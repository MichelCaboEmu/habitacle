import numpy as np,trimesh,sys
sys.path.insert(0,'car')
from build import M,MN
d=np.load('car/raw.npz'); P,N,T,Ma=d['P'],d['N'],d['T'],d['M']
sc=trimesh.Scene(); G=lambda a:np.stack([a[:,1],a[:,2],a[:,0]],1)  # x avant→z, z haut→y
lin=lambda c:(np.array(c)/255.)**2.2
for i,m in enumerate(MN):
    t=T[Ma[T[:,0]]==i]
    if not len(t): continue
    u,inv=np.unique(t,return_inverse=True); c,mask,f0,sh,hd,tl=M[m]
    mat=trimesh.visual.material.PBRMaterial(name={'paint':'Car_Paint'}.get(m,m),baseColorFactor=[*(lin(c)*255).astype(int),70 if m in('glass','lens') else 255],metallicFactor=.9 if m in('alloy','chrome','disc') else 0.,roughnessFactor=1-sh*.9,alphaMode='BLEND' if m in('glass','lens') else 'OPAQUE',emissiveFactor=[1,1,1] if hd else ([1,0,0] if tl else [0,0,0]))
    sc.add_geometry(trimesh.Trimesh(G(P[u])*100,inv.reshape(-1,3),vertex_normals=G(N[u]),visual=trimesh.visual.TextureVisuals(material=mat),process=False),node_name=m)
big=int(sys.argv[2]) if len(sys.argv)>2 else 0
if big:
    for _ in range(big):
        for g in list(sc.geometry.values()): pass
open(sys.argv[1],'wb').write(sc.export(file_type='glb'))
