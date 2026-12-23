# Aveo 2012 (modèle fourni) → deux maillages légers : un détaillé à l'arrêt, un léger en mouvement
import numpy as np
S=np.load('car/src.npz',allow_pickle=True); V,N,T,TN,M,O=(S[k] for k in('V','N','T','TN','M','O')); mats=list(S['mats'])
# matière : couleur sRGB, masque peinture, réflectivité, netteté, phare, feu, transparent
MAT={'body':((235,237,238),255,.050,1.0,0,0,0),'black_m':((24,26,28),0,.030,.45,0,0,0),'gum':((20,21,23),0,.014,.1,0,0,0),'chrome':((186,192,196),0,.45,.9,0,0,0),
 'd_gass':((14,20,24),0,.075,1.0,0,0,1),'black':((9,10,11),0,0,0,0,0,0),'glass':((210,222,230),0,.07,1.0,0,0,1),'r_glass':((165,10,16),0,.06,1.0,0,235,0),'o_glass':((215,110,24),0,.06,.9,0,0,0),
 'gold':((206,160,70),0,.30,.8,0,0,0),'silver':((172,177,181),0,.32,.55,0,0,0),'plate':((222,226,228),0,.04,.4,0,0,0),'refract':((200,210,216),0,.20,1.0,10,0,0),'bulb':((225,230,235),0,.30,1.0,255,0,0),'reflector':((186,192,196),0,.45,.9,255,0,0)}
MN=list(MAT); m2=np.array([MN.index(m) for m in mats])
Ma=m2[M]
for o in (55,56): Ma[O==o]=MN.index('bulb')
for o in (49,54): Ma[O==o]=MN.index('reflector')
lo,hi=V.min(0),V.max(0); used=np.unique(T); lo,hi=V[used].min(0),V[used].max(0); s=4.04/(hi[0]-lo[0])
P=np.stack([-(V[:,0]-(lo[0]+hi[0])/2)*s,-(V[:,1]-(np.median(V[:,1])*0+1328))*s,(V[:,2]-lo[2])*s],1); Nn=np.stack([-N[:,0],-N[:,1],N[:,2]],1); Nn/=np.maximum(np.linalg.norm(Nn,axis=1,keepdims=True),1e-9)
def corners():
    """sommets uniques (position, normale, matière)"""
    k=np.stack([T.ravel(),TN.ravel(),np.repeat(Ma,3)],1); u,inv=np.unique(k,axis=0,return_inverse=True); return P[u[:,0]],Nn[u[:,1]],u[:,2],inv.reshape(-1,3)
if __name__=='__main__':
    p,n,m,t=corners(); print(len(p),len(t),p.min(0),p.max(0)); np.savez('car/full.npz',P=p,N=n,M=m,T=t)
