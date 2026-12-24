// Le reflet au sol : la même voiture à l'envers, colorée aux sommets, qui se fond dans le sol avec la hauteur.
attribute vec4 aPos, aNrm, aCol, aMat;
uniform mat4 uVP; uniform mat3 uTurn; uniform vec3 uShift; uniform float uScale, uFlip, uOpen, uHead, uRefl; varying mediump vec3 vC;
void main(){
  vec3 p=uTurn*(aPos.xyz*uScale)+uShift, n=uTurn*aNrm.xyz*uFlip; float ao=aNrm.w*0.5+0.5; ao=mix(ao,max(ao,0.8),uOpen);
  vec3 w=vec3(p.xy,min(-p.z,-0.008)), V=normalize(vec3(uEye.xy,-uEye.z)-p), col=aCol.rgb*aCol.rgb; float f0=aMat.x, d=dot(n,V), x=1.0-clamp(d,0.0,1.0), z=2.0*d*n.z-V.z;
  float f=(f0+(1.0-f0)*smoothstep(0.0,0.04,f0)*(0.35+0.65*aMat.y)*x*x*x*x*x)*smoothstep(0.0,0.55,ao+0.12);
  vec3 c=mix(col*daylight(n,ao),mix(uGround*0.62,mix(uSkyHor,uSkyTop,clamp(z*1.6,0.0,1.0)),smoothstep(-0.2,0.2,z)),f)+(vec3(1.0,0.95,0.86)*(aMat.z*2.6)+vec3(1.0,0.05,0.04)*(aMat.w*0.9))*uHead;
  vC=toScreen(mix(backdrop(normalize(w-uEye)),c,uRefl*exp(-p.z*2.6))); gl_Position=uVP*vec4(w,1.0);
}
