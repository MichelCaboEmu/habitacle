# aveo_source.bin (découpé par pieces.py) → app/assets/aveo.bin, prêt pour la carte graphique d'un autoradio modeste :
# seulement ce qui se voit, allégé, un seul côté par surface, trié par pièce, et une version grossière pour le reflet au sol
# python3 car/ranger.py [triangles] [triangles du reflet]
import ctypes, numpy as np, struct, moderngl, sys, meshoptimizer as mo; from scipy.spatial import cKDTree
S=2.2; PLEIN,DEUX,VERRE,PLAQUE,REFLET=range(5); SORTES,PIECES=5,7          # sortes de surfaces : vues d'un côté, des deux, vitres, plaques, reflet
CHARNIERE={1:(.665,.775,-62),2:(.665,-.775,62),3:(-.405,.775,-60),4:(-.405,-.775,60),5:(-1.585,1.395,72),6:(1.035,.958,-50)} # comme Scene.java
COULEUR={'body':(235,237,238),'black_m':(24,26,28),'gum':(20,21,23),'chrome':(186,192,196),'d_gass':(14,20,24),'black':(9,10,11),'glass':(210,222,230),'r_glass':(165,10,16),'o_glass':(215,110,24),'gold':(206,160,70),'silver':(172,177,181),'plate':(222,226,228),'refract':(200,210,216),'bulb':(225,230,235)}
POIDS={'body':1,'silver':.5,'chrome':.22,'black_m':.25,'gum':.18,'d_gass':.6,'glass':.3,'r_glass':.6,'o_glass':.25,'gold':.2,'plate':.3,'refract':.1,'bulb':.1,'black':.05}; NOMS=list(COULEUR)

