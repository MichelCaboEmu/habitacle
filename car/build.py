# Citadine 5 portes originale, modélisée par champs implicites puis découpée le long de contours nets.
import numpy as np, sys, struct
from scipy.interpolate import PchipInterpolator, CubicSpline
from skimage.measure import marching_cubes
from shapely.geometry import Polygon, LineString
import shapely, fast_simplification

def smax(a,b,k):
    h=np.maximum(k-np.abs(a-b),0)/k
    return np.maximum(a,b)+h*h*h*k/6
def smin(a,b,k): return -smax(-a,-b,k)
def curve(pts,smooth=True):
    pts=sorted(pts); x=np.array([p[0] for p in pts]); y=np.array([p[1] for p in pts])
    f=PchipInterpolator(x,y)
    if smooth: # lisse la courbe pour des reflets continus
        xx=np.linspace(x[0],x[-1],400); yy=f(xx)
        from scipy.ndimage import gaussian_filter1d
        s=smooth if smooth is not True else 9
        ext=60; dx=xx[1]-xx[0]
        l=yy[0]-(yy[1]-yy[0])*np.arange(ext,0,-1); r=yy[-1]+(yy[-1]-yy[-2])*np.arange(1,ext+1)
        g=gaussian_filter1d(np.concatenate([l,yy,r]),s)
        gx=np.concatenate([xx[0]-dx*np.arange(ext,0,-1),xx,xx[-1]+dx*np.arange(1,ext+1)])
        return lambda t:np.interp(t,gx,g)
    return lambda t:f(np.clip(t,x[0],x[-1]))

XF,XR,ZW,RW=1.225,-1.30,0.322,0.322     # essieux, rayon de roue
ARCH=0.360
z_hood=curve([(2.05,.655),(1.95,.735),(1.82,.808),(1.6,.876),(1.4,.920),(1.2,.952),(1.0,.975),(.6,.99),(0,.995),(-1,1.005),(-1.7,1.01),(-1.95,.995),(-2.1,.98)])
w_plan=curve([(2.05,.77),(1.9,.795),(1.6,.838),(1.2,.857),(.5,.858),(-.5,.862),(-1.3,.866),(-1.65,.846),(-1.9,.805),(-2.1,.77)])
crease=lambda x: .775+.030*(1.4-x)
sect=curve([(-.70,-.16),(-.56,-.058),(-.47,-.012),(-.41,.000),(-.33,-.010),(-.22,-.024),(-.12,-.020),(-.035,-.002),(.0,.0),(.035,-.011),(.12,-.036),(.22,-.077),(.35,-.14)],4)
x_front=curve([(.10,1.84),(.2,1.905),(.3,1.965),(.42,2.004),(.55,2.012),(.66,1.995),(.74,1.955),(.82,1.88),(.95,1.72)],6)
x_rear=curve([(.10,-1.86),(.2,-1.93),(.32,-1.985),(.46,-2.01),(.60,-2.005),(.70,-1.975),(.82,-1.955),(1.0,-1.93),(1.1,-1.90)],6)
def flare(x,z):
    o=0
    for xc in (XF,XR):
        r=np.hypot(x-xc,z-ZW)
        o=o+.017*np.exp(-(np.maximum(r-ARCH,0)/.075)**2)*(z>.02)
    return o
def f_lower(x,y,z):
    y=np.abs(y)
    top=(z-(z_hood(x)-.055*(y/.8)**2.4))*.96
    # nervures de capot
    rib=np.exp(-((y-(.36+.10*(1.9-x)))/.035)**2)*np.clip((1.9-x)*3,0,1)*np.clip((x-1.05)*4,0,1)
    top=top-.008*rib
    side=y-(w_plan(x)+sect(z-crease(x))+flare(x,z))
    fr=(x-(x_front(z)-.30*(y/.8)**2.7))*.93
    re=(x_rear(z)+.16*(y/.8)**3.2-x)*.97
    f=smax(top,side,.15)
    f=smax(f,fr,.16)
    f=smax(f,re,.13)
    return smax(f,.175-z+.03*np.clip(x-1.4,0,1),.06)
z_roof=curve([(1.0,1.29),(.6,1.392),(.35,1.441),(.1,1.474),(-.2,1.490),(-.5,1.489),(-.9,1.470),(-1.3,1.430),(-1.6,1.390),(-1.9,1.345)])
w_g=curve([(.85,.822),(.95,.806),(1.05,.782),(1.2,.733),(1.35,.672),(1.45,.628),(1.55,.58)])
g_plan=curve([(1.3,-.12),(.9,-.055),(.5,-.015),(0,0),(-.6,0),(-1.1,-.018),(-1.5,-.055),(-1.9,-.12)])
x_ws=curve([(.9,1.27),(.98,1.135),(1.1,.945),(1.2,.785),(1.3,.612),(1.4,.415),(1.5,.17)])
x_hatch=curve([(.9,-1.955),(1.0,-1.925),(1.1,-1.875),(1.2,-1.808),(1.3,-1.725),(1.4,-1.62),(1.5,-1.49)])
def f_green(x,y,z):
    y=np.abs(y)
    top=z-(z_roof(x)-.050*(y/.6)**2)
    side=(y-(w_g(z)+g_plan(x)))*.94
    ws=(x-(x_ws(z)-.17*(y/.7)**2.2))*.52
    ha=(x_hatch(z)+.10*(y/.65)**2.4-x)*.82
    f=smax(top,side,.13); f=smax(f,ws,.055); f=smax(f,ha,.055)
    return smax(f,.80-z,.02)
