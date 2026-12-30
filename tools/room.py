#!/usr/bin/env -S python3 -I
"""Lets a run start when its machine has room for it, by what the run says it needs.

usage: room.py --mem GB --cpu THREADS [--alone] [--name TEXT] [--waited FILE] -- COMMAND [ARGS...]
       room.py --list       what runs and what waits on this machine, its limits and where they come from

The command takes a ticket, waits its turn, runs COMMAND, signs off, and ends with COMMAND's exit code. First come, first
served: nothing starts before a run that came earlier and still waits. A run starts when, with what it needs added,
  - the memory and the threads the runs have asked for stay within the machine's limits `mem` and `cpu`;
  - all that is in use on the machine, other programs too, stays within `used` (a run counts for what it asked, or for
    what it has taken if that is more).
--alone: it starts when no other run is registered, and none starts beside it (a run whose time is measured). What runs
without a ticket it cannot wait for (it may never end): how many threads were busy at the start is told and logged.
--waited FILE: how long it waited is written there, so that the times COMMAND measures of itself are its own, and with it
everything else room.py says, so that COMMAND's output stays its own (else it goes to stderr). A run that waits says why
at once and again every ten minutes.
A run that asks more than the machine's limits ever give is refused (exit 2).

The state is one directory a machine, ~/.run-room (ROOM_DIR), shared by every checkout and session. Its file `limits`
holds lines like `mem = 53`, `cpu = 48`, `used = 56` (GB, threads, GB; `#` begins a comment), read anew at every look, so
a change acts at once on the runs that wait (one that cannot be read leaves them the limits they had); without it: the machine's memory less 4 GB, its threads, its memory less 3 GB.
A ticket is held by a lock on its file that COMMAND inherits, so it is gone when the last of its programs is, however it
ended (so give no ticket to what leaves a daemon behind, as ./gradlew does). A run ended by a signal: all its programs get
it. A run inside a run that has a ticket takes none of its own. ROOM=off: no tickets, COMMAND runs at once.
Every ended run is a line in `log`: what it asked, the most it took, the time it waited and ran.
"""
import argparse, fcntl, json, os, signal, subprocess, sys, time

DIR = os.environ.get("ROOM_DIR") or os.path.expanduser("~/.run-room")
LOOK = float(os.environ.get("ROOM_LOOK", "2"))  # s between two looks
AGAIN = float(os.environ.get("ROOM_AGAIN", "600"))  # s after which a run that waits says so again
GB = 1024.0 * 1024.0  # kB in a GB


def meminfo():
    m = {}
    with open("/proc/meminfo") as f:
        for line in f:
            k, v = line.split(":")
            m[k] = int(v.split()[0]) / GB
    return m


class Unreadable(Exception):
    pass


def limits():
    total = meminfo()["MemTotal"]
    out = {"mem": total - 4.0, "cpu": float(os.cpu_count()), "used": total - 3.0}
    try:
        with open(os.path.join(DIR, "limits")) as f:
            for line in f:
                line = line.split("#")[0].strip()
                if line:
                    k, v = (x.strip() for x in line.split("="))
                    if k not in out:
                        raise ValueError(k)
                    out[k] = float(v)
    except FileNotFoundError:
        pass
    except ValueError as e:
        raise Unreadable(f"{DIR}/limits cannot be read: {e}")
    return out


def procs():
    """GB resident by process, and the processes each one started."""
    rss, kids = {}, {}
    page = os.sysconf("SC_PAGE_SIZE") / 1024.0
    for p in filter(str.isdigit, os.listdir("/proc")):
        try:
            with open(f"/proc/{p}/stat") as f:
                s = f.read()
        except OSError:
            continue
        rest = s[s.rindex(")") + 2:].split()
        rss[int(p)] = int(rest[21]) * page / GB
        kids.setdefault(int(rest[1]), []).append(int(p))
    return rss, kids


def tree(root, kids):
    out = [root]
    for p in out:
        out += kids.get(p, [])
    return out


def rss_by_root(roots):
    """GB resident of each process of roots and all it started."""
    rss, kids = procs()
    return {r: sum(rss.get(p, 0.0) for p in tree(r, kids)) for r in roots}


