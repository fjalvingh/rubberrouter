"""The RubberRouter plugin's work outside KiCad's windows: its settings, finding Java, the router and a
Python that can export a board, and the commands it runs. Nothing here needs wx; `plugin.py` is the part
inside KiCad.

How a board is routed (`plugin.py` calls these in this order):

1. The board as it stands in the editor is written to a work folder of its own as `board.kicad_pcb`
   (`pcbnew.SaveBoard`, without its project settings: the open project is not touched), and the
   project file and the custom rules beside the board file are copied there as `board.kicad_pro` and
   `board.kicad_dru` (`stage_project`). The router reads all three beside the DSN.
2. A Python of its own (`find_python`) runs `prepare.py` on that copy: the Specctra DSN.
3. Java runs the router's own window on the DSN with `--ses board.ses --notes board.notes.json`
   (`window_command`, the default, so that a long routing can be watched): it starts routing unless
   told not to within a few seconds, and when the routing is done asks whether to bring it back; yes
   writes `board.ses` and the notes and closes the window. Or, without the window, the router runs
   unseen (`router_command`) and writes the same two files.
4. The plugin imports the session into the board in the editor, and has KiCad draw its own teardrops
   where that was chosen (`plugin.py`, `teardrops_on`).
"""
import json
import os
import re
import shlex
import shutil
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))

# the Java the router is built for
JAVA_NEEDED = 25

DEFAULTS = {
    "java": "",  # the java executable; empty: JAVA_HOME's, else the one on the path
    "jar": "",  # the router's jar; empty: the newest in the plugin's own jar folder
    "memory_gb": 4,  # the most memory the router may take (Java's -Xmx)
    "workers": 4,  # threads
    "pair_names": "",  # the placing: pairs only KiCad knows by their names, taken as pairs too (--pair-names)
    "options": "",  # more for the router: -D... and -X... go to Java, the rest to the router
    "teardrops": "kicad",  # one of TEARDROPS
    "fill_zones": True,  # fill the zones after the traces are in
    "stop_at_pairs": True,  # end after the differential pairs where one cannot be laid (-Dwe.pairs.stop)
    "via_in_pad": "ask",  # one of VIA_IN_PAD: a via on a small pad that no trace can leave (-Dwe.viaInPad)
    "window": True,  # route in the router's own window, to watch it (the user, 2026-12-15: the default)
}

# A via on a pad that a pin is soldered to (a ball of a fine ball grid that no trace can leave): the board's maker
# has to fill and cap it, so it is the owner's choice. "ask": the router ends before it routes and names the pads.
VIA_IN_PAD = (("ask", "Stop and say so, where the board needs them"), ("true", "Make them (filled and capped vias)"), ("false", "Never: such pads stay open"))
VIA_IN_PAD_LABEL = "Vias on pads"

# Whose teardrops, as the dialog names them. A session file has tracks and vias only, so the router's own
# teardrops come in as fans of short tracks, which mislead what counts tracks or adds up their lengths.
TEARDROPS = (("kicad", "KiCad's own"), ("tracks", "As short tracks"), ("none", "None"))


def settings_path():
    """Where the settings are kept: KiCad's own settings folder, else ~/.config."""
    try:
        import pcbnew

        base = pcbnew.SETTINGS_MANAGER.GetUserSettingsPath()
    except Exception:
        base = os.path.join(os.path.expanduser("~"), ".config")
    return os.path.join(base, "rubberrouter.json")


def load_settings():
    s = dict(DEFAULTS)
    try:
        with open(settings_path(), encoding="utf-8") as f:
            got = json.load(f)
        s.update({k: v for k, v in got.items() if k in DEFAULTS})
        if s["teardrops"] not in dict(TEARDROPS):
            s["teardrops"] = DEFAULTS["teardrops"]
        if s["via_in_pad"] not in dict(VIA_IN_PAD):
            s["via_in_pad"] = DEFAULTS["via_in_pad"]
    except (OSError, ValueError):
        pass
    return s


def save_settings(s):
    try:
        os.makedirs(os.path.dirname(settings_path()), exist_ok=True)
        with open(settings_path(), "w", encoding="utf-8") as f:
            json.dump({k: s[k] for k in DEFAULTS}, f, indent=2)
    except OSError:
        pass  # (the settings are then asked for again next time)


def _exe(name):
    return name + ".exe" if os.name == "nt" else name