def f_spoiler(x,y,z):
    y=np.abs(y)
    t=np.clip((-1.50-x)/.27,0,1)
    zc=z_roof(-1.5)-.006-.055*t-.045*(y/.6)**2-.02*0
    return smax(smax(np.abs(z-zc)-(.022-.012*t),(-1.775+.10*(y/.6)**2.5)-x,.02),smax(x+1.42,y-.585,.03),.02)
def F(x,y,z):
    f=smin(f_lower(x,y,z),f_green(x,y,z),.030)
    return smin(f,f_spoiler(x,y,z),.035)

def grad(f,p,e=1e-3):
    x,y,z=p.T
    return np.stack([f(x+e,y,z)-f(x-e,y,z),f(x,y+e,z)-f(x,y-e,z),f(x,y,z+e)-f(x,y,z-e)],1)/(2*e)
def project(f,p,n=3,mx=.02):
    p=p.copy()
    for _ in range(n):
        g=grad(f,p); v=f(*p.T); d=(v/np.maximum((g*g).sum(1),1e-4))[:,None]*g
        l=np.linalg.norm(d,axis=1,keepdims=True); p-=d*np.minimum(1,mx/np.maximum(l,1e-9))
    return p
def nrm(v): return v/np.maximum(np.linalg.norm(v,axis=1,keepdims=True),1e-9)
def mc(f,lo,hi,res,proj=True):
    n=[int(np.ceil((h-l)/res))+1 for l,h in zip(lo,hi)]
    ax=[l+res*np.arange(k) for l,k in zip(lo,n)]
    G=np.meshgrid(*ax,indexing='ij'); v=f(*[g.ravel() for g in G]).reshape(n)
    V,T,_,_=marching_cubes(v,0.0)
    V=V*res+np.array(lo)
    if proj: V=project(f,V)
    # orientation vers l'extérieur
    a,b,c=V[T[:,0]],V[T[:,1]],V[T[:,2]]
    g=grad(f,(a+b+c)/3); s=(np.cross(b-a,c-a)*g).sum(1)
    if np.median(np.sign(s))<0: T=T[:,::-1]
    return V,T
def weld(V,T,tol=1e-5):
    k=np.round(V/tol).astype(np.int64); _,i,inv=np.unique(k,axis=0,return_index=True,return_inverse=True)
    T=inv.reshape(-1)[T]; ok=(T[:,0]!=T[:,1])&(T[:,1]!=T[:,2])&(T[:,0]!=T[:,2])
    return V[i],T[ok]
def split(V,T,val,proj=None):
    """coupe les triangles le long de val(V)=0"""
    d=val(V); d=np.where(np.abs(d)<4e-4,0,d); s=np.sign(d)
    st=s[T]; cross=(st.min(1)<0)&(st.max(1)>0)
    keep=T[~cross]; C=T[cross]; 
    if len(C)==0: return V,T
    E=np.concatenate([C[:,[0,1]],C[:,[1,2]],C[:,[2,0]]]); Es=np.sort(E,1)
    m=s[Es[:,0]]*s[Es[:,1]]<0
    U,inv=np.unique(Es[m],axis=0,return_inverse=True); inv=inv.reshape(-1)
    lo=np.zeros(len(U)); hi=np.ones(len(U)); a,b=V[U[:,0]],V[U[:,1]]; da=d[U[:,0]]
    for _ in range(12):
        mid=(lo+hi)/2; dm=val(a+(b-a)*mid[:,None]); same=dm*da>0
        lo=np.where(same,mid,lo); hi=np.where(same,hi,mid)
    N=a+(b-a)*((lo+hi)/2)[:,None]
    if proj is not None: N=project(proj,N,2,.004)
    idx=-np.ones(len(E),int); idx[m]=inv+len(V); n=len(C); e=idx.reshape(3,n).T
    V2=np.concatenate([V,N]); out=[keep]
    for i in range(3): # un sommet pile sur la coupe
        j,k=(i+1)%3,(i+2)%3
        q=(s[C[:,i]]==0); 
        if q.any(): out+= [np.stack([C[q,i],C[q,j],e[q,j]],1),np.stack([C[q,i],e[q,j],C[q,k]],1)]
        q=(s[C[:,i]]*s[C[:,j]]<0)&(s[C[:,i]]*s[C[:,k]]<0)
        if q.any(): out+=[np.stack([C[q,i],e[q,i],e[q,k]],1),np.stack([e[q,i],C[q,j],C[q,k]],1),np.stack([e[q,i],C[q,k],e[q,k]],1)]
    return V2,np.concatenate(out)

