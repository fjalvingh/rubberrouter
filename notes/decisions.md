# The user's decisions

What the user decided or laid down, newest last within each part, with the date; quoted where the words were
written down. A later decision replaces an earlier one: change the line, do not add a second. The journal entry of
the day has the reasons and the measurements.

## The goal and the way of working

- **The goal is a router that can route boards like the mainboard, not the mainboard itself.** A mainboard problem
  gets a general fix from geometry or capacity, never a default tuned to one board. The router itself recognises
  what is open (`plan.Diagnosis`) and acts on it.
- **A fix of clearly incorrect behaviour always goes in, if it does fix it; there are no exceptions** (the user, 2026-12-28 and 2026-12-31). First, 2026-12-28, on `we.x.viaKeeps`, which makes the search count what the capacity check counts and
  left the kept variant worse on four seeds of five): "things that fix code that is incorrect should go in, even if they perform the same or slightly worse than the baseline. This because we assume that code does what
  it means to do, and that is part of all reasoning. If we allow that to lapse, just because things get a bit worse, we also reduce the quality of reasoning (and even new improvements) because we use a side effect of a
  bug as a quality improvement. That leads to unpredictability. So, if a fix that provably corrects a flaw performs similar it should go in, if it performs (a lot) worse we should investigate why, because that points
  to a more realistic thing to work on." Then, 2026-12-31, on T101 (the search mended in every search, which by itself ends a negotiation worse, and the one-plan rule made to go with it): "A fix for clearly incorrect behavior will always go in, if it indeed fixes the issue. We can add that as a rule, because
  there will be no exceptions: we cannot depend on code intentionally buggy. (That of course does not mean we cannot make rules more "fuzzy" if that helps, but that is a _controlled_ way of bending rules). That a fix can have an unfortunate effect is of course to be expected. Not accepting a fix because
  it makes routing worse is an absolute no-no, for the reasons stated before. So for this case I would say: both fix and mend need to go in, but it might be a plan to better evaluate why the mend performs not as hoped, or to find another workaround." So: a fix of a flaw is never a candidate that stays off,
  and never left out of one part of the code because the flaw routes better there; it goes in as the default, and a worse result is looked into with the fix in. What the flaw did by accident and was worth having is written as a rule of its own, in the open.
  A stricter or looser rule that is not the exact correction (a test that refuses what would have been taken after all) is not such a fix and is judged as any change of the routing.
  **And the fix itself must be proven correct** (the user, the same morning: "a change that fixes an actual bug does of course need to be proven to be correct"): a test that fails without it and passes with it, and a
  check over the boards that the property it restores holds and that it refuses or changes nothing else. Figures of boards coming out alike are not that proof.
- **The router stays deterministic**, with no cut-off that depends on timing (2026-11-08). A change meant only for
  speed gives byte-identical SES on every bench board; a change of the routing is judged over perturbed runs.
- **Results should not jump between runs** (2026-11-23, T1): "Lottery wise it would be ok if the run time would
  vary with the seed, but one would hope the results would be more similar." One mainboard run moves by about 25
  per variant between seeds: compare over several seeds.
- **Step by step** (2026-11-25): a step that gets better is kept; then the next step is studied for why it does not
  do better with the better input.
- **Faster tests first** (2026-11-27): tests of minutes before more fixes (`-Dwe.stopAt=drawn`, subsets,
  PocketBeagle).
- **The common boards route fully first** (2026-11-28); what is known to make the mainboard (a lot) worse goes
  behind a switch; the mainboard is the next phase and must not get worse. A board routed in full is a gain even
  without a gain on the mainboard.
- **A fix of a plain fault is on by default** (2026-12-01): "fixed but … switched off by default, that does not
  seem proper"; the switch is the way back.
- **A change that is more precise should give better results** (2026-12-02); where it does not, "either the change
  is wrong or the change exposes another problem. It is better to know what."
- **History is git's, not files'** (2026-12-03): documents of the past (the port, its comparisons) are deleted.
- **To-do items are numbered** (2026-11-23): "we should start to number todo/postponed items so we can more easily
  refer to them"; a number is never used twice.

## Rules for runs and files