def no_window():
    """Keyword arguments that keep a console window from opening on Windows."""
    return {"creationflags": 0x08000000} if os.name == "nt" else {}


def find_java(configured):
    """The java executable: the one configured, else JAVA_HOME's, else the one on the path; or None."""
    for c in (configured, os.path.join(os.environ.get("JAVA_HOME", ""), "bin", _exe("java")) if os.environ.get("JAVA_HOME") else "", shutil.which("java")):
        if c and (os.path.isfile(c) or shutil.which(c)):
            return c
    return None


def java_major(java):
    """The major version of a java executable (25 for 25.0.1, 8 for 1.8), or 0 if it cannot be run."""
    try:
        out = subprocess.run([java, "-version"], capture_output=True, text=True, timeout=60, **no_window())
    except (OSError, subprocess.SubprocessError):
        return 0
    m = re.search(r'version "(\d+)(?:\.(\d+))?', out.stderr + out.stdout)
    if not m:
        return 0
    major = int(m.group(1))
    return int(m.group(2) or 0) if major == 1 else major


def find_jar(configured):
    """The router's jar: the one configured, else the newest in the plugin's own `jar` folder; or None."""
    if configured and os.path.isfile(configured):
        return configured
    folder = os.path.join(HERE, "jar")
    if os.path.isdir(folder):
        jars = sorted((os.path.getmtime(os.path.join(folder, f)), f) for f in os.listdir(folder) if f.endswith(".jar"))
        if jars:
            return os.path.join(folder, jars[-1][1])
    return None


def find_python():
    """A Python that can import pcbnew, to run `prepare.py` in: KiCad's own first; or None."""
    seen = []
    exe = sys.executable or ""
    base = os.path.dirname(exe)
    candidates = []
    if os.path.basename(exe).lower().startswith("python"):
        candidates.append(exe)
    candidates += [os.path.join(base, _exe("python3")), os.path.join(base, _exe("python")), getattr(sys, "_base_executable", "")]
    candidates += [shutil.which("python3"), shutil.which("python")]
    for c in candidates:
        if not c or c in seen or not os.path.isfile(c):
            continue
        seen.append(c)
        try:
            r = subprocess.run([c, "-c", "import pcbnew"], capture_output=True, timeout=120, **no_window())
            if r.returncode == 0:
                return c
        except (OSError, subprocess.SubprocessError):
            pass
    return None


def work_dir():
    """A new folder for one routing: the board copy, the DSN, the session, the log."""
    return tempfile.mkdtemp(prefix="rubberrouter-")


def stage_project(board_file, work, stem="board"):
    """Copies the project file and the custom rules beside the board file into `work` as stem.kicad_pro
    and stem.kicad_dru, where there are such files; returns the extensions copied."""
    base = os.path.splitext(board_file)[0]
    copied = []
    for ext in (".kicad_pro", ".kicad_dru"):
        if os.path.isfile(base + ext):
            shutil.copy2(base + ext, os.path.join(work, stem + ext))
            copied.append(ext)
    return copied


def prepare_command(python, pcb, dsn):
    return [python, os.path.join(HERE, "prepare.py"), pcb, dsn]


def split_options(text):
    """The options typed for the router: those for Java (-D..., -X...) and those for the router."""
    jvm, prog = [], []
    for t in shlex.split(text or "", posix=os.name != "nt"):
        (jvm if t.startswith("-D") or t.startswith("-X") else prog).append(t)
    return jvm, prog


def pairs_option(stop_at_pairs):
    """The switch for what a differential pair that cannot be laid does. (Put before the options typed: Java takes the last.)"""
    return [] if stop_at_pairs else ["-Dwe.pairs.stop=false"]


def via_in_pad_option(choice):
    """The switch for a via on a small pad that no trace can leave; none where the router is to stop and say so."""
    return ["-Dwe.viaInPad=" + choice] if choice in ("true", "false") else []


def refused_text(log_text):
    """Why the router took no board (exit status 6), in its own words from its log, with the plugin's setting named
    where the router names its switch; "" if the log has no such line."""
    said = ""
    for line in (log_text or "").splitlines():
        if line.startswith("rr: error: "):
            said = line[len("rr: error: "):].strip()
    if "-Dwe.viaInPad" in said:
        cut = said.find(" Say which it is to be:")
        said = (said[:cut] if cut > 0 else said) + (
            ' Press RubberRouter again and set "%s": "%s" or "%s". Or change the board: a narrower trace or a smaller'
            " clearance for these nets in its rules may let a trace through." % (VIA_IN_PAD_LABEL, VIA_IN_PAD[1][1], VIA_IN_PAD[2][1]))
    return said


