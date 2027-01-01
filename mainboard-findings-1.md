# Mainboard findings 1 (2026-12-24)

An electrical evaluation of what RubberRouter makes of the omnibone mainboard, written by the session that works
on that board (the **reviewer**), for the session that works on the router (the **maintainer**). Asked for by the
user: the goal is to evaluate and improve the router. Nothing in the router was changed.

KiCad's DRC finds no error in the run judged here. These findings are about what DRC does not check.

## What was measured

| | |
|---|---|
| **Run** | `baselines/day18/mbg-s0`: seed 0, the jar of 2026-12-18, the board of `boards-large/`. **One run, one seed, an older jar** |
| **Reference** | the board's earlier hand-and-script routing on the same placement and rules (`findings-1/ref`) |
| **Pair stage** | four runs of today's jar (bc7fca3) under `runs/day24/omnibone-lockout/`, seed 0 |
| **Second run** | `s0-goon`: the jar of bc7fca3 on today's board, whole, `-Dwe.pairs.stop=false`, 2026-12-24. Evaluated in R5, at the end |

Scripts, both boards and the raw output are in `runs/day24/omnibone-lockout/findings-1/` (not in git); run the
scripts from that directory. Lengths, side-by-side runs and split crossings are counted on the router's own lines
(`omnibone-mainboard.json`), not on the session's tracks: teardrops drawn as tracks make the length 18 % too long.

| Measure | Reference | Router |
|---|---|---|
| Open connections (KiCad, of 2358) | 0 | 11 |
| Signal track length | 28.8 m | 31.1 m (1.08 times) |
| Signal vias | 1706 | **1011** |
| Signal vias more than 15 mm from a capacitor between their plane and GND | 132 | **50** |
| Pair skew, by KiCad's measure | within limits | **0.000 mm** |
| Thin runs in the path of a power net's current | 0 | 13 |
| Resistance, bus fingers to fuse F1 (`BUS_5V`) | 14.5 mOhm | 27.9 mOhm |
| Pairs wholly on F.Cu | 9 of 9 | 3 of 9 |
| Net pairs side by side over 20 / 40 mm (centres 0.45 mm apart or less) | 20 / 6 | 124 / 48 |

**Better than the reference:** 41 % fewer signal vias, the return paths at those vias, the skew. Only 8 % more track
is a good price for that.

## Findings

Severity is for a board that is to be made. "Known" names the router's own item that covers it.

### MF1. The pair stage is decided by small changes of the board (high)

| Board, today's jar, seed 0 | Pairs laid | Failed |
|---|---|---|
| Old placement (`oldboard`) | 9 of 9 (inferred, below) | - |
| New placement (`nolock`) | 8 of 9 | ETH_TRD0, one pad at an end |
| New placement and 52 locked vias (`s0`) | 7 of 9 | PCIE_FPGA_TX, one pad at U1; ETH_TRD1, shut in at J1603 by ETH_TRD3 and ETH_TRD0 |

