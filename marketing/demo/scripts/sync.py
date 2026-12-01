import json, subprocess, sys
W,H=96,54
def diffs(path):
    raw=subprocess.run(["ffmpeg","-v","error","-i",path,"-vf",f"fps=30,scale={W}:{H},format=gray","-f","rawvideo","-"],capture_output=True).stdout
    n=len(raw)//(W*H); fr=[raw[i*W*H:(i+1)*W*H] for i in range(n)]
    return [0]+[sum(abs(a-b) for a,b in zip(fr[i],fr[i-1]))/(W*H) for i in range(1,n)]
for name in sys.argv[1:]:
    d=diffs(f"v2/{name}.mp4"); keys=json.load(open(f"v2/{name}.keys.json"))
    out=[]
    for k in keys:
        if k["key"].startswith("event"): out.append({**k,"vis":None}); continue
        f0=int(k["t"]*30); best=None
        for f in range(max(1,f0-15), min(len(d),f0+40)):
            if d[f]>1.2: best=f; break
        out.append({**k,"vis": round(best/30,3) if best else None, "lag": round(best/30-k["t"],3) if best else None})
    lags=sorted(o["lag"] for o in out if o.get("lag") is not None)
    med=lags[len(lags)//2] if lags else 0
    for o in out: o["press"]=round(o["t"]+med-0.1,3)   # indicator fires ~0.1 s before the screen reacts
    json.dump(out,open(f"v2/{name}.sync.json","w"),indent=0)
    print(name,"median lag",med,[ (o["key"][5:9] if o["key"].startswith("DPAD") else o["key"][:6], o["t"], o["vis"]) for o in out])