# The label of the plugin's tick box; the router's window names it too (MainWindow.offerToBringBack).
STOP_LABEL = "Stop when a differential pair cannot be laid"


def kinds(data):
    """KINDS in the order they are shown: the differential pairs up front where the run stopped after them."""
    if data.get("summary", {}).get("stopped"):
        return sorted(KINDS, key=lambda k: {"rule": 0, "pair": 1}.get(k[0], 2))
    return list(KINDS)


def to_do(note):
    """Whether there is something to do on a note: a remark, or a pair laid as asked, is only to know."""
    return note.get("kind") != "remark" and note.get("severity") != "info"


def groups(data):
    """The notes in the window's groups, [(name, notes, whether there is something to do on them)]: by their kind, those with
    something to do first; what is only to know comes after, in groups of its own that count as dealt with."""
    out, known = [], []
    for kind, label in kinds(data):
        notes = [n for n in data["notes"] if n.get("kind") == kind]
        work = [n for n in notes if to_do(n)]
        rest = [n for n in notes if not to_do(n)]
        if work:
            out.append((label, work, True))
        if rest:
            known.append((label if kind == "remark" else label + ", nothing to do", rest, False))
    return out + known


def head_text(data):
    """The routing in a line: how much is routed; of a run that stopped after the pairs, how many of those."""
    s = data.get("summary", {})
    board = data.get("board", "The board")
    if s.get("stopped"):
        return "%s: routing STOPPED, %s of %s differential pairs laid" % (board, s.get("pairs_laid", "?"), s.get("pairs", "?"))
    return "%s: %s of %s connections routed" % (board, s.get("routed", "?"), s.get("connections", "?"))


def stopped_text(data):
    """Of a run that stopped after the pairs: what KiCad then shows, and what can be done; else None."""
    if not data.get("summary", {}).get("stopped"):
        return None
    return (
        "KiCad counts every connection of the board that is not routed, so it reports many more than the pairs below.\n"
        "What you can do:\n"
        "1. Lay the pairs below by hand, lock their tracks and vias, and press RubberRouter again. Or\n"
        '2. press RubberRouter again and untick "%s": the whole board is then routed, '
        "with a pair that cannot be laid as two loose traces." % STOP_LABEL
    )


def router_command(java, jar, memory_gb, workers, options, dsn, ses, notes=None, teardrops="tracks", stop_at_pairs=True, via_in_pad="ask"):
    jvm, prog = split_options(options)
    jvm = pairs_option(stop_at_pairs) + via_in_pad_option(via_in_pad) + jvm
    more = ["--notes", notes] if notes else []
    more.append("--ses-teardrops" if teardrops == "tracks" else "--no-ses-teardrops")
    return [java, "-Xmx%dg" % int(memory_gb), *jvm, "-jar", jar, dsn, "-o", ses, "--workers", str(int(workers)), *more, *prog]


# ---- placing parts ----
#
# The router reads the board copy itself (`rr --place`; no DSN, so no Python of its own is needed) and
# writes a session that names the parts it placed. The plugin moves those parts in the editor by it, and
# does not import the session: KiCad's import takes every track and via that is not locked off the board.


def place_command(java, jar, memory_gb, pcb, ses=None, only=(), pair_names=""):
    """The command that places the parts outside the board, or just those `only` names, wherever they are;
    without `ses` it only tells which. `pair_names`: nets to take as pairs that only KiCad takes for one."""
    cmd = [java, "-Xmx%dg" % int(memory_gb), "-jar", jar, "--place"]
    if only:
        cmd += ["--move", ",".join(only), "--only", ",".join(only)]
    if pair_names:
        cmd += ["--pair-names", pair_names]
    return cmd + (["-o", ses] if ses else ["--list"]) + [pcb]


def can_be_named(ref):
    """Whether a part's reference can be given to the router: "," and "*" have a meaning of their own there."""
    return bool(ref) and not re.search(r"[,*]", ref) and ref == ref.strip()


def to_place(text):
    """The parts `rr --place` says it would place (what it prints with --list)."""
    out = []
    for m in re.finditer(r"^to place, (?:outside the board|named): \d+ \((.*)\)$", text, re.M):
        out += m.group(1).split(" ")
    return out