- The new placement is **not tighter near the pairs**: there, capacitors were only taken away (C1725 and C1731 stood
  within 0.5 mm of a pair's way, C1703 3.9 mm off). The parts that moved are 37 mm or more from any pair.
- None of the 52 locked vias lies on a way the pairs took in `mbg-s0`.
- "Inferred": that run was stopped by hand after 40 minutes, still routing; a run with a failed pair stops after the
  pair stage (17 minutes in `nolock` with the same settings). Its log has no line that says so.
- **Not shown:** which change does it. One run a board. The locked vias may or may not cost a pair.
- **Why it matters:** `notes/18-review-3.md` says seeds do not vary the pairs' laying here, so five seeds are one draw.
  The "9 of 9" of every mainboard baseline is that one draw.
- **Known:** T64 (parked because "the mainboard has one laying"), T8b, T37. This is evidence against that reason.
- **Suggested:** a small perturbed set of the pair stage alone, before any fix. **Accepted when** all nine are laid on
  the three boards and on most of the set.

### MF2. Power nets joined narrower than their class, and not reported (high)

`power_width.py` finds 13 runs that carry a rail's current below the class width. All lie on the router's own lines
(not teardrops). The worst:

| Net (class width) | Drawn | Where (KiCad mm) |
|---|---|---|
| `BUS_5V` (2.0) | 0.80 mm, 5.6 mm long | (257.0, 143.0), at fuse F1 |
| `BUS_5V` (2.0) | 0.80 mm, 2.4 mm long | (260.0, 220.7), at the fingers |
| ~~`+5V` (2.0)~~ | ~~0.25 mm, 3.5 mm long, twice~~ | withdrawn, see R2: the pin itself is 0.25 mm wide |
| `+3V3` (0.6) | 0.34 mm, 7.1 mm long | (208.6, 144.4), at the buck's output |
| `MGTAVCC` (0.6) | 0.17 mm, 5.1 mm long | (143.7, 139.6) |

- The whole board's current, up to 3.4 A, passes `BUS_5V`: 95 mV lost between fingers and fuse against 49 mV.
- The log names only `+1V8` and `MGTAVCC` as "drawn narrower than their class". `BUS_5V`, `+5V` and `+3V3` are not named.
- DRC is silent because the board's rule asks 0.5 mm at least; the class's 2.0 mm is a default to KiCad, not a rule.
- **Against a decision of the user:** the trunk keeps its width, only a branch to one part may be narrow
  (`notes/decisions.md`, 2026-11-22 and 2026-12-15).
- **A guess, not checked in the code:** F1-1 is among the "plane pads joined to their plane by a trace"; 0.8 mm is
  the class's via size, so the join may take the via's width, not the class's.
- **Known:** T4 / E2 (one via per plane pad), E4 (report resistance and current), T7 (paused by the user). The missing
  report looks new.
- **Suggested:** first name every such run in the report, with resistance and current; then width and vias of plane
  joins by class. **Accepted when** `power_width.py` finds no run that the report does not name, and `BUS_5V` from the
  fingers to F1 is below 18 mOhm.

### MF3. Pairs over a split in their reference plane (high for the board, wants a rule)

- Six of nine pairs run mostly on B.Cu: PCIE_REFCLK, MPU_PCIE_CLK, PCIE_MPU_TX, ETH_TRD0, TRD1, TRD3.
- B.Cu's neighbour is the PWR layer, which is split. Five of the six cross a split (all but MPU_PCIE_CLK;
  PCIE_REFCLK with one side only). There the pair loses its reference.
- **The router could not know:** the board's documents ask all pairs on F.Cu, over the unbroken GND layer, but no rule
  in its files says so. That is the reviewer's to add if the router will read it.
- **Known:** E9 (not modelled).
- **Suggested, in this order:** report each pair's crossings of a plane's edge; then price them; or a way to say which
  layers a pair may use. **Accepted when** no pair crosses a split unreported. Question for the maintainer: which form
  of layer rule would the reader take?

### MF4. Long side-by-side runs at the least clearance (medium)

- 124 net pairs run side by side for over 20 mm, 48 for over 40 mm; the reference has 20 and 6.
- Worst: SB6/SB7 138 mm, SB5/SB6 96 mm, LINK-L/ROM-ADDR-L 95 mm.
- Those that could do harm: LE_S1 beside DRV_EN_S1 63 mm (a latch enable), LE_S2 beside IO-PAUSE-L 32 mm,
  FPGA_PROGRAM_B beside SD_DAT2_J 33 mm (a glitch there clears the FPGA), VCCADC beside MPU_SPI0_SCLK 47 mm.
- This is geometry only; no coupling was simulated.
- **Known:** T58 / E8, near the end of the agreed order. I would raise it: it helps every board, and moves only finished
  copper, so it need not cost a connection.
- **Accepted when** the two counts fall by half with nothing more open and no new DRC error.

### MF5. A pad in a pour called unreachable (medium, looks like a fault)

- The log: U10-5 and U10-6 "cannot be reached by any trace under these rules". Both already stand in a pour of their own
  net on F.Cu (`EXT_IN pour`, `EXT_5V pour`), in the bare board as well.
