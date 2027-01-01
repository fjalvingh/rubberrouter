"""Export an unrouted Specctra DSN of a KiCad board, from a copy: tracks, arcs and vias removed.

usage: export_dsn.py SRC_DIR NAME OUT_DIR [--keep-locked] [--lock-nets FILE]
Copies NAME.kicad_pcb/.kicad_pro/.kicad_dru into OUT_DIR/NAME/, strips the copy, writes OUT_DIR/NAME.dsn
and, beside it, the stripped board as OUT_DIR/NAME.kicad_pcb (saved by pcbnew) with the project and the
custom rules (NAME.kicad_pro, NAME.kicad_dru): what the router reads beside a DSN.
The source is only read.
The teardrops of a routed board (zones that belong to its tracks) are removed with the tracks.
Rule areas that forbid neither tracks, vias nor pads (they only scope .kicad_dru rules) are removed
before the export too: ExportSpecctraDSN writes every rule area as a full keepout, whatever it forbids.
The board saved beside the DSN keeps them, for the rules that name them.

--keep-locked      the locked tracks, arcs and vias stay, on the board and in the DSN (as wiring of type "fix"),
                   and the router keeps them
--lock-nets FILE   first locks, on the copy, all copper of the nets FILE names, one a line (a routed board as the
                   source); implies --keep-locked
"""
import argparse, os, re, shutil
import pcbnew
a = argparse.ArgumentParser()
a.add_argument('src'); a.add_argument('name'); a.add_argument('out')
a.add_argument('--keep-locked', action='store_true'); a.add_argument('--lock-nets')
a = a.parse_args()
src, name, out, keep = a.src, a.name, a.out, a.keep_locked or a.lock_nets is not None


def via_line(text):
    """The vias the router may use: the (via ...) of the DSN's structure, its place in the text."""
    return re.search(r'^[ \t]*\(via [^\n]*\)[ \t]*$', text[:text.index('(placement')], re.M)


work = os.path.join(out, name)
os.makedirs(work, exist_ok=True)
for ext in ('.kicad_pcb', '.kicad_pro', '.kicad_dru'):
    p = os.path.join(src, name + ext)
    if os.path.exists(p):
        shutil.copy2(p, work)
pcb = os.path.join(work, name + '.kicad_pcb')
assert os.path.exists(os.path.join(work, name + '.kicad_pro')), 'no .kicad_pro next to the copy: net classes would be lost'
board = pcbnew.LoadBoard(pcb)
classes = set()
for net in board.GetNetsByName().values():
    classes.add(str(net.GetNetClassName()))
tracks = list(board.GetTracks())     # read everything first
if a.lock_nets:
    nets = set(l.strip() for l in open(a.lock_nets) if l.strip())
    have = set(str(t.GetNetname()) for t in tracks)
    assert nets and nets <= have, 'no copper on the board of the nets: %s' % sorted(nets - have)
    for t in tracks:
        if str(t.GetNetname()) in nets:
            t.SetLocked(True)
locked = [t for t in tracks if t.IsLocked()] if keep else []
tracks = [t for t in tracks if not (keep and t.IsLocked())]
kept = {}
for t in locked:
    kept[t.GetClass()] = kept.get(t.GetClass(), 0) + 1
kinds = {}
for t in tracks:
    kinds[t.GetClass()] = kinds.get(t.GetClass(), 0) + 1
areas = [z for z in board.Zones() if z.GetIsRuleArea()
         and not (z.GetDoNotAllowTracks() or z.GetDoNotAllowVias() or z.GetDoNotAllowPads())]
area_names = sorted(z.GetZoneName() or '(unnamed)' for z in areas)
removed = []
for t in tracks:                             # remove last, keep them referenced
    board.Remove(t)
    removed.append(t)
# A teardrop is a zone on its track's net: left in, the export writes it as a pour of that net.
drops = [z for z in board.Zones() if z.IsTeardropArea()]
for z in drops:
    board.Remove(z)
    removed.append(z)
# The board beside the DSN keeps the scoping rule areas: the .kicad_dru rules name them.
pcbnew.SaveBoard(os.path.join(out, name + '.kicad_pcb'), board)
for t in areas:
    board.Remove(t)
    removed.append(t)
dsn = os.path.join(out, name + '.dsn')
ok = pcbnew.ExportSpecctraDSN(board, dsn)
if locked:
    # A kept via of a size of its own is written among the vias the router may use: the line is put back as the
    # board without its tracks has it (the padstack stays, for the kept vias).
    text = open(dsn).read()
    for t in locked:
        board.Remove(t)
        removed.append(t)
    bare = os.path.join(work, name + '-bare.dsn')
    ok = pcbnew.ExportSpecctraDSN(board, bare) and ok
    mine, plain = via_line(text), via_line(open(bare).read()).group(0)
    if mine.group(0) != plain:
        print('the vias to be used: %s (with the kept vias the export had %s)' % (plain.strip(), mine.group(0).strip()))
        open(dsn, 'w').write(text[:mine.start()] + plain + text[mine.end():])
for ext in ('.kicad_pro', '.kicad_dru'):
    if os.path.exists(os.path.join(work, name + ext)):
        shutil.copy2(os.path.join(work, name + ext), os.path.join(out, name + ext))
pads = sum(len(list(f.Pads())) for f in board.GetFootprints())
print('%s: removed %s and %d teardrops, kept locked %s, scoping rule areas %s; %d footprints, %d pads, %d nets, net classes %s, %d copper layers, %d zones; export %s -> %s' % (
    name, kinds, len(drops), kept, area_names, len(board.GetFootprints()), pads, board.GetNetCount(), sorted(classes),
    board.GetCopperLayerCount(), len(list(board.Zones())), ok, dsn))
if not ok:
    raise SystemExit('the export failed')
