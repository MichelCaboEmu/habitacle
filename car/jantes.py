# dessine les autres jantes : une roue par fichier, centrée sur le moyeu, face vers +y (y absolu, comme sur la voiture)
# python3 car/jantes.py <dossier>   → jante1.bin (dix branches), jante2.bin (doubles branches), jante3.bin (turbine)
import numpy as np, struct, sys, trimesh
sys.path.insert(0,'car'); S=2.2; RINT,RMOY=.221,.079; FACE=.8475   # rayon intérieur du cerclage, rayon du moyeu, face avant du moyeu
def lisse(a,b,x): t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)
class Forme:
    def __init__(s): s.v=[];s.t=[]
    def bande(s,A,B,f=False):
        """relie deux lignes de points de même longueur"""
        n=len(s.v); m=len(A); s.v+=[*A,*B]
        for i in range(m-1): a,b,c,d=n+i,n+i+1,n+m+i+1,n+m+i; s.t+=[(a,b,c),(a,c,d)] if not f else [(a,c,b),(a,d,c)]
    def branche(s,ang,larg,face,prof,r0,r1,m=12,chanfrein=.0035):
        """ang(r) angle de l'axe, larg(r) demi-largeur, face(r) hauteur de la face, prof(r) épaisseur"""
        L=[[] for _ in range(6)]
        for r in np.linspace(r0,r1,m):
            a=ang(r); e=np.array([np.sin(a),0,np.cos(a)]); dr=1e-4; a2=ang(r+dr); e2=np.array([np.sin(a2),0,np.cos(a2)]); d=(e2*(r+dr)-e*r); d/=np.linalg.norm(d); w=np.array([d[2],0,-d[0]]); o=e*r; h,f,p=larg(r),face(r),prof(r); y=lambda q:np.array([0,q,0]); c=min(chanfrein,h*.45)
            for i,(x,z) in enumerate(((-h-.002,f-p),(-h,f-c),(-h+c,f),(h-c,f),(h,f-c),(h+.002,f-p))): L[i].append(o+w*x+y(z))
        for i in range(5): s.bande(L[i],L[i+1],f=False)
    def tour(s,prof,n=60,f=True):
        """profil (rayon, y) tourné autour du moyeu"""
        A=np.linspace(0,2*np.pi,n+1)
        for (r0,y0),(r1,y1) in zip(prof[:-1],prof[1:]): s.bande([(r0*np.sin(a),y0,r0*np.cos(a)) for a in A],[(r1*np.sin(a),y1,r1*np.cos(a)) for a in A],f)
def moyeu(f,R=RMOY):
    f.tour([(.0005,FACE-.009),(.033,FACE-.009),(.036,FACE-.002),(.044,FACE-.002),(.049,FACE-.029),(.070,FACE-.029),(.075,FACE-.004),(R-.002,FACE-.003),(R,FACE-.006),(R+.001,FACE-.034)])   # le creux laisse dépasser les écrous de la voiture
def dix():
    f=Forme(); moyeu(f)
    for k in range(10): a0=k*2*np.pi/10; f.branche(lambda r:a0,lambda r:.0135-.0045*lisse(.07,.15,r)+.006*lisse(.18,.221,r),lambda r:FACE-.005-.013*np.sin(np.pi*np.clip((r-.07)/.15,0,1)*.8),lambda r:.026-.008*lisse(.07,.2,r),.070,RINT+.004)
    return f
def doubles():
    f=Forme(); moyeu(f)
    for k in range(5):
        a0=k*2*np.pi/5
        for g in (-1,1): f.branche(lambda r:a0+g*np.arcsin((.0125+.0335*np.clip((r-.066)/.156,0,1))/r),lambda r:.0088+.0036*lisse(.16,.221,r),lambda r:FACE-.004-.013*lisse(.12,.222,r),lambda r:.028-.010*lisse(.08,.2,r),.066,RINT+.004,10)
    return f
def turbine():
    f=Forme(); moyeu(f)
    for k in range(15): a0=k*2*np.pi/15; f.branche(lambda r:a0+.62*lisse(.055,.235,r)**1.15,lambda r:.0072+.0078*lisse(.07,.21,r),lambda r:FACE-.006-.006*lisse(.10,.22,r),lambda r:.024-.006*lisse(.07,.2,r),.072,RINT+.004,12,.003)
    f.tour([(.168,FACE-.0195),(.1685,FACE-.0125),(.1745,FACE-.0125),(.175,FACE-.0195)],60); return f