def smoothpoly(pts,r=.02,n=0):
    return Polygon(pts).buffer(-r).buffer(2*r,quad_segs=10).buffer(-r,quad_segs=10) if r else Polygon(pts)
def sdf(poly):
    b=poly.boundary
    def f(u,v):
        p=shapely.points(u,v); d=shapely.distance(b,p); return np.where(shapely.contains(poly,p),-d,d)
    return f
def line(pts,smooth=True,n=60):
    pts=np.array(pts,float)
    if smooth and len(pts)>2:
        t=np.r_[0,np.cumsum(np.linalg.norm(np.diff(pts,axis=0),axis=1))]; tt=np.linspace(0,t[-1],n)
        pts=np.stack([PchipInterpolator(t,pts[:,0])(tt),PchipInterpolator(t,pts[:,1])(tt)],1)
    L=LineString(pts); return lambda u,v:shapely.distance(L,shapely.points(u,v))

BIG=1.0
def sline(pts,smooth=True,n=40):
    pts=np.array(pts,float)
    if smooth and len(pts)>2:
        t=np.r_[0,np.cumsum(np.linalg.norm(np.diff(pts,axis=0),axis=1))]; tt=np.linspace(0,t[-1],n)
        pts=np.stack([PchipInterpolator(t,pts[:,0])(tt),PchipInterpolator(t,pts[:,1])(tt)],1)
    A,B=pts[:-1],pts[1:]; D=B-A; L2=(D*D).sum(1)
    def f(u,v):
        best=np.full(len(u),1e9); sg=np.ones(len(u))
        for a,d,l in zip(A,D,L2):
            w=np.clip(((u-a[0])*d[0]+(v-a[1])*d[1])/l,0,1); ex=u-a[0]-w*d[0]; ey=v-a[1]-w*d[1]; q=ex*ex+ey*ey
            m=q<best; best=np.where(m,q,best); sg=np.where(m,np.where(d[0]*(v-a[1])-d[1]*(u-a[0])>=0,1,-1),sg)
        return np.sqrt(best)*sg
    return f
# ---- zones de la carrosserie (y>=0) ----
sDLO=sdf(smoothpoly([(.86,.985),(.80,1.045),(.50,1.235),(.24,1.362),(.0,1.407),(-.40,1.421),(-.85,1.402),(-1.18,1.358),(-1.40,1.275),(-1.56,1.150),(-1.50,1.110),(-1.1,1.083),(-.3,1.035)],.018))
def dlo(p):
    x,y,z=p.T; return np.where(y>.40,sDLO(x,z),BIG)
SB=sline([(-.265,.9),(-.300,1.5)]); SC=sline([(-1.115,.9),(-1.205,1.5)]); SM=sline([(.60,.9),(.60,1.5)])
PILL=[(lambda p,S=S:S(p[:,0],p[:,2]),lambda p,S=S,e=e:np.abs(S(p[:,0],p[:,2]))-e) for S,e in ((SB,.040),(SC,.018),(SM,.010))]
pill_b,pill_c,pill_m=[q[1] for q in PILL]
sWS=sdf(smoothpoly([(-.70,1.00),(-.55,1.408),(.55,1.408),(.70,1.00)],.03))
def wsh(p):
    x,y,z=p.T; zz=z-.022*(y/.6)**2*(z-1.0)/.43*-1
    return np.where((x>.05)&(z>.9),sWS(y,zz),BIG)
def wsb(p): return wsh(p)+.030            # sérigraphie noire
sCOWL=sdf(smoothpoly([(-.74,.955),(-.735,1.03),(.735,1.03),(.74,.955)],.01))
def cowl(p):
    x,y,z=p.T; gap=f_green(x,y,z); return np.where((x>.75)&(x<1.26)&(y<.76),np.maximum(z-.996+.05*(y/.7)**2,np.maximum(gap-.010,y-.675+.25*np.clip(1.05-x,0,1))),BIG)
sRG=sdf(smoothpoly([(-.60,1.055),(-.535,1.325),(.535,1.325),(.60,1.055)],.035))
def rgl(p):
    x,y,z=p.T; return np.where((x<-1.50)&(z>1.0)&(z<1.385),sRG(y,z),BIG)
