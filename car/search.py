import sys,subprocess,numpy as np,itertools,io,contextlib
sys.path.insert(0,'car'); sys.argv=['lod.py']
import lod
from PIL import Image
def render(b,out):
    code=f"""
import sys; sys.argv=['view.py','{b}','/tmp/x.png']; sys.path.insert(0,'car')
import view, numpy as np
np.save('{out}',np.stack([np.asarray(view.shot('/tmp/x_.png','jour',a,3.4,dist=10.7)) for a in (33,75,125,215,320)]))"""
    subprocess.run(['python3','-c',code],check=True)
render('/tmp/full.bin','/tmp/ref.npy'); ref=np.load('/tmp/ref.npy').astype(float)
def score(name):
    subprocess.run(['python3','car/bake_aveo.py','1',f'car/{name}.npz',f'/tmp/{name}.bin','x'],check=True,stdout=subprocess.DEVNULL); render(f'/tmp/{name}.bin',f'/tmp/{name}.npy'); d=np.abs(np.load(f'/tmp/{name}.npy')-ref).max(-1); car=d[:,120:600,250:960]; return car.mean(),(car>16).mean()*100
for target in (120000,50000):
    for wn,wa in ((.05,.03),(.15,.05),(.4,.1),(1.,.2),(.4,.4)):
        with contextlib.redirect_stdout(io.StringIO()) as f: L=lod.simplify(lod.big if hasattr(lod,'big') else lod.T,target,.08,wn,wa); lod.pack(L,'try')
        print(target,wn,wa,'%.3f moyen, %.2f %% pixels visibles'%score('try'),f.getvalue().split('écart')[1].split('\n')[0],flush=True)
