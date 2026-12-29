# T97 parked: the small board of `keepFits` and `repair.tightest`

The journal, 2026-12-29, 10:20 to 11:06 and 15:45, has the tables. `KeepScanTest.java.txt` makes the 77 shapes of the board and
routes them (put it in `src/test/java/to/etc/rr/`; `KeepMain.java.txt` runs it without Gradle); `arms*.txt` are the
switches of each run, `scan-NAME.txt` its result: the boards with something open, and why. `ktry.diff` is the trial of a trace that
gives up only what the gap has no room for. `pair-routing-test-with-t97-on.patch`: what two test boards need when the
three switches of T97 become the default.
