import sys
from PIL import Image
n=sys.argv[2:]; c=2; r=(len(n)+1)//2; im=[Image.open(f'/tmp/s/{x}.png') for x in n]; w,h=im[0].size
g=Image.new('RGB',(w*c,h*r)); [g.paste(i,(w*(k%c),h*(k//c))) for k,i in enumerate(im)]; g.resize((1920,int(1920*h*r/(w*c))),3).save(sys.argv[1])