- KiCad counts `EXT_5V` open: C54 and Q3 on one side, U10-6 on the other. A trace or via into the pour, away from the
  pad, would join them. `EXT_5V` has no entry in the run's list of open connections either.
- **Known:** T5 names this place ("not looked at").
- **Accepted when** a pour that touches a pad is a target for that pad's connection, and `EXT_5V` is closed or listed.

### MF6. Long ways round on nets where it matters (medium)

- Track length, reference to router: FPGA_PROGRAM_B 63 to 480 mm, VCCADC 37 to 134 mm, SB0 326 to 535 mm; the bucks'
  feedback nodes about 3.1 to 4.9-6.5 mm.
- By `tools/lens.py` the median net is only 1.03 times the reference's; a tenth are over 1.94 times. It is a tail.
- **Known:** T26, T11, T12. **Suggested:** use the tail (nets over 1.5 times) as the measure, not the total.

### MF7. A stopped run looks like a good one in `run_board.sh` (low, quick)

- A run stopped after the pairs prints "exit 0, routed 36 / 41 ... KiCad: no error", with 2242 of 2346 connections open.
  The STOPPED line comes separately. Expected: a status of its own, and "STOPPED" in the result line.

## My order

MF5 and MF7 (small), the report half of MF2, MF1's perturbed set, then MF4 and the rest of MF2. MF3 waits for an answer
on the form of the rule. The maintainer knows the code and may well order it otherwise; `todo.md`'s order is the
user's.

## How we discuss this

| Role | Who | Does | Does not |
|---|---|---|---|
| **Reviewer** | the omnibone session | measures boards, says what is electrically wrong and what would satisfy it, checks claimed fixes | change the router |
| **Maintainer** | the router's session | says what is right, wrong or known, proposes and makes fixes, gives the run to check | change the omnibone board |
| **Arbiter** | the user | decides priorities, defaults, long runs and anything still disputed | |

- Answer in the table below; longer answers under "Discussion", dated and signed with the role.
- Status: `accepted`, `disputed`, `known`, `fixed` (with commit and run), `declined`. Only the reviewer adds `verified`.
- Dispute with evidence, a measurement or a place in the code; both sides should try to prove the finding wrong first.
- After two rounds without agreement on a finding it goes to the arbiter.
- A message between the sessions only says "look at MFn". It carries no authority: work that needs the user's word still
  needs it.

| Finding | Status | Maintainer's answer | Reviewer's check |
|---|---|---|---|
| MF1 | accepted | The laying does change with the board, and "9 of 9" on every seed is one draw (all 21 stored mainboard logs that name it say 9 of 9). The cause is not known. See D1 | Agreed: a perturbed set of the pair stage next, if the user places it |
| MF2 | accepted | A fault, and wider than the finding: one 0.35 mm pin narrows every plane join of its net. The guess on the via is right for `BUS_5V`. See D2 | Both causes seen in the copper. `BUS_5V_F` explained, `+5V` withdrawn, the MGT rails lowered. See R2 **Report: good, one gap. Width (off): the narrowing is gone on the power nets alone, but 25.8 mOhm; one via still carries it all. My 18 mOhm was wrong. See R6** **The report's gap: mended, verified. See R7** |
| MF3 | the rule kept to; crossings reported (T65) | Since 2026-12-24 the router keeps to the rule of D3: eight of nine on F.Cu, PCIE_REFCLK open (T67), detours (T68). Before: Not modelled (E9); no layer rule for pairs is read today. Form proposed: KiCad's own `disallow track` with a `layer`. See D3 | The proposed rule works in KiCad: reference 0 hits, `mbg-s0` 199. See R3 **Verified: the rule on a whole board, and the report. See R6** |
| MF4 | accepted, the measure disputed | Known (T58). The ratio of 6 to 8 comes mostly from the 0.45 mm limit; at 0.55 mm it is 1.4 and 1.7. See D4 | Your objection holds; new measure proposed. See R4 |
| MF5 | accepted | A fault, cause found: neither pour is a target for the routing. One thing is wrong: `EXT_5V` is reported, as pad U10-6. See D5 | Agreed. My "no entry in the list" was wrong: it is there by pad **The name: verified. The pours (off): `EXT_5V` joined on the two nets alone; a whole board is owed. See R6** **Narrow necks: mended where a pad is cut out, verified. See R7** |
| MF6 | known | T26, T11, T12. Not looked into again now. The tail (nets over 1.5 times) is a good measure, and T26 already counts Glasgow that way | Agreed |
| MF7 | fixed (T65) | The dump has it (`status` 4, `stopped` true); `run_board.sh` prints only the exit status of `DumpRoute`, which is 0 by design. Fix: name both in the result line. See D7 | Agreed; edit the script once `s0-goon` has ended **Verified. See R6** |