def busy(seconds):
    """How many threads of the machine were busy, over that long."""
    def ticks():
        with open("/proc/stat") as f:
            t = [int(x) for x in f.readline().split()[1:9]]
        return sum(t), t[3] + t[4]
    a = ticks()
    time.sleep(seconds)
    b = ticks()
    return os.cpu_count() * (1.0 - (b[1] - a[1]) / max(1, b[0] - a[0]))


class Locked:
    """One at a time over the state."""

    def __enter__(self):
        os.makedirs(os.path.join(DIR, "tickets"), exist_ok=True)
        self.f = open(os.path.join(DIR, "lock"), "w")
        fcntl.flock(self.f, fcntl.LOCK_EX)

    def __exit__(self, *_):
        self.f.close()


def tickets():
    """The tickets held, in the order they were taken; those nobody holds any more are cleared away. (Locked.)"""
    out = []
    d = os.path.join(DIR, "tickets")
    for name in sorted(os.listdir(d)):
        path = os.path.join(d, name)
        with open(path) as f:
            try:
                fcntl.flock(f, fcntl.LOCK_EX | fcntl.LOCK_NB)
                os.unlink(path)
                continue
            except BlockingIOError:
                out.append(json.load(f))
    return out


def why_not(me, all_, lim):
    """Why the run `me` may not start now, or None."""
    for t in all_:
        if t["seq"] < me["seq"] and not t["runs"]:
            return f"{t['name']} came first and waits"
    runs = [t for t in all_ if t["runs"]]
    if me["alone"] and runs:
        return f"it is to run alone and {len(runs)} other(s) run"
    for t in runs:
        if t["alone"]:
            return f"{t['name']} runs alone"
    mem, cpu = (sum(t[k] for t in runs) for k in ("mem", "cpu"))
    if mem + me["mem"] > lim["mem"] + 1e-9:
        return f"memory: the runs have asked {mem:.1f} of {lim['mem']:.0f} GB"
    if cpu + me["cpu"] > lim["cpu"] + 1e-9:
        return f"threads: the runs have asked {cpu:g} of {lim['cpu']:g}"
    took = rss_by_root([t["pid"] for t in runs])
    m = meminfo()
    used = m["MemTotal"] - m["MemAvailable"] + sum(max(0.0, t["mem"] - took[t["pid"]]) for t in runs)
    if used + me["mem"] > lim["used"] + 1e-9:
        return f"memory: {used:.1f} GB in use on the machine or promised, at most {lim['used']:.0f}"
    return None


def show():
    lim = limits()
    with Locked():
        all_ = tickets()
    took = rss_by_root([t["pid"] for t in all_])
    m = meminfo()
    print(f"limits: runs {lim['mem']:.0f} GB and {lim['cpu']:g} threads; in use on the machine at most {lim['used']:.0f} GB, now {m['MemTotal'] - m['MemAvailable']:.1f}")
    try:
        with open(os.path.join(DIR, "limits")) as f:
            print("".join("  " + line for line in f if line.startswith("#")), end="")
    except FileNotFoundError:
        print(f"  (no {DIR}/limits: reckoned from the machine)")
    for t in all_:
        since = time.strftime("%F %T", time.localtime(t["since"]))
        print(f"{'runs ' if t['runs'] else 'waits'} {since}  {t['mem']:5.1f} GB (has {took[t['pid']]:.1f})  {t['cpu']:3g} threads{'  alone' if t['alone'] else ''}  pid {t['pid']}  {t['name']}")
    if not all_:
        print("nothing runs or waits")