sfr=lambda p:np.abs(p[:,1])+(2.0-p[:,0])
srr=lambda p:np.abs(p[:,1])+(p[:,0]+2.0)
sHL=sdf(smoothpoly([(.47,.700),(.56,.665),(.80,.668),(1.02,.700),(1.20,.765),(1.40,.868),(1.36,.880),(1.12,.838),(.86,.775),(.62,.728)],.012))
def hl(p): return np.where((p[:,0]>1.2)&(p[:,1]>.1),sHL(sfr(p),p[:,2]),BIG)
sBAR=sdf(smoothpoly([(-.52,.690),(-.40,.712),(0,.722),(.40,.712),(.52,.690),(.40,.668),(0,.664),(-.40,.668)],.004))
def bar(p): return np.where(p[:,0]>1.7,np.maximum(sBAR(p[:,1],p[:,2]),-(hl(p)-.006)),BIG)
sINT=sdf(smoothpoly([(-.62,.275),(-.545,.470),(-.42,.520),(.42,.520),(.545,.470),(.62,.275),(.5,.245),(-.5,.245)],.022))
def intake(p): return np.where(p[:,0]>1.5,sINT(p[:,1],p[:,2]),BIG)
sFOG=sdf(smoothpoly([(.735,.330),(.755,.475),(.985,.520),(1.03,.500),(.96,.345)],.018))
def fog(p): return np.where(p[:,0]>1.4,sFOG(sfr(p),p[:,2]),BIG)
def skirt(p):   # bas de caisse noir
    x,y,z=p.T; return z-(.250+.02*np.clip(-x-1.5,0,1)*2)
sTL=sdf(smoothpoly([(.70,.985),(1.22,.988),(1.285,.958),(1.13,.885),(1.07,.775),(1.02,.725),(.85,.728),(.795,.765),(.765,.86)],.020))
def tl(p): return np.where((p[:,0]<-1.5)&(p[:,1]>.1),sTL(srr(p),p[:,2]),BIG)
sRP=sdf(smoothpoly([(-.30,.635),(-.33,.80),(.33,.80),(.30,.635)],.02))
def rplate(p): return np.where(p[:,0]<-1.7,sRP(p[:,1],p[:,2]),BIG)
sRB=sdf(smoothpoly([(-.62,.22),(-.56,.40),(.56,.40),(.62,.22)],.03))
def rbump(p): return np.where(p[:,0]<-1.7,sRB(p[:,1],p[:,2]),BIG)
# ---- jeux de carrosserie ----
GAP=.0036
side_ok=lambda p:(p[:,1]>.66)
LINES=[ # (fonction signée 2D, projection, domaine)
 (sline([(.88,.985),(.905,.90),(.895,.70),(.845,.47),(.80,.345),(.74,.300),(.60,.292),(-.2,.294),(-.90,.300),(-.985,.315),(-.955,.40),(-.930,.52),(-.965,.66),(-1.10,.775),(-1.36,.88),(-1.50,.98),(-1.545,1.10)],n=70),(0,2),lambda p:side_ok(p)),
 (sline([(-.262,1.04),(-.262,.294)]),(0,2),lambda p:side_ok(p)&(p[:,2]>.294)&(p[:,2]<1.05)),
 (sline([(1.375,.862),(1.44,.74),(1.50,.60)]),(0,2),lambda p:side_ok(p)&(p[:,2]<.868)),
 (sline([(-1.70,.90),(-1.665,.70),(-1.61,.55),(-1.60,.40)]),(0,2),lambda p:side_ok(p)&(p[:,2]<.86)),
 (sline([(1.93,.40),(1.84,.60),(1.66,.715),(1.35,.752),(1.05,.750),(.90,.742)]),(0,1),lambda p:(p[:,2]>.72)&(p[:,0]>.86)),
 (sline([(-.1,.752),(.46,.722)]),(1,2),lambda p:(p[:,0]>1.86)&(p[:,1]<.47)),
 (sline([(.655,.80),(.64,.66),(.615,.592),(.56,.580),(-.05,.576)],False),(1,2),lambda p:(p[:,0]<-1.75)&(p[:,2]<1.0)),
]
def mkgap(L):
    f,(i,j),dom=L
    def sg(p): return np.where(dom(p),f(p[:,i],p[:,j]),BIG)
    return sg,lambda p:np.abs(sg(p))-GAP
GP=[mkgap(L) for L in LINES]
fuel_s=lambda p:np.where(p[:,1]>.7,np.hypot(p[:,0]+1.475,p[:,2]-.805)-.072,BIG)
GP.append((fuel_s,lambda p:np.abs(fuel_s(p))-GAP*.8))
arch=lambda p:np.minimum(np.hypot(p[:,0]-XF,p[:,2]-ZW),np.hypot(p[:,0]-XR,p[:,2]-ZW))-ARCH

# matériaux : couleur, masque peinture, réflectivité, netteté, phare, feu
M={ 'paint':((235,237,238),255,.050,1.0,0,0),'glass':((14,20,24),0,.075,1.0,0,0),'gloss':((10,12,14),0,.055,1.0,0,0),
    'matte':((26,28,30),0,.018,.15,0,0),'gap':((38,41,44),0,.0,.0,0,0),'dark':((9,10,11),0,.0,.0,0,0),
    'lens':((210,222,230),0,.07,1.0,0,0),'lampin':((30,34,38),0,.10,.7,0,0),'drl':((236,243,250),0,.05,.5,255,0),'proj':((120,132,142),0,.30,1.0,190,0),
    'tail':((168,10,16),0,.06,1.0,0,255),'tail2':((92,8,12),0,.06,1.0,0,120),'alloy':((176,181,185),0,.34,.55,0,0),'alloyd':((70,74,78),0,.22,.5,0,0),
    'tyre':((23,24,26),0,.015,.1,0,0),'disc':((104,108,112),0,.25,.4,0,0),'seat':((46,49,53),0,.01,.1,0,0),'plate':((214,218,220),0,.04,.4,0,0),
    'amber':((205,96,20),0,.06,.9,0,0),'chrome':((190,196,200),0,.5,.9,0,0)}
