# full.npz → lod0 (détail, à l'arrêt) et lod1 (léger, en mouvement)
import ctypes, numpy as np, moderngl, sys, meshoptimizer as mo
sys.path.insert(0,'car')
from aveo import MAT,MN
_L=mo.simplifier.lib; _f=_L.meshopt_simplifyWithAttributes; _p=ctypes.c_void_p; _z=ctypes.c_size_t
_f.restype=_z; _f.argtypes=[_p,_p,_z,_p,_z,_z,_p,_z,_p,_z,_p,_z,ctypes.c_float,ctypes.c_uint,_p]
def attr_simplify(out,I,p,at,w,target,err,opt,e):
    at=np.ascontiguousarray(at,np.float32); w=np.ascontiguousarray(w,np.float32); return _f(out.ctypes.data,I.ctypes.data,len(I),p.ctypes.data,len(p),12,at.ctypes.data,at.shape[1]*4,w.ctypes.data,len(w),None,target,err,opt,e.ctypes.data)
D=np.load('car/full.npz'); P,N,M,T=D['P'],D['N'],D['M'],D['T']; AO=np.load('car/ao.npy')
tr=np.array([MAT[k][6] for k in MN])[M[T[:,0]]].astype(bool)
def look(e,t,fov,asp,n,f):
    F=t-e; F=F/np.linalg.norm(F); s=np.cross(F,[0,0,1]); s/=np.linalg.norm(s); u=np.cross(s,F); V=np.eye(4); V[0,:3],V[1,:3],V[2,:3]=s,u,-F; V[:3,3]=-V[:3,:3]@e; k=1/np.tan(np.radians(fov)/2); Q=np.zeros((4,4)); Q[0,0]=k/asp; Q[1,1]=k; Q[2,2]=(f+n)/(n-f); Q[2,3]=2*f*n/(n-f); Q[3,2]=-1; return Q@V
def visible():
    ctx=moderngl.create_context(standalone=True,backend='egl'); W,H=2400,1100
    pr=ctx.program('#version 330\nin vec3 p; uniform mat4 m; flat out int id; void main(){ id=gl_VertexID/3; gl_Position=m*vec4(p,1.); }','#version 330\nflat in int id; uniform int base; out vec4 c; void main(){ int i=id+base+1; c=vec4(i&255,(i>>8)&255,(i>>16)&255,255)/255.; }')
    order=np.concatenate([np.where(~tr)[0],np.where(tr)[0]]); no=(~tr).sum(); vb=ctx.buffer(P[T[order]].astype('f4').tobytes()); va=ctx.vertex_array(pr,[(vb,'3f','p')])
    fb=ctx.simple_framebuffer((W,H),4); seen=np.zeros(len(T),bool)
    def view(e,t,fov,n):
        pr['m'].write(look(np.array(e,float),np.array(t,float),fov,W/H,n,40.).T.astype('f4').tobytes()); fb.use(); fb.clear(0,0,0,0,depth=1.); ctx.enable(moderngl.DEPTH_TEST)
        for first,cnt in ((0,no),(no,len(T)-no)):
            pr['base'].value=0; va.render(moderngl.TRIANGLES,vertices=cnt*3,first=first*3)
            a=np.frombuffer(fb.read(components=4,dtype='f1'),np.uint8).reshape(-1,4).astype(np.int64); i=np.unique(a[:,0]+a[:,1]*256+a[:,2]*65536); i=i[i>0]-1; seen[order[i]]=True
    for az in range(0,360,8):
        a=np.radians(az)
        for d,el,tx,tz,fov in ((10.7,3.4,0,.66,13.5),(6.5,7,.27,.87,22),(3.0,10.4,.55,1.08,34)):
            e=np.radians(el); c=(tx+d*np.cos(e)*np.cos(a),d*np.cos(e)*np.sin(a),tz+d*np.sin(e)); view(c,(tx,0,tz),fov,.3)
        e=np.radians(-6.5); view((10.7*np.cos(e)*np.cos(a),10.7*np.cos(e)*np.sin(a),.66+10.7*np.sin(e)),(0,0,.66),13.5,.3)   # reflet au sol
    return seen
# --- soudure par position pour propager la visibilité
key=np.round(P/1e-5).astype(np.int64); _,pid=np.unique(key,axis=0,return_inverse=True); pid=pid.reshape(-1); TP=pid[T]
import os
C='car/seen.npy'
seen=np.load(C) if os.path.exists(C) else visible(); np.save(C,seen); print('visibles',seen.sum(),'/',len(T))
for _ in range(1): v=np.zeros(pid.max()+1,bool); v[TP[seen]]=True; seen=v[TP].any(1)
print('avec marge',seen.sum())
T=T[seen]; tr=tr[seen]
KN={'body':1,'silver':.45,'chrome':.12,'black_m':.25,'gum':.12,'d_gass':.6,'glass':.15,'r_glass':.3,'o_glass':.1,'gold':.1,'plate':.3,'refract':.1,'bulb':.1,'reflector':.5,'black':.05}
fn=np.array([KN[k] for k in MN])[M]
def simplify(T,target,err,wn,wa):
    u,inv=np.unique(T,return_inverse=True); I=inv.reshape(-1).astype(np.uint32); p=P[u].astype(np.float32).copy(); at=np.concatenate([N[u]*fn[u,None],AO[u,None]*np.sqrt(fn[u,None])],1).astype(np.float32).copy(); w=np.array([wn]*3+[wa],np.float32); out=np.zeros(len(I),np.uint32); e=np.zeros(1,np.float32)
    sc=float(mo.simplify_scale(p)); n=attr_simplify(out,I,p,at,w,int(target)*3,err/sc,mo.SIMPLIFY_PRUNE,e); print('  ',len(T),'→',n//3,'écart %.2f mm'%(float(e[0])*sc*1000)); return u[out[:n]].reshape(-1,3)
def flip_check(T0): pass
def pack(T,name):
    # ordre GPU : cache de sommets puis moins de recouvrement
    u,inv=np.unique(T,return_inverse=True); I=inv.reshape(-1).astype(np.uint32); p=P[u].astype(np.float32).copy(); a=np.zeros_like(I); mo.optimize_vertex_cache(a,I,len(I),len(u)); b=np.zeros_like(I); mo.optimize_overdraw(b,a,p,len(I),len(u),threshold=1.05)
    np.savez('car/%s.npz'%name,P=P[u],N=N[u],M=M[u],T=b.reshape(-1,3).astype(np.int64),AO=AO[u]); print(name,len(u),'sommets',len(b)//3,'triangles')
if __name__=='__main__':
    big=T
    print('détail'); L0=simplify(big,int(sys.argv[1]),.02,float(sys.argv[3]),float(sys.argv[4])); pack(L0,'lod0')
    print('mouvement'); L1=simplify(big,int(sys.argv[2]),.05,float(sys.argv[5]),float(sys.argv[6])); pack(L1,'lod1')