def loose_pairs(text):
    """The pairs of nets that KiCad takes for differential pairs by their names and `rr --place` does not:
    "SRXP00 and SRXN00, ..."; "" for none."""
    m = re.search(r"^\d+ pairs? of nets (?:is a differential pair|are differential pairs) to KiCad by the names alone, "
                  r"and not placed as (?:one|such): (.*?)(?: \(--pair-names names those that are\))?$", text, re.M)
    return m.group(1) if m else ""


def not_placed(text):
    """The lines in which `rr --place` names parts it could not place."""
    return [line for line in text.splitlines() if line.startswith("not placed, ")]


def board_full(text):
    """What `rr --place` says of a board too full for the room it wants: its line without "note: "; "" when it is not."""
    m = re.search(r"^note: (the board is full: .*)$", text, re.M)
    return m.group(1) if m else ""


def placements(ses):
    """What a session of `rr --place` says: [(reference, x mm, y mm, KiCad's angle)], y down as in KiCad.
    (A part keeps its side; on the back a Specctra angle is half a turn from KiCad's.)"""
    out = []
    with open(ses, encoding="utf-8") as f:
        for line in f:
            m = re.match(r'\s*\(place "([^"]+)" (-?\d+) (-?\d+) (front|back) (\S+)\)\s*$', line)
            if m:
                turn = float(m.group(5)) - (180.0 if m.group(4) == "back" else 0.0)
                out.append((m.group(1), int(m.group(2)) / 1e4, -int(m.group(3)) / 1e4, turn % 360.0))
    return out


# ---- the notes on a routing, kept beside the board ----
#
# The router writes its notes on the result (`--notes`, JSON: a summary and one note each, with an id
# that stays the same from one routing to the next). After the import the plugin keeps them beside the
# board as BOARD.rubberrouter-notes.json, with what was marked done ("done": id -> {"when", "how"}), so
# that the window of notes can be opened again in a later session.


def via_drills(ses):
    """The drill (mm) of each via of the session, by its place: {(x, y) in whole um of the board: drill}.
    KiCad's import leaves a via's drill unset, and it then takes that of its net's class: a small via of a net
    whose class has a larger one (under a ball grid) would get the larger hole, and too narrow a ring. The
    router's name for such a via gives its hole 0.001 um more, which KiCad does keep; here it is the hole meant."""
    with open(ses, encoding="utf-8", errors="replace") as f:
        text = f.read()
    per_um = float((re.search(r"\(resolution\s+um\s+(\d+)", text) or [0, 10])[1])
    out = {}
    for hole, x, y in re.findall(r'\(via\s+"?[^"\s()]*_[\d.]+:([\d.]+)_um"?\s+(-?[\d.]+)\s+(-?[\d.]+)', text):
        out[(round(float(x) / per_um), round(-float(y) / per_um))] = round(float(hole), 2) / 1000.0
    return out


def broken_net_points(ses, names):
    """Where the copper of the nets with a line break in their name lies: {(x, y) in nm of the board: the net's name},
    for every point of their wires and vias in the session. A sheet whose name ends in a line break gives its nets
    such names; the session has the break as backslash and n (KiCad refuses a name over two lines), KiCad's import
    finds no net of that name and leaves the copper without one. `names` are the board's net names."""
    broken = {n.replace("\n", "\\n"): n for n in names if "\n" in n}
    if not broken:
        return {}
    with open(ses, encoding="utf-8", errors="replace") as f:
        text = f.read()
    res = re.search(r"\(routes\s*\(resolution\s+(\w+)\s+(\d+)\)", text)
    nm = {"um": 1000.0, "mm": 1e6, "mil": 25400.0, "inch": 2.54e7}[res.group(1).lower()] / float(res.group(2))
    out = {}
    for m in re.finditer(r'\(net "([^"\n]*)"(.*?)(?=\n\s*\(net |\Z)', text, re.S):
        if m.group(1) not in broken:
            continue
        for w in re.finditer(r"\((?:path|qarc) \S+ \S+((?:\s+-?[\d.]+)+)\)|\(via \S+\s+(-?[\d.]+) (-?[\d.]+)\)", m.group(2)):
            v = [float(x) for x in (w.group(1).split() if w.group(1) else [w.group(2), w.group(3)])]
            for i in range(0, len(v) - 1, 2):
                out[(round(v[i] * nm), round(-v[i + 1] * nm))] = broken[m.group(1)]
    return out


