# maillages finis → les mêmes, découpés en pièces : portes, hayon, capot, jantes, vitres, plaques
# python3 car/pieces.py <entrée.bin> <sortie.bin>   (à lancer après bake_aveo.py ; les octets 6 et 7 de chaque sommet, libres jusque-là, reçoivent la pièce mobile et la famille)
import numpy as np, struct, sys, scipy.sparse as sp, scipy.sparse.csgraph as cg
sys.path.insert(0,'car')
FIXE,AVG,AVD,ARG,ARD,HAYON,CAPOT=range(7)                                   # octet 6 : pièce mobile (avant/arrière, gauche/droite)
RIEN,RAYONS,JANTE,CABINE,PAREBRISE,VITRE_AV,VITRE_AR,PLAQUE_AR,PLAQUE_AV,RECUL,TOIT=range(11) # octet 7 : famille
C={'body':(235,237,238),'black_m':(24,26,28),'gum':(20,21,23),'chrome':(186,192,196),'d_gass':(14,20,24),'black':(9,10,11),'glass':(210,222,230),'r_glass':(165,10,16),'o_glass':(215,110,24),'gold':(206,160,70),'silver':(172,177,181),'plate':(222,226,228),'refract':(200,210,216),'bulb':(225,230,235)}
F0={'body':.050,'black_m':.030,'gum':.014,'chrome':.45,'d_gass':.075,'black':0,'glass':.07,'r_glass':.06,'o_glass':.06,'gold':.30,'silver':.32,'plate':.04,'refract':.20,'bulb':.30}; MN=list(C)

def lit(f):
    b=open(f,'rb').read(); _,_,nv,no,ng,S,r0,r1,r2,r3,W,H=struct.unpack('<4s4i5f2i',b[:48]); V=np.frombuffer(b[48:48+nv*20],np.uint8).reshape(-1,20).copy(); I=np.frombuffer(b[48+nv*20:48+nv*20+(no+ng)*4],'<u4').reshape(-1,3).astype(np.int64)
    assert not V[:,6:8].any(),'déjà découpé'; return V,I,no//3,S,(r0,r1,r2,r3,W,H),b[48+nv*20+(no+ng)*4:]
def ecrit(f,V,I,no,S,R,ombre):
    u,k=np.unique(I.ravel(),return_index=True); o=np.argsort(k); rang=np.empty(len(V),int); rang[u[o]]=np.arange(len(u)); V=V[u[o]]; I=rang[I]                    # ordre de première apparition : cache du GPU
    with open(f,'wb') as h: h.write(struct.pack('<4s4i5f2i',b'CARM',1,len(V),no*3,(len(I)-no)*3,S,*R)); h.write(V.tobytes()); h.write(I.astype('<u4').tobytes()); h.write(ombre)
    print(f,len(V),'sommets',no,'+',len(I)-no,'triangles')

