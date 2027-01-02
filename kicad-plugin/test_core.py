#!/usr/bin/env python3
"""Tests of the plugin's work outside KiCad's windows (rubberrouter/core.py, teardrops.py). Needs no KiCad and no wx.

usage: python3 kicad-plugin/test_core.py
"""
import importlib.util
import json
import os
import re
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
# (core.py by its file: the package's __init__ registers the plugin with KiCad)
def module(name):
    spec = importlib.util.spec_from_file_location(name, os.path.join(HERE, "rubberrouter", name + ".py"))
    m = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(m)
    return m


core = module("core")
teardrops = module("teardrops")


class Commands(unittest.TestCase):
    def test_options_go_to_java_or_to_the_router(self):
        self.assertEqual((["-Dwe.pairs=false", "-Xss4m"], ["--seed", "3"]), core.split_options("-Dwe.pairs=false --seed 3 -Xss4m"))
        self.assertEqual(([], []), core.split_options(""))

    def test_the_routers_command(self):
        cmd = core.router_command("java", "rr.jar", 4, 6, "-Dwe.tidy=false --seed 3", "b.dsn", "b.ses", "n.json")
        self.assertEqual(
            ["java", "-Xmx4g", "-Dwe.tidy=false", "-jar", "rr.jar", "b.dsn", "-o", "b.ses", "--workers", "6", "--notes", "n.json", "--ses-teardrops", "--seed", "3"], cmd)

    def test_the_windows_command_takes_javas_options_only(self):
        cmd = core.window_command("java", "rr.jar", 4, "-Dwe.tidy=false --seed 3", "b.dsn", "b.ses")
        self.assertEqual(["java", "-Xmx4g", "-Dwe.tidy=false", "-jar", "rr.jar", "--app", "b.dsn", "--ses", "b.ses", "--ses-teardrops"], cmd)

    def test_teardrops_are_tracks_only_where_asked(self):
        for key, _ in core.TEARDROPS:
            window = core.window_command("java", "rr.jar", 4, "", "b.dsn", "b.ses", None, key)
            unseen = core.router_command("java", "rr.jar", 4, 6, "", "b.dsn", "b.ses", None, key)
            self.assertEqual(key == "tracks", "--ses-teardrops" in window)
            self.assertEqual(key != "tracks", "--no-ses-teardrops" in window)
            self.assertEqual(key == "tracks", "--ses-teardrops" in unseen)
            self.assertEqual(key != "tracks", "--no-ses-teardrops" in unseen)
        self.assertIn(core.DEFAULTS["teardrops"], dict(core.TEARDROPS))


class Placing(unittest.TestCase):
    def test_the_command_to_place(self):
        start = ["java", "-Xmx4g", "-jar", "rr.jar", "--place"]
        self.assertEqual(start + ["--list", "b.kicad_pcb"], core.place_command("java", "rr.jar", 4, "b.kicad_pcb"))
        self.assertEqual(start + ["-o", "b.ses", "b.kicad_pcb"], core.place_command("java", "rr.jar", 4, "b.kicad_pcb", "b.ses"))
        self.assertEqual(
            start + ["--move", "U1,R2", "--only", "U1,R2", "-o", "b.ses", "b.kicad_pcb"],
            core.place_command("java", "rr.jar", 4, "b.kicad_pcb", "b.ses", ["U1", "R2"]))

        self.assertEqual(
            start + ["--pair-names", "SRX*,CLK_P0", "-o", "b.ses", "b.kicad_pcb"],
            core.place_command("java", "rr.jar", 4, "b.kicad_pcb", "b.ses", (), "SRX*,CLK_P0"))

    def test_the_pairs_only_kicad_knows(self):
        head = "board: 1 x 1 mm\n"
        tail = " (--pair-names names those that are)\nsignal nets now: 1 mm\n"
        self.assertEqual("DP0 and DN0", core.loose_pairs(
            head + "1 pair of nets is a differential pair to KiCad by the names alone, and not placed as one: DP0 and DN0" + tail))
        self.assertEqual("DP0 and DN0, A(P) and A(N)", core.loose_pairs(
            head + "2 pairs of nets are differential pairs to KiCad by the names alone, and not placed as such: DP0 and DN0, A(P) and A(N)" + tail))
        self.assertEqual("", core.loose_pairs(head))

    def test_what_the_router_says_of_the_parts(self):
        text = "stay, on the board: 1 (J1)\nto place, outside the board: 2 (U1 R2)\nto place, named: 0\nplaced: 1 (U1)\nnot placed, no room found: 1 (R2)\n"
        self.assertEqual(["U1", "R2"], core.to_place(text))
        self.assertEqual(["not placed, no room found: 1 (R2)"], core.not_placed(text))
        self.assertEqual([], core.to_place("to place, outside the board: 0\n"))
        full = "the board is full: with little room for their traces the parts need 93 % of the free area, and the placing aims at 70 %. Take it as a start only"
        self.assertEqual(full, core.board_full(text + "signal nets placed: 12 mm\nnote: " + full + "\nwrote b.ses\n"))
        self.assertEqual("", core.board_full(text))

    def test_the_lines_read_are_those_the_router_writes(self):
        with open(os.path.join(HERE, "..", "src", "main", "java", "to", "etc", "rr", "place", "PlaceCli.java"), encoding="utf-8") as f:
            java = f.read()
        for what in ("to place, outside the board", "to place, named", "not placed, no room found", "not placed, no net says where"):
            self.assertIn('"%s"' % what, java)
        self.assertIn('"note: the board is full: ', java)

    def test_references_the_router_can_be_given(self):
        self.assertEqual([True, True, False, False, False], [core.can_be_named(r) for r in ("U1", "R 1", "G***", "R1,R2", "")])