def net_at(points, ends):
    """The net whose copper has one of these ends (`broken_net_points`; nm), or None: a nm either way is the same."""
    for x, y in ends:
        for dx in (0, -1, 1):
            for dy in (0, -1, 1):
                if (x + dx, y + dy) in points:
                    return points[(x + dx, y + dy)]
    return None


def drill_at(drills, x_mm, y_mm):
    """The drill of the via at that place of the board (`via_drills`), or None: a um either way is the same place."""
    x, y = round(x_mm * 1000), round(y_mm * 1000)
    for dx in (0, -1, 1):
        for dy in (0, -1, 1):
            if (x + dx, y + dy) in drills:
                return drills[(x + dx, y + dy)]
    return None


def notes_path(board_file):
    """Where the notes of a board are kept: beside its file."""
    return os.path.splitext(board_file)[0] + ".rubberrouter-notes.json"


def load_notes(path):
    """The notes kept at `path`, or None."""
    try:
        with open(path, encoding="utf-8") as f:
            data = json.load(f)
    except (OSError, ValueError):
        return None
    if not isinstance(data, dict) or not isinstance(data.get("notes"), list):
        return None
    data.setdefault("done", {})
    return data


def save_notes(path, data):
    """Writes the notes to `path` (whole, through a file beside it, so a failed write leaves the old)."""
    tmp = path + ".tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
    os.replace(tmp, path)


def keep_notes(routed_notes, board_file):
    """After an import: the router's notes (the file it wrote) kept beside the board, with the board's
    name. A new routing starts a new list: what was marked done on the last one is not carried over,
    since the router has laid every track that was not locked afresh. Returns the path, or None."""
    data = load_notes(routed_notes)
    if data is None:
        return None
    data["board"] = os.path.basename(board_file)
    data["done"] = {}
    path = notes_path(board_file)
    save_notes(path, data)
    return path


def note_teardrops_off(routed_notes, pads, vias):
    """Adds to the router's notes that the plugin left off the teardrops of `pads` (by name, REF-PIN) and of
    `vias` vias, which would have reached into an area closed to tracks."""
    data = load_notes(routed_notes)
    if data is None or not (pads or vias):
        return
    what = " and ".join("%d %s%s" % (n, one, "" if n == 1 else "s") for n, one in ((len(pads), "pad"), (vias, "via")) if n)
    data["notes"].append({
        "id": "plugin:teardropsOff",
        "kind": "remark",
        "severity": "info",
        "net": "",
        "pads": pads,
        "title": "No teardrops at %s beside an area closed to tracks" % what,
        "text": "KiCad's teardrops are turned off at %s: they would reach, or nearly, into a rule area closed to tracks. KiCad draws a teardrop "
        "there all the same, and its design rule check then calls it an item that is not allowed." % what,
    })
    save_notes(routed_notes, data)


def split_pad(name, has_part):
    """A pad's name as the DSN gives it, REF-PIN, as (ref, pin): the first split whose ref is a part on
    the board (`has_part(ref)`), since a pin's name may hold a '-' too; None if none is."""
    i = name.find("-")
    while i > 0:
        if has_part(name[:i]):
            return name[:i], name[i + 1:]
        i = name.find("-", i + 1)
    return None


KINDS = [  # (kind, the group's name in the window), in the window's order
    ("rule", "Design rules broken"),
    ("open", "Open connections"),
    ("hand", "To finish by hand"),
    ("plane", "Planes"),
    ("pair", "Differential pairs"),
    ("remark", "Remarks"),
]


def picture_page(note, folder):
    """A note's picture (an SVG the router drew: where a differential pair's trouble is) as a page of its own for the
    browser, written to `folder`. Returns its path, or None if the note has none."""
    svg = note.get("picture")
    if not isinstance(svg, str) or not svg.lstrip().startswith("<svg"):
        return None
    esc = lambda s: s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    name = "".join(c if c.isascii() and c.isalnum() else "_" for c in note.get("title", ""))[:80] or "picture"
    path = os.path.join(folder, name + ".html")
    with open(path, "w", encoding="utf-8") as f:
        f.write(
            '<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><title>%s</title><style>body{background:#14181a;color:#e8e4da;'
            "font-family:sans-serif;margin:1em;line-height:1.45}svg{width:100%%;height:auto;max-height:85vh}</style></head><body><h2>%s</h2>"
            "<p>%s</p>%s</body></html>" % (esc(note.get("title", "")), esc(note.get("title", "")), esc(note.get("text", "")), svg)
        )
    return path


