# sheet in.mp4 out.png every_s
d=$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$1"); ffmpeg -v error -y -i "$1" -vf "fps=1/$3,scale=384:-1,drawbox=c=black@0:t=0,tile=5x$(python3 -c "import math;print(math.ceil($d/$3/5))")" -frames:v 1 "$2"