MN=list(M)
parts=[]   # (V,N,T,mat,mirror)
def add(V,T,mat,N=None,mirror=True):
    V=np.asarray(V,float); T=np.asarray(T)
    if N is None:
        a,b,c=V[T[:,0]],V[T[:,1]],V[T[:,2]]; fn=np.cross(b-a,c-a); N=np.zeros_like(V)
        for i in range(3): np.add.at(N,T[:,i],fn)
        N=nrm(N)
    u,inv=np.unique(T,return_inverse=True); parts.append((V[u],N[u],inv.reshape(-1,3),mat,mirror))

def body(res):
    V,T=mc(F,(-2.12,-2*res,.10),(2.12,1.0,1.60),res)
    V,T=weld(V,T,1e-5)
    # allègement : la courbure est portée par les normales analytiques
    V,T=fast_simplification.simplify(V.astype(np.float32),T.astype(np.int32),target_reduction=REDUCE,agg=2)
    V=project(F,V.astype(float),3,.01)
    V,T=split(V,T,lambda p:p[:,1]); c=V[T].mean(1); T=T[c[:,1]>0]
    V[:,1]=np.where(np.abs(V[:,1])<1e-3,0,V[:,1])
    P=F
    V,T=split(V,T,arch,P); T=T[arch(V[T].mean(1))>0]
    regs=[dlo,wsh,wsb,cowl,rgl,hl,bar,intake,fog,skirt,tl,rplate,rbump]
    for g in regs: V,T=split(V,T,g,P)
    ins=lambda q,g:g(q)<0
    for g in (dlo,): 
        for q in PILL:
            for h in q: V,T=split(V,T,lambda p,h=h:np.where(dlo(p)<.05,h(p),BIG),P)
    dl2=lambda p:dlo(p)+.011
    V,T=split(V,T,dl2,P)
    for sg,g in GP: V,T=split(V,T,sg,P); V,T=split(V,T,g,P)
    c=V[T].mean(1); lab=np.full(len(T),'paint',dtype=object)
    I={g.__name__:g(c)<0 for g in regs}
    N=nrm(grad(F,c))
    glass_any=I['dlo']|I['wsh']|I['rgl']|I['hl']|I['tl']|I['bar']|I['intake']|I['fog']|I['cowl']
    for _,g in GP: lab[(g(c)<0)&~glass_any&~I['skirt']]='gap'
    lab[I['skirt']]='matte'; lab[I['rbump']]='matte'
    lab[I['cowl']]='matte'
    lab[I['dlo']]='gloss'
    win=(dl2(c)<0)&(pill_b(c)>0)&(pill_c(c)>0)&(pill_m(c)>0); lab[win]='glass'
    lab[I['wsh']]='gloss'; lab[I['wsb']]='glass'; lab[I['rgl']]='glass'
    lab[I['bar']]='gloss'; lab[I['intake']]='grid'; lab[I['fog']]='fogp'; lab[I['hl']]='lens'; lab[I['tl']]='tail'
    lab[I['rplate']&~I['rgl']]='paint'
    lab[c[:,2]<.196]='dark'
    return V,T,lab

def revolve(prof,n=48,axis='y'):
    prof=np.array(prof,float); m=len(prof); a=np.linspace(0,2*np.pi,n,endpoint=False)
    V=np.stack([np.outer(np.cos(a),prof[:,0]),np.tile(prof[:,1],(n,1)),np.outer(np.sin(a),prof[:,0])],2).reshape(-1,3)
    i,j=np.meshgrid(np.arange(n),np.arange(m-1),indexing='ij'); i=i.ravel(); j=j.ravel(); k=(i+1)%n
    A,B,C,D=i*m+j,k*m+j,k*m+j+1,i*m+j+1
    return V,np.concatenate([np.stack([A,B,C],1),np.stack([A,C,D],1)])
