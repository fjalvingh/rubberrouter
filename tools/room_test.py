#!/usr/bin/env python3
"""The tests of room.py, in a state directory of their own: python3 tools/room_test.py (some 15 seconds)."""
import os, re, signal, subprocess, sys, tempfile, time, unittest

ROOM = os.path.join(os.path.dirname(os.path.abspath(__file__)), "room.py")


class RoomTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = self.tmp.name
        self.env = {k: v for k, v in os.environ.items() if not k.startswith("ROOM")}
        self.env.update(ROOM_DIR=self.dir, ROOM_LOOK="0.1")
        self.limits("mem = 10\ncpu = 8 # threads\nused = 100000\n")
        self.started = []

    def tearDown(self):
        for p in self.started:
            if p.poll() is None:
                p.terminate()
            p.communicate()
        self.tmp.cleanup()

    def limits(self, text):
        with open(self.dir + "/limits.new", "w") as f:
            f.write(text)
        os.rename(self.dir + "/limits.new", self.dir + "/limits")

    def run_(self, name, mem, cpu, seconds, *more, env=None):
        """A run that writes `+name` when it starts and `-name` when it ends."""
        c = f"echo +{name} >> {self.dir}/seen; sleep {seconds}; echo -{name} >> {self.dir}/seen"
        p = subprocess.Popen([ROOM, "--mem", str(mem), "--cpu", str(cpu), "--name", name, *more, "--", "bash", "-c", c], env=env or self.env, stderr=subprocess.PIPE, text=True)
        self.started.append(p)
        self.until(lambda: re.search(rf"\b{name}$", self.list(), re.M) or p.poll() is not None or f"-{name}" in self.seen())
        return p

    def seen(self):
        return self.text("seen").split()

    def text(self, name):
        try:
            with open(self.dir + "/" + name) as f:
                return f.read()
        except FileNotFoundError:
            return ""

    def list(self):
        return subprocess.run([ROOM, "--list"], env=self.env, capture_output=True, text=True, check=True).stdout

    def until(self, what, most=10.0):
        end = time.time() + most
        while not what():
            self.assertLess(time.time(), end, "not in time: " + self.list() + str(self.seen()))
            time.sleep(0.02)

    def ended(self, *runs):
        for p in runs:
            self.assertEqual(0, p.wait(timeout=20))

    def test_as_many_as_the_memory_gives_and_the_next_when_one_ends(self):
        a, b, c = self.run_("a", 5, 1, 0.8), self.run_("b", 5, 1, 2.0), self.run_("c", 5, 1, 0.1)
        self.ended(a, b, c)
        s = self.seen()
        self.assertLess(s.index("-a"), s.index("+c"))  # (not both at once)
        self.assertLess(s.index("+c"), s.index("-b"))  # (and not after both)

    def test_many_small_ones_are_held_by_the_threads(self):
        runs = [self.run_(f"r{i}", 0.1, 4, 0.5) for i in range(6)]
        self.ended(*runs)
        now = most = 0
        for x in self.seen():
            now += 1 if x[0] == "+" else -1
            most = max(most, now)
        self.assertEqual(2, most)

    def test_a_large_one_is_not_passed_by_small_ones(self):
        a, big, small = self.run_("a", 6, 1, 0.8), self.run_("big", 9, 1, 0.2), self.run_("small", 1, 1, 0.1)
        self.ended(a, big, small)
        s = self.seen()
        self.assertLess(s.index("+big"), s.index("+small"))

    def test_alone(self):
        a, t, b = self.run_("a", 1, 1, 0.5), self.run_("timed", 1, 1, 0.5, "--alone"), self.run_("b", 1, 1, 0.1)
        self.ended(a, t, b)
        self.assertEqual(["+a", "-a", "+timed", "-timed", "+b", "-b"], self.seen())
        self.assertRegex(self.text("log"), r"alone, \d+\.\d threads of the machine busy at its start.*: timed")

    def test_the_wait_is_written_and_the_list_says_where_the_limits_come_from(self):
        self.limits("# the test's words\nmem = 10\ncpu = 8\nused = 100000\n")
        self.assertIn("the test's words", self.list())
        a, b = self.run_("a", 9, 1, 1.2), self.run_("b", 9, 1, 0.1, "--waited", self.dir + "/w")
        self.ended(a, b)
        self.assertRegex(self.text("w"), r"(?s)^\S+ b waits: memory: .*\nwaited [12] s for room\n$")
        self.assertEqual("", b.stderr.read())

    def test_a_limits_file_that_cannot_be_read_ends_no_run_that_waits(self):
        a, b = self.run_("a", 9, 1, 1.2), self.run_("b", 9, 1, 0.1)
        self.limits("mem = 10\ncpu =")
        self.ended(a, b)
        self.assertEqual(1, b.stderr.read().count("cannot be read"))
        r = subprocess.run([ROOM, "--mem", "1", "--cpu", "1", "--", "true"], env=self.env, capture_output=True, text=True)
        self.assertEqual(1, r.returncode)
        self.assertIn("cannot be read", r.stderr)

    def test_a_run_that_waits_long_says_so_again(self):
        a, b = self.run_("a", 9, 1, 1.5), self.run_("b", 9, 1, 0.1, env={**self.env, "ROOM_AGAIN": "0.4"})
        self.ended(a, b)
        self.assertGreaterEqual(b.stderr.read().count("b waits: memory"), 3)

    def test_a_counter_cut_off_is_made_anew(self):
        a = self.run_("a", 9, 1, 0.8)
        open(self.dir + "/seq", "w").close()
        b = self.run_("b", 9, 1, 0.1)
        self.ended(a, b)
        self.assertEqual(["+a", "-a", "+b", "-b"], self.seen())

    def test_what_other_programs_use_counts(self):
        self.limits("mem = 10\ncpu = 8\nused = 5.0\n")  # (less than any machine that runs this has in use)
        a = self.run_("a", 5, 1, 0.1)
        time.sleep(0.5)
        self.assertEqual([], self.seen())
        self.limits("mem = 10\ncpu = 8\nused = 100000\n")  # (a limit changed acts on the one that waits)
        self.ended(a)

    def test_a_killed_run_leaves_its_place_only_when_its_program_is_gone(self):
        a = self.run_("a", 6, 1, 1.5)
        self.until(lambda: "+a" in self.seen())
        a.send_signal(signal.SIGKILL)
        a.wait()
        b = self.run_("b", 6, 1, 0.1)
        self.ended(b)
        s = self.seen()
        self.assertLess(s.index("-a"), s.index("+b"))  # (a's program went on after room.py was killed, and held its place)

    def test_a_run_ended_while_it_waits_is_out_of_the_queue(self):
        a, b, c = self.run_("a", 9, 1, 1.0), self.run_("b", 9, 1, 0.1), self.run_("c", 1, 1, 0.1)
        b.terminate()
        self.assertEqual(128 + signal.SIGTERM, b.wait(timeout=5))
        self.ended(c, a)
        self.assertNotIn("+b", self.seen())
        self.assertLess(self.seen().index("+c"), self.seen().index("-a"))

    def test_a_signal_reaches_the_program(self):
        p = subprocess.Popen([ROOM, "--mem", "1", "--cpu", "1", "--name", "p", "--", "sleep", "30"], env=self.env)
        self.started.append(p)
        self.until(lambda: "runs" in self.list().split("\n", 1)[1])
        time.sleep(0.2)
        p.terminate()
        self.assertEqual(128 + signal.SIGTERM, p.wait(timeout=5))
        self.assertIn("nothing runs", self.list())

    def test_a_signal_reaches_what_the_program_started(self):
        c = f"(trap 'echo -in >> {self.dir}/seen; exit' TERM; echo +in >> {self.dir}/seen; while :; do sleep 0.05; done) & wait"
        p = subprocess.Popen([ROOM, "--mem", "1", "--cpu", "1", "--name", "p", "--", "bash", "-c", c], env=self.env)
        self.started.append(p)
        self.until(lambda: "+in" in self.seen())
        p.terminate()
        p.wait(timeout=5)
        self.until(lambda: "-in" in self.seen())
        self.until(lambda: "nothing runs" in self.list())

    def test_too_much_is_refused_and_the_exit_code_is_the_commands(self):
        run = lambda *c, **e: subprocess.run([ROOM, *c], env={**self.env, **e}, capture_output=True, text=True)
        self.assertEqual(2, run("--mem", "11", "--cpu", "1", "--", "true").returncode)
        self.assertEqual(2, run("--mem", "1", "--cpu", "9", "--", "true").returncode)
        self.assertEqual(7, run("--mem", "1", "--cpu", "1", "--", "bash", "-c", "exit 7").returncode)
        self.assertEqual(127, run("--mem", "1", "--cpu", "1", "--", "/no/such/program").returncode)
        self.assertEqual(0, run("--mem", "11", "--cpu", "1", "--", "true", ROOM="off").returncode)

    def test_a_run_inside_a_run_takes_no_second_place(self):
        r = subprocess.run([ROOM, "--mem", "9", "--cpu", "1", "--", ROOM, "--mem", "9", "--cpu", "1", "--", "echo", "in"], env=self.env, capture_output=True, text=True, timeout=10)
        self.assertEqual("in\n", r.stdout)

    def test_the_peak_is_logged(self):
        c = "import time; x = bytearray(300 << 20); time.sleep(0.8)"
        r = subprocess.run([ROOM, "--mem", "0.1", "--cpu", "1", "--name", "fat", "--", sys.executable, "-c", c], env=self.env, capture_output=True, text=True)
        self.assertEqual(0, r.returncode)
        self.assertIn("had asked 0.1", r.stderr)
        self.assertRegex(self.text("log"), r"took 0\.3 GB  MORE THAN ASKED.*exit 0: fat")


if __name__ == "__main__":
    unittest.main()
