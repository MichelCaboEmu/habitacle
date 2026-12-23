from PIL import Image
g=Image.new('RGB',(1440,2460))
for k,n in enumerate(('full','lod0','lod1')): g.paste(Image.open(f'/tmp/{n}_z.png'),(0,820*k))
g.save('/tmp/cmp.png')