class Maille:
    def __init__(s,V,I,verre,S): s.V,s.I,s.verre,s.S=V,I,verre,S; s.pose(); s.nom=s.matiere()
    def pose(s): s.P=s.V[:,:6].copy().view(np.int16)/32767.*s.S
    def matiere(s):
        col,m=s.V[:,12:15].astype(int),s.V[:,16].astype(int); out=np.full(len(s.V),-1)
        for i,k in enumerate(MN): out[(np.abs(col-np.array(C[k])).max(1)<=1)&(np.abs(m-F0[k]*255)<=1.01)&(out<0)]=i
        return out[s.I[:,0]]
    def composantes(s):
        k=np.round(s.P*2000).astype(np.int64); _,w=np.unique(k,axis=0,return_inverse=True); J=w.reshape(-1)[s.I]; n=J.max()+1; g=sp.coo_matrix((np.ones(len(J)*2),(np.r_[J[:,0],J[:,1]],np.r_[J[:,1],J[:,2]])),(n,n)); return cg.connected_components(g,False)[1][J[:,0]]
    def coupe(s,quels,f,arrondi=1e-4):
        """découpe les triangles choisis par la surface f(P)=0 ; renvoie l'indice du triangle d'origine de chacun"""
        d=f(s.P); T=s.I; o=np.arange(len(T)); a=d[T]; cr=quels&(a.max(1)>arrondi)&(a.min(1)<-arrondi); out=[(i,) for i in range(0)]; NV=[]; neuf=[]; org=[]; n0=len(s.V); vus={}
        def milieu(i,j):
            i,j=min(i,j),max(i,j)
            if (i,j) not in vus:
                t=d[i]/(d[i]-d[j]); x,y=s.V[i],s.V[j]; v=x.copy(); v[:6]=((1-t)*x[:6].copy().view(np.int16)+t*y[:6].copy().view(np.int16)).round().astype(np.int16).view(np.uint8)
                v[8:12]=((1-t)*x[8:12].copy().view(np.int8)+t*y[8:12].copy().view(np.int8)).round().astype(np.int8).view(np.uint8); v[12:]=((1-t)*x[12:]+t*y[12:]).round().astype(np.uint8); vus[(i,j)]=n0+len(NV); NV.append(v)
            return vus[(i,j)]
        for k in np.where(cr)[0]:
            for sg in (1,-1):
                p=[]
                for q in range(3):
                    i,j=T[k,q],T[k,(q+1)%3]
                    if d[i]*sg>=0: p.append(i)
                    if d[i]*d[j]<0: p.append(milieu(i,j))
                for q in range(1,len(p)-1): neuf.append((p[0],p[q],p[q+1])); org.append(k)
        if NV: s.V=np.concatenate([s.V,np.array(NV)])
        ordre=np.concatenate([o[~cr],np.array(org,int)]); T2=np.concatenate([T[~cr],np.array(neuf,int).reshape(-1,3)]); q=np.argsort(ordre,kind='stable'); s.I=T2[q]; ordre=ordre[q]; s.verre=s.verre[ordre]; s.nom=s.nom[ordre]; s.pose(); return ordre

