import os, re, sys, shutil
E='build/eval-2026-11-17'; A=sys.argv[1]
REPO=os.getcwd()
def clean(b):
    try: t=b.decode('utf-8')
    except UnicodeDecodeError: return None
    t=t.replace(REPO,'REPO').replace(REPO.replace('/','-'),'-REPO').replace(os.path.expanduser('~'),'/home/USER')
    t=re.sub(r'\b'+re.escape(os.path.basename(os.path.expanduser('~')))+r'\b','USER',t)
    return t
SCRIPT=('.sh','.py','.java','.patch','.diff','.nets')
RESULT=('kicad_check.out','props.txt','time.txt','summary.md')
n={'script':0,'result':0,'out':0,'log':0,'skipped-binary':0}; size=0
def put(rel, text):
    global size
    p=os.path.join(A,rel); os.makedirs(os.path.dirname(p),exist_ok=True)
    open(p,'w').write(text); size+=len(text.encode())
for d,ds,fs in os.walk(E):
    ds[:]=[x for x in ds if x not in('__pycache__',) and not x.endswith('-backups')]
    rel=os.path.relpath(d,E)
    for f in fs:
        p=os.path.join(d,f); r=os.path.normpath(os.path.join(rel,f))
        if os.path.islink(p): continue
        kind=None
        if f.endswith(SCRIPT): kind='script'
        elif f in RESULT or re.match(r'results.*\.txt$',f): kind='result'
        elif f.endswith(('.out','.txt','.md')) and os.path.getsize(p)<200_000 and f not in ('conn.txt','drc.out','routes.txt','export.log'): kind='out'
        if not kind: continue
        t=clean(open(p,'rb').read())
        if t is None: n['skipped-binary']+=1; continue
        put(r,t); n[kind]+=1
    # the last lines of a whole run's log, where the run was checked by KiCad
    if 'kicad_check.out' in fs:
        for f in fs:
            if f.endswith('.log') and f!='gc.log':
                lines=open(os.path.join(d,f),errors='replace').read().splitlines()[-40:]
                put(os.path.normpath(os.path.join(rel,f+'.tail')), clean(('\n'.join(lines)+'\n').encode()) or ''); n['log']+=1
print(n, 'total %.1f MB'%(size/1e6))
