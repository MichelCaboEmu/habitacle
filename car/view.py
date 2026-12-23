import moderngl,numpy as np,struct,sys
from PIL import Image
A='app/assets/'
BIN=sys.argv[1] if len(sys.argv)>1 else A+'car.bin'
b=open(BIN,'rb').read(); h=struct.unpack('<4if4f2i',b[4:4+44]); _,nv,no,ng,S,*R=h[:9]; W,H=h[9:]
o=48; V=b[o:o+nv*24]; V=np.frombuffer(V,np.uint8).reshape(-1,24)[:, :].copy() if False else b[o:o+nv*20]; stride=20
o+=nv*stride; I=b[o:o+(no+ng)*4]; o+=(no+ng)*4; F=b[o:o+W*H]
ctx=moderngl.create_context(standalone=True,backend='egl')
rd=lambda n:open(A+'gl/'+n).read()
def prog(v,f): return ctx.program('#version 100\nprecision highp float;\n'+rd(v),'#version 100\nprecision highp float;\n'+rd('common.glsl')+rd(f))
pc,pb,pf=prog('car.vert','car.frag'),prog('quad.vert','bg.frag'),prog('floor.vert','floor.frag')
raw=np.frombuffer(V,np.uint8).reshape(-1,20); fl=np.concatenate([raw[:,:6].copy().view(np.int16)/32767.,np.maximum(raw[:,8:12].copy().view(np.int8)/127.,-1)],1).astype('f4')
vb=ctx.buffer(fl.tobytes()); vb2=ctx.buffer(raw[:,12:20].copy().tobytes()); ib=ctx.buffer(I); va=ctx.vertex_array(pc,[(vb,'3f4 4f4','aPos','aNrm'),(vb2,'4f1 4f1','aCol','aMat')],ib,index_element_size=4)
q=ctx.buffer(np.array([0,0,1,0,0,1,1,1],'f4').tobytes()); vq=ctx.vertex_array(pb,[(q,'2f','aPos')]); vf=ctx.vertex_array(pf,[(q,'2f','aPos')])
ft=ctx.texture((W,H),1,F,alignment=1); ft.swizzle='000R'; ft.repeat_x=ft.repeat_y=False
lin=lambda s:(np.array([int(s[i:i+2],16) for i in (1,3,5)])/255.)**2.2
TH={'jour':dict(top='#6E9DBB',hor='#BFD7E2',g='#9FB2BB',gf='#B4C9D2',key=(.62,.60,.56),kd=(.55,.45,.70),amb=.80,box=1.5,head=0,shade=.85,sh='#1E2C35',refl=.20),
 'aube':dict(top='#7F97B6',hor='#F2C3A8',g='#AE9C9C',gf='#DDB5A3',key=(.66,.40,.25),kd=(.75,.55,.35),amb=.62,box=.9,head=.5,shade=.85,sh='#2A2734',refl=.22),
 'soir':dict(top='#455A82',hor='#EA955E',g='#7D6665',gf='#BE7C5B',key=(.78,.33,.13),kd=(.55,.75,.28),amb=.60,box=.8,head=.8,shade=.88,sh='#1B1826',refl=.26),
 'nuit':dict(top='#0B1626',hor='#24405F',g='#141F2C',gf='#1D3247',key=(.07,.09,.12),kd=(.3,.5,.8),amb=1.5,box=1.0,head=1,shade=.9,sh='#03060A',refl=.32)}
def look(e,t,fov,asp,shift=(0,0)):
    f=t-e; f/=np.linalg.norm(f); s=np.cross(f,[0,0,1]); s/=np.linalg.norm(s); u=np.cross(s,f)
    Vm=np.eye(4); Vm[0,:3],Vm[1,:3],Vm[2,:3]=s,u,-f; Vm[:3,3]=-Vm[:3,:3]@e
    n,fa=1.,60.; k=1/np.tan(np.radians(fov)/2); Pm=np.zeros((4,4)); Pm[0,0]=k/asp; Pm[1,1]=k; Pm[0,2]=-shift[0]; Pm[1,2]=-shift[1]; Pm[2,2]=(fa+n)/(n-fa); Pm[2,3]=2*fa*n/(n-fa); Pm[3,2]=-1
    return Pm@Vm
