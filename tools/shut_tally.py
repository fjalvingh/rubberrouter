# per kept set of mainboards: the laying of its pairs (a hash of their lengths) and what is open in >= 85 % of the variants
import json,glob,os,re,collections,hashlib,sys
R=os.path.expanduser("~/git/routing"); S=collections.defaultdict(lambda:[0,0,collections.Counter(),set(),0])
for f in sorted(glob.glob(R+"/*/runs/*/mb-s[0-9]/omnibone-mainboard.json")):
    try: d=json.load(open(f)); race=d["stats"]["race"]
    except Exception: continue
    if not race or "left" not in race[0]: continue
    try: log=open(f[:-4]+"log").read()
    except Exception: continue
    p=re.findall(r"^    (\S+): routed as a pair.*?P ([\d.]+) mm",log,re.M)
    h=hashlib.sha1(repr(sorted(p)).encode()).hexdigest()[:6]; k=(f.split("/")[-5]+"/"+f.split("/")[-3],h,len(p)); s=S[k]
    s[4]+=1
    for v in race:
        s[0]+=1; s[1]+=v["open"]
        for o in v["left"]: s[2][o["net"]+" "+"-".join(sorted((o["src"],o["dst"])))]+=1
for k,s in S.items():
    a=[f"{n} {100*c//s[0]}%" for n,c in s[2].most_common(6) if c>=.85*s[0]]
    print("%-28s laying %s pairs %d seeds %d  open/variant %.1f  shut: %s"%(k[0],k[1],k[2],s[4],s[1]/s[0],"; ".join(a) or "-"))