def nothing_text(data):
    """What the window says where the router left no notes: (title, text)."""
    s = data.get("summary", {})
    if s.get("exit") == 0:
        return (
            "Nothing to look at",
            "Every connection is routed, the result measured clean, and the router has nothing to remark on. "
            "KiCad's own check (DRC) has the last word.",
        )
    return ("No notes", s.get("said") or "The router left no notes on this routing.")


def report_text(data):
    """The notes as plain text, for a file beside the board."""
    s = data.get("summary", {})
    out = [
        "RubberRouter notes on %s (%s, %s)" % (data.get("board", "the board"), data.get("router", ""), data.get("made", "")),
        "%s, %s vias. %s" % (head_text(data), s.get("vias", "?"), s.get("said", "")),
        "",
    ]
    if stopped_text(data):
        out += [stopped_text(data), ""]
    done = data.get("done", {})
    for label, notes, work in groups(data):
        if work:
            out.append("%s (%d, %d done)" % (label, len(notes), sum(1 for n in notes if n.get("id") in done)))
        else:
            out.append("%s (%d)" % (label, len(notes)))
        for n in notes:
            d = done.get(n.get("id")) if work else None
            out.append("  %s %s" % (("[x]" if d else "[ ]") if work else "-", n.get("title", "")))
            out.append("      " + n.get("text", ""))
            if d:
                out.append("      done %s%s" % (d.get("when", ""), ": " + d["how"] if d.get("how") else ""))
        out.append("")
    return "\n".join(out)


def window_command(java, jar, memory_gb, options, dsn, ses, notes=None, teardrops="tracks", stop_at_pairs=True, via_in_pad="ask"):
    """The router's window opened on the DSN, bringing the routing back to `ses` (and its notes to
    `notes`); the program options are the window's own settings, so only those for Java are passed."""
    jvm, _ = split_options(options)
    jvm = pairs_option(stop_at_pairs) + via_in_pad_option(via_in_pad) + jvm
    cmd = [java, "-Xmx%dg" % int(memory_gb), *jvm, "-jar", jar, "--app", dsn, "--ses", ses]
    if notes:
        cmd += ["--notes", notes]
    # (whatever the window's own setting says, which is kept for boards opened without KiCad)
    cmd.append("--ses-teardrops" if teardrops == "tracks" else "--no-ses-teardrops")
    return cmd


# The router's exit status (`rr`, "Running" in its documentation).
STATUS = {
    0: "every connection routed and the result measured clean",
    1: "the result is clean, but some connections are open",
    2: "the router was given a wrong command line",
    3: "the result breaks a design rule: check it before you keep it",
    4: "a differential pair could not be laid as a pair (the log says which, where and why)",
    5: "the result is clean, but one of the routings it was chosen from failed: a fault of the router, please report"
       " it with the log",
    6: "the board or a file with it could not be used: the log says which and why",
    7: "the router ran out of memory: give it more in the plugin's settings",
    8: "the router failed, a fault of its own: please report it with the log",
}
# Those with a result to import.
WITH_RESULT = (0, 1, 3, 4, 5)


def verdict(rc, ses_written, notes, log_text=""):
    """The router's verdict for the plugin's window: its own words from its notes file where it stopped after the
    pairs, and from its log where it took no board."""
    if rc == 6 and refused_text(log_text):
        return "Router: " + refused_text(log_text) + " Nothing was changed on the board."
    try:
        with open(notes, encoding="utf-8") as f:
            s = json.load(f).get("summary", {})
    except (OSError, ValueError, TypeError):
        s = {}
    if s.get("stopped") and ses_written:
        return s.get("said", "") + " Import what was laid to see where the trouble is."
    return "Router: %s (exit status %d)." % (said(rc, ses_written), rc)


def said(rc, ses_written):
    """What the router's exit status means. Java itself ends with 1 when it cannot start (the memory asked
    for is not there, the jar is damaged): then there is no session."""
    if rc in WITH_RESULT and not ses_written:
        return "it did not start or ended without a result: see the log"
    return STATUS.get(rc, "it ended with an error")