def ecrit(nom,f,voiture):
    T=np.array(f.t); P=np.array(f.v,float); m=trimesh.Trimesh(P,T,process=False); fn=m.face_normals; ar=m.area_faces; ok=ar>1e-10; T=T[ok]; fn=fn[ok]
    # normales : lissées sous 32°, arêtes vives au-delà
    k=np.round(P*20000).astype(np.int64); _,w=np.unique(k,axis=0,return_inverse=True); w=w.reshape(-1); N=np.zeros((len(T),3,3)); pf=[[] for _ in range(w.max()+1)]
    for i,t in enumerate(T):
        for c in range(3): pf[w[t[c]]].append(i)
    for i,t in enumerate(T):
        for c in range(3): q=np.array(pf[w[t[c]]]); g=q[(fn[q]@fn[i])>.85]; n=(fn[g]*ar[ok][g][:,None]).sum(0); N[i,c]=n/np.linalg.norm(n)
    # la face visible regarde vers l'extérieur (+y) ; les flancs restent comme construits
    Q=P[T].reshape(-1,3); NN=N.reshape(-1,3); occ=trimesh.util.concatenate([trimesh.Trimesh(P,T,process=False),voiture]); rng=np.random.default_rng(2); ao=np.zeros(len(Q)); D=96
    i=np.arange(D)+.5; r=np.sqrt(i/D); a=i*2.399963; dirs=np.stack([r*np.cos(a),r*np.sin(a),np.sqrt(1-r*r)],1); up=np.where(np.abs(NN[:,2:3])<.9,[[0,0,1.]],[[1.,0,0]]); t=np.cross(up,NN); t/=np.linalg.norm(t,axis=1,keepdims=True); b=np.cross(NN,t)
    for q in dirs:
        d=t*q[0]+b*q[1]+NN*q[2]; loc,ir,_=occ.ray.intersects_location(Q+NN*.0012,d,multiple_hits=False); h=np.full(len(Q),9.); h[ir]=np.linalg.norm(loc-(Q+NN*.0012)[ir],axis=1); ao+=np.clip(h/.35,0,1)**.7
    ao/=D; key=np.concatenate([np.round(Q*20000),np.round(NN*20)],1).astype(np.int64); _,ix,inv=np.unique(key,axis=0,return_index=True,return_inverse=True); inv=inv.reshape(-1); aom=np.bincount(inv,ao)/np.bincount(inv)
    V=np.concatenate([(Q[ix]/S*32767).round().astype(np.int16).view(np.uint8).reshape(-1,6),np.tile([0,1],(len(ix),1)).astype(np.uint8),np.concatenate([NN[ix]*127,(aom*2-1)[:,None]*127],1).round().astype(np.int8).view(np.uint8),np.tile([172,177,181,0,82,140,0,0],(len(ix),1)).astype(np.uint8)],1); I=inv.reshape(-1,3)
    with open(nom,'wb') as o: o.write(struct.pack('<4s4i5f2i',b'CARM',1,len(V),len(I)*3,0,S,0,0,1,1,1,1)); o.write(V.tobytes()); o.write(I.astype('<u4').tobytes()); o.write(b'\0')
    print(nom,len(V),'sommets',len(I),'triangles, ombre %.2f–%.2f'%(aom.min(),aom.max()))
if __name__=='__main__':
    # le pneu et le disque de la voiture ferment la roue : ils assombrissent le fond des branches
    b=open('app/assets/aveo_leger.bin','rb').read(); _,_,nv,no,ng,s,*_=struct.unpack('<4s4i5f2i',b[:48]); V=np.frombuffer(b[48:48+nv*20],np.uint8).reshape(-1,20); I=np.frombuffer(b[48+nv*20:48+nv*20+no*4],'<u4').reshape(-1,3); P=V[:,:6].copy().view(np.int16)/32767.*s; c=P[I].mean(1); q=(np.hypot(c[:,0]-1.128,c[:,2]-.308)<.31)&(c[:,1]>.6)&(V[I[:,0],7]!=1); roue=trimesh.Trimesh(P-[1.128,0,.308],I[q],process=False)
    for i,f in enumerate((dix,doubles,turbine)): ecrit(sys.argv[1]+'/jante%d.bin'%(i+1),f(),roue)
