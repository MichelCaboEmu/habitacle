import sys; B,out=sys.argv[1:3]; sys.argv=['v',B]; sys.path.insert(0,'car')
import view
from PIL import Image
g=Image.new('RGB',(1600,1000))
for i,(th,az) in enumerate((('nuit',33),('nuit',5),('soir',33),('nuit',205))):
    im=view.shot('/tmp/z_.png',th,az,3.4,dist=4.2 if i<3 else 6,size=(1600,1000),tgt=(1.4,.25,.72) if i<3 else (-1.4,0,.7),shift=(0,0)); g.paste(im.resize((800,500),3),(800*(i%2),500*(i//2)))
g.save(out)
