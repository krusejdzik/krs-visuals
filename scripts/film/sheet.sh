#!/bin/bash
# sheet.sh out.jpg cols width "id:t1,t2,.." ... : frames of takes side by side
S=${FILM_WORK:?set the working folder}/film
o=$1; c=$2; w=$3; shift 3; rm -rf $S/tmp; mkdir -p $S/tmp; i=100
for a in "$@"; do id=${a%%:*}; for t in $(echo ${a#*:} | tr , ' '); do ffmpeg -v error -y -ss $t -i $S/${OUT:-out}/$id.mkv -frames:v 1 -vf scale=$w:-2 $S/tmp/$((i++)).png; done; done
python - $S/tmp $o $c <<'P'
import sys,glob
from PIL import Image
f=[Image.open(x).convert('RGB') for x in sorted(glob.glob(sys.argv[1]+'/*.png'))];c=int(sys.argv[3]);w=max(x.width for x in f);h=max(x.height for x in f)
o=Image.new('RGB',(w*min(c,len(f)),h*(-(-len(f)//c))))
for i,x in enumerate(f): o.paste(x,(i%c*w,i//c*h))
o.save(sys.argv[2],quality=90)
P
