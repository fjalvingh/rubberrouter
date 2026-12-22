# usage: strip_export.py SRC.kicad_pcb OUTDIR NAME  -- copy, remove tracks and vias, save, export DSN (scratch; source only read)
import os, shutil, sys
import pcbnew
src, out, name = sys.argv[1], sys.argv[2], sys.argv[3]
os.makedirs(out, exist_ok=True)
pcb = os.path.join(out, name + '.kicad_pcb')
shutil.copy2(src, pcb)
b = pcbnew.LoadBoard(pcb)
tr = list(b.GetTracks())
for t in tr: b.Remove(t)
pcbnew.SaveBoard(pcb, b)
b = pcbnew.LoadBoard(pcb)
ok = pcbnew.ExportSpecctraDSN(b, os.path.join(out, name + '.dsn'))
print(name, 'tracks removed', len(tr), 'zones', len(list(b.Zones())), 'export', ok)
