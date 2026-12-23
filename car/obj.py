# lit l'OBJ en tableaux : positions, normales, triangles, matière et objet par triangle
import numpy as np,sys
def load(path):
    V=[];N=[];F=[];FM=[];FO=[];mats=[];objs=[];m=o=-1
    with open(path,encoding='latin1') as f:
        for l in f:
            c=l[:2]
            if c=='v ': V.append(l.split()[1:4])
            elif c=='vn': N.append(l.split()[1:4])
            elif c=='f ':
                p=[q.split('/') for q in l.split()[1:]]; q=[(int(a[0])-1,int(a[2])-1) for a in p]
                for i in range(1,len(q)-1): F.append((q[0],q[i],q[i+1])); FM.append(m); FO.append(o)
            elif c=='us': n=l.split()[1]; m=mats.index(n) if n in mats else (mats.append(n) or len(mats)-1)
            elif l.startswith('g ') : objs.append(l.split()[1]); o=len(objs)-1
    F=np.array(F,np.int64); return np.array(V,float),np.array(N,float),F[...,0],F[...,1],np.array(FM),np.array(FO),mats,objs
if __name__=='__main__':
    V,N,T,TN,M,O,mats,objs=load('car/source/Chevrolet Aveo Sonic 2012.obj'); np.savez('car/src.npz',V=V,N=N,T=T,TN=TN,M=M,O=O,mats=mats,objs=objs)
    print(V.min(0),V.max(0),V.max(0)-V.min(0),len(T))
    A=np.linalg.norm(np.cross(V[T[:,1]]-V[T[:,0]],V[T[:,2]]-V[T[:,0]]),axis=1)/2
    for i,m in enumerate(mats): k=M==i; v=V[T[k]].reshape(-1,3); print(f'{m:10s} {k.sum():7d} tri  aire {A[k].sum():12.0f}',v.min(0).round(),v.max(0).round())
    print()
    for i,m in enumerate(objs): k=O==i; v=V[T[k]].reshape(-1,3); print(i,m,mats[M[k][0]],k.sum(),v.min(0).round().astype(int),v.max(0).round().astype(int))