def main():
    a = argparse.ArgumentParser(usage=__doc__.split("\n\n")[1], add_help=False)
    a.add_argument("--mem", type=float)
    a.add_argument("--cpu", type=float)
    a.add_argument("--alone", action="store_true")
    a.add_argument("--name")
    a.add_argument("--waited")
    a.add_argument("--list", action="store_true")
    a.add_argument("command", nargs=argparse.REMAINDER)
    o = a.parse_args()
    if o.list:
        return show()
    cmd = o.command[1:] if o.command[:1] == ["--"] else o.command
    if not cmd or o.mem is None or o.cpu is None or not o.mem > 0 or not o.cpu > 0:
        a.error("--mem, --cpu (both more than 0) and a command")
    if os.environ.get("ROOM") == "off" or os.environ.get("ROOM_TICKET"):
        os.execvp(cmd[0], cmd)
    lim = limits()
    if o.mem > min(lim["mem"], lim["used"]) or o.cpu > lim["cpu"]:
        print(f"room: refused: {o.mem:g} GB and {o.cpu:g} threads asked, this machine gives at most {min(lim['mem'], lim['used']):.1f} GB and {lim['cpu']:g}", file=sys.stderr)
        return 2
    if o.waited:
        open(o.waited, "w").close()

    def say(text):
        if o.waited:
            with open(o.waited, "a") as f:
                f.write(text + "\n")
        else:
            print("room: " + text, file=sys.stderr, flush=True)

    name = (o.name or " ".join(cmd))[:120].replace("\n", " ")

    child, got = None, []

    def on(sig, _):
        got.append(sig)
        if child is not None and child.poll() is None:
            pass_on(sig)

    def pass_on(sig):
        # (all of them: /usr/bin/time, for one, dies of it and leaves what it measures running)
        for p in tree(child.pid, procs()[1]):
            try:
                os.kill(p, sig)
            except ProcessLookupError:
                pass

    for s in (signal.SIGTERM, signal.SIGINT, signal.SIGHUP):
        signal.signal(s, on)

    with Locked():
        path = os.path.join(DIR, "seq")
        try:
            with open(path) as f:
                seq = int(f.read()) + 1
        except (FileNotFoundError, ValueError):  # (the first one, or a write cut off)
            seq = max([int(x) for x in os.listdir(os.path.join(DIR, "tickets"))], default=0) + 1
        with open(path, "w") as f:
            f.write(str(seq))
        me = {"seq": seq, "pid": os.getpid(), "name": name, "mem": o.mem, "cpu": o.cpu, "alone": o.alone, "runs": False, "since": time.time()}
        mine = open(os.path.join(DIR, "tickets", f"{seq:09d}"), "w")
        fcntl.flock(mine, fcntl.LOCK_EX)

        def write():
            mine.seek(0)
            mine.write(json.dumps(me))
            mine.truncate()
            mine.flush()

        write()
    said, last, bad = None, 0.0, None
    while True:
        if got:
            return 128 + got[0]
        try:
            lim, bad = limits(), None
        except Unreadable as e:
            if str(e) != bad:
                bad = str(e)
                say(f"{time.strftime('%T')} {bad}; the limits as they were hold")
        with Locked():
            why = why_not(me, tickets(), lim)
            if why is None:
                waited = time.time() - me["since"]
                me.update(runs=True, since=time.time())
                write()
                break
        if why.split(":")[0] != said or time.time() - last >= AGAIN:
            said, last = why.split(":")[0], time.time()
            say(f"{time.strftime('%T')} {name} waits: {why}")
        time.sleep(LOOK)
    peak, beside = 0.0, ""
    if o.alone:
        beside = f"; alone, {busy(1.0):.1f} threads of the machine busy at its start"
    if o.waited or o.alone:
        say(f"waited {waited:.0f} s for room{beside}")
    if got:
        return 128 + got[0]
    try:
        child = subprocess.Popen(cmd, pass_fds=(mine.fileno(),), env={**os.environ, "ROOM_TICKET": str(seq)})
    except OSError as e:
        print(f"room: {cmd[0]}: {e.strerror}", file=sys.stderr)
        return 127
    if got:
        pass_on(got[0])  # (it came while the command was being started)
    while True:
        try:
            rc = child.wait(timeout=LOOK if peak else min(LOOK, 0.2))
            break
        except subprocess.TimeoutExpired:
            peak = max(peak, rss_by_root([child.pid])[child.pid])
    rc = rc if rc >= 0 else 128 - rc
    over = "  MORE THAN ASKED" if peak > 1.05 * o.mem else ""
    with Locked(), open(os.path.join(DIR, "log"), "a") as f:
        f.write(f"{time.strftime('%F %T')}  asked {o.mem:.1f} GB {o.cpu:g} threads, took {peak:.1f} GB{over}; waited {waited:.0f} s{beside}, ran {time.time() - me['since']:.0f} s, exit {rc}: {name}\n")
    if over:
        say(f"{name} took {peak:.1f} GB and had asked {o.mem:g}")
    return rc


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Unreadable as e:
        sys.exit(f"room: {e}")