- **Nothing is run with a new switch off** (2026-12-17: "if every switch gets tested off and on in all runs we waste 50%
  of time for almost nothing."; 2026-12-27: "We agreed to not run tests with switches off, to prove they do nothing."),
  the bench included. That off is the old code is seen in the diff. Only the on side is run, against the stored reference
  or baseline; a baseline is run again only when the defaults have changed for that board.
- **Every routing run writes its notes file** (2026-12-26, after the reviewer's run of its own board had none): "That is a Bad Plan (tm), because it
  reduces the amount of info available. Producing a notes file should be on by default." So `rr` and `bench.DumpRoute` write `NAME.notes.json`
  beside the session unless `--no-notes` is given; a run tool does not switch it off.
- **The baseline is `main` with every switch at its default, as decided last** (2026-12-26): "I assume the baseline should be:
  whatever is commited and accepted in main, i.e. the run with all switches to defaults, as decided last." A run with a
  switch on that is not the default is no baseline, however good: it is the comparison only for runs that have that switch
  on too. (It came up because T66's and T69's mainboards, run at the defaults, had been read against three runs with
  `we.lastTry` on, which lays two or three connections more a run.) When a switch becomes the default, the runs that
  decided it are the new baseline.
- **A set of runs that decides a question is stopped when its answer can no longer change** (2026-12-19): "When a vote is
  taken by runs stop runs when the vote can no longer change"; first done to the mainboard with `planes.offPads`, three
  seeds each 3 to 6 connections worse where the baseline's seeds differ by one, the last two stopped. So that this can be
  seen: what the set decides and by what measure is said before it starts, and every result is read when it comes, not
  at the set's end. **Early only for a "no"** (agreed the same day, "Yes, I agree."): a "yes" that makes a default gets
  every seed agreed, since a seed that loses a pair or stops is what the last seeds are there to find.
- **Ask before anything that runs more than 30 minutes** (the mainboard, perturbed sets), and before nights; a
  night or a window is used as agreed then. **Not on chatelet** (2026-12-16): "You do not need to ask my
  permission for chatelet runs. If they fit a task we agreed to do you can start them anytime regardless their
  length."
- **Memory**: every run at most `-Xmx8g` (2026-11-19); a mainboard at `--heat 8` may have `-Xmx16g` when memory is
  free (2026-11-21). **While the user works, all runs together "not more than about 16GB"** (2026-12-01).
- **Every test and routing run has `-XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=DIR`** (2026-11-19).
- **KiCad files are never edited by hand**, only copies with the `.kicad_pro` beside them; **the omnibone source
  repository is never written to** (a copy is in `build/eval-2026-11-17/ref/`).
- **Commit only when asked.**
- **ulx3s's hole clearance is 0.2** in `boards-large/ulx3s.kicad_pro` (2026-12-02, set through pcbnew): the copy's
  0.25 was KiCad's default, not the designers' rule.
- **The CPArti copies stay out of git** (its repository states no licence; ignored since 2026-12-03).

- 2026-12-27, **a test is weighed against the time it costs** (the performance session had queued a whole mainboard, two and a half hours, to prove the pairs' checkpoint, which five bench boards with pairs already proved in
  minutes each). The user: "we have other, way faster boards that should prove this, and i do not see what adding another 2 1/2 hour test would prove more", and in general: "we are trying to reduce time waiting for tests. Not
  everything needs to be proven by a set of mainboard runs. If needed do, but weight gain of the test against costs in time." So: before a run of more than about half an hour, say what it shows that the fast boards do not; a change
  that must leave the routing as it was is proven by the bench's sessions, byte for byte; and neither a merge nor the next step waits for a confirmation beyond that.
- 2026-12-28, **large pages for the heap are the default of `tools/run_board.sh`** (`-XX:+UseTransparentHugePages`; the user: "Yes, keep it default."): the same bytes and the same memory,
  3.5 % fewer cycles in a lone mainboard variant, 8 % less wall in one pair of heat-8 mainboards (the journal, 2026-12-28, 09:30 and 10:40).
- 2026-12-28, **speed changes are decided one by one with the user and merged as one set** (the user: "We will ask the routing session to merge after we have decided on everything."): the four speed-only
  changes are committed on the performance branch (be73c86); the router session merges when the whole set is decided, and checks once.
- 2026-12-28, **how a trial is judged has to change, and the effort goes first into a cheaper or sharper test** (the performance session had shown that a kept variant by KiCad is the best of eight noisy results, that five
  seeds show only changes of 13 to 18 % of the mean over the variants, and proposed ten seeds). The user: "If we judge on noise then results will be random. In that respect I understand that something needs to change,
  and it is important. If there is REALLY no alternative then I will have to accept the 10 seeds, so it is not off the table. But I want to spend significant effort to either finding an alternative or making that a
  whole lot cheaper." And before: "The speed of testing is the reason progress is slow ... The main reason for slowness is the mainboard." So: no trial is called on a difference inside the noise; ten seeds only when
  nothing else is found (T95).
- 2026-12-28, **a trial of the repairs or of anything after them is measured over all the variants, pair by pair** (the user, about 18:20: "Agreed"): both arms go on from the baseline's kept checkpoints
  (`--checkpoint-keep-repair`, `--go-on-from`), so each of the forty variants of five seeds is a pair that shares everything before the tail; the measure is the mean difference a variant with its standard error, and
  what difference the trial can show is said before it starts. KiCad's count of the kept variant (the best of eight) is the check that nothing broke, not the measure.
- 2026-12-28, **a switch that becomes a default gets a proper name** (`we.x.unvia` renamed `we.unvia.limit`; the user: "Let's rename it as it's cheap; consistency helps").
- 2026-12-28, **T72 is not called finished yet** although its aim is met (a lone mainboard variant under an hour; the user: "Congratulations, because that is nice work! Let's wait with calling it finished until the
  dust settles on the remaining issues from tonight and take inventory of what remains"). **The Rust measurement (T90) stays wanted, not urgent**: "There are lots of reports nowadays around the efficacy of Rust
  solutions, especially in the area of memory use. As a lot of our performance work showed using less memory also improves performance I'd still like to give it a try".

## The router's behaviour

- 2026-12-28, evening, **T72 stays open with its aim restated as the time of a trial** (the user: "I agree to keep T72 open restated as you said"; and before: "Core goal is definitely to reduce testing time, and that
  can be done also by better using the available possibilities"): open until each remaining gain is in use or ruled out (`todo.md`, T72).
- **Widths** (2026-11-22): "Trace widths cannot be reduced except as defined earlier, as a single trace to a single
  component, or as part of a rule." "Narrowing inside a courtyard is fine, as long as it ends in there; a 2mm trace
  should not narrow there, pass through, and widen to 2mm." The trunk keeps its width; a branch to one component
  necks along its own way (T7).
- **Every signal ball of a ball-grid part leaves its footprint** (2026-11-21, T6). The ways out are for finishing
  open connections by hand, not for the count (2026-11-23): on by default, `--no-breakout` per board, not adaptive.
- **A power net's balls of an array are each joined from outside it** (2026-11-22, option (a)).
- **An end is narrowed only where something is near only if a needless narrowing shows** (2026-11-23, T16). It showed (T7); since 2026-12-25 `we.widen` gives the width back.
- **Withdrawal stays off** (2026-11-25): "its effect seems to be marginal"; the work goes to the drawing itself.
- **On by default** (2026-11-29): `severity`, `bridge`, early exact at 5 um. **Off**: `exact`, `exitEdge`, round
  corners.
- **`padArcs` on, the margin 0.001** (2026-12-01); the margin stays 0.001 (0.003 is revisited "with more proof",
  2026-12-01 and 12-02).
- **`--fast`** (2026-12-01): "-fast disables those slow optimizations and allows more traces open, while its absence
  indicates that the router needs to do its utmost". A member of the full set must be slower but never worse. Round
  corners stay out of both, a `-D` switch.
- **On by default** (2026-12-01): `bridge.merged`, `endsAlways`, `viaWideEnd`, `neckShut`; (2026-12-02):
  `grownBase`, `endsLeast`, `cornerCut`, and a ball-grid part with corner marks taken for an array (`arrayMarks`).
- **The order of the width family** (2026-12-01): the via case, then necking.
- **After the exact passage, the routed via at the rule** (2026-12-03), done the same day.
- **`viaPitches=46` is the default, without `late`** (2026-12-07). **The five `we.x.*` corrections stay
  switches** (2026-12-07): they gain nothing on the mainboard.
- **`t9.repSettle` is the default** (2026-12-16): "Yes, make it default", on the five mainboard seeds from the
  start (KiCad 18.2 to 14.2 open), no board worse elsewhere, about 1.25 times the time. Off with `--fast`, as the
  other slow optimizations are (the `--fast` decision above).
- **Pairs routed as pairs are the default** (2026-12-16): "I want to make routing differential pairs the default,
  because we really cannot do without it. It does not mean testing around it is finished but as it is it is
  already rather functional." The stop and the failed status of 2026-12-10 come with it, but for short pairs:
  "Make short pairs just a warning, then commit" (the same day): a pair within `pairs.short` routed as two
  loose nets is a warning (`WARNING` lines, the notes' severity "warning"), not a failure (no status 4 for it).
- **`pairs.channel`, `pairs.outward`, `pairs.portLeads` and `pairs.moveVias` are the default, together**
  (2026-12-17): "Yes, please", on the mainboard's five seeds (KiCad 14.2 to 12.2 open, none worse). `leftLoose` taken
  out. `channel` without `moveVias` costs the mainboard two pairs: never the one without the other.
- **No comparisons with other programs or toolkits in the comments** (2026-12-07, of the Qt comparisons in `app`):
  "remove the Qt comparisons because that too has no bearing at all on the code base".
- 2026-12-28, **a repair after the drawing negotiates only while that helps: `we.repair.negotiate=adapt` is the default** (tried as `we.x.repNeg`; the user, about 20:55, on the summary and the question whether it
  becomes the default under a proper name: "Yes"). Over the baseline's five mainboard seeds, each variant gone on from the start of its repairs: all five results the baseline's bytes, 39 variants of 40 the same, the
  time after the first repair's start a fifth less (a tenth of a run). The twelve bench boards keep the reference's bytes; in the perturbed set 4 runs of 63 differ, the two devboards', level; `-Dwe.repair.negotiate=always` gives the repairs as they were.
- 2026-12-29, **the `adapt` default goes into `main`** (asked whether it may be committed, merged with the router session's `main` and passed on once the whole check has passed: "Yes"). **The finder's bound stays out**
  (asked whether it stays out, not committed, with its patch and evidence in the tried list: "Yes"). **The via-removing pass left out of the repair rounds is judged on the new baseline** before it is put to the
  user as a default (asked whether to run that judgement: "Yes"): as a change for speed, by the time of the repairs' stage, with no difference shown in the mean and KiCad inside its guard.
- 2026-12-28, **the via-removing pass does less work by default** (`we.x.unvia=1:4` as judged: once over the connections, a try only where at most 4 wires are in the way, not in the pairs laid alone first).
  The user, on 13 % fewer instructions for about 3 % more vias and a level result over five seeds (714 open over the variants for 695, KiCad 44 for 41): "I think taking 13% less time for a few more via's is
  reasonable, so I'd make it a default." Owed: the default in the code with a switch that gives the old pass back, the bench reference recorded anew, and the five mainboards with the switch as the new baseline.

## The project

- **The name is RubberRouter, `rr` for short** (2026-12-03); WeaveEngine is the Python project it came from.
- **The Python project is acknowledged, and referred to nowhere else** (2026-12-15): "We can acknowledge the
  work done by the original author of that python code, that is not a problem. We should not use python
  references anywhere else as the code has no real relations with it anymore." The acknowledgement stands on the
  documentation's front page and in the README; the rest of `docs/` and the code's comments do not refer to it.
- **The aim is a KiCad plugin**, not Freerouting (2026-12-03).
- **The documentation in `docs/` is published on the user's website** (2026-12-03), https://etc.to/software/rubberrouter/,
  included from GitHub once the repository was made public ("there is no secret there"); "so that it will be
  updated when needed", it is rebuilt after a push that changes `docs/` (`CLAUDE.md`). Only how the router is used and how it works goes there;
  plans, notes and build documents stay where they are. Menu order by front matter, each level from 10 by 10.
- **Differential pairs routed as pairs are the next phase** (T8; 2026-12-03, late evening): "I think I would
  actually like better to start working on the differential pairs. A lot of board already route pretty well, and
  routing differential pairs by hand is actually hard. It would be a good addition that adds real value to the
  existing router." The plan: `11-pairs.md`.
- **How pairs are routed** (the user's answers, 2026-12-03, late evening; `11-pairs.md`): a pair that cannot be
  laid as a pair is "not routed but reported. Partial routing could remain"; "keeping a pair routed is more
  important than having a net routed"; pairs by their names for now ("later we'll add some flexible way");
  without a skew rule the mainboard's limit is the default (0.13 mm, the stricter of its two), with a warning
  "when the default must be used because of absence of a real spec"; P and N not swapped by default, "but add an
  option that allows it".
- **The documentation explains every new switch** (2026-12-05): "New rule: new switches that are added need an
  explanation there, so that they can be understood better." The site is updated with them.
- **The answers of 2026-12-05 (morning)**: `giveBack.drawn` and `planes.join` become defaults ("giveBack and
  planes should become defaults"); `atRule` waits: "We need to find out why atRule performs worse before
  deciding". Short pairs that cannot be laid are routed as two nets: "Yes, let's route them. But we should give
  a warning about them." The stored question (MEM-START-L by hand): "I can only give an answer if I route the
  entire board by hand ... The better question might be: why does rr resort to this very long detour?"; layer
  directions: "yes, many routers and people use that; why don't we experiment with it?". The skew default: the
  user does not know what 0.13 mm means for Ethernet or PCIe and asked; told it is the common PCIe rule (5 mil,
  under 1 ps; TI asks 20 mil for gigabit Ethernet), "OK, keep 0.13 as default". `replan.more`: asked "is there a
  general rule what's worse, via's or copper?".
- **`atRule` becomes a default** (2026-12-05, evening, after its losses were shown to be noise): "You can make
  atRule the default." The user pushes `main` and rebuilds the site themselves ("Don't worry about actually
  triggering the website update, i will do that myself"; since 2027-01-01 a session may rebuild the site, since 2027-01-02 `rr-routing` pushes `main`). New switches get a page of their own, newest first
  ("This page should show, in date order, the new switches that were added"), and every switch an anchor its
  row links to. The "Routed boards" page gets new pictures (improved routing, the pairs), ulx3s in place of
  ALU ("a board that is a bit more complex"), the mainboard drawn from `mainboard-pairs5` (the user's choice,
  no new mainboard run).
- **2026-12-06:** `tieDeclared` on by default ("Make tieDeclared the default"), after its ulx3s run: the same
  routing, KiCad's errors of traces and teardrops at RP1 to RP3 gone. blinkSP1's loss with the cheap via to be
  looked at before a via price becomes a default ("look at blinkSP1").
- **Runs in the day** (2026-12-06): pairs as pairs stay a separate run, not mixed into the via price's A/B (the
  user asked for the whole mainboard with pairs tonight beside it, "it should use the newest set of settings").
  Day runs: "do estimate the run, do not start (or ask for permission) if you estimate it running longer than
  30mns, but do NOT abort a run after 30 minutes if they take longer - that would be a waste of time".
- **2026-12-08 (evening):** `viaPitches.late` out ("Take it out"); `replan.more` stays a knob, off, no runs planned
  ("Keep as a knob, off"). `wideNarrow`: the user asked what "0044 flips" means (a PCBWorld board open or routed
  by changes that should not matter, such as the margin; with `wideNarrow=1` routed at every margin; routed at
  today's defaults without it); then "Keep as a knob, off". No more features while the queued trials wait to be judged
  ("We should not add so much work that we need days of postponed testing").
- **2026-12-09 (morning):** `pairs.faceApart` out ("Yes, take it out"): the same SES on every test. Runs past an
  agreed window may be started "as long as they do not take more than 16-18gb memory".
- **2026-12-09 (14:00):** the day's correctness work committed ("Commit work"). The whole mainboard with the
  day's jar: "Mainboard runs for the night". A variant of the race that fails: "Drop and continue" (left out with a
  `WARNING:` line, the others go on). T10 (the router's own vias give way): "Yes". R3 and the neck's test without
  `NECK_U1` were not understood as asked ("I do not understand", "Explain"): explained again, open.
- **2026-12-09 (14:25):** after both were explained once more: "Neck: yes to the night of runs. R3: yes, do it."
  The neck's test without `NECK_U1`: five whole mainboard seeds tonight. R3: the race takes 8 variants on every
  machine, the workers deciding only how many run at once.
- **2026-12-09 (14:43):** the night begins "around 22:00, but it depends. I will tell you when you can start, as
  usual." T10's ceiling runs: "Can we not start them now within the daytime memory limit?" (started, one at a
  time under 8 GB). The afternoon's work: "Yes, commit" (34a6330).
- **2026-12-09 (22:00):** "The machine is yours till 9:00 tomorrow": the night's runs started at 22:02
  (`day9/night9.sh`).
- **2026-12-10 (08:15):** three scratch runs of mine in a slow step, with the day's limit coming: "Yes, kill them."
  And the rule on stopping runs, replacing "never stop it" of 2026-12-06: "You should not kill a run using a
  timeout; if a run takes longer than expected, passing the agreed end time, leave it, and let me decide whether
  it's ok to let it finish. But runs that are going wrong or are no longer useful you can kill, especially as it
  gives more time to do something else."
- **2026-12-10 (08:25):** `mb-n9-s0` (the whole mainboard with T10's trial, 18 GB, one variant slow in the plane
  joins) may run past 09:00: "Let it run."
- **2026-12-10 (11:30):** the night's work and the morning's: "Do commit, then let's discuss the remaining
  questions one by one."
- **2026-12-10 (11:50):** T10. On a small test first: "make sure it is at least representative enough. So far it
  looks like getting this to really work is costing a very large amount of time for unsure results." On the
  whole-board test that would take a day: "How realistic is it that this would actually go somewhere?" (my
  estimate: one in three that the test passes, one in five that it ends as a default). Then: "Agreed. Park T10,
  without any more runs."
- **2026-12-10 (12:10):** pairs. "A board that has pairs clearly needs them. Leaving pairs off just means they
  will have to be done by hand, and that MUST be done before routing commences - which probably means a worse
  result?" So the pairs phase is judged against the pairs laid by hand and locked with the rest routed, not
  against each net routed by itself. The baseline runs: "You can start whatever fits in the daytime run. The
  night will start around 22:00."
- **2026-12-10 (16:50):** the kept traces that join their pads, and the notes: "Commit the changes."
- **2026-12-10 (17:00), how pairs are to be routed** (the user's words): "Pairs are hard to route, which means
  we should probably do them first. And if a pair cannot be routed even when the board is mostly empty then we
  should really not continue routing at all, because once all other traces are laid out that pair will be even
  harder to route, so it is actually a failed result which takes a long time - for nothing. Once pairs are laid
  out the router should be allowed to play with them but never in a way that makes them unconnected, for the
  same reason. They do not need to be completely locked, but any routing change must fully reconnect them.
  That might cause worse routing compared to a routing ignoring pairs but that is an invalid comparison:
  obviously things are easier when you forget about the hard parts. I propose to let the router die early when
  pairs cannot be routed. We can add an option to switch that off, but the idea would be for that case to drop
  back into Kicad with the pairs that did work, let the user fix routing (which would often mean changing
  placement, really) and then let the remainder be routed by rr." My proposal in answer, not yet confirmed:
  measure the locked form first (the pairs laid alone, locked, the rest routed), build the two stages if it
  holds, and the rule that a moved pair must be laid again only if locked pairs cost connections.
- **2026-12-10 (17:20):** pairs: the locked form is measured first, and the rule that a moved pair must be laid
  again is built only if locked pairs cost connections: "1. Agree." The early stop where the router is the
  cause: "2. Let's discuss. If the designers made it work with the smaller via, why is this not an option that
  worked?" (Glasgow's test copy has the class's via and pair size, not the designers': `11-pairs.md`.)
- **2026-12-10 (17:30):** "The early stop, especially with a detailed message, is ok." So: a pair that cannot be
  laid on the nearly empty board ends the run, on every board, and the message says which pair, where and why
  (a pair asked for wider than the room between two balls, for one); a switch turns the stop off. Glasgow with
  its designers' sizes, started before it was asked: "you already started what I wanted to ask next".
- **2026-12-10 (18:00):** a pair too short to be laid as a pair (Glasgow's Z14, Z11): "route them not as a pair,
  but still fail the routing, allowing the designer to check them, fix them, and re-route with them there." The
  other pairs that failed on Glasgow at the designers' sizes "probably need fixes": started in the day. And:
  "Commit those changes."
- **2026-12-10 (23:00): the goal of the coming period.** "Goal for the coming period will be to get pairs routed
  proper, initially. Once we have that at a state where it is acceptable we will go to the new routing
  negotiation where a pair can only be changed if it reconnects proper." So first the pairs (T8) until they
  are laid acceptably, and only then the negotiation in which a laid pair may be moved only if it is
  connected properly again afterwards (with "a laid pair is never left open" of the same day).
- **2026-12-10 (23:10): what "acceptable" is for the pairs.** Agreed: (1) every pair laid whole and clean, or
  the run stops saying which, where and why; (3) coupling and skew as now. Not agreed: (2) the router's pairs
  judged by the open count of the rest against the designer's pairs locked: "that is debatable. Single traces
  are usually a lot more easy to route than pairs, and I really do not know what would be an alternative.
  Idea's?"
- **2026-12-11: Glasgow and the neck.** "Ok on replacing Glasgow": `boards-large/glasgow` is the corrected
  copy (the designers' via 0.3 / 0.2 and pair 0.09 / gap 0.1 in the class; the old one is in git before that
  commit). The neck: "I agree with your proposal": no default that names an area (`NECK_U1`); the neck goes
  into T8's pairs stage as a neck only where a pair needs it to reach its pads, judged there.
- **2026-12-11 (21:55):** T8 steps 1 to 3: "Commit the changes, and the mainboard runs are OK for the night"
  (b1df3b8; `day11/night11.sh`, seeds 1 and 2 of the two stages against `mb-n10-o1`, `-o2`). Code changes
  made during the night by the night's own sessions (T31): "I will need to think about that."
- **2026-12-12:** "Commit today's work" (e8dd211). The neck only where needed: asked what it does to the plain
  nets; "Yes" to two whole mainboard runs tonight without the neck (price 10, seeds 1 and 2) before it is built.
- 2026-12-12 evening: after the neck off cost 7 open on two seeds (the pairs' ends at J1603 take the channel the
  plain nets come out by), the whole mainboard with the new code, the neck off (`neckNeeded`) and on, seeds 1 and
  2, tonight after the Glasgow Z6 runs (`day12/night13.sh`, 4 x 1.5 h). The user: "Yes".
- 2026-12-12 evening, the user: "You will be able to run more in parallel when I'm done with the PC, which I
  expect will be around 23:00. You will then be able to use it until around 9:00". `night13` became a list of
  eight (the neck off and on, seeds 1, 2, 0, 3) for two workers, the second from 23:00 if 22 GB are free; no run
  starts after 07:15.
- 2026-12-12 evening: the order of the to-do list (T8, T8b, T9 with T1, T7, T26 and T17, the rest), the user: "Yes"; in `todo.md`, "Order".
- 2026-12-13: the turn only where a pair needs it (`pairs.turnNeeded`), the hole rule for a moved via
  (`holesMoved`) and a plan whose piece no longer meets its via's triangle refused, not a fault: the user "Yes"
  to each, committed (f465afb, 0b2673c). Glasgow's Bank C Vin: the user "Park it" (one pair, the run names it).
- 2026-12-13: night14 started by day with one worker (the user: "Put Glasgow first in the queue. You can start
  one run, the rest of the memory currently available will be for testing things we discuss. There will be a
  window of about 5 hours this afternoon where you have the whole machine too.").
- 2026-12-13: the price on the other nets' lines while the pairs are laid, `-Dwe.pairs.others`, defaults to 10
  (five seeds a side: 18.0 open at 10, 28.8 at 0). A sweep of other prices (5, 20, 30) was offered; the user:
  "Pfff, no, that is a very large amount of time. Let's go with 10 at this time."
- 2026-12-13: after the pairs' summary (the expected gains): one try left in T8, the ways out of a ball array laid
  before the pairs (Glasgow's U8, where the pairs cost about 8 open against the designers'); Glasgow's J6 as a
  group, T8b, `pairs.neck`, a price sweep and Bank C's Vin parked; then T9 with T1. The user: "Yes, and let's mark
  the others as postponed/parked." Behind it: "I want to prevent spending large amounts of time on marginal gains."
- 2026-12-13: T27 closed (what is left is the footprints' own errors); T23 (starved thermal reliefs) as a quick
  item after T8's last try and before T9. The user: "Yes, please".
- 2026-12-13: T23 parked after a look (not a quick item: a change of the fan-out, some days, for KiCad's error
  count only); after T8's last try, T9. The user: "Yes".
- 2026-12-13: T8 closed after its last try failed; T9 with T1 is the current phase. The user: "Yes".
- 2026-12-15: the notes tidied, then T7 (a connection narrowed along its way) as the current phase, T9 left at its
  census. The user: "Tidy the notes, after that we'll continue on T7. One thing around that: narrowing can be done
  but the result needs to be electrically safe; we should ensure we agree on the definition for that." No
  narrowing along a way is built before that definition is agreed.
- 2026-12-15: **T7, the rules of an electrically safe narrowing to try** (the user: "Ok, let's try those rules and
  see where they bring us"): only a branch (a connection to a pad with no other connection of its net), never
  the trunk; never the branch of the pin that feeds the net (the sources named on the command line; a net of two
  pads not narrowed along its way); the width never under the narrower side of the branch's pad, the board's least
  width, or a rule area's width where the trace passes one; only over the stretch where the class width does not
  fit, the length under the class width limited (a knob, 5 mm to start); never pairs or nets whose width is set
  for impedance, plane joins and plane pads' vias, nor a decoupling capacitor's connection; every narrowing
  reported (net, ends, width, length, the added resistance, what the width carries at a 10 C rise by IPC-2221),
  and a switch turns it off. What is to be told apart (sources, decoupling capacitors) is settled while building.
- 2026-12-15, T7, after the designer's narrow runs on the mainboard were shown (`17-necking.md`): the definition
  is to be tuned. The user: "in general thinning traces to resistors is fine; the exception might be high
  frequency traces or traces to very small values resistors for current sensing. And technically, a trace can
  thin over a long stretch if anything it reaches does not sink a large amount of current. Even a decoupling cap,
  provided it is close enough to its target, can have a more narrow trace if the target it reaches also can do
  with a narrow one." The user looks at the mainboard to see what allowed its narrow traces (remembered only
  round the FPGA).
- 2026-12-15, T7 **paused**, after `tools/narrow_check.py` judged the mainboard's narrow runs (`17-necking.md`):
  the user first looks at the mainboard itself ("it is not a given that it is correct"). The principles given:
  "in general you could say that small ICs can do with less thick lines. Where it will not work is things like
  (MOS)FETs: these can be small but can handle substantial current. And there is an extra risk with small ICs in
  vintage electronics. These often use terminated buses, and use drives that can actually sink a pretty large
  amount of current per bit. Narrowing power to those might be ok for one trace going from power pin to wide
  power trace, but we cannot and should not narrow a trace feeding multiple. I think in general we need to be
  safe: where we are reasonably sure it would work we route (perhaps with a warning) but if not leave things
  open, and let the designer take the decision what to do." For the definition this means: a small IC's supply
  pin may be reached narrow, but only by a single stub from the class-wide trace to that one pin, never a narrow
  trace that feeds more than one; a transistor (a FET however small) draws much; doubt leaves the connection
  open, reported, for the designer; a narrowing that is made is reported.
- 2026-12-15, T34, the router's notes in KiCad: a window of the plugin only, no markers on the board. The user:
  "If we have a plugin window then we do not need other markers. It should, however, be possible to reopen that
  window in a next session after routing so that fixing can be continued over time. We should also probably have
  a way to mark things as done." Next after the documentation of the repair (the user: "showing router comments
  and warnings in an attractive/useful way in the plugin").
- 2026-12-15, the plugin routes in the router's window by default, and the window writes the notes too. The user:
  "Showing the window should also be the default; not showing it hides all progress information which is
  unacceptable for large boards."
- 2026-12-18, **the tidying of the finished board (`we.tidy`, T35) is the default**, after the night's runs (the bench with it off byte for byte, PCBWorld board
  by board as before, ulx3s the same connections open, the mainboard over five seeds KiCad 11.6 open against 12.2). The user: "Make tidying default, and yes,
  commit." The rule for a via on a pad of its net, the same day: "By itself it is technically possible to have them when the vias are filled and covered,
  apparently. But that would mean we need to warn about these. Perhaps an idea would be to try to prevent them, but if nothing works to allow them and give
  a warning in the log." So: never forbidden; moved off in the last pass, and each one left warned of in the report and the notes. On preventing them where the vias
  are placed the user gave a view, not a decision (the same day: "It's not a decision, per se, just my idea on effectiveness. You are always welcome to
  challenge my remarks."): "I am not sure the prevention step will be useful. It would lead to those connections remaining open. Having a warning allows
  the designer to look at a proposed route and to fix it manually with an example." (the user wrote "designed"). It is not planned; see T35 in `todo.md`. A via wholly in a thermal pad is not warned of (my proposal, not objected to).
- 2026-12-19, **`pairs.leaveWays`, `boneOffMiddle` and `giveBack.rest` are the default; `keptNoBone` and `pairs.leavePads` are taken out;
  `planes.offPads` stays off until the pairs' stage is mended (T37).** Asked with the night's tables (`11-pairs.md` 2026-12-19 08:00: Glasgow 16.7 to 7.0
  open in KiCad with the first two, the mainboard unchanged by them and 11.6 to 11.2 with `giveBack.rest`; `keptNoBone` worse on the mainboard and
  Glasgow), "Shall I make set B and `giveBack.rest` the defaults and take `keptNoBone` and `pairs.leavePads` out of the code, tests and
  documentation?", the user: "yes". The evening before, on T37 (a neck given for another pair's sake taken back when a pair fails) built as a
  trial switch after these: "Yes."
- 2026-12-22, **`ses.arcs` is the default** (T40; `=false` writes the curves as straight pieces). The user looked at ulx3s seed 0 with arcs inside
  the editor: "It looks fine."; asked "Should I make `ses.arcs` the default?", the user: "Yes".
- 2026-12-22, **`planes.spokeTraces` is the default** (T38; `=false` turns it off). Asked, with Glasgow's whole runs found to be the baseline's routing
  plus the traces (279 starved to 152) and ulx3s five seeds whole on HEAD's jar 206 to 51, "Should `we.planes.spokeTraces` become the default, and should
  I commit the notes?", the user: "Yes, make it default, then commit and push".
- 2026-12-22, **review 3 and the order of work** (`review-3.md`: the code's quality, the electrical choices, the to-do list against the goal,
  the test boards; asked for by the user). Its order of work, section 5, is the to-do list's order from that day (`todo.md`, "Order"; T42 to T58):
  the basics into git, the boards for the testing gap (each measured before any fix), the safety net, the quick wins, then the larger issues.
  The user, on the review with its order: "This is fine"; then "Work the review notes in the todo.md list as decided, so that the next steps
  will follow the review's decided order." Asked for with it: every issue a code of its own, unique in the document ("the different sections
  all start their codes at 1 making it hard to refer to a specific thing").
- 2026-12-22, **no hosted CI**. The review's first draft proposed one; the user: "Considering that everything on this project is being worked
  on by us, here, and tested here - what would CI gain? In addition, a full set of runs takes hours on the two machines available, and these
  are a lot faster that the CI ones.. If we would set it up it can only hold basic testing." Agreed ("Ok"): the checks become one command run
  from the repository on our own machines, against tracked checksums (T42, T44). A CI starts to pay in two cases, neither of them now: the
  plugin on Windows and macOS, and somebody else sending a change.
- 2026-12-22, **T28 is done; the plugin on Windows and macOS is not for now.** The user: "T28 is already done" (review 3 had taken the notes'
  older "not tried inside the editor" for its state; corrected). And: "I will not be able to test on Windows and MacOS, so these will be solved
  by the community once that exists. You can record that as a gap that will not be done for now." Recorded as T59.
- 2026-12-22, **the answers on review 3's open points**: (1) the notes, `CLAUDE.md` and `improvements-2.md` stay tracked, `review-3.md` with them;
  personal detail (travel, when someone is away) is kept out of tracked files from now on: "Agreed". (2) Pair names: KiCad's name rule is not
  taken as it is (it would pair ulx3s' 28 `GP`/`GN` GPIO and the supply rails `/+15` and `/-15`); today's rule stays, the log is to name what
  KiCad's rule would pair and the router does not, and an option is to name pairs by pattern: "Agreed. It is not urgent." (T48). (3) T1 closed:
  "Agreed". (4) **The licence is the GPL, version 3, not "or later"**: "It is 3.0"; the README and the documentation's front page corrected.
  The nine bench boards: "came from WeaveEngine's repo" (six of them are there, byte for byte; no source or licence is stated for them there:
  T42). (5) The plugin manager's install and undo: "Consider them done."
- 2026-12-22, **the bench boards**: the five boards that are the Python project's author's own (ALU, blinkSP1, Micromouse2026PCB, RAM Selector
  Tree, Word of RAM) were taken out of that project the day after its release; "we might consider replacing them with the new set" (its four
  open-source boards). km11-2 is the user's own design, as omnibone is. Of the user's other designs: "Both amdcpu-orig and cpuexperiment can be
  used. Their license is also GPL 3.0." uTracer11 and its M93X2probe are not the user's (another author's, BSD 3-Clause). The candidates and
  what each stands in for: T42 in `todo.md`; how and when the five are replaced is part of T43.
- 2026-12-22, **few test boards, each earning its place**: "we should not have a zillion test cards unless they really add value and/or are
  cheap to route. Running all tests on all boards like mainboard takes multiple hours and really influences progress." A board goes in only for
  what no other board tests, or because it is cheap; its measured time is said with the proposal. omnibone-bareboard leaves the bench ("Yes,
  leave it out"). `hpbone`'s testcard is the user's own ("Yes, testcard is mine").
- 2026-12-22, **the bench's boards, further**: "km11-big should definitely stay." And amdcpu-orig is not wanted as the stand-in for RAM
  Selector Tree and ALU: "this is also a board of mine AND expensive, and I'm not that experienced in this. I think we need to look for an
  alternative." So that place goes to a board by someone else, with a licence, and cheaper than amdcpu-orig's 456 s.
- 2026-12-22, **the bench is nine boards, about 700 s a pass** (the user, "Yes"): km11g-small, ulx3s and km11g-big stay; pic-programmer,
  pico-vga, rp2040-minimal, lily58-pro, tiny-8088 and rp2350-pico2-bb48 come in; ALU, blinkSP1, Micromouse2026PCB, RAM Selector Tree, Word of RAM
  and omnibone-bareboard go; coldfire and discretesim-hwtest are kept outside the bench, for when a routing change is judged. The measurements:
  `notes/18-review-3.md`; what is to do for the change: T43. Both published sets of autorouter test boards are in the checkout
  `~/git/routing/examples/autorouter-bench` (its own eight, and `zap25`); the new boards by Raspberry Pi, Olimex and cnlohr are from them.
- 2026-12-22, **km11g-big and km11g-small are under the GPL version 3** (the user: "km11g's license is GPL-3.0 too"); written in `boards/README.md`.
- 2026-12-22, **the bench's boards are changed before the rest of T42** (the user: "I think the very first thing to do would be to actually change the reference boards?"; then "Ok, do the licenses, then swap the boards. Use the Juno board."): juno-chorus takes RAM Selector Tree's place, not tiny-8088 (GPL 2 only); omnibone-bareboard leaves ("Yes, leave it out"). After the swap the baseline runs.
- 2026-12-22, **T42: the scripts and patches of `build/eval-2026-11-17` go into the public repository** (the user: "The scripts and patches move into the public repo."). Whether the home path in them is replaced was not said; proposed: replaced by a placeholder.
- 2026-12-22, **`RouteSome` goes into the source tree** (the user: "RouteSome: put it in the tree"): `bench.RouteSome`, built with the router. **Of the 124 GB of run output the question is what is needed, not where it goes** (the user: "what do we really need? Because that seems a large amount of largely historic data no one really needs anymore").
- 2026-12-22, **the licence texts in the jar and the plugin's zip** (the user, "Yes"): the GPL version 3 for the router; the Eclipse Distribution License 1.0 for JTS (taken under it, not under the Eclipse Public License) and for the one JTS class Tinfour carries; the Apache License 2.0 for Tinfour, Gson and the errorprone annotations; a list of the libraries with holder, licence and source (`META-INF/THIRD-PARTY.txt`). That these go together with the GPL 3 is the usual reading, not legal advice.
- 2026-12-22, **the instruments in use are in `tools/`** (the user: "move the instruments under tools"), kept working; new runs go under `runs/`, not under `build/`. **The second machine's old run output is deleted too** (the user: "Delete chatelet's obsolete data in run"; its old perturbed sets as well), by the rule used here; the baselines are on both machines in `baselines/`.
- 2026-12-22, **the plugin's work folder is kept after a run** (the user: "keep the plugin work folder"). **Few seeds**: "not worse" on
  five seeds makes a default only with another reason behind it (`DEVELOPMENT.md`; the user: "it depends on what we test, but in
  general- yes"): the general rule, to be weighed by what is tested.
- 2026-12-23, the user ("Yes to all 3 questions"): (1) **the bench's reference for rp2350-pico2-bb48 recorded anew** and the three fixes (arcs
  too flat for KiCad, teardrops side by side, a thermal pad and its hole) committed and pushed; (2) **`we.x.paths`, `x.restore`, `x.hold` and
  `x.catchUp` become the default, `x.hist` and `x.viaApart` stay off** (T46; five seeds of the mainboard a draw, the bench the same); (3) the
  check for pins of plain parts shut in by a pair is a task, beside T50 (**T60**).
- 2026-12-23, the test boards rounded off (the user, "Yes" twice): KiCad's check of the bench in `tools/check.sh`; rp2040-devboard and
  stm32h7-hdmi-sodimm from the wide set into the bench, and rp2040-devboard-locked (locked copper); the wide set (four boards) by a script and
  its results in the archive; five seeds of it and the perturbed baseline of the new boards on chatelet.
- 2026-12-24, the findings on the mainboard (`mainboard-findings-1.md`): (1) the user, "Let's do both": the rule "Pairs on F.Cu" (`disallow track` on B.Cu for the pairs' class) goes into the omnibone board's own file, and the
  router keeps to such rules; (2) "add the items as high prio": T65 to T69 come before T60.
- 2026-12-24, teardrops (T71): KiCad's own in place of the fans of short tracks, tested first; the tracks stay as a choice that is visible in the UI, "so that when rr is used with other tools than Kicad it can be
  re-enabled" (the user). The arcs' last bit (T70) and this come after T69 and before T68 (the user).
- 2026-12-25: **T18, a gap that is exactly the rule for several traces**: not a smaller margin ("reducing the margin to whatever non-zero value will not help because that will always overflow the width") but the gap counted
  by the rule itself, "for n traces, not just 2" (`we.atRule.gates`, built, off until judged).
- 2026-12-25: **T7, from the mainboard's narrowed traces, finding 1 (fuse F1)**, the user: "Yes, agreed" to three rules: (1) a branch that feeds only a resistor like R27 (10k, a divider to ground) may always be narrow; (2) on a main path a
  trace keeps its full width up to the pad, and narrows only where something nearby leaves no room; (3) a small part on the net never sets the width of the path past it. T16 moves up to right after T66.
- 2026-12-25, T7, finding 2 (EXT_IN at C52, R24, R43: 0.5 mm of 2, a second way round), the user: "seems to be fine".
- 2026-12-25, T7, finding 3 (BUS_5V leaves its plane for fuse F1 through one via, C77's): "Yes, that is a pretty large fault." Rule 4: a main path enters and leaves a plane through as many vias as it gets at its other changes of layer. The piece to C77 itself is fine.
- 2026-12-25, T7, finding 5 (EXT_5V's zone and the trace to Q3 touch at a corner): the piece to C54 is fine; rule 5, the user "yes": a trace that carries a zone's current overlaps the zone over the trace's full width. It goes into T69.
- 2026-12-25, T7, findings 6 and 7, the user: L3's output to +3V3 (0.335 mm at the pad, 0.6 mm on, one via for the whole rail) a large fault: "yes"; the narrow ends at C57 and R35 (feedback) fine: "yes". **T4 moves up to right after T16** ("yes to moving T4").
- 2026-12-25, T7, findings 8 to 25 (a short narrow end to one small part or one pin, about as wide as its pad: C1727, C56, R1305, U1304-8, C1604, C1614, pin 1 of the twelve level shifters), the user: "look fine".
- 2026-12-25, T7, findings 26 and 27 (ETH_TRD1 and TRD0 at the jack J1601), the user: "Yes, agreed": rule 6, a pair keeps its full width and spacing right up to its pads, and narrows only where there is no room, both traces over the same stretch; and the side a pair comes in from is chosen so that its leads are short and make no loop.
  Both go into T68. Their addition: "perhaps pairs might also be helped by a 'cleanup' pass before the router starts work on the rest".
- 2026-12-25, T7, a1 (the six +5V pins of J1603 on one via, by 0.19 mm of copper), the user: "yes, that is a fault too": copper that feeds several pins of a part is a main path, not a stub to one pin, inside the part's courtyard as well (rules 2 and 4 hold for it).
- 2026-12-25, **T7's definition agreed** (the user: "yes"). A trace may be narrower than its class: (1) only on a branch to one pin or one small part, then about as narrow as that pad; copper that feeds several pins of a part is a main path, inside its courtyard too; (2) a main path keeps its full width up to the pad, narrower only where
  something nearby leaves no room; (3) a small part never sets the width of the path past it; (4) into and out of a plane a main path gets as many vias as at its other changes of layer; (5) at a zone a trace overlaps it over the trace's full width; (6) a pair keeps its full width and spacing up to its pads, narrower only where there is no
  room, both traces over the same stretch. `tools/narrow_check.py` is rewritten to it.
- 2026-12-25, T7: the definition is not eased for the supply pins of small chips, though the designer's own board feeds them by 0.3 mm. The user: "It is better to be safe than sorry", and what is a small chip? "MOSFETs can be quite small yet carry a large amount of current." The size of a part says nothing about its current.
- 2026-12-25, **`widen` is the default** (T16; `=false` turns it off). Asked, with six finished mainboards on which every main path that was narrower than its
  room was mended, KiCad without an error and no more open, "Shall I make `we.widen` the default and commit T16 to `main`, without pushing?", the user: "Yes,
  make it default, then commit."
- 2026-12-25, **no check that has been made already**: the whole check was started once more after the default was turned round; the user: "we just ran tests that
  decided T16 was ok. Why check again?" What the switch-on runs have shown is not run again for the flip; only what the flip itself changes is
  (the bench's reference of the one board whose session differs).
- 2026-12-25, **`planes.mainVias` is the default** (T4; `=false` turns it off). Asked with six finished mainboards (17 main paths through too few vias to 1, no more open, no error), the user:
  "Make T4 default and commit".
- 2026-12-25, **`ends.own` taken out, T66 closed**. The user: "If the problem of the too narrow traces is already solved by T66 then definitely take it out." (T16 is what solves it, on
  six mainboards; T66 is what is taken out.)
- 2026-12-25, **the benchmark mainboard stays as it is** (MF13 of the reviewer's second findings: the "Pairs on F.Cu" rule in its rule file, or today's omnibone board as a second board). The user: "I do not want to replace the
  existing mainboard; everything gets judged by it. The one currently under omnibone stands by itself, and is not a reference." And: "Leave everything as is. If the reviewer wants to review its new board with the new router it needs to
  route it by itself, that is not our task here." So `boards-large/omnibone-mainboard.*` is not changed, no rule is added to it, and the omnibone board of today is no board of ours. (The question had been put to the user as a
  replacement, which the reviewer had not asked; a request of another session is put in its own words.)
- 2026-12-25, **lily58-pro's least via ring is 0.05 mm** (the user, "Yes"; set through pcbnew): the 0.1 in our copy is not in the designer's KiCad 5 file, whose own
  vias have 0.05. The bench's reference recorded anew for it.
- 2026-12-25, **a comparison with Freerouting in the documentation** (the user asked for it: run time, open connections, trace length, vias and what else is useful): the one page that
  names another program; the rule that comments and the other pages do not stays.
- 2026-12-25, **a solution that should work and does not is looked into before it is taken out** (the user, on `we.atRule.gates`, which gained on one bench board and lost on four): "If we test a solution which theoretically should do
  well and it proves not to work we must find out why, just taking it out without knowing why it failed can easily throw out good solutions that fail for another issue or a bug." A "no" from a set of runs ends the runs, not the
  question: an entry in `tried.md` says what made it lose, shown on a case, or that the cause was looked for and what was ruled out.
- 2026-12-26, **T60 goes before T72, and T72 to another session** (asked "Shall I move T60 up to directly after T68, ahead of T72?", with cm5io's 43 open with its pairs and 3 without as the reason). The user: "We will do t72 by a
  different session. So t60 can be "before" it."
- 2026-12-26, **T63's mainboards go first** (asked, with cm5io's 43 open falling to 7 by its switches: "Shall I put T63's six mainboard runs first on chatelet tomorrow, ahead of T18's and before building T60?"). The user: "Yes".
- 2026-12-26, **`ends.shared` is the default** (T78; `=false` goes back). Asked with three mainboards each way (KiCad 37 open on both sides, 388 against 472 over the variants, 8 % less computing), the user: "Yes".
- 2026-12-27, **`pairs.viaEnd` is the default at once** (T89: a pair's trace ends at its via, no more past it and back). The user, asked about whole mainboards first: "The original was wrong in two ways: both visually, but the extra copper will
  also have caused the skew to be wrong. That clearly needs a fix, so if it does have consequences on routing those are not a reason to switch this off." So the mending of a fault is not judged by the open count; whole mainboards
  after it are the new baseline.
- 2026-12-28, **the order after T94**: every variant's open connections in the dump (T96), T63 (its five mainboards at once on chatelet, 9 GB each), then the connections open run after run, `EN_EXT` first (T97). The user, asked whether to put them on the list in that order: "Yes".
- 2026-12-29, **T63 is the default** (`we.ownClearance`, `.vias`, `we.viaPoints.exact`). The user: "Yes, commit it, and make it default. But the followup, finding out why ulx3s does worse, is important to at least investigate. Why would merging be a separate question?" So a merge into `main` that was put together with a
  commit goes in when the whole check has passed; it is not asked again unless the check shows something.
- 2026-12-29, **T98 is the default** (`we.areaEdge`). The user: "yes, make it default. Do not run a separate mainboard check; if a mainboard run fails for some reason after we can probably determine that this could be a reason."
- 2026-12-29, **T96 committed and merged**; **T97's three committed, and to be the default** once their tests are done ("Yes, commit, and you can also make it default"); **T94's faster check committed, the switch off**.
- 2026-12-29, **T94 is to be the default** (`we.viaRoom`). The user, told that the search counts otherwise than the laying and that this can cost a connection: "Yes, it sounds like it must go in as default. Losing 13% is sad, but code that is wrong will never help with getting the best results. We should then do a follow-up on why it loses out in the end."
- 2026-12-29, **how a change of the routing is judged** (put to the user in six points; "Yes"). With one and the same router two sets of five mainboards gave 43 and 51 open by KiCad, 49 and 56 for the best variants, 707 and 730 over the forty variants:
  1. Before its runs a change says **which stage it should better, and is judged there first** (faults in the first drawing, refused plans, open after the negotiation).
  2. Of the end result **the mean over all variants decides**, each copy once, always given with its standard error (about 1.2 open a variant for five boards against five).
  3. **KiCad guards it:** no errors, and a count more than about 10 worse over five boards is looked into before anything goes in.
  4. **"No difference shown" is an answer of its own**, not a small gain or loss.
  5. **The mending of a plain mistake goes in all the same**, unless the result is clearly worse.
  6. **More than five boards only where it matters:** ten see about 1.7 a variant where five see 2.5.
- 2026-12-29, **T94 goes into `main` when its loss of time is dealt with** (the user, on the measured 1.78 times: "Before merging T94 we need to address the performance loss if it cannot be explained by some other cause"). How much may remain was left to the router session ("Pick what you find reasonable considering what it does/gains"): **up to 10 % over a whole run it is merged**; above that the check is made cheaper first. (It mends a wrong count and is ahead after the negotiation, but its gain at the end is not shown; 13 % had been accepted for it, on a wrong figure.)
- 2026-12-29, 18:25, **T94 goes in, whatever remains of its cost; it may take more time to make it as cheap as can be done** (the user: "I think we need to fix T94. So a fix WILL need to go in. The effort now is to make it as cheap as can be done, and that is allowed to take more time; to me the bug does seem important to fix."). So the 10 % no longer decides whether, and T94 with its check is the router session's alone.
- 2026-12-29, **T97 is parked if the last two of its five mainboards show no gain either** (the user: "agreed"). The faults left at the end of the repairs cost about 2.4 of 13.6 open connections a variant, so no more than that is to be won. When it is taken up again, first: why `we.repair.tightest` helps on the small board and not on the mainboard.
- 2026-12-29, **`replan` stays off** (a repair round's settling without the via-removing pass, `we.x.repVias=replan`; the performance session's trial). It passed the measure agreed that morning (8.7 % of a tail, the mean
  level, KiCad 44 open for 38), and the proposal was changed after the user asked "what exactly got worse? Do we have any idea why": only the best variant of a run, which is the board that is kept (51 summed for 39),
  because no variant repairs down to no fault without the pass. The user: "Yes, leave replan off." So a change for speed that leaves the mean level and narrows the spread of a run's variants is judged by the board
  that is kept as well: the mean alone does not carry it (`tried.md`).
- 2026-12-29, 20:30, **T97's three are the default** (`we.keepFits`, `we.capPiece`, `we.mendPlaces`), merged and pushed after one whole check, no new mainboards for it; `we.repair.tightest` off. The user had it taken up again that evening ("Take it up, but finish the small things first"); told of the
  gain (fifteen mainboards, likely and not proven) and of the small board where more stays open with it: "Yes".
- 2026-12-29, **T94 is the router session's alone, the cost of its check included.** The user, to the performance session, about 18:20: "you now both seem to be working on T94. I want the router session to take that,
  so that you can work on something else." So the performance session hands over what it has (the fourth version's patch, test and recordings, the misses by line with the three ways it sees) and makes nothing more
  in the room check or in what it reads; it goes on with T72's other points.
- 2026-12-29, **the single-run speed work is parked after T63's check; what is left of T72 is the time of testing.** The performance session weighed where the mainboard stands (a lone variant about half of what it
  took on 2026-12-26; the code changes still listed about a tenth more, the via points perhaps more) and proposed an order. The user, about 18:36: "I agree to finishing T63. I think we should then park the rest of
  the single-run performance work; you did magnificent work so far. I would like to see what we can still do to improve testing performance, if there are steps left there to do." So the exact test of the via
  points is finished (the same bytes); the end of a run, the via points tried, the wires' nets as an array and the search itself are parked, with what was measured of each in the journal (2026-12-29, 17:15, 18:21,
  18:33); the steps for testing are put to the user as a list.
- 2026-12-29, **the seed's turn of the weighting is left out.** The user, asked at 21:45 with the gain (one variant in twenty of a set twice) and the price (a step that works is about 0.2 % a seed; the baseline's
  seeds 1 and up anew): "Leave it out". The router session was of the same mind. `tried.md`.
- 2026-12-30, 09:20, **T97's last four are the default** (`we.repair.floor`, `we.capEmpty`, `we.repair.holds`, `we.cutLine`), the bench's reference recorded anew, merged into `main` and pushed; `we.repair.tightest` stays off. The user, given the five mainboards (366 open for 565,
  KiCad 22 for 33), that `we.cutLine`'s share is likely and not proven, and that `SB15` is open more often: "Yes to both questions."
- 2026-12-30, 10:44, **in the pairs' clean-up a crossed line of another net counts as 3 mm, not 10** (three tenths of its price, as while a pair is laid again; the 10 mm limit of 2026-12-26 stays). The user, "Yes", told that ETH_TRD0 without its neck is 1.1 mm longer and crosses one line more,
  so 11.1 mm worse by the old count, and that PCIE_MPU_TX keeps its neck either way (14 lines more). Committed with the mend on T68's branch, not on `main`.
- 2026-12-30, 11:45, **a memory limit the user gives for a machine is for RubberRouter's processes together**, not for all that is in use there: "when I tell to use max 32GB it means the rubberrouter processes. The others can use the remainder."
- 2026-12-30, **the performance session stops after the trial baseline.** The user, to "Shall I commit the staged notes on my branch (journal, `state.md`, `todo.md`) and stop this session's work there?": "Yes". The baseline on `main` 1a6e702 is in (`state.md`); the single-run items stay parked (2026-12-29), the largest of them the repair rounds' legalising and drawing of the whole board for a few moved wires (20 % of a variant in rounds 4 to 8; the journal, 2026-12-30). T72 stays in `todo.md` as parked, for whoever takes it up.
- 2026-12-30, 12:25, **T95 is closed**: the test of five mainboards read variant by variant is sharp and quick enough. The user: "Yes, T95 can be closed. I will decide on T93 a bit later." So T93 has no place in the order yet.
- 2026-12-30, about 16:55, **the sessions' tasks are kept apart**: T93, T101 and T91 are wholly `rr-helper`'s, its reports and questions too; the router session has T68, then T60 and on. The user: "I want a clear separation of tasks between you two. So what rr-helper does stays there, and
  you pick up something else. You can of course discuss and help one another with idea's and issues., but having two conversations more or less ask me the same questions is getting confusing."
- 2026-12-30, about 16:50, **T93: the small mend goes in if its five mainboards are level or better, the present switch goes out, the full mend is an item of its own (T101).** The user, to `rr-helper`'s three proposals: "I agree with the proposals. The full mend can be
  continued to be tested/studied/repaired tonight when all machines can be fully used."
- 2026-12-30, 12:24, **T93 and T91 go to the session `rr-helper`**, beside T68, T93 measured first on today's `main`. The user: "The new session can take T93 and T91."
- 2026-12-30, about 20:10, **T68's four switches are the default**, merged and pushed with T93's mend, though one of cm5io's three seeds came out worse (KiCad 6, 7, 19 open for 12, 14, 14). The user: "Yes, let's merge, you cannot win them all."
- 2026-12-30, about 20:16, **a mainboard run over an hour makes work on speed the next thing.** The user, told that T68 makes the mainboard 16 minutes slower: "Let's add a new rule, because that kind of thing will get us back to 4 hour mainboard runs if we do nothing.
  Whenever a single mainboard run exceeds an hour, we have a mandatory session to improve performance." What a "single run" is was settled right after: the 45 minutes the user had in mind is one variant by itself, not a whole run of eight.
  The user: "We can perhaps use both, as they should be related as long as we run the same set in parallel. If we know how a set of n performs, considering a lone run takes 45 minutes, we could make a rule that mentions that time plus a max."
  **The limits** (the user, about 21:15: "Yes"): **one variant by itself on pere 60 minutes; a run in a set of five at once on chatelet 2:20.** Measured for it, seed 0, both side by side on pere (`rr-room/runs/lone`): 43:37 without T68 (1a6e702) and 51:03 with it (cabc098);
  the sets of five on chatelet took 1:42 and 2:01 on average, 2.33 and 2.37 times as long. So `main` is under both. pere gets a maximum of its own from the baseline of that night. T72 comes back from the parked items, to the first place ("Agreed").
- 2026-12-31, about 09:35, **T51's low meanders are the default** (`we.pairs.tune.low`), the bench's reference recorded anew. The user, with the five mainboards' figures before them: "Yes, make it the default". The next baseline is to hold both this and T101.
- 2026-12-31, about 09:45, **T52 is closed**: the pair code's fixed distances stay in millimetres (fourteen boards, 244 ends: none left out wrongly or laid worse). The user: "Yes".
- 2026-12-31, about 09:45, **chatelet is the master for the time limit of a mainboard run** (in place of the two limits of 2026-12-30). The user: "chatelet might be more "stable", timing wise, than pere?", and "yes" to this: a run in a set of five at once on chatelet
  may take 2:20, and that alone decides; a lone variant is an early warning, about 1:20 on chatelet and 50 minutes on pere (it was 60 on pere, which is looser than the 2:20); pere's times never decide, they compare two versions side by side.
  Measured: a lone variant 51:03 on pere for 1:19:05 on chatelet (cabc098) and 39:43 for 1:05:00 (54652e4): 1.6 times, with other work beside them; the whole mainboard, seeds 0 to 3, the same routing, no checkpoints: 1:42:49 four at once on pere,
  1:41:28 five at once on chatelet. A lone variant on pere took 35:24 with it quiet and 39:44 to 41:16 with other work.
- 2026-12-31, about 09:40, **all the documentation's pictures are drawn anew the next time their boards are routed** with the router as it then is; no hurry (T89).
- 2026-12-31, about 09:52, **the pairs are not laid several times on every board** (T60, T64): "It is one thing to take more time for a board that really has trouble, but doing it for everyone is not a good plan?" So first a test that tells such a board: "let's do that test, and if we can prevent a re-layout on all
  other boards then it can be automatic. If not we can make this a switch which is also visible in the plugin, and which is advised to be switched on when the router stops with unrouted pairs." And T8b again: "allowing to re-layout the pairs late in the process with the rule that these would only "hold" if the redo was complete?"
- 2026-12-31, about 10:26, **T67 is parked: a pair that starts deep under a chip should change layer.** The user: "Routing an entire trace deep in a ball plane out without via's without blocking other traces seems very unlikely. To me it looks like one should accept a plane change here". Where a board's own rule
  forbids it, the router keeps the rule and the pair's note says so and what would help. **T18 is judged by itself**, not for T67. The user: "Agreed to all 3, so also to the independent investigation of T18".
- 2026-12-31, about 16:15, **a connection of a wide net that feeds nothing but parts that draw little may be routed at its pad's width over its whole length**, not only near the pad (T107). The user: "Yes", to that question, with these facts before them: /power/BUS_5V_F's branch to R26, a 100 kOhm resistor, is of the 2 mm class and narrowed only the last 2.1 mm, and is open in 12 of 40 variants.
  It keeps to the rule of 2026-11-22 (a trace is narrowed only as a single trace to a single component, or as part of a rule): what draws little is told by the part (`plan.Draws`).
- 2027-01-01, about 09:05, **T106, T108, T109 and T110 go into `main`** and are pushed, as mends of real defects, though the mainboard's figures lean the wrong way within chance (336 open for 309, KiCad 24 for 15). The user: "You can merge the branch."
- 2027-01-01, about 09:10, **T92 and T103 (`we.pairs.channelVias`, `we.pairs.rowsTwoByTwo`) become the default on a branch**, to be checked whole before they are asked for `main`. The user, given cm5io's 29 pairs for 19 and the mainboard level: "Yes. Wait with the check."
- 2027-01-01, about 09:27, **T69: `we.pours.join` stays off; a zone's edge that gives way to another net's trace is a new item (T115) after T114, T18 and T112.** Asked with the three mainboards (256 open for 172, KiCad 17 for 8), the lane of 1.3 mm for 1.4 and the 8 of 23 open connections at U10; the user chose "Off, new item later".
- 2027-01-01, about 09:29, **T92 and T103 go into `main` when their whole check passes**, before `t111-keep`. The user chose "Merge if it passes"; it passed and was merged (c29562e).
- 2027-01-01, about 09:33, **the mainboard's new baseline (`main` with T92, T103, T111 and T113) runs on chatelet before `rr-helper`'s five mainboards for T107**, which are then read against it. The user chose "chatelet first, T107 waits".
- 2027-01-01, about 09:35, **`main` is pushed now** (the user: "Push now"), and **the reviewer's R7 in `mainboard-findings-1.md` is committed as it is** (the user: "Commit it as it is").
- 2027-01-01, about 09:37, **where `~/RUNS.md` and the notes differed on pere's limit, the row in `~/RUNS.md` holds.**
- 2027-01-01, about 09:48, **T107's mend of the fan-out (`we.planes.arraySites`, `rr-helper`'s) goes into `main` before the new baseline**, which then has it; its own five mainboards are not run. The user: "Getting it in now would save a few hours. Is it only a fix? Because that must go in anyway, and while we will not know its exact effects the new mainline can be evaluated for new issues. They will just be harder to assign to one of those fixes." Told that by its code it acts only for a plane pad the rays find no place for, they chose "Yes, before the baseline".
- 2027-01-01, about 09:56, **the times and limits of machine use are kept in `~/RUNS.md` only.** The user: "About machine use and time: the times and limits should be maintained in runs.md only, not claude.md". `CLAUDE.md` and the notes point there and state no figure or hour of it.
- 2027-01-01, about 10:00, **T114's mend does not go into `main` before the new baseline**; it is read against that baseline. And on batching: the user: "I propose to not merge t114 before the baseline. We can experiment a bit with skipping baseline runs for every change, but we should start carefully." So far one baseline takes T92, T103, T107's mend, T111 and T113 together; no more is added to it.
- 2027-01-01, about 10:08, **mutation runs of the tests (T116) are done by a separate session on the laptop**, a pilot first. The user: "It might be a good plan to run a set of mutation testing runs to validate our tests." and, asked who does the pilot: "I propose a separate session on the laptop".
- 2027-01-01, about 10:12, **commits need no asking; only a merge into `main` does.** The user: "Push main. And a new rule: commits are allowed without asking me. Only merges to main need to be asked for." And a few minutes later, asked about pushes: "Pushes are free too."
- 2027-01-01, about 10:17, **the site may be pushed and its rebuild forced by the session.** The user: "Pushing the site and forcing a rebuild there is allowed provided you can do that." It can: the site's last build is started again with `gh run rerun` (tried at once; `CLAUDE.md` has the command).
- 2027-01-01, about 10:14, **the pairs' clean-up (T68: 820 s of a mainboard's pairs' stage) is worked on before T18**; before it, T84 is looked at again to close it. The user: "The pairs clean-up should go before t18. Before that however let's see if we can get rid of t84."
- 2027-01-01, about 10:17, **T84 is closed: the pictures do not draw the zones.** The user, shown the first picture again and three ways on: "1. Close and leave as is. Zones cannot be drawn like that." The option `--zones` of the picture tool stays, off.
- 2027-01-01, about 10:22, **T18 goes first after all; the pairs' clean-up waits** as a speed item. The figure the order of 10:20 rested on (820 s) was of 2026-12-30; it is 375 to 392 s now, at most about 4 minutes of a run to win. The user: "No, then let's start on t18".
- 2027-01-01, about 10:32, **`we.atRule.gates` becomes the default**, after the new baseline (as T114): it is the right count by the rule, and no test board has gaps for it to act on, so the boards cannot judge it. Owed: the suite with it on, the bench recorded anew, five mainboards against the new baseline. The user: "Make it default".
- 2027-01-01, about 11:16, **T111 and T113 go into `main` and the baseline starts**; asked in the same message whether T114, the gates and `rr-helper`'s second T107 fix (`we.branches.viaEnd`) get one set of five mainboards together or one each, with one set recommended. The user: "Yes,merge and continue". Read as: the merge, and on with what was recommended; said back to them, and open to their word until that set starts.
- 2027-01-01, about 12:49, **`pro-minimal` into `main`**: "yes" to the merge of the fix for a project file without board settings and of the teardrops in `tools/export_dsn.py` (both found by the board-collecting session).
- 2027-01-01, 14:09, **`dsn-backslash` is merged into `main`** (the user: "Yes"): DSN and session files are read without escapes.
- 2027-01-01, about 16:47, **the small boards first, under discussion and begun:** the user: "I would like to discuss a change of plans, definitely, based on trying to fix things on the easier boards first before returning to larger ones. Currently progress in router improvement is very, very slow; perhaps spending some quality time on faster runs would improve things faster." and "If we look at the classes of failures we have so far as todo's, perhaps we can map those to simpler boards to fix first." With the user's yes the board collection (`rr-newboards`) is asked for a working set: on to about 150 boards, the three fastest boards for each class of failure, and a search for the classes the first sixty do not show (a pour as the target, inner planes with a small ball-grid part, wide traces beside fine pitch). **Not yet decided:** how often the mainboard's five run as the guard, whether T18's default and T117 are finished first or parked, who has T107's kind on the small boards. No new mainboard run is started until then; what runs is read.
- 2027-01-01, about 16:55, **the mainboard's guard is nightly** (daily, late in the morning, since 2027-01-02: below)**:** five whole mainboards of what is in `main`, once a night on chatelet, read against the last good set for "not worse" (the user's choice of four: "Nightly, on what is in main"). A change goes into `main` on the user's yes after its test, the small working set and the bench; a worse night is split the next day. This replaces five mainboards for every change.
- 2027-01-01, about 16:58, **the items in flight are decided one by one** (the user: "We need to decide one by one, depending on their current status and expected remaining time to completion. We can also discuss them in the context of the new boards: if we can find boards that exhibit the same flaws these are for we can opt to continue them using those boards instead of mainboard."). **T114: split off the three and merged on its own** after its whole check, the merge asked for with the result. **T112: merged** ("Merge it"), 779b102.
- 2027-01-01, about 17:08 to 17:15, **the rest of the items in flight and the order on the small boards** (the user, one by one): **T18 parked, the switch stays off** ("Park it, switch stays off"; it replaces "Make it default" of 10:32). **T117:** "Read the run, go on with small boards": no new mainboard run for it. **The walled-in class on the small boards is `rr-helper`'s**, and it starts no more mainboard runs (the user to that session, 17:10: "Yes, but do not start any more mainboard runs."). **The order for the router session: cheapest first**: the crash fix's check and merge, T118, T119, T117, the pairs, the gap class. **T118's rule:** "Outer layers with SMD pads are routed": such a layer is a signal layer and its zones pours; inner power layers stay planes.
- 2027-01-01, about 17:09, **on the small boards the designer's routing is the measure** (the user): "We should have boards where the designer made a working routing for all small boards. When a board does not route and we see in the designer routing a behavior that we do not allow then we need to add some rule to that board that would allow our router to use at least the same solution as used by the designer. We need to do well, but not better than the designer." So: for a board that stays open, look first at what the designer did at that place; where it is something the router forbids, the board gets a rule that allows the router the same, and the router is not asked to route it under a stricter reading than the designer's. (This is for the collection's boards, each with a complete routing by its designer. The benchmark mainboard's reference routing stays what it was: proof that it can be done, with faults of its own, and no reason to loosen a rule there.)
- 2027-01-01, about 18:08, **a via on a small pad that no trace can leave is the board owner's choice, said by a switch; where a board needs it the router stops at once; the plugin can set it.** Asked whether via-in-pad for ball grids should be built as an opt-in switch, off by default, the user: "You can build the via-in-pad change, but consider its ui: if it really needs the flag the sooner the router stops the better, and the kicad plugin would need to be able to set the option." Built as `we.viaInPad` with three states (T107): not said, a board with such pads is not routed and the pads are named; `true`; `false`.
- 2027-01-01, about 18:35, **`small-2` (T119's first part and T121) goes into `main`** (the user: "Merge it"), on its whole check, with two bench boards one connection worse by the one run and inside their perturbed runs, and the mainboard not measured (nothing starts on chatelet); the mainboard sees it at the first nightly guard. Before it, about 18:15, the user's "That is fine." to a status report that said, among other things, that a yes relayed by another session (`rr-helper`, for `t107-viaend`) is not taken as the yes for a merge and that this session asks for it itself once that branch is rebased and checked (this session's reading: no objection to that way of working; it is not a yes to that merge).
- 2027-01-01, 19:10 and 19:39, **`t107-viaend` (`rr-helper`'s `we.branches.viaEnd`) and `crashes-2` (T122) go into `main`** (the user, to this session's question for each: "Merge it"). Each after its whole check with the bench at the reference's bytes; neither ran on a mainboard by itself, the first nightly guard sees them.
- 2027-01-01, about 20:55 and 21:05, **`t107-own` (`rr-helper`: `we.planes.inPad`, `we.inPadVias`) and `t123-names` (T123's four reader mends) go into `main`** (the user, to this session's question for each: "Merge it").
- 2027-01-01, about 21:00, **the night's work is gathered on a branch `collection`; nothing more goes into `main` until the morning** (the user, to all sessions: "the night starts. You can use all of pere as you see fit. Goal is to use the new boards to try to find faster proofs for issues, and to fix issues as they arise. The mainboard run should be scheduled at the end of the night, so that we can see the effects of the accepted changes in the morning. As far as accepting them goes: create a \"collection\" branch for fixes/changes that look like they should go into main, and work from that branch. Then in the morning we can decide on merging that combined branch, or to merge individual parts one by one in main. This should prevent blocking. Run the mainboard on the combined branch."). As arranged by this session: `collection` starts at `main` c8c0faa and is on `origin`; each session merges its own checked work into it (the bench "same" on the merged state, or the reference recorded there for a change meant to alter the routing); the last push is at 04:15; then its whole check and five mainboards on pere, read against `runs/t112-five`.
- 2027-01-02, about 13:00, **the router's own clearance check goes on forgiving 0.1 um; the allowance stays out of `main`** (T119; the user: "Yes", asked whether to leave it out, on the figures of the journal, 12:58: 568 connections open for 570 over fourteen small boards and five seeds, level). It replaces the choice of that morning, 0.5 um as KiCad's. The branch `t119-allowance` is kept.
- 2027-01-02, about 10:10, **a board with pads only a via on the pad can join: the router stopping at once is decided** (the word of 2027-01-01, 18:08, above); it is no longer a question of its own, it comes with the merge of `collection`.
- 2027-01-02, about 10:15, **the guard runs by itself** (the user's choice of three: "Yes, from tonight"; about 13:15 **moved from the night to late in the morning, first on 2027-01-03**, the user: "the night can be spent on improving and testing code", and its result "would also allow choices to be made just after, which can change the direction of the work that should follow"): five whole mainboards of what is in `main`, once a day on chatelet, only when the router has changed since the last set. It is the one exception to "nothing starts on chatelet" of 2027-01-01, 17:16, which stands for everything else. The hour is in `~/RUNS.md`.
- 2027-01-02, about 10:45, **`collection` goes into `main` whole** (the user's choice of three, "Merge it whole"), this morning's four parts included (`t117-ports`, `we.tieHoles`, `we.ripup.viaOwners`, `we.planes.stubFits`), which no whole mainboard has seen: the first daily guard measures them.
- 2027-01-02, about 11:55, **who merges into `main`, and what is asked for**, replacing the word of 2027-01-01, 10:12, on merges: only the router session (`rr-routing`) merges into `main`; the other sessions hand it their branches, and it decides when they go in. Free: merges that change no router code (tests, notes, tools), once the tests pass, and fixes of real bugs. Every other change of the router is still asked for. The user to `rr-mutation`, as that session passed it on: "Hand them to rr-routing. That is a new rule: it controls when what is merged to main."; then here, on the choice "Other sessions hand to me, tests free" (router changes still asked for): "Tests and fixes for real bugs are actually free. So it is 1 and this new part."
- 2027-01-02, about 12:30, **a board with a rule on the angle between joined tracks gets no teardrop fans in the session** (T123, `t123-angle`; "yes" to building it, "Merge and push" to the merge): KiCad can draw its own; `--ses-teardrops` writes the fans all the same.
- 2027-01-02, about 12:30, **the rules on sessions and tokens** ("Sessions and tokens" in `CLAUDE.md`, and the agent `.claude/agents/checker.md`), agreed with the user in the session `rr-helper`, whose two commits were written on `main` of 2026-12-30. Where they went against the rules of 2027-01-01 those stand (the user's choice of four, "Merge, keep the 1 January rules"): commits are free, and the session may rebuild the site after a change of `docs/`.
- 2027-01-02, about 13:00, **when work on the tests with mutation runs is finished: each mutant not caught is written down with its reason**; no minimal percentage. **It asks nothing of other work: a change of the code needs no mutation run.** The user, to `rr-mutation`: "Yes, but this should probably also influence how we finish a part? We should have a minimal percentage, or an evaluation on what still needs to be done somehow." and then: "I do not want to run mutation tests all the time? I assume it talks about when we do work on improving tests using mutation testing?"
- 2027-01-02, about 13:10, **KiCad's fault with teardrops in areas closed to tracks (T126) is noted and not reported**: "I do not want to report it unless we actually have a solution too, and that's not a goal today." The plugin goes round it.
- 2027-01-02, about 14:36, **the larger numbers of errors first, on the small fast boards; no long sets in the place of the mainboard's:** the user, to the session of T117: "We are again having very long test runs, and I was trying to circumvent that for a while by selecting a set of smaller boards.. It looks like we are spending lots of time on relatively small effects of a change. That does not mean that these are not important, but I'd rather focus first on reducing the larger number of errors, particularly on smaller (faster) boards.. We seem to have half replaced the mainboard run with the 149 boards runs - which does not sound like a real improvement."
- 2027-01-02, about 14:41, **one way of working for every session, for the coming time:** the user, on the four steps put to them (the one board; the 82 boards under 60 s once; seeds only when too close to call; the 149 now and then): "Yes, and I think we should have this way of working central for all sessions for the coming time, so that we all use the same approach." It stands in `CLAUDE.md`, "How we work on the router", and nowhere else; it goes before the six points of 2026-12-29 (five mainboards for a change) as long as it holds.
- 2027-01-02, afternoon, **`we.pairs.branches=shut` is the default** (T68): the branches of a laid pair's end are routed with the rest of the board where they are what shuts a pad in, and stay as laid elsewhere. The user, on the figures of kawa, the 82 small boards and the longer ones: "Yes".
