"""lock.py BOARD: all copper of a routed copy locked (the copy in this directory only)."""
import sys, pcbnew
p=sys.argv[1]; assert '/runs/day23/t17/' in p
b=pcbnew.LoadBoard(p); ts=list(b.GetTracks())
for t in ts: t.SetLocked(True)
pcbnew.SaveBoard(p,b); print(p,len(ts),'locked')