_L=mo.simplifier.lib; _f=_L.meshopt_simplifyWithAttributes; _p=ctypes.c_void_p; _z=ctypes.c_size_t; _f.restype=_z; _f.argtypes=[_p,_p,_z,_p,_z,_z,_p,_z,_p,_z,_p,_z,ctypes.c_float,ctypes.c_uint,_p]
def allege(P,A,T,cible,ecart,poids,fige=None):
    """simplifie sans bouger les sommets de `fige`"""
    u,inv=np.unique(T,return_inverse=True); I=inv.reshape(-1).astype(np.uint32); p=P[u].astype(np.float32).copy(); a=np.ascontiguousarray(A[u],np.float32); w=np.array(poids,np.float32); out=np.zeros(len(I),np.uint32); e=np.zeros(1,np.float32); ech=float(mo.simplify_scale(p)); k=None if fige is None else fige[u].astype(np.uint8)
    n=_f(out.ctypes.data,I.ctypes.data,len(I),p.ctypes.data,len(p),12,a.ctypes.data,a.shape[1]*4,w.ctypes.data,len(w),None if k is None else k.ctypes.data,int(cible)*3,ecart/ech,mo.SIMPLIFY_PRUNE,e.ctypes.data); print('  ',len(T),'→',n//3,'triangles, écart %.2f mm'%(float(e[0])*ech*1000)); return u[out[:n]].reshape(-1,3)

def lit(f):
    d=open(f,'rb').read(); h=struct.unpack('<4s4i5f2i',d[:48]); nv,no,ng=h[2],h[3],h[4]; V=np.frombuffer(d,np.uint8,nv*20,48).reshape(nv,20).copy(); I=np.frombuffer(d,'<u4',no+ng,48+nv*20).reshape(-1,3).astype(np.int64); return V,I,no//3,h[6:10],h[10:12],d[48+nv*20+(no+ng)*4:]
def pose(V): return V[:,:6].copy().view(np.int16)/32767.*S
def ouvre(P,part,k):
    Q=P.copy()
    for i,(a,b,deg) in CHARNIERE.items():
        m=part==i; t=np.radians(deg*k); s,c=np.sin(t),np.cos(t); j=1 if i<5 else 2; x,y=P[m,0]-a,P[m,j]-b; g=1 if i<5 else -1; Q[m,0]=a+x*c-g*y*s; Q[m,j]=b+g*x*s+y*c
    return Q

class Vue:
    """compte les pixels de chaque triangle, vus de face et de dos"""
    def __init__(s,W=2200,H=1240):
        s.W,s.H=W,H; s.c=moderngl.create_context(standalone=True,backend='egl'); s.fb=s.c.simple_framebuffer((W,H),4)
        s.p=s.c.program('#version 330\nin vec3 p; uniform mat4 m; flat out int id; void main(){ id=gl_VertexID/3; gl_Position=m*vec4(p,1.); }','#version 330\nflat in int id; out vec4 c; void main(){ int i=id+1; c=vec4(i&255,(i>>8)&255,(i>>16)&255,gl_FrontFacing?255:100)/255.; }')
    def matrice(s,c):
        e,t,fov=np.array(c[0],float),np.array(c[1],float),c[2]; F=t-e; F/=np.linalg.norm(F); r=np.cross(F,[0,0,1]); r/=np.linalg.norm(r); u=np.cross(r,F); M=np.eye(4); M[0,:3],M[1,:3],M[2,:3]=r,u,-F; M[:3,3]=-M[:3,:3]@e; k=1/np.tan(np.radians(fov)/2); n,f=.3,40.; Q=np.zeros((4,4)); Q[0,0]=k*s.H/s.W; Q[1,1]=k; Q[2,2]=(f+n)/(n-f); Q[2,3]=2*f*n/(n-f); Q[3,2]=-1; return Q@M
    def voir(s,P,I,verre,cams):
        o=np.concatenate([np.where(~verre)[0],np.where(verre)[0]]); no=int((~verre).sum()); n=len(I); R=np.zeros((2,n+1),np.int64); vb=s.c.buffer(P[I[o]].astype('f4').tobytes()); va=s.c.vertex_array(s.p,[(vb,'3f','p')])
        for c in cams:
            s.p['m'].write(s.matrice(c).T.astype('f4').tobytes()); s.fb.use(); s.fb.clear(0,0,0,0,depth=1.); s.c.enable(moderngl.DEPTH_TEST)
            for a,q in ((0,no),(no,n-no)):                                     # sans les vitres d'abord : l'habitacle se voit à travers
                if q: va.render(moderngl.TRIANGLES,vertices=q*3,first=a*3); b=np.frombuffer(s.fb.read(components=4,dtype='f1'),np.uint8).reshape(-1,4).astype(np.int64); i=b[:,0]+b[:,1]*256+b[:,2]*65536; f=b[:,3]>200; R[0]+=np.bincount(i[f],minlength=n+1); R[1]+=np.bincount(i[~f],minlength=n+1)
        out=np.zeros((2,n),np.int64); out[:,o]=R[:,1:]; return out
def cam(az,d,el,tx=0,tz=.66,fov=20): a,e=np.radians(az),np.radians(el); return ((tx+d*np.cos(e)*np.cos(a),d*np.cos(e)*np.sin(a),tz+d*np.sin(e)),(tx,0,tz),fov)
FERMEE=[c for az in range(0,360,8) for c in (cam(az,10.7,3.4,fov=16),cam(az,10.7,10.4,fov=16),cam(az,6.1,2.2,1.05,.60),cam(az,4.6,3.2,-1.2,.8,24),cam(az,3.,10.4,.55,1.08,34))]
OUVERTE=[c for az in range(0,360,12) for c in (cam(az,11.2,9,0,.5),cam(az,13.2,26,0,.1))]
MIROIR=[cam(az,10.7,-e,fov=16) for az in range(0,360,12) for e in (3.4,9)]
def cotes(v,P,part,I,verre):
    r=v.voir(P,I,verre,FERMEE)
    for k in (.3,1.): r=r+v.voir(ouvre(P,part,k),I,verre,OUVERTE)
    return r

def lisse(V,T,angle):
    """réunit les sommets de même place et de même matière dont les normales sont proches"""
    u,inv=np.unique(T,return_inverse=True); W=V[u]; N=W[:,8:11].copy().view(np.int8).astype(float); N/=np.linalg.norm(N,axis=1,keepdims=True)+1e-9; cle=np.concatenate([W[:,:8],W[:,12:]],1); _,g=np.unique(cle,axis=0,return_inverse=True); g=g.reshape(-1); o=np.argsort(g,kind='stable'); rep=np.arange(len(W)); som=N.copy(); ao=W[:,11].copy().view(np.int8).astype(float); nb=np.ones(len(W)); lim=np.cos(np.radians(angle)); i=0
    while i<len(o):
        j=i
        while j<len(o) and g[o[j]]==g[o[i]]: j+=1
        chefs=[]
        for k in o[i:j]:
            for c in chefs:
                if N[k]@(som[c]/np.linalg.norm(som[c]))>lim: rep[k]=c; som[c]+=N[k]; ao[c]+=ao[k]; nb[c]+=1; break
            else: chefs.append(k)
        i=j
    W=W.copy(); W[:,8:11]=(som/(np.linalg.norm(som,axis=1,keepdims=True)+1e-9)*127).round().astype(np.int8).view(np.uint8); W[:,11]=(ao/nb).round().astype(np.int8).view(np.uint8); return W,rep[inv.reshape(-1)].reshape(-1,3)

# coupe d'un pneu, du flanc intérieur au flanc extérieur : largeur, rayon, creux de la bande de roulement
COUPE=[(.652,.224,0),(.6437,.262,0),(.649,.300,0),(.662,.3125,0),(.680,.3166,0)]+[q for y in (.7015,.7405,.7795) for q in ((y-.005,.3168,0),(y,.3085,1),(y+.005,.3168,0))]+[(.808,.3166,0),(.826,.3138,0),(.8385,.3055,0),(.8468,.291,0),(.8498,.264,0),(.8472,.236,0),(.838,.2125,0)]
def pneus(V,I,P,nom,no):
    """remplace les quatre pneus sculptés (22 000 triangles) par des pneus tournés, plus ronds et bien plus légers"""
    C=P[I].mean(1); X=[];T=[]; ote=np.zeros(len(I),bool); n=len(V); tour=52; k=len(COUPE); Y,R,creux=np.array(COUPE).T
    for cx in (1.1279,-1.4037):
        for cote in (-1,1):
            cz=.3168; d=np.hypot(C[:,0]-cx,C[:,2]-cz); m=(nom[I[:,0]]==NOMS.index('gum'))&(V[I[:,0],7]==0)&(C[:,1]*cote>.62)&(d>.19)&(d<.325)&(np.arange(len(I))<no); ote|=m; vieux=np.unique(I[m])
            a=np.arange(tour)*2*np.pi/tour; ca,sa=np.cos(a),np.sin(a); p=np.stack([cx+np.outer(ca,R),np.tile(Y*cote,(tour,1)),np.maximum(cz+np.outer(sa,R),.0004)],2)
            g=np.gradient(np.array([Y,np.where(creux>0,.3168,R)]),axis=1); ny,nr=-g[1],g[0]; l=np.hypot(ny,nr); ny,nr=ny/l,nr/l; q=np.stack([np.outer(ca,nr),np.tile(ny*cote,(tour,1)),np.outer(sa,nr)],2); p,q=p.reshape(-1,3),q.reshape(-1,3)
            _,pres=cKDTree(P[vieux]).query(p,24); ao=np.percentile(V[vieux][:,11].copy().view(np.int8)[pres].astype(float),70,axis=1); fond=np.tile(creux,tour)>0; ao=np.where(fond,-127+(ao+127)*.35,ao)
            W=np.tile(V[vieux[0]],(len(p),1)); W[:,:6]=(p/S*32767).round().astype('<i2').view(np.uint8).reshape(-1,6); W[:,8:11]=(q*127).round().astype(np.int8).view(np.uint8); W[:,11]=ao.round().astype(np.int8).view(np.uint8); W[fond,12:15]=(12,13,14); X.append(W)
            i,j=np.meshgrid(np.arange(tour),np.arange(k-1),indexing='ij'); A=(i*k+j).ravel(); B=(((i+1)%tour)*k+j).ravel(); t=np.concatenate([np.stack([A,B,A+1],1),np.stack([A+1,B,B+1],1)]); T.append((t if cote<0 else t[:,::-1])+n); n+=len(p)
    print('pneus :',int(ote.sum()),'→',sum(map(len,T)),'triangles'); return np.concatenate([V]+X),ote,np.concatenate(T)

def paquet(V,groupes):
    """trie par sorte et par pièce ; chaque groupe suit l'ordre qui ménage la mémoire du GPU"""
    I=[];cut=[0]
    for s in range(SORTES):
        T=groupes.get(s,np.zeros((0,3),np.int64))
        for p in range(PIECES):
            t=T[V[T[:,0],6]==p] if len(T) else T
            if len(t): u,inv=np.unique(t,return_inverse=True); a=inv.reshape(-1).astype(np.uint32); b=np.zeros_like(a); mo.optimize_vertex_cache(b,a,len(a),len(u)); I.append(u[b.astype(np.int64)])
            cut.append(cut[-1]+t.size)
    I=np.concatenate(I); u,k=np.unique(I,return_index=True); o=np.argsort(k); rang=np.empty(len(V),np.int64); rang[u[o]]=np.arange(len(u)); W=V[u[o]].copy(); J=rang[I]; assert len(W)<65536,len(W)
    fam=W[:,7].copy(); sombre=W[:,12]<128; verre=np.zeros(len(W),bool); verre[J[cut[VERRE*PIECES]:cut[VERRE*PIECES+PIECES]]]=True; peint=W[:,15]==255
    W[:,6:8]=np.where((fam==3)|(fam==9)&verre,32767,0).astype('<i2').view(np.uint8).reshape(-1,2)                                                 # éclairé par le plafonnier, ou feu de recul
    W[peint,12:15]=(240,242,242); W[:,15]=np.where(verre,np.where(sombre,222,20),255); return W,J.astype('<u2'),cut                                # peinture blanche ; opacité des vitres et des verres de phare
def ecrit(f,morceaux,rect,taille,ombre):
    with open(f,'wb') as h:
        h.write(struct.pack('<4s2i5f2i',b'CARM',2,len(morceaux),S,*rect,*taille))
        for W,J,cut in morceaux: h.write(struct.pack('<2i',len(W),len(J))); h.write(struct.pack('<%di'%len(cut),*cut)); h.write(W.tobytes()); h.write(J.tobytes())
        h.write(ombre)

def bords(V,I,P,nom,plaque):
    """les tranches des deux plaques : elles partent avec elles quand la voiture n'en porte pas"""
    m=np.zeros(len(I),bool); g=(nom[I[:,0]]==NOMS.index('gum'))&(V[I[:,0],7]==0); T=P[I]
    for t in (I[plaque&(V[I[:,0],7]==f)] for f in (7,8)):
        q=P[t].reshape(-1,3); a,b=q.min(0),q.max(0); pres=(np.abs(T[:,:,0]-q[:,0].mean())<.03).all(1)&(np.abs(T[:,:,1])<b[1]+.002).all(1); m|=g&pres&((np.abs(np.abs(T[:,:,1])-b[1])<.002).all(1)|(np.abs(T[:,:,2]-a[2])<.003).all(1)|(np.abs(T[:,:,2]-b[2])<.003).all(1))
    print('tranches des plaques :',int(m.sum())); return m

if __name__=='__main__':
    cible=int(sys.argv[1]) if len(sys.argv)>1 else 46000; bas=int(sys.argv[2]) if len(sys.argv)>2 else 14000; V,I,no,rect,taille,ombre=lit('car/aveo_source.bin'); P=pose(V); verre=np.arange(len(I))>=no; vue=Vue(); fam=V[I[:,0],7]; plaque=(fam==7)|(fam==8); r=cotes(vue,P,V[:,6],I,verre); vu=r.sum(0)>0
    _,pid=np.unique(np.round(P/1e-5).astype(np.int64),axis=0,return_inverse=True); pid=pid.reshape(-1)[I]; m=np.zeros(pid.max()+1,bool); m[pid[vu]]=True; vu|=m[pid].all(1); print(len(I),'triangles,',int(vu.sum()),'visibles')
    couleur=lambda V: np.argmin(np.abs(V[:,None,12:15].astype(int)-np.array(list(COULEUR.values()))[None]).sum(2),1); nom=couleur(V); creux=(V[:,6]==5)&(V[:,15]==255)&(P[:,0]<-1.8)&(np.abs(P[:,1])<.37)&(P[:,2]>.63)&(P[:,2]<.835); V[creux,11]=np.maximum(V[creux,11].copy().view(np.int8),((.74-1.7*(P[creux,2]-.63))*254-127).round().astype(np.int8)).view(np.uint8) # le creux du hayon se voit aussi sans plaque : il perd l'ombre qu'elle y faisait
    vitre=verre&((fam==4)|(fam==5)|(fam==6)); plaque|=bords(V,I,P,nom,plaque); V,ote,Tp=pneus(V,I,P,nom,no); vu&=~ote; P=pose(V); nom=couleur(V)
    fn=np.array([POIDS[k] for k in NOMS])[nom]; N=V[:,8:11].copy().view(np.int8)/127.; AO=(V[:,11].copy().view(np.int8)/127.+1)/2; A=np.concatenate([N*fn[:,None],(AO*np.sqrt(fn))[:,None]],1)
    q=P[I[vitre]]; w=np.random.default_rng(1).dirichlet([1,1,1],40); pres=cKDTree(np.concatenate([(q[:,None]*w[None,:,:,None]).sum(2).reshape(-1,3),q.reshape(-1,3)])).query(P)[0]<.012   # autour des vitres, rien ne bouge : le bord noir et la carrosserie s'y superposent à un millimètre près
    pres|=cKDTree(P[(nom==NOMS.index('gold'))|(nom==NOMS.index('r_glass'))]).query(P)[0]<.015                                    # le logo et les feux ronds gardent leur contour
    To=allege(P,A,I[vu&~verre&~plaque],cible,.008,[.35]*3+[.25],pres); Tg=np.concatenate([I[vu&vitre],allege(P,A,I[vu&verre&~vitre],1300,.01,[.4]*3+[.1])])
    T=np.concatenate([Tp,To,Tg]); g=np.arange(len(T))>=len(Tp)+len(To); f,d=cotes(vue,P,V[:,6],T,g); garde=f+d>0; T,g,f,d=T[garde],g[garde],f[garde],d[garde]; dos=(d>6)&(d>f*.004); deux=dos&(f>0); seul=dos&~deux; print('de face',int((f>0).sum()),'de dos aussi',int(deux.sum()),'seulement de dos',int(seul.sum()))
    # une surface vue seulement de dos est retournée une fois pour toutes
    q=seul&~g; u,inv=np.unique(T[q],return_inverse=True); X=V[u].copy(); X[:,8:11]=(-X[:,8:11].copy().view(np.int8)).view(np.uint8); T[q]=(inv.reshape(-1).reshape(-1,3)+len(V))[:,::-1]; V=np.concatenate([V,X])
    W,J=lisse(V,np.concatenate([T,I[plaque]]),22); n=len(T); sorte=np.where(g,VERRE,np.where(deux,DEUX,PLEIN)); principal=paquet(W,{s:J[:n][sorte==s] for s in (PLEIN,DEUX,VERRE)}|{PLAQUE:J[n:]})
    # reflet : le bas de la voiture, vu par en dessous, très simplifié
    B=np.concatenate([W[:,:6].copy().view(np.int16)/32767.*S]); K=J[:n][~g]; h=B[K][:,:,2].min(1)<1.05; K=K[h]; r=vue.voir(B,K,np.zeros(len(K),bool),MIROIR).sum(0); K=K[r>0]; nm=W[:,8:11].copy().view(np.int8)/127.; cl=W[:,12:15]/255.; am=(W[:,11].copy().view(np.int8)/127.+1)/2
    K=allege(B,np.concatenate([nm,cl,am[:,None]],1),K,bas,.05,[.08]*3+[.3]*3+[.1]); Wr,Kr=lisse(W,K,40); reflet=paquet(Wr,{REFLET:Kr})
    for nom_,(a,b,c) in (('voiture',principal),('reflet',reflet)): print(nom_,len(a),'sommets',len(b)//3,'triangles',[ (c[s*PIECES+PIECES]-c[s*PIECES])//3 for s in range(SORTES)])
    ecrit('app/assets/aveo.bin',[principal,reflet],rect,taille,ombre)
