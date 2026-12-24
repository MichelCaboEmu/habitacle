// aPos.w : éclairé par le plafonnier, ou feu de recul pour un verre ; aNrm.w : ombre ; aCol.w : opacité ; aMat : reflet, netteté, phare, feu rouge
attribute vec4 aPos, aNrm, aCol, aMat;
uniform mat4 uVP; uniform mat3 uTurn; uniform vec3 uShift; uniform float uScale, uFlip, uOpen, uHead, uCabin, uBack;
varying mediump vec4 vN, vV, vC;
void main(){
  vec3 q=aPos.xyz*uScale, p=uTurn*q+uShift, n=uTurn*aNrm.xyz*uFlip; float ao=aNrm.w*0.5+0.5; ao=mix(ao,max(ao,0.8),uOpen);
  vec3 col=aCol.rgb*aCol.rgb, irr=daylight(n,ao); float f0=aMat.x, occ=smoothstep(0.0,0.55,ao+0.12);
  vN=vec4(n,f0*occ); vV=vec4(normalize(uEye-p),(1.0-f0)*smoothstep(0.0,0.04,f0)*(0.35+0.65*aMat.y)*occ);
#ifdef GLASS
  vC=vec4(col*irr*0.35+vec3(1.0,0.97,0.92)*(uBack*1.5*aPos.w),max(aCol.w,uBack*0.9*aPos.w));
#else
  float lamp=uCabin*aPos.w; vec3 d=q-vec3(-0.25,0.0,1.30); col=mix(col,vec3(0.085,0.080,0.076),lamp); irr+=vec3(1.0,0.80,0.55)*(lamp*(0.35+0.65*max(n.z,0.0))*1.7/(1.0+1.8*dot(d,d)));
  vC=vec4((col*irr*(1.0-f0)+vec3(1.0,0.95,0.86)*(aMat.z*uHead*2.6)+vec3(1.0,0.05,0.04)*(aMat.w*uHead*0.9))/(1.0-f0*occ),aMat.y>0.95?0.0:aMat.y>0.7?0.25:aMat.y>0.3?0.50:0.75);
#endif
  gl_Position=uVP*vec4(p,1.0);
}
