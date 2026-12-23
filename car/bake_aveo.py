import numpy as np, struct, sys
sys.path.insert(0,'car')
from embreex import rtcore_scene as rs
from embreex.mesh_construction import TriangleMesh
from aveo import MAT as M,MN
d=np.load(sys.argv[2]); P,N,T,Ma=d['P'],d['N'],d['T'],d['M']; OUT=sys.argv[3]
NR=int(sys.argv[1])
tr=[i for i,k in enumerate(MN) if M[k][6]]
occ=~np.isin(Ma[T[:,0]],tr)
sc=rs.EmbreeScene(); TriangleMesh(sc,P[T[occ]].astype(np.float32))
rng=np.random.default_rng(1)
def dirs(n):  # cosinus, stratifié
    i=np.arange(n)+.5; r=np.sqrt(i/n); a=i*2.399963; return np.stack([r*np.cos(a),r*np.sin(a),np.sqrt(1-r*r)],1)
D=dirs(NR)
def occl(p,n,far,floor=None):
    a=np.where(np.abs(n[:,2:3])<.9,[[0,0,1.]],[[1.,0,0]]); t=np.cross(a,n); t/=np.linalg.norm(t,axis=1,keepdims=True); b=np.cross(n,t)
    vis=np.zeros(len(p))
    rot=rng.random(len(p))*6.283; cs,sn=np.cos(rot)[:,None],np.sin(rot)[:,None]
    t,b=t*cs+b*sn,b*cs-t*sn
    for q in D:
        dd=(t*q[0]+b*q[1]+n*q[2]).astype(np.float32)
        o=(p+n*.004).astype(np.float32)
        h=sc.run(o,dd,np.full(len(p),far,np.float32),query='DISTANCE')
        v=np.where(h>=far*.999,1.,np.clip(h/far,0,1)**2*.5)
        if floor is not None:
            dn=dd[:,2]<-1e-3; tt=np.where(dn,-o[:,2]/np.minimum(dd[:,2],-1e-3),1e9); hit=dn&(tt<h)
            v=np.where(hit,floor(o[:,0]+dd[:,0]*tt,o[:,1]+dd[:,1]*tt),v)
        vis+=v
    return vis/len(D)
R=(-3.2,-2.1,3.2,2.1); W,H=192,128
gx,gy=np.meshgrid(R[0]+(np.arange(W)+.5)/W*(R[2]-R[0]),R[1]+(np.arange(H)+.5)/H*(R[3]-R[1]))
fp=np.stack([gx.ravel(),gy.ravel(),np.zeros(W*H)],1); fn=np.tile([0,0,1.],(W*H,1))
D=dirs(256); fa=occl(fp,fn,6.).reshape(H,W) if len(sys.argv)<=4 else np.ones((H,W)); D=dirs(NR)
import cv2; fa=cv2.GaussianBlur(fa,(0,0),.8)
# l'ombre s'éteint avant le bord du tapis
wx=np.clip((3.2-np.abs(gx))/1.0,0,1); wy=np.clip((2.1-np.abs(gy))/1.0,0,1); fsh=np.clip((1-fa)-.035,0,1)*1.05*(wx*wx*(3-2*wx))*(wy*wy*(3-2*wy))
def floor(x,y):
    i=np.clip(((x-R[0])/(R[2]-R[0])*W).astype(int),0,W-1); j=np.clip(((y-R[1])/(R[3]-R[1])*H).astype(int),0,H-1); return fa[j,i]
if len(sys.argv)>4:   # ombres déjà calculées sur le modèle complet
    ao=d['AO']
else: ao=occl(P,N,2.5,floor)
# lissage léger entre voisins de même matériau
for _ in range(0 if len(sys.argv)>4 else 2):
    s=ao.copy(); c=np.ones(len(ao))
    for a,b in ((0,1),(1,2),(2,0)):
        np.add.at(s,T[:,a],ao[T[:,b]]); np.add.at(c,T[:,a],1); np.add.at(s,T[:,b],ao[T[:,a]]); np.add.at(c,T[:,b],1)
    ao=s/c
if len(sys.argv)<=4: np.save('car/ao.npy',ao); np.save('car/floor.npy',fsh)
else: fsh=np.load('car/floor.npy')
# soude les sommets identiques, trie opaque / transparent
col=np.array([M[m][0]+(M[m][1],) for m in MN],float)[Ma]; mat=np.array([(M[m][2]*255,M[m][3]*255,M[m][4],M[m][5]) for m in MN])[Ma]
# la parabole brille autour de l'ampoule et s'éteint vers le bord
if 'reflector' in MN:
    B=np.array([[1.726,.491,.6455],[1.632,.637,.675]]); q=P*[1,0,1]+np.abs(P)*[0,1,0]; dist=np.min([np.linalg.norm((q-b)[:,1:],axis=1) for b in B],0); k=Ma==MN.index('reflector'); mat[k,2]=(20+235*np.exp(-(dist[k]/.030)**2))
nrm=np.concatenate([N*127,(ao*2-1)[:,None]*127],1).round().clip(-127,127).astype(np.int8)
S=2.2; pos=(P/S*32767).round().clip(-32767,32767).astype(np.int16)
V=np.concatenate([pos.view(np.uint8).reshape(-1,6),np.zeros((len(P),2),np.uint8),nrm.view(np.uint8),col.round().astype(np.uint8),mat.round().clip(0,255).astype(np.uint8)],1)
key=np.concatenate([V[:,:6],np.round(N*24).astype(np.int8).view(np.uint8),Ma[:,None].astype(np.uint8)],1)
_,i,inv=np.unique(key,axis=0,return_index=True,return_inverse=True); inv=inv.reshape(-1); V=V[i]; T2=inv[T]
ok=(T2[:,0]!=T2[:,1])&(T2[:,1]!=T2[:,2])&(T2[:,0]!=T2[:,2]); T2=T2[ok]; tt=~occ[ok]
op,gl=T2[~tt],T2[tt]
# ordre d'indices par première apparition : cache GPU
order=np.concatenate([op,gl]).ravel(); u,f=np.unique(order,return_index=True); rank=np.empty(len(V),int); rank[u[np.argsort(f)]]=np.arange(len(u)); V=V[u[np.argsort(f)]]
op,gl=rank[op],rank[gl]
with open(OUT,'wb') as o:
    o.write(b'CARM'); o.write(struct.pack('<4if4f2i',1,len(V),len(op)*3,len(gl)*3,S,*R,W,H)); o.write(V.tobytes()); o.write(np.concatenate([op,gl]).astype('<u4').tobytes()); o.write((fsh*255).clip(0,255).astype(np.uint8).tobytes())
print(len(V),'sommets',len(op),'+',len(gl),'triangles', round((24*len(V)+12*(len(op)+len(gl)))/1e6,2),'Mo')