def wheel():
    out=[]
    # pneu
    p=[(.218,-.092),(.232,-.100),(.262,-.103),(.295,-.098),(.313,-.086),(.321,-.066),(.322,-.03),(.322,.03),(.321,.066),(.313,.086),(.295,.098),(.262,.103),(.232,.100),(.218,.092)]
    V,T=revolve(p,56); out.append((V,T,'tyre'))
    V,T=revolve([(.218,.092),(.223,.097),(.219,.101),(.212,.096),(.208,.085),(.202,.05),(.200,-.06)],64); out.append((V,T,'alloy'))
    V,T=revolve([(.200,-.06),(.06,-.065)],48); out.append((V,T,'dark'))
    V,T=revolve([(.135,-.005),(.135,.006),(.055,.008)],48); out.append((V,T,'disc'))
    def sp(x,y,z):
        r=np.hypot(x,z); a=np.arctan2(z,x); sec=2*np.pi/5; af=np.abs((a+sec/2)%sec-sec/2)
        # double branche en Y
        t=np.clip((r-.07)/.13,0,1); ang=.055+.30*t**1.1
        d=np.abs(af-ang)*r-(.0165-.0035*t)
        yo=.078+.012*np.clip(r/.19,0,1)**2-.014*np.exp(-(r/.05)**2)
        th=.020
        s=smax(d,np.abs(y-(yo-th/2))-th/2,.010); s=smax(s,r-.210,.004)
        hub=smax(r-.062,np.abs(y-(.066-.014))-.018,.012)
        s=smin(s,hub,.018)
        for k in range(5):
            b=k*sec+sec/2; s=smax(s,.0075-np.hypot(x-.040*np.cos(b),z-.040*np.sin(b)),.003) if False else s
        return s
    V,T=mc(sp,(-.22,.02,-.22),(.22,.11,.22),.0052)
    V,T=fast_simplification.simplify(V.astype(np.float32),T.astype(np.int32),target_reduction=.80,agg=3)
    V=V.astype(float); N=nrm(grad(sp,V)); 
    keep=N[T].mean(1)[:,1]>-.6; out.append((V,T[keep],'alloy',N))
    V,T=revolve([(.026,.070),(.024,.074),(.0,.0745)],24); out.append((V,T,'gloss'))
    return out
def fixori(V,T,out=None):
    c=V[T].mean(1); a,b,d=V[T[:,0]],V[T[:,1]],V[T[:,2]]; n=np.cross(b-a,d-a)
    return T
def rbox(c,h,r,rot=0.0):
    c=np.array(c);h=np.array(h)
    def f(x,y,z):
        x=x-c[0];y=y-c[1];z=z-c[2]
        cs,sn=np.cos(rot),np.sin(rot); x,z=cs*x+sn*z,-sn*x+cs*z
        q=[np.abs(x)-h[0]+r,np.abs(y)-h[1]+r,np.abs(z)-h[2]+r]
        return np.sqrt(sum(np.maximum(a,0)**2 for a in q))+np.minimum(np.maximum(np.maximum(q[0],q[1]),q[2]),0)-r
    return f
def simp(V,T,r):
    V,T=fast_simplification.simplify(V.astype(np.float32),T.astype(np.int32),target_reduction=r,agg=3); return V.astype(float),T

REDUCE=.58
def build(res=.0165):
    V,T,lab=body(res)
    N=nrm(grad(F,V))
    # renfoncements
    def zone(mask,mat,depth,fn,wall='dark',offN=None):
        t=T[mask]
        if len(t)==0: return
        u,inv=np.unique(t,return_inverse=True); t=inv.reshape(-1,3); v=V[u]; n=N[u]
        v2=v-n*depth if offN is None else v+np.array(offN)*depth
        add(v2,t,mat,n)
        if depth>0: # paroi
            e=np.concatenate([t[:,[0,1]],t[:,[1,2]],t[:,[2,0]]]); k=np.sort(e,1); uq,idx,cnt=np.unique(k,axis=0,return_index=True,return_counts=True)
            b=e[idx[cnt==1]]; b=b[~((np.abs(v[b[:,0],1])<1e-4)&(np.abs(v[b[:,1],1])<1e-4))]
            m=len(v); VV=np.concatenate([v,v2]); W=np.concatenate([np.stack([b[:,0],b[:,1],b[:,1]+m],1),np.stack([b[:,0],b[:,1]+m,b[:,0]+m],1)])
            add(VV,W,wall)
    add(V,T[lab=='paint'],'paint',N); add(V,T[lab=='gap'],'gap',N)
    zone(lab=='glass','glass',.004,None,'gloss'); zone(lab=='gloss','gloss',.0025,None,'gloss')
    add(V,T[lab=='matte'],'matte',N); add(V,T[lab=='dark'],'dark',N)
    zone(lab=='tail','tail',.002,None,'gloss')
    zone(lab=='grid','dark',.055,None,'matte',(-1,0,0)); zone(lab=='fogp','matte',.030,None,'matte',(-.9,-.3,0))
    # optique : fond, projecteur, signature, glace transparente
    t=T[lab=='lens']; add(V-N*.001,t,'lens',N)
    zone(lab=='lens','lampin',.050,None,'lampin',(-.8,-.45,0))
    lamp_details(V,N)
    details()
    return parts

def on_front(y,z,off=0):   # point de la surface avant à (y,z)
    x=np.full_like(np.asarray(y,float),2.1); y=np.asarray(y,float); z=np.asarray(z,float)
    for _ in range(80): 
        v=F(x,y,z); x=x-np.maximum(v,0)*.9
    return np.stack([x,y,z],1)