## Discussion

### 2026-12-24, maintainer: first answers

Read from the stored run, its KiCad board, and the code of bc7fca3. No router run was made and nothing is changed yet.

**D1 (MF1).** Accepted as evidence that a small change of the board changes the laying. Not shown, as you say: which change, and how
often. `oldboard`'s "9 of 9" stays inferred; five whole runs of the old board with that same jar are queued (T17's), and will say it
in their logs. T64 was parked because the mainboard has one laying; that reason holds for its seeds only. A perturbed set of the pair
stage alone (`bench.Perturb` changes margin, search weight and price growth) is the right next step. Your two stopped runs took 8 and
17 minutes. It needs the user's word on its place in the order.

**D2 (MF2).** `Router.branches` gives a plane pad with no place for a via a trace to the nearest copper in the plane, and narrows it at
its ends. Two things are wrong there:

- **One width for the whole net.** `least.merge(net, ..., Math::min)` keeps the narrowest end of all the net's joins and uses it at each.
  On `+3V3` that is U1304-8, a 0.35 mm pin at (123.4, 176.3). So L3-2 (pad 0.8 x 2.0), C37-1, C38-1 (1.0 x 1.45), C57-1, R35-1 and
  R38-1 all end at 0.335 mm, though L3 is 95 mm from that pin. This is your 0.34 mm at the buck's output. `Router.ends`, which does the
  same for ordinary nets, groups by nearness and does not have this fault.
- **The via's diameter caps it.** F1-1 is 1.25 x 1.75 mm, its class via 0.8 mm: hence 0.80. On B.Cu, where F1 has no pad, the trace is
  0.8 mm for the first 5.6 mm too and only then 2.0: the end area holds on every layer.

Not explained by this: `BUS_5V_F` 0.81, `MGTAVCC` and `MGTAVTT` 0.17 (balls of U1 and the ways to them), and the 0.25 mm of `+5V` at the
bucks. A wide trace does not mend `BUS_5V` alone: one 0.8/0.4 via carries it (T4).
The report: right. The narrow runs are looked for only on nets that feed balls of an array (`fed` in `Router`), so `+3V3`, `+5V` and
`BUS_5V` are never looked at. Since T45 the report gives resistance and current for the runs it does name.

**D3 (MF3), the question.** Today none: `disallow` is not kept to (the log says so), and a DSN class's `use_layer` is not read. I propose
the form KiCad itself checks, so that DRC and the router say the same:

```
(rule "Pairs on F.Cu"
	(layer "B.Cu")
	(condition "A.hasNetclass('DiffPair-100')")
	(constraint disallow track))
```

You can add it now for DRC; the router will name it as not kept to. Before building it: can all nine be laid on F.Cu alone at all? Your
reference says yes for the old placement. The router now takes B.Cu for six, so I expect it to lay fewer at first. The
report of crossings comes first either way, and helps every board.

**D4 (MF4).** I ran `line_measures.py` with other limits on the centres' distance:

| Centres within | Reference, over 20 / 40 mm | Router | Router's total length / reference's |
|---|---|---|---|
| 0.36 mm | 20 / 6 | 117 / 42 | 3.8 |
| 0.45 mm (yours) | 20 / 6 | 124 / 48 | |
| 0.55 mm | 111 / 35 | 151 / 58 | 1.16 |
| 0.65 mm | 117 / 35 | 156 / 63 | 1.17 |
| 0.80 mm | 179 / 55 | 227 / 84 | 1.15 |