def jointure(P): return P[:,0]+.3775+.0935*(P[:,2]-1.)                       # montant central : la porte avant est devant
def decoupe(entree,sortie):
    V,I,no,S,R,ombre=lit(entree); m=Maille(V,I,np.arange(len(I))>=no,S); m.nom=m.matiere(); lab=m.composantes(); ok=lambda a,b,e=.02: abs(a-b)<e
    piece=np.zeros(len(I),int); fam=np.zeros(len(I),int); cadre=np.zeros(len(I),bool); vitre=np.zeros(len(I),bool); garde=np.ones(len(I),bool); vu={}
    T=m.P[m.I]; A=T.min(1); B=T.max(1); K=lab.max()+1; lo=np.full((K,3),9.); hi=np.full((K,3),-9.); np.minimum.at(lo,lab,A); np.maximum.at(hi,lab,B); ct=T.mean(1)
    for k in range(K):
        q=lab==k; l,h=lo[k],hi[k]; n=MN[np.bincount(m.nom[q],minlength=len(MN)).argmax()]; g=l[1]>0; yl,yh=(l[1],h[1]) if g else (-h[1],-l[1]); av,ar=(AVG,ARG) if g else (AVD,ARD); cote=l[1]*h[1]>0; nom=None
        roue=min(np.hypot((l[0]+h[0])/2-x,(l[2]+h[2])/2-.308) for x in (1.128,-1.404))
        if cote:
            if n=='body' and ok(l[0],-.377) and ok(h[0],.703): piece[q]=av; nom='peau avant'
            elif n=='body' and ok(l[0],-1.441) and ok(h[0],.659): cadre|=q; nom='cadre'
            elif n=='d_gass' and ok(l[0],-1.209) and ok(h[0],.826): vitre|=q; nom='vitre'
            elif l[0]>.44 and h[0]<.69 and yl>.68 and l[2]>.92 and h[2]<1.14: piece[q]=av; fam[q&(m.nom==0)]=TOIT; nom='rétroviseur'
            elif l[0]>-.345 and h[0]<-.09 and yl>.80 and l[2]>.82 and h[2]<.90: piece[q]=av; nom='poignée'
            elif n=='black_m' and ok(l[0],-.412) and ok(h[0],-.274): piece[q]=av; nom='montant avant'
            elif n=='black_m' and ok(l[0],-.502) and ok(h[0],-.377): piece[q]=ar; nom='montant arrière'
            elif l[0]>-1.39 and h[0]<-1.16 and l[2]>1.03 and yl>.55 and n=='black_m': piece[q]=ar; nom='custode'
            elif n=='gum' and ok(l[2],.274) and ok(h[0],.75) and yl>.66: piece[q]=av; nom='panneau avant'
            elif n=='gum' and ok(l[2],.275) and ok(l[0],-1.361) and yl>.66: piece[q]=ar; nom='panneau arrière'
            elif n=='silver' and h[0]-l[0]>.3 and yh>.855: fam[q]=RAYONS; nom='rayons'
            elif n=='silver' and h[0]-l[0]>.3 and yh-yl>.02: fam[q]=JANTE; nom='jante'
        if n=='body' and l[2]>1.35 and h[0]<.25: fam[q&(m.nom==0)]=TOIT; nom='toit'
        elif h[0]<-1.55 and l[2]>1.: piece[q]=HAYON; fam[q&(m.nom==0)]=TOIT; nom='haut de hayon'
        elif ok(h[0],-1.642,.01) and ok(l[2],.582,.01) and ok(h[2],1.072,.01): piece[q&((m.nom==0)|(np.abs(ct[:,1])<.33))]=HAYON; nom='bas de hayon'
        elif h[0]<-1.85 and l[2]>.97 and h[2]<1.005: piece[q]=HAYON; nom='lettres'
        elif h[0]<-1.90 and l[2]>.83 and h[2]<1. and max(h[1],-l[1])<.33: piece[q]=HAYON; nom='sigle et baguette'
        elif n=='plate': garde&=~q; nom='plaque'; plan=np.unique(m.P[m.I[q].ravel()].round(4),axis=0)
        elif ok(l[0],1.026) and ok(h[0],1.867) and n=='body': piece[q]=CAPOT; nom='capot'
        elif n=='black_m' and ok(l[0],1.298,.01) and ok(h[0],1.32,.01): piece[q]=CAPOT; nom='gicleur'
        if nom: vu[nom]=vu.get(nom,0)+1
    attendu={'peau avant':2,'cadre':2,'vitre':2,'montant avant':2,'montant arrière':2,'panneau avant':2,'panneau arrière':2,'rayons':4,'jante':8,'capot':1,'gicleur':2,'plaque':1,'bas de hayon':1,'toit':2}
    print(vu); assert all(vu.get(k)==v for k,v in attendu.items()),{k:vu.get(k) for k in attendu}
    dg=m.nom==MN.index('d_gass'); fam[dg&(ct[:,0]>.15)&~vitre]=PAREBRISE; fam[dg&(ct[:,0]<-1.5)]=VITRE_AR; fam[(m.nom==MN.index('glass'))&(ct[:,0]<-1.6)]=RECUL
    r=np.minimum(np.hypot(ct[:,0]-1.128,ct[:,2]-.308),np.hypot(ct[:,0]+1.404,ct[:,2]-.308)); dedans=(ct[:,0]>-1.72)&(ct[:,0]<1.17)&(np.abs(ct[:,1])<.74)&(ct[:,2]>.26)&(ct[:,2]<1.45)&~((r<.36)&(np.abs(ct[:,1])>.62))
    fam[dedans&(fam==0)&np.isin(m.nom,[MN.index(k) for k in ('gum','chrome')])]=CABINE
    # le cadre et la vitre latérale courent sur les deux portes : on les scie au montant central, et la vitre juste devant le rétroviseur
    def suit(o):
        nonlocal piece,fam,cadre,vitre,garde
        piece,fam,cadre,vitre,garde=(x[o] for x in (piece,fam,cadre,vitre,garde))
    suit(m.coupe(cadre|vitre,jointure)); suit(m.coupe(vitre,lambda P:P[:,0]-.655)); ct=m.P[m.I].mean(1); devant=jointure(ct)>0; g=ct[:,1]>0; x=cadre|vitre
    piece[x]=np.where(devant,np.where(g,AVG,AVD),np.where(g,ARG,ARD))[x]; piece[vitre&(ct[:,0]>.655)]=FIXE; fam[vitre]=np.where(devant,VITRE_AV,VITRE_AR)[vitre]
    m.I,m.verre,piece,fam,m.nom=m.I[garde],m.verre[garde],piece[garde],fam[garde],m.nom[garde]
    # un sommet n'appartient qu'à une pièce et une famille
    cle=np.stack([m.I.ravel(),np.repeat(piece,3),np.repeat(fam,3)],1); u,inv=np.unique(cle,axis=0,return_inverse=True); W=m.V[u[:,0]].copy(); W[:,6]=u[:,1]; W[:,7]=u[:,2]; J=inv.reshape(-1,3)
    # pièces ajoutées : deux plaques et le fond du compartiment moteur
    NV=[];NT=[]
    def quad(pts,n,ao,coul,mat,p,f):
        b=len(W)+len(NV)
        for q in pts: NV.append(np.concatenate([(np.array(q)/S*32767).round().astype(np.int16).view(np.uint8),np.array([p,f],np.uint8),np.r_[np.array(n)*127,(ao*2-1)*127].round().astype(np.int8).view(np.uint8),np.array(coul,np.uint8),np.array(mat,np.uint8)]))
        NT.extend([(b,b+1,b+2),(b,b+2,b+3)])
    def plaque(c,larg,haut,sens,pente,p,f):
        nx=np.array([sens*np.cos(pente),0,np.sin(pente)]); up=np.array([-sens*np.sin(pente),0,np.cos(pente)]); y=np.array([0,1.,0]); e=[c+y*a*larg/2+up*b*haut/2 for a,b in ((-1,-1),(1,-1),(1,1),(-1,1))]; quad(e,nx,.92,(222,226,228,0),(10,90,0,0),p,f)
        d=[q-nx*.018 for q in e]
        for i in range(4): j=(i+1)%4; k=np.cross(e[j]-e[i],nx); k/=np.linalg.norm(k); k*=np.sign(k@((e[i]+e[j])/2-c)); quad([e[i],e[j],d[j],d[i]],k,.55,(20,21,23,0),(4,26,0,0),p,RIEN)
    bas,ht=plan[plan[:,2]<plan[:,2].mean()].mean(0),plan[plan[:,2]>plan[:,2].mean()].mean(0); pente=np.arctan2(ht[0]-bas[0],ht[2]-bas[2]); c=(bas+ht)/2; c[1]=0; n=np.array([-np.cos(pente),0,np.sin(pente)])
    print('plaque arrière : centre',c.round(4),'pente %.1f°'%np.degrees(pente)); plaque(c+n*.006,.50,.107,-1,pente,HAYON,PLAQUE_AR); plaque(np.array([2.023,0,.4205]),.50,.107,1,.02,FIXE,PLAQUE_AV)
    X=np.linspace(1.06,1.84,5); Y=np.linspace(-.60,.60,5)
    for i in range(4):
        for j in range(4): quad([(X[i],Y[j],.60),(X[i+1],Y[j],.60),(X[i+1],Y[j+1],.60),(X[i],Y[j+1],.60)],(0,0,1),.30,(20,21,23,0),(4,26,0,0),FIXE,RIEN)
    W=np.concatenate([W,np.array(NV)]); J=np.concatenate([J[~m.verre],np.array(NT),J[m.verre]]); ecrit(sortie,W,J,(~m.verre).sum()+len(NT),S,R,ombre)
if __name__=='__main__': decoupe(*sys.argv[1:3])
