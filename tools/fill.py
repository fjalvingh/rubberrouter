# usage: fill.py board.kicad_pcb   (refills every zone and saves; the board must be a copy)
import pcbnew, sys, os
pcb = sys.argv[1]
assert os.path.exists(os.path.splitext(pcb)[0] + '.kicad_pro')
b = pcbnew.LoadBoard(pcb)
zones = list(b.Zones())
pcbnew.ZONE_FILLER(b).Fill(b.Zones())
b.Save(pcb)
print(len(zones), 'zones filled')
