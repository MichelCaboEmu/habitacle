# calcule une fois pour toutes ce que la carte graphique refaisait à chaque point de l'écran → app/assets/textures.bin
import numpy as np
def doux(a,b,x): t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)
def octets(x): return (np.clip(x,0,1)*255+.5).astype(np.uint8)
# 1. le studio qui se reflète sur la voiture, vu dans une boule : horizon, dégradé du ciel, plafonnier (rouge, vert, bleu).
#    Les couleurs du moment s'y appliquent dans car.frag. Quatre netteté, l'une sous l'autre : peinture, chrome, aluminium, caoutchouc.
N=256; i=((np.arange(N)+.5)/N-.5)/.98; mx,my=np.meshgrid(i,i); r2=np.minimum(mx*mx+my*my,.25); z=1-8*r2; c=4*np.sqrt(np.maximum(1-4*r2,0)); x,y=mx*c,my*c; E=[]
for net in (1.,.9,.5,.1):
    w=.55+(.03-.55)*net; s=.9+(.12-.9)*net; iz=1/np.maximum(z,.12); boite=(1-doux(.62-s,.62+s,np.abs(y*iz+.10)))*(1-doux(2.3-s,2.3+s,np.abs(x*iz)))*doux(.12,.45,z); E.append(np.stack([doux(-w,w,z+.02),np.clip(z*1.6,0,1),boite],2))
E=octets(np.concatenate(E))
# 2. la lumière au sol : phares (deux faisceaux) et feux de recul ; le long de l’axe de la voiture, puis en travers. Scene.java la ramène à 60 %.
W,H=128,128; u=(np.arange(W)+.5)/W; v=((np.arange(H)+.5)/H*2-1)*2.9; X,Y=np.meshgrid(u,v); d=X*6.35
def faisceau(y): w=.16+d*.30; return np.exp(-(Y-y)**2/(w*w))*doux(0,.9,d)*np.exp(-d*.62)
phares=(faisceau(.62)+faisceau(-.62))/.6*(1-doux(1.6,2.9,np.abs(Y)))*(1-doux(3.05,6.35,d)); e=X*4.45; w=.55+e*.45; recul=np.exp(-Y*Y/(w*w))/.6*doux(0,.8,e)*np.exp(-e*.75)*(1-doux(2.55,4.45,e)); L=np.stack([octets(phares),octets(recul)],2)
# 3. un grain très fin, qui évite les bandes dans les dégradés
B=np.random.default_rng(12).integers(0,256,(64,64)).astype(np.uint8)
open('app/assets/textures.bin','wb').write(E.tobytes()+L.tobytes()+B.tobytes()); print(E.shape,L.shape,B.shape,'phares max',phares.max(),'recul max',recul.max())
# courbe d'écran : [c(1+.10c)/(1+.22c)]^(1/2.2) en fonction de s = racine de c, pour car.frag
s=np.linspace(0,1.75,900); f=(s*s*(1+.1*s*s)/(1+.22*s*s))**.4545; p=1/(.12+f); A=np.stack([s,s*s,s**3],1); k=np.linalg.lstsq(A*p[:,None],f*p,rcond=None)[0]; print('courbe',k.round(4),'écart max (sur 255) %.2f'%(np.abs(A@k-f)[f<=1].max()*255), 'à', s[np.abs(A@k-f).argmax()], 'ordre 4 :'); A4=np.stack([s,s*s,s**3,s**4],1); k4=np.linalg.lstsq(A4*p[:,None],f*p,rcond=None)[0]; print(k4.round(4),'%.2f'%(np.abs(A4@k4-f)[f<=1].max()*255))