def shot(name,th,az,el,dist=11.5,fov=20,size=(1280,720),tgt=(0,0,.62),shift=(0,-.12),paint='#F1F3F3'):
    t=TH[th]; fb=ctx.framebuffer([ctx.renderbuffer(size,4,samples=4)],ctx.depth_renderbuffer(size,samples=4)); out=ctx.simple_framebuffer(size,4); fb.use()
    a,e=np.radians(az),np.radians(el); tg=np.array(tgt,float); eye=tg+dist*np.array([np.cos(e)*np.cos(a),np.cos(e)*np.sin(a),np.sin(e)])
    VP=look(eye,tg,fov,size[0]/size[1],shift); inv=np.linalg.inv(VP)
    kd=np.array(t['kd']); kd=kd/np.linalg.norm(kd)
    U=dict(uSkyTop=lin(t['top']),uSkyHor=lin(t['hor']),uGround=lin(t['g']),uGroundFar=lin(t['gf']),uKeyCol=t['key'],uKeyDir=kd,uEye=eye,uBox=t['box'],uHead=t['head'],uTail=min(1,t['head']),uPaint=lin(paint),uRefl=t['refl'],uAmb=t['amb'],uShade=t['shade'],uShadow=lin(t['sh'])**(1/2.2))
    S4=np.diag([S,S,S,1.])
    for p in (pc,pb,pf):
        for k,v in U.items():
            if k in p: p[k].value=float(v) if np.isscalar(v) else tuple(map(float,v))
        if 'uRect' in p: p['uRect'].value=(-1,-1,1,1) if p is pb else tuple(R)
        if 'uInv' in p: p['uInv'].write(inv.T.astype('f4').tobytes())
        if 'uVP' in p: p['uVP'].write((VP).T.astype('f4').tobytes())
    ctx.clear(); ctx.disable(moderngl.DEPTH_TEST|moderngl.CULL_FACE|moderngl.BLEND); vq.render(moderngl.TRIANGLE_STRIP)
    ctx.enable(moderngl.DEPTH_TEST)
    pc['uScale'].value=S
    pc['uGlass'].value=0; pc['uMirror'].value=-1; va.render(moderngl.TRIANGLES,vertices=no)
    pc['uGlass'].value=1; va.render(moderngl.TRIANGLES,vertices=ng,first=no)
    fb.depth_mask=False; ctx.enable(moderngl.BLEND); ctx.disable(moderngl.DEPTH_TEST); ctx.blend_func=(moderngl.ONE,moderngl.ONE_MINUS_SRC_ALPHA); ft.use(0); vf.render(moderngl.TRIANGLE_STRIP)
    fb.depth_mask=True; ctx.disable(moderngl.BLEND); ctx.enable(moderngl.DEPTH_TEST); ctx.clear(depth=1.) if False else fb.clear(depth=1.0,viewport=None) if False else None
    ctx.enable(moderngl.DEPTH_TEST); pc['uGlass'].value=0; pc['uMirror'].value=1
    va.render(moderngl.TRIANGLES,vertices=no)
    ctx.enable(moderngl.BLEND); ctx.blend_func=(moderngl.SRC_ALPHA,moderngl.ONE_MINUS_SRC_ALPHA); pc['uGlass'].value=1; fb.depth_mask=False
    ctx.enable(moderngl.CULL_FACE); va.render(moderngl.TRIANGLES,vertices=ng,first=no); fb.depth_mask=True
    ctx.copy_framebuffer(out,fb); im=Image.frombytes('RGB',size,out.read()).transpose(1); im.save(name); return im
if __name__=='__main__':
    n=sys.argv[2]; ims=[shot('/tmp/a.png','jour',33,3.4,dist=10.7),shot('/tmp/b.png','jour',215,3.4,dist=10.7),shot('/tmp/c.png','jour',90,3.4,dist=10.7),shot('/tmp/d.png','nuit',20,3.4,dist=10.7)]
    g=Image.new('RGB',(2560,1440)); [g.paste(i,(1280*(k%2),720*(k//2))) for k,i in enumerate(ims)]; g.resize((1920,1080),3).save(n); ims[0].crop((280,150,1000,560)).resize((1440,820),3).save(n.replace('.png','_z.png'))