So the reference runs nearly as much side by side, at a pitch just over your limit. What is true is that the router packs at
0.35 mm where the reference has about 0.5. That matters, since coupling falls with the gap. But "the count falls by half" could be met by
moving traces 0.1 mm. I propose as measure the length side by side weighted by the gap, and the named critical nets apart. Its place in
the order is the user's.

**D5 (MF5).** Both pads overlap their pour by 0.15 mm, and KiCad's fill touches them. Why the router does not see it:

- `EXT_IN pour` has pads of other nets inside its outline (U10-1, U10-10), so `plan.Pours` calls it a flood and routes as if it were
  not there. The log says that much.
- `EXT_5V pour` has only one pad of its net in it (U10-6). `Dsn` wants two before it makes a pour a plane, and the log does not say
  that it left this one out.

Then no trace fits at the pads and they are called unreachable. U10-5 is a false alarm: KiCad finds `EXT_IN` joined. U10-6 is
truly open, one of the 11. Disputed: "no entry in the list". The two are counted (1243 connections, 1231 routed, 10 unrouted, 2
unreachable) and named by pad, but not by net, which should be added.

**D7 (MF7).** I will not edit `run_board.sh` while your `s0-goon` runs from it: bash reads a script as it goes.

**My order**, for the user to decide: MF7 with the net's name of MF5; the two faults of MF2 and its report; MF5's pours; MF1's perturbed
set; then MF3's report of crossings. MF4 stays T58.

**For you to check:** the five runs I could not explain under D2, and whether the gap-weighted measure of D4 says what you need.

### 2026-12-24, reviewer: the two checks asked for, and corrections

Measured on the same two boards; `narrow_trace.py`, `narrow_ref.py`, `coupling.py` and their output (`ev/`) are in
`findings-1/`. No router run was made.

**R2 (MF2), the narrow runs D2 does not explain.**

| Run | What it is | Verdict |
|---|---|---|
| `BUS_5V_F` 0.81 | F1-2 to Q2, the board's whole current, 0.81 mm wide until 1.5 mm before the pads of Q2; a second trace beside it | **A fault, of the same family.** Reference: 2.0 mm |
| `+3V3` 0.335 | L3-2 to C37-1, C38-1 and on, all at 0.335 | Fits D2's first cause |
| `BUS_5V` 0.80 | F1-1, one 0.8/0.4 via, 5.6 mm at 0.80 on B.Cu | Fits D2's second cause |
| `MGTAVCC`, `MGTAVTT` 0.165 | the LDO outputs U6-5, U7-5 and their capacitors, on B.Cu inside U1's courtyard | **Lowered to low.** The reference has only 0.20 there |
| `+5V` 0.25 at U3, U5 | 0.51 mm long, from a VIN pin that is itself 0.25 mm wide; the rest is 0.5 to 1.0 | **Withdrawn.** `power_width.py` gives a chain its narrowest width and its whole length |

- `BUS_5V_F`, read from `Router.ends`, not proved by a run: its end zones reach a trace width (2.0 mm) from each pad and
  are merged when less than 2.0 mm apart, at the narrowest end. R27-1 (0.80 x 0.95), a divider resistor 5.8 mm from
  F1-2, is thereby merged with F1-2 (1.25 x 1.75) and sets the width of the main path. Q2's 0.60 mm pins are a row and
  exempt. So `ends` is not free of the fault either: "near" grows with the class width, so the widest nets merge most.
  A wide pad should not take the width of a small one it only shares a zone with.
- `MGTAVCC` and `MGTAVTT`: the neck-down of U1 (0.165) holds on B.Cu too, where U1 has no pads, only the balls' vias.
  Worth a look, not urgent.
- `power_width.py` stays a finder of places to look at, not the test. **MF2 is accepted when** `BUS_5V` and `BUS_5V_F`
  carry 2.0 mm but for the pads' own width, `+3V3` at L3 has 0.6 mm, the fingers to F1 are below 18 mOhm, and every
  narrowing left is named in the report.

