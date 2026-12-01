#!/bin/bash
# Rebuild the demo: extract footage frames, make the soundtrack, render frames in headless Chrome, encode.
set -e
cd "$(dirname "$0")"
node -e '
const fs=require("fs"),vm=require("vm"),{execFileSync}=require("child_process");
vm.runInThisContext(fs.readFileSync("data9.js","utf8"));
for(const s of SEGS){const dir="f8/"+s.id; fs.mkdirSync(dir,{recursive:true}); if(fs.readdirSync(dir).length) continue;
 execFileSync("ffmpeg",["-v","error","-ss",String(s.s0),"-to",String(s.s1),"-i","raw/"+s.clip+".mp4","-vf","fps=30","-q:v","3",dir+"/%04d.jpg"]);}
const c={};for(const s of SEGS)c[s.id]=fs.readdirSync("f8/"+s.id).length; fs.writeFileSync("counts9.js","globalThis.COUNTS="+JSON.stringify(c)+";")'
node audio9.mjs soundtrack.wav
cat head.part body9.part > index.html
rm -rf out && PAGE=index.html node render.mjs out 30
ffmpeg -v error -y -framerate 30 -i out/%05d.jpg -i soundtrack.wav -af "loudnorm=I=-14:TP=-1.5:LRA=14" -c:v libx264 -preset slow -crf 22 -pix_fmt yuv420p -c:a aac -b:a 192k -ar 48000 -shortest -movflags +faststart ../screen-porch-demo.mp4
echo built ../screen-porch-demo.mp4
