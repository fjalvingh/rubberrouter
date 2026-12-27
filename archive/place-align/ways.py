# ways.py: both boards placed in each of the four directions from three starts; what each measures
import subprocess,os,sys,re
from concurrent.futures import ThreadPoolExecutor as T
W=['TL','BL','BR','TR']; J=os.environ['JAVA']
def one(a):
    b,w,s=a; o=f'ways/{b}-{W[w]}-{s}'; os.makedirs(o,exist_ok=True)
    e=dict(os.environ,OUT=o,JAVA_TOOL_OPTIONS=f'-Dpl.seed={s} -Dpl.way={w} -Djava.util.concurrent.ForkJoinPool.common.parallelism=5')
    r=subprocess.run(['python3','place1.py','ways.jar','def',f'../../boards/{b}.kicad_pcb'],capture_output=True,text=True,env=e).stdout
    c=f"""import pcbnew,os
b=pcbnew.LoadBoard('../../boards/{b}.kicad_pcb'); pcbnew.ImportSpecctraSES(b,'{o}/{b}-def.ses'); pcbnew.SaveBoard('{o}/{b}.kicad_pcb',b); os._exit(0)"""
    subprocess.run(['python3','-c',c],capture_output=True)
    g=subprocess.run(['python3','cross3.py',f'{o}/{b}.kicad_pcb'],capture_output=True,text=True).stdout.strip().split('\n')[-1]
    return f"{b:12} {W[w]} {s} length {re.search(r'placed: (.d+|[0-9]+) mm',r)[1]}  {g}"
jobs=[(b,w,s) for b in ('km11g-small','km11g-big') for w in range(4) for s in range(3)]
with T(4) as t:
    for l in t.map(one,jobs): print(l,flush=True)