class Status(unittest.TestCase):
    def test_every_status_of_the_router_is_told(self):
        with open(os.path.join(HERE, "..", "src", "main", "java", "to", "etc", "rr", "cli", "Notes.java"), encoding="utf-8") as f:
            notes = f.read()
        for name in ("INPUT", "MEMORY", "FAULT"):
            self.assertIn(int(re.search(r"\b%s = (\d+)" % name, notes).group(1)), core.STATUS, name)
        self.assertEqual(set(range(9)), set(core.STATUS))

    def test_a_status_without_its_session_is_no_result(self):
        for rc in core.WITH_RESULT:
            self.assertEqual(core.STATUS[rc], core.said(rc, True))
            self.assertIn("without a result", core.said(rc, False))
        self.assertIn("memory", core.said(7, False))
        self.assertIn("error", core.said(-9, False))


class Files(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.addCleanup(self.dir.cleanup)

    def path(self, name, text=None):
        p = os.path.join(self.dir.name, name)
        if text is not None:
            with open(p, "w", encoding="utf-8") as f:
                f.write(text)
        return p

    def test_the_project_and_rules_beside_the_board_are_copied(self):
        board = self.path("my.board.kicad_pcb", "")
        self.path("my.board.kicad_pro", "{}")
        os.mkdir(self.path("work"))
        self.assertEqual([".kicad_pro"], core.stage_project(board, self.path("work")))
        self.assertEqual(["board.kicad_pro"], os.listdir(self.path("work")))

    def test_the_places_in_a_session(self):
        ses = self.path("p.ses", '(session "b"\n  (placement\n    (component "R_0402"\n      (place "R1" 1000000 -205000 front 90)\n    )\n'
                        '    (component "C"\n      (place "C1" -5000 30000 back 225)\n    )\n  )\n)\n')
        self.assertEqual([("R1", 100.0, 20.5, 90.0), ("C1", -0.5, -3.0, 45.0)], core.placements(ses))

    def test_the_drills_of_a_sessions_vias(self):
        ses = self.path("v.ses", '(session "b"\n (routes\n  (resolution um 10)\n  (library_out\n   (padstack "Via[0-3]_450:250_um"\n   ))\n'
                        '  (network_out (net "GND"\n   (via "Via[0-3]_450:250_um" 1539399 -1659734)\n'
                        '   (via "Via[0-3]_450:300.001_um" 1200000 -30005)\n   (via Via[0-1]_600:300_um -50 40)))))\n')
        drills = core.via_drills(ses)
        self.assertEqual(3, len(drills))
        self.assertEqual(0.25, core.drill_at(drills, 153.9399, 165.9734))
        self.assertEqual(0.3, core.drill_at(drills, 120.0, 3.0005))  # (the same diameter, another drill)
        self.assertEqual(0.3, core.drill_at(drills, -0.005, -0.004))
        self.assertIsNone(core.drill_at(drills, 153.95, 165.9734))

    def test_the_copper_of_a_net_with_a_line_break_in_its_name_is_found_by_place(self):
        ses = self.path("n.ses", '(session "b"\n (routes\n  (resolution um 10)\n  (library_out)\n  (network_out\n'
                        '   (net "/USB2\\n/VBUS"\n    (wire (path F.Cu 1270 100 -100 20000 -100 20000 -5000))\n'
                        '    (via "Via[0-3]_500:200_um" 20000 -5000))\n'
                        '   (net "/USB2\\n/DP"\n    (wire (qarc F.Cu 1270 100 -9000 300 -9100 200 -9000)))\n'
                        '   (net "GND"\n    (wire (path F.Cu 1270 100 -19000 20000 -19000))))))\n')
        points = core.broken_net_points(ses, ["GND", "/USB2\n/VBUS", "/USB2\n/DP"])
        self.assertEqual("/USB2\n/VBUS", core.net_at(points, [(5, 5), (2000000, 10000)]))
        self.assertEqual("/USB2\n/VBUS", core.net_at(points, [(2000001, 500000)]))  # (its via, a nm off)
        self.assertEqual("/USB2\n/DP", core.net_at(points, [(10000, 900000)]))
        self.assertIsNone(core.net_at(points, [(10000, 1900000), (2000000, 1900000)]))  # (GND's: named by the import)
        self.assertEqual({}, core.broken_net_points(ses, ["GND", "A"]))

    def test_the_notes_of_a_new_routing_start_undone(self):
        board = self.path("b.kicad_pcb")
        routed = self.path("n.json", json.dumps({"notes": [{"id": "x", "kind": "open", "title": "é"}], "done": {"x": {}}}))
        kept = core.keep_notes(routed, board)
        self.assertEqual(self.path("b.rubberrouter-notes.json"), kept)
        got = core.load_notes(kept)
        self.assertEqual(("b.kicad_pcb", {}, "é"), (got["board"], got["done"], got["notes"][0]["title"]))
        self.assertIn("Open connections (1, 0 done)", core.report_text(got))

    def test_a_notes_picture_is_a_page_of_its_own(self):
        note = {"title": "/USB/D<1>: not laid as a pair", "text": "no room & no way", "picture": "<svg width=\"1\"></svg>"}
        page = core.picture_page(note, self.path("x", "").rsplit(os.sep, 1)[0])
        self.assertTrue(page.endswith("_USB_D_1___not_laid_as_a_pair.html"), page)
        with open(page, encoding="utf-8") as f:
            text = f.read()
        self.assertIn('<svg width="1"></svg>', text)
        self.assertIn("/USB/D&lt;1&gt;: not laid", text)
        self.assertIn("no room &amp; no way", text)
        for none in ({}, {"picture": 3}, {"picture": "a.png"}):
            self.assertIsNone(core.picture_page(none, "nowhere"))

    def test_a_run_that_stopped_after_the_pairs_says_so(self):
        s = {"routed": 23, "connections": 25, "exit": 4, "said": "Routing stopped after the differential pairs.", "stopped": True, "pairs_laid": 0, "pairs": 1}
        data = {"board": "b.kicad_pcb", "summary": s, "notes": []}
        self.assertEqual("b.kicad_pcb: routing STOPPED, 0 of 1 differential pairs laid", core.head_text(data))
        text = core.report_text(data)
        self.assertNotIn("23", text)  # (the planes' connections, which are not in the result)
        self.assertIn(core.STOP_LABEL, text)
        self.assertIn("lock their tracks", core.stopped_text(data))
        self.assertEqual(["rule", "pair", "open"], [k for k, _ in core.kinds(data)][:3])
        self.assertEqual(sorted(core.KINDS), sorted(core.kinds(data)))
        notes = self.path("n.json", json.dumps(data))
        self.assertTrue(core.verdict(4, True, notes).startswith("Routing stopped after the differential pairs."))
        self.assertIn("without a result", core.verdict(4, False, notes))
        # any other run: as it was
        data["summary"] = {"routed": 23, "connections": 25, "exit": 1}
        self.assertEqual("b.kicad_pcb: 23 of 25 connections routed", core.head_text(data))
        self.assertIsNone(core.stopped_text(data))
        self.assertEqual(core.KINDS, core.kinds(data))
        self.assertIn(core.STATUS[1], core.verdict(1, True, self.path("nowhere.json")))

    def test_what_is_only_to_know_is_not_to_do(self):
        self.assertTrue(core.to_do({"kind": "pair", "severity": "error"}))
        self.assertTrue(core.to_do({"kind": "open", "severity": "warning"}))
        self.assertFalse(core.to_do({"kind": "pair", "severity": "info"}))
        self.assertFalse(core.to_do({"kind": "remark", "severity": "warning"}))

    def test_what_is_only_to_know_stands_apart_and_ticked(self):
        def note(kind, severity, title):
            return {"id": title, "kind": kind, "severity": severity, "title": title}

        data = {"summary": {}, "done": {}, "notes": [
            note("pair", "error", "a"), note("pair", "info", "b"), note("remark", "warning", "c"), note("open", "error", "d")]}
        self.assertEqual(
            [("Open connections", ["d"], True), ("Differential pairs", ["a"], True),
             ("Differential pairs, nothing to do", ["b"], False), ("Remarks", ["c"], False)],
            [(label, [n["title"] for n in notes], work) for label, notes, work in core.groups(data)])
        text = core.report_text(data)
        self.assertIn("[ ] a", text)
        self.assertIn("  - b", text)

    def test_the_stop_at_the_pairs_can_be_switched_off(self):
        off = "-Dwe.pairs.stop=false"
        for make in (lambda **k: core.router_command("java", "rr.jar", 4, 6, "-Dwe.pairs.stop=true", "b.dsn", "b.ses", **k),
                     lambda **k: core.window_command("java", "rr.jar", 4, "-Dwe.pairs.stop=true", "b.dsn", "b.ses", **k)):
            self.assertNotIn(off, make())
            cmd = make(stop_at_pairs=False)
            self.assertLess(cmd.index(off), cmd.index("-Dwe.pairs.stop=true"))  # (what is typed goes before the tick)
            self.assertLess(cmd.index(off), cmd.index("-jar"))
        self.assertTrue(core.DEFAULTS["stop_at_pairs"])

    def test_via_in_pad(self):
        # not said: no switch, so the router ends before it routes where the board needs such vias
        self.assertEqual("ask", core.DEFAULTS["via_in_pad"])
        for make in (lambda **k: core.router_command("java", "rr.jar", 4, 6, "-Dwe.tidy=false", "b.dsn", "b.ses", **k),
                     lambda **k: core.window_command("java", "rr.jar", 4, "-Dwe.tidy=false", "b.dsn", "b.ses", **k)):
            self.assertFalse([a for a in make() if "viaInPad" in a])
            self.assertFalse([a for a in make(via_in_pad="ask") if "viaInPad" in a])
            for choice in ("true", "false"):
                cmd = make(via_in_pad=choice)
                self.assertIn("-Dwe.viaInPad=" + choice, cmd)
                self.assertLess(cmd.index("-Dwe.viaInPad=" + choice), cmd.index("-Dwe.tidy=false"))  # (what is typed goes last)
                self.assertLess(cmd.index("-Dwe.viaInPad=" + choice), cmd.index("-jar"))

    def test_refused_text(self):
        log = ("== Routing\n   java -jar rr.jar b.dsn\n"
               "rr: error: 2 pads of this board can be joined only by a via on the pad itself: no trace can leave them between the pads round them,"
               " and no via fits beside them (U1: 2 (U1-B2, U1-D3)). A via on a pad that a pin is soldered to must be filled and capped by the board's maker."
               " Say which it is to be: -Dwe.viaInPad=true makes these vias; -Dwe.viaInPad=false routes the board without them, and the connections of these pads stay open."
               " (Or change the board: a narrower trace or a smaller clearance for these nets in its rules may let a trace through.)\n")
        said = core.refused_text(log)
        self.assertIn("U1-B2, U1-D3", said)
        self.assertIn("filled and capped", said)
        self.assertNotIn("-Dwe.viaInPad", said)  # (the plugin names its own setting)
        self.assertIn(core.VIA_IN_PAD_LABEL, said)
        self.assertEqual(1, said.count("Or change the board"))
        self.assertTrue(core.verdict(6, False, "no-such-notes.json", log).startswith("Router: 2 pads of this board"))
        self.assertEqual("", core.refused_text("== Routing\nnothing of the kind\n"))
        self.assertEqual("there is no file b.dsn", core.refused_text("rr: error: there is no file b.dsn\n"))
        self.assertIn("exit status 6", core.verdict(6, False, "no-such-notes.json", ""))

    def test_a_routing_without_notes_is_told(self):
        self.assertEqual("Nothing to look at", core.nothing_text({"summary": {"exit": 0}, "notes": []})[0])
        self.assertEqual(("No notes", "Some are open."), core.nothing_text({"summary": {"exit": 1, "said": "Some are open."}}))

    def test_notes_that_are_none_are_not_kept(self):
        for text in ("", "[]", '{"notes": 3}'):
            self.assertIsNone(core.keep_notes(self.path("n.json", text), self.path("b.kicad_pcb")))
        self.assertIsNone(core.load_notes(self.path("nowhere.json")))


class Teardrops(unittest.TestCase):
    """The shape a teardrop keeps within (mm), and an area closed to tracks from y = 234 down (T126)."""
    FINGER = [(160.706, 232.156), (162.738, 232.156), (162.738, 245.364), (160.706, 245.364)]  # (the mainboard's J1-BV1)
    CLOSED = [(23, 234), (290.5, 234), (290.5, 247), (23, 247)]

    def reach(self, path, more=()):
        drop = teardrops.outline(self.FINGER, (161.722, 232.918), path, list(more), 0.2, 1.0, 2.0, 2.032, False)
        return teardrops.area(teardrops.common(self.CLOSED, drop)), drop

    def test_a_slanted_track_near_the_area_reaches_into_it(self):
        got, drop = self.reach([(161.7834, 233.6434), (163.1114, 232.2606)])
        self.assertGreater(got, 0.001)
        for p in ((163.1835, 232.3299), (163.0393, 232.1913), (162.7378, 234.0597)):  # (KiCad's own corners)
            self.assertLess(teardrops.area(teardrops.hull(drop + [p])) - teardrops.area(drop), 0.002)

    def test_a_track_from_above_does_not(self):
        self.assertEqual(0, self.reach([(161.722, 233.0), (161.722, 230.0)])[0])

    def test_a_track_wholly_inside_the_pad_has_none(self):
        self.assertIsNone(teardrops.outline(self.FINGER, (161.722, 232.918), [(161.7, 233), (161.7, 240)], [], 0.2, 1.0, 2.0, 2.032, False))

    def test_a_short_track_goes_on_along_the_next_unless_that_turns_away(self):
        short = [(161.722, 233.0), (161.722, 232.0)]
        on = self.reach(short, [(161.722, 232.0), (161.722, 229.0)])[1]
        self.assertAlmostEqual(231.156, min(y for _, y in on))  # (its whole length of 1 above the pad)
        back = self.reach(short, [(161.722, 232.0), (164.0, 232.1)])[1]
        self.assertAlmostEqual(232.0, min(y for _, y in back))

    def test_the_part_of_a_shape_within_another(self):
        square = teardrops.hull([(0, 0), (2, 0), (2, 2), (0, 2), (1, 1)])
        self.assertEqual(4, len(square))
        self.assertAlmostEqual(1, teardrops.area(teardrops.common([(1, 1), (1, 5), (5, 5), (5, 1)], square)))
        self.assertEqual(0, teardrops.area(teardrops.common([(3, 3), (4, 3), (4, 4)], square)))

    def test_what_was_left_off_is_a_remark(self):
        with tempfile.TemporaryDirectory() as d:
            path = os.path.join(d, "n.json")
            core.save_notes(path, {"notes": []})
            core.note_teardrops_off(path, [], 0)
            self.assertEqual([], core.load_notes(path)["notes"])
            core.note_teardrops_off(path, ["J1-BV1", "J1-BU1"], 1)
            n = core.load_notes(path)["notes"][0]
            self.assertEqual(("No teardrops at 2 pads and 1 via beside an area closed to tracks", False), (n["title"], core.to_do(n)))
            core.note_teardrops_off(os.path.join(d, "none.json"), ["J1-BV1"], 0)
            self.assertFalse(os.path.exists(os.path.join(d, "none.json")))


class Names(unittest.TestCase):
    def test_a_pads_name_with_more_than_one_dash(self):
        self.assertEqual(("U1", "A-3"), core.split_pad("U1-A-3", lambda r: r == "U1"))
        self.assertEqual(("U-1", "3"), core.split_pad("U-1-3", lambda r: r == "U-1"))
        self.assertIsNone(core.split_pad("X9-1", lambda r: False))


if __name__ == "__main__":
    unittest.main()