def tube(path,w,h,mat,push=(0,0,0),up=(0,0,1),mirror=True):
    P=np.array(path)+np.array(push); d=nrm(np.gradient(P,axis=0)); up=np.array(up,float); s=nrm(np.cross(d,up)); u=nrm(np.cross(s,d))
    ang=np.linspace(0,2*np.pi,12,endpoint=False); n=len(P); ring=[]
    for a in ang:
        ca,sa=np.cos(a),np.sin(a); q=lambda c:np.sign(c)*abs(c)**.6
        ring.append(P+s*w*q(ca)+u*h*q(sa))
    V=np.stack(ring,1).reshape(-1,3); m=12; T=[]
    for i in range(n-1):
        for j in range(m):
            a,b,c,e=i*m+j,i*m+(j+1)%m,(i+1)*m+(j+1)%m,(i+1)*m+j; T+= [(a,b,c),(a,c,e)]
    V=np.concatenate([V,P[:1],P[-1:]]); a0=n*m
    for j in range(m): T+=[(a0,(j+1)%m,j),(a0+1,(n-1)*m+j,(n-1)*m+(j+1)%m)]
    T=np.array(T); a,b,c=V[T[:,0]],V[T[:,1]],V[T[:,2]]; ctr=P[np.minimum(np.arange(len(T))//(2*m),n-1)]
    if np.median(((a+b+c)/3-ctr)[:len(ctr)].__mul__(np.cross(b-a,c-a)[:len(ctr)]).sum(1))<0: T=T[:,::-1]
    add(V,T,mat,mirror=mirror)
def lamp_details(V,N):
    # courbe basse du phare → signature lumineuse
    ys=np.linspace(.485,.80,26); z=.683+.012*np.sin((ys-.485)/.315*np.pi*.5)+.055*np.clip((ys-.62)/.18,0,1)**1.8
    P=on_front(ys,z); P=P[P[:,0]>1.45]; tube(P,.006,.0075,'drl',(-.022,-.006,.004))
    for (yc,zc,r) in ((.655,.728,.026),(.735,.757,.022)):
        c=on_front([yc],[zc])[0]+np.array([-.030,-.006,-.004])
        V1,T1=mc(lambda x,y,z:np.sqrt((x-c[0])**2+(y-c[1])**2+(z-c[2])**2)-r,c-r*1.3,c+r*1.3,r/4.5); add(V1,T1,'proj')
    for ztab in (.315,.360,.405,.450):   # lames de calandre
        yy=np.linspace(0,.60,24); P=on_front(yy,np.full(24,ztab)); tube(P,.010,.005,'matte',(-.030,0,0))
    c=on_front([.70],[.425])[0]          # antibrouillard
    V1,T1=revolve([(.030,-.02),(.034,.004),(.030,.008),(.0,.012)],20); V1=V1[:,[1,0,2]]; add(V1+c+np.array([-.022,-.004,0]),T1[:,::-1],'lampin')
def details():
    # roues
    W=wheel()
    for xc in (XF,XR):
        for w in W:
            Vv=w[0]+np.array([xc,.752,ZW]); add(Vv,w[1],w[2],w[3] if len(w)>3 else None)
    # passages de roue
    for xc in (XF,XR):
        n=40; a=np.linspace(-.35,np.pi+.35,n); r=ARCH+.004
        ys=np.array([.56,.70,.80,.868]); G=np.stack([np.repeat(xc+r*np.cos(a),4),np.tile(ys,n),np.repeat(ZW+r*np.sin(a),4)],1)
        # la lèvre suit la carrosserie
        side=lambda x,z:w_plan(x)+sect(z-crease(x))+flare(x,z)-.004
        edge=side(G[3::4,0],np.maximum(G[3::4,2],.2)); G[3::4,1]=edge; G[2::4,1]=edge-.05
        T=[]
        for i in range(n-1):
            for j in range(3): b=i*4+j; T+=[(b,b+1,b+5),(b,b+5,b+4)]
        add(G,np.array(T),'dark')
        c=np.array([[xc,.56,ZW]]); V=np.concatenate([G[0::4],c]); T=np.array([(i,i+1,n) for i in range(n-1)]); add(V,T,'dark')
    # rétroviseur
    mc0=np.array([.665,.945,1.045])
    def mir(x,y,z):
        X,Y,Z=(x-mc0[0]),(y-mc0[1]),(z-mc0[2]); X=X+.10*Y
        q=np.sqrt((np.maximum(X,0)/.105)**2+(np.minimum(X,0)/.045)**2+(np.abs(Y)/.112)**2.6+(np.abs(Z)/.072)**2.6)
        return smax((q-1)*.05,-(X+.035),.012)
    V,T=mc(mir,mc0-[.13,.15,.10],mc0+[.14,.15,.10],.0085); V,T=simp(V,T,.4)
    zc=lambda p:p[:,2]-(mc0[2]-.022); V,T=split(V,T,zc); c=V[T].mean(1); N=nrm(grad(mir,V))
    back=nrm(grad(mir,c))[:,0]<-.8
    add(V,T[(c[:,2]>mc0[2]-.022)&~back],'paint',N); add(V,T[(c[:,2]<=mc0[2]-.022)&~back],'gloss',N); add(V,T[back],'chrome',N)
    st=lambda x,y,z:rbox((.70,.835,.985),(.045,.09,.018),.012,.1)(x,y,z)
    V,T=mc(st,(.62,.72,.93),(.78,.95,1.04),.009); add(V,T,'gloss')
    # poignées
    for xh,zh in ((-.115,.870),(-.985,.895)):
        yb=(w_plan(xh)+sect(zh-crease(xh))); h=rbox((xh,yb+.016,zh),(.088,.010,.013),.0095,.02)
        V,T=mc(h,(xh-.11,yb-.01,zh-.03),(xh+.11,yb+.04,zh+.03),.006); V,T=simp(V,T,.5); add(V,T,'paint',nrm(grad(h,V)))
    # intérieur
    for (sx,sy) in ((.10,.36),(-.78,.36)):
        w=.235 if sx>0 else .30
        f=lambda x,y,z:smin(smin(rbox((sx,sy,.60),(.25,w,.09),.06,-.10)(x,y,z),rbox((sx-.33,sy,.88),(.055,w-.01,.33),.05,-.22)(x,y,z),.05),
                            rbox((sx-.41,sy,1.215),(.045,.115,.075),.04,-.15)(x,y,z),.02)
        V,T=mc(f,(sx-.6,sy-.36,.45),(sx+.35,sy+.36,1.35),.04); V,T=simp(V,T,.3); add(V,T,'seat',nrm(grad(f,V)))
    f=lambda x,y,z:smax(rbox((.86,0,.80),(.30,.76,.17),.07,.10)(x,y,z),-y-.02,.01)
    V,T=mc(f,(.5,-.04,.55),(1.25,.80,1.05),.035); V,T=simp(V,T,.3); add(V,T,'seat')
    V=np.array([[-1.75,0,.50],[1.1,0,.50],[1.1,.78,.50],[-1.75,.78,.50]]); add(V,np.array([(0,1,2),(0,2,3)]),'dark')
    # volant (à gauche seulement)
    a=np.linspace(0,2*np.pi,28); P=np.stack([.52+.07*np.sin(a)*-1,.36+.175*np.cos(a),.985+.16*np.sin(a)],1)
    tube(P,.012,.012,'matte',mirror=False,up=(1,0,.3))
    # plaques neutres
    yy=np.linspace(0,.26,8); lo=on_front(yy,np.full(8,.556)); hi=on_front(yy,np.full(8,.640)); 
    V=np.concatenate([lo,hi])+np.array([.010,0,0]); T=[]
    for i in range(7): T+=[(i,i+1,i+9),(i,i+9,i+8)]
    add(V,np.array(T),'plate')
    V=np.array([[-2.0,0,.665],[-2.0,.26,.665],[-1.985,.26,.755],[-1.985,0,.755]])+[-.006,0,0]; add(V,np.array([(0,2,1),(0,3,2)]),'plate')
    # antenne, essuie-glaces
    tube(np.array([[-1.28,0,1.425],[-1.34,0,1.465],[-1.45,0,1.530]]),.004,.004,'matte',up=(0,1,0),mirror=False)
    def on_ws(y,z):
        x=np.full(len(y),1.4)
        for _ in range(90): x=x-np.maximum(F(x,y,z),0)*1.3
        return np.stack([x,y,z],1)
    y=np.linspace(-.05,.60,16); tube(on_ws(y,1.012+.030*(y-.0)),.006,.007,'matte',(.010,0,.006),mirror=False)
    y=np.linspace(-.62,-.10,16); tube(on_ws(y,1.012+.018*(-y)),.006,.007,'matte',(.010,0,.006),mirror=False)

if __name__=='__main__':
    res=float(sys.argv[1]) if len(sys.argv)>1 else .0165
    build(res)
    P=[];Nn=[];T=[];Ma=[];o=0
    for V,N,t,m,mir in parts:
        for s in ((1,-1) if mir else (1,)):
            v=V*[1,s,1]; n=N*[1,s,1]; tt=t if s==1 else t[:,::-1]
            P.append(v);Nn.append(n);T.append(tt+o);Ma.append(np.full(len(v),MN.index(m))); o+=len(v)
    P=np.concatenate(P);Nn=np.concatenate(Nn);T=np.concatenate(T);Ma=np.concatenate(Ma)
    # normales cohérentes avec l'orientation des triangles (pièces sans normale analytique)
    np.savez('car/raw.npz',P=P,N=Nn,T=T,M=Ma)
    from collections import Counter
    c=Counter(np.array(MN)[Ma[T[:,0]]]); print(len(P),'sommets',len(T),'triangles',dict(c)); print(P.min(0),P.max(0))
