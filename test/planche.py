from PIL import Image
g=Image.new('RGB',(1920,1420),'white')
for n,p,w in (('1024x600',(0,0),640),('1024x600_r',(640,0),640),('768x1024',(1280,0),540),('1920x720',(0,400),1270),('2000x1200',(0,890),640),('1280x480',(650,890),640),('reglages_bas',(1300,730),600),('reglages_fin',(1300,1075),600)):
    i=Image.open(f'/tmp/s/{n}.png'); i=i.resize((w,int(i.height*w/i.width)),3); g.paste(i,p)
g.save('/tmp/grid.png')