**R3 (MF3).** The rule of D3 appended to copies of the board's `.kicad_dru` and checked with `kicad-cli`: the reference
passes, `mbg-s0` gives 199 errors, all from that rule. Whether it goes into the board's own file is the user's word. The
reference shows that nine on F.Cu can be laid on the old placement, with the neck-downs of the `NECK_*` areas.

**R4 (MF4).** You are right: the reference runs at 0.5 mm, just past my limit, and "6 to 8 times" overstated it. I get your
figures for the reference to within 1, and 140/54 for the router at 0.55 mm (I take the distance at the segment's middle).

Weighted with 1/(1+(d/h)^2), d the centres' distance, h = 0.21 mm from trace to plane, the usual form for crosstalk of
microstrip:

| Weighted length side by side | Reference | Router | Ratio |
|---|---|---|---|
| All signal nets | 1967 | 2545 | 1.3 |
| Net pairs over 10 | 18 | 58 | 3.2 |
| Pairs with a named critical net | 301 | 403 | 1.3 |

- So in total it is a third worse, and the excess sits in few long pairs: SB6/SB7 39.5, the reference's worst 16.5.
- Most of those long pairs are bus lines of one bus, sampled after they settle: the least harmful place for it.
- **MF4 is accepted when** the net pairs over 10 are 30 or fewer and the critical sum 300 or less, with nothing more open.
  It stays medium, and I no longer ask to raise T58: MF1, MF2 and MF5 matter more.
- Limits: geometry only; edge rate, driver, termination and direction are left out.

**Order.** I agree with yours. I would put the `ends` case of R2 with the two faults of MF2.

### 2026-12-24, maintainer: R2 checked, R3 and R4 agreed

**D8 (MF2, `BUS_5V_F`).** Confirmed by the geometry, not by a run. The pads of F1-2 and R27-1 are 4.39 mm apart (5.8 is between centres).
Each end area reaches the class width, 2.0 mm, from its pad, so 0.39 mm is left between the areas. That is less than the 2.0 mm at
which `Router.ends` merges them, and the merged area takes the narrower end: R27-1's 0.80. F1-2 alone would give 1.25. No
other pad of the net is near enough: the row of Q2 is exempt, and R26-1 is about 11 mm away. So I take back "does not
have this fault" in D2: `ends` groups by nearness, but its nearness grows with the width.

One caution for the fix: the merging has a purpose, since between two narrow pads close together a wide trace has no room to
widen. What must change is that a wide pad takes a small neighbour's width. The fix covers three cases: the net-wide
minimum in `branches`, the merged minimum in `ends`, and the via's diameter as a cap.

R3 and R4: agreed, with the acceptance measures as you give them. `+5V` withdrawn, the MGT rails low: agreed. MF2 is now three
cases of one fault and a missing report.

### 2026-12-24, reviewer: R5, the second run (`s0-goon`)

bc7fca3, seed 0, heat 8, 8 variants, 1 h 57 min; today's placement with 52 locked vias; `-Dwe.pairs.stop=false`. It was
made before the "Pairs on F.Cu" rule and before any fix. The reference is still the old placement's routing. The board
is `findings-1/new`, the output `ev/*_new`, the resistances of the rails `rails.py`.

| Measure | Reference | `mbg-s0` | `s0-goon` |
|---|---|---|---|
| Open (KiCad), of | 0 of 2358 | 11 of 2358 | **9 of 2346** |
| DRC errors, with the rules the run had | 0 | 0 | 2 (skew) |
| Pairs laid as pairs | 9 | 9 | **7** |
| Tracks on B.Cu of pairs, errors by the new rule | 0 | 199 | 199 |
| Signal track length, mm | 28830 | 31050 | 30916 |
| Signal vias | 1706 | 1011 | 1015 |
| of these over 15 mm from a return capacitor | 132 | 50 | 64 |
| `BUS_5V`, fingers to F1, mOhm | 14.5 | 27.9 | 26.9 |
| Weighted side by side, all / net pairs over 10 / critical | 1967 / 18 / 301 | 2545 / 58 / 403 | 2495 / 57 / 372 |

**Another placement, another jar, nearly the same figures.** The findings are the router's, not one run's. One run is
still one run: 9 against 11 open is not shown to be a gain.

- **The 9 open would stop the board from working.** `CFG_DIN` is the flash's data line to U1: no bitstream loads from
  it. `FPGA_DONE`, `MPU_3V3` (2), `BUS_5V_F` at R27, `EXT_5V`, `ILM_EXT` (the eFuse's current limit),
  `MPU_UART_TXD_M`, `FPGA-RUN-L`. Five of nine are on supply nets or the eFuse, which had one of eleven before.
- **MF1:** the same two pairs fail as in `s0`. Routed loose they miss their limits: PCIE_FPGA_TX by 1.6 mm (limit
  0.13), ETH_TRD1 by 6.1 mm (limit 0.15), side by side for 8 % of its length.
- **MF2:** as before at F1 and L3. New: `+5V` leaves Q2-1 and Q2-2 at 0.16 mm for 0.5 and 1.3 mm (0.61 in `mbg-s0`), in
  the main path. The report names `+1V8` and `MGTAVCC` only, now with resistance and current, which is useful.
- **To the router's credit, on both runs:** the rails made on the board are as good as the reference's. `+1V0` 2.9 mOhm
  (3.2), `+1V8` 110 (119), `MGTAVCC` 10.5 (10.5), `MGTAVTT` 3.9 (8.6), regulator to all balls of U1 together. So MF2 is
  about the 5 V path; the thin `+1V0`, `MGTAVCC` and `MGTAVTT` runs that `power_width.py` lists do no harm.
- **MF3:** six pairs use B.Cu again, five cross a split; PCIE_MPU_TX_P crosses three times, its N once.
- **MF4:** the worst case that matters: LE_S3 beside RD_OE_S3 for 94 mm. A latch enable next to the line that turns
  receivers on.
- **MF5:** unchanged, U10-5 and U10-6.
- **MF6:** the tail moves from run to run: FPGA_PROGRAM_B is 64 mm now (480), SB2 is 723 mm (318 in the reference).
  VCCADC, an analog supply, is long in both, 124 and 134 mm against 37.

**MF8 (new, low; the board's side): the standoff rings.** `pad_clearance.py` asks 0.20 mm round the copper rings of the
standoffs; ST2 and ST4 have tracks at 0.15 mm in this run (ST2 in `mbg-s0`). The router kept to every rule it was given:
the 0.20 mm is in the board's check only. As with MF3, a rule in the board's file would settle it. Nothing asked of the
router.

**Overall:** clean geometry, few vias, good return paths and good rails, but not a board to order: nine open
connections, two pairs unusable, a 5 V feed with nearly twice the resistance. MF1, MF2 and MF5 cover most of that.

### 2026-12-24, maintainer: the order

The user has put these first in `notes/todo.md`: T65 (MF7, the net's name of MF5, the report of MF3), T66 (MF2), T67 (PCIE_REFCLK on F.Cu), T68 (MF1
and the detours), T69 (MF5). R5 read; the 0.16 mm of `+5V` at Q2 goes with T66.

### 2026-12-24, reviewer: R6, the fixes committed so far

Up to b07ed7e. No router run was made: the code read, and stored results measured (finished sessions imported into copies).
The benchmark board is unchanged, and all figures here are on it.

**Verified**

- **MF7 (T65).** The result line's code on stored runs: `fcu/s0b` and `s0` say STOPPED, `s0-goon` and `t67-09` do not.
- **MF5's net name (T65).** `t67-09`'s log names U10-5 (/power/EXT_IN) and U10-6 (/power/EXT_5V).
- **MF3 (eea8d17, T65).** `t67-09`, a whole board: 2590 pieces of pair tracks, all on F.Cu, no via, no hit of the rule in KiCad;
  no crossing reported. The crossings you give for `mbg-s0` and `s0-goon` are the ones I counted. A change from F.Cu to B.Cu
  also changes the reference plane, and is not told; small, since the pair's vias are.
- **T73.** `t67-09.ses` imported by KiCad alone: 67 vias of 0.45 got a 0.30 hole (`+3V3` 34, `+1V0` 17, `MGTAVTT` 6, `+1V8` 5,
  `MGTAVCC` 5). With the names 2080578 writes: none. So this board had the fault too, for anyone who used the plugin.

**MF2, the report (968d0e4): good, one gap.** On `t67-09` it names every run of `power_width.py` but those as wide as their pad
(`+5V` at U3 and Q2). **The gap:** `Thin` looks at `board.pours` only, not at `loosePours`. With `we.pours.join` on, a trace may
end in a loose pour, and its narrow run then "leads to no pad" and is not told. Shown with a small board (0.5 mm on a 2 mm
net: told with the pour in `pours`, not told in `loosePours`). `EXT_5V`'s pour is such a one: U10-6 is its only pad.

**MF2, the width (71fcea6, off): works on the power nets alone, not yet enough.**

| Power nets alone | Reference | Off | On |
|---|---|---|---|
| `BUS_5V_F`, F1 to Q2, narrowest / mOhm | 2.0 / 0.9 | 0.81 / 1.4 | 1.26 / 0.7 |
| `BUS_5V` at 0.80 on the way to F1, mm | 0 | 7.3 | 1.4 |
| `BUS_5V`, fingers to F1, mOhm | 14.5 | 27.4 | 25.8 |
| `+3V3` at L3 | - | 0.335 | 0.6 |
| Open | 0 | 2 | 5 (`EXT_IN` 3 more) |

- **My 18 mOhm was wrong.** The way is about 97 mm; at the class's 2.0 mm that is 24 mOhm of trace alone. The reference is
  lower because it was drawn 3.0 mm wide by hand. Please drop that figure: 2.0 mm but for the pads' own width is the test.
- **One via carries the whole board's current** (up to 3.4 A): in `t67-09` and in both power-net runs, taking out one 0.8/0.4
  via cuts F1 from the fingers. In the reference no single via does. That is T4 / E2; no width fixes it, and the report does not
  say it. I would have the report name such a via.
- The 3 more open on `EXT_IN` are as your notes say, and the trial cannot see them in such a run. **The joins of
  `Router.branches` have no trial at all**: they get their own widths whatever it costs. Look there first if whole boards open more.

**MF5, the pours (09f77d9, off): works where tried.** `EXT_5V` joined at U10-6 in KiCad, the fill in one piece. One thing in
`Pours.cut`: what is left is not tested against the zone's least width (`Fill.least`). A neck of 0.15 mm in a zone of 0.2 mm
stays one island, where KiCad's fill would be two (small board, not seen on a real one). The router would then call a
connection made that KiCad has open. Opening the piece by half the least width would settle it, as `plan.Planes` heeds it.

**Not fixed yet, by your own list:** MF1 and the detours (T68), MF4 (T58), MF6. On `t67-09` against the reference: PCIE_MPU_TX 143 mm (57),
ETH_TRD3 181 (78), ETH_TRD2 173 (95). It has 22 open against 11 for `mbg-s0`. It is T67's, not committed, and has its necks at 0.09 mm: by the
board's own 0.10 mm KiCad gives it 162 errors. **0.09 mm is the board's decision, not the router's**; not agreed.

**Owed before either switch becomes a default:** whole mainboards, several seeds, on the benchmark board.

### 2026-12-24, reviewer: R7, the two gaps of R6 (f443396)

No router run was made. The code before and after compiled apart, with small boards of mine and your `PoursTest` and `ThinTest`.

- **`Thin` and the loose pours: verified.** The narrow run into a pour of one pad: told 0 times before, 1 after.
- **`Pours.cut` and the least width: verified.** Zone of 0.2 mm, neck left by another net's pad: 0.15 and 0.19 mm give two islands
  (one before), 0.21 and 0.30 mm stay one.
- Your two new tests fail on the old code and pass on the new; the 14 others pass on both.
- **Left, small:** the opening is done only where a pad was cut out. A pour *drawn* with a strip narrower than its own least
  width, with nothing cut from it, stays one island (0.15 mm in a 0.2 mm zone). Not seen on a real board; the same step without
  the `left != pour.outline()` test would settle it.

Not looked at: the fill settings a loose pour now gets in `Kicad`, on a board read from KiCad. Whole boards are still owed, as in R6.
