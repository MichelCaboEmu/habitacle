varying vec3 vP,vN,vL,vK; varying vec4 vC,vM;
uniform vec3 uPaint,uBandCol,uTint; uniform vec4 uRim; uniform mediump float uMirror;
uniform float uHead,uTail,uGlass,uRefl,uAmb,uRimF,uBand,uBack,uCabin; uniform sampler2D uPlate;
vec3 env(vec3 d,float sharp){
  float w=mix(0.55,0.030,sharp);
  float up=clamp(d.z*1.6,0.0,1.0);
  vec3 sky=mix(uSkyHor,uSkyTop,up);
  // plafonnier de studio : une longue bande douce au-dessus de la voiture
  float iz=1.0/max(d.z,0.12); vec2 q=d.xy*iz; float s=mix(0.9,0.12,sharp);
  float box=smoothstep(0.62+s,0.62-s,abs(q.y+0.10))*smoothstep(2.3+s,2.3-s,abs(q.x));
  sky+=uKeyCol*uBox*box*smoothstep(0.12,0.45,d.z);
  vec3 gr=uGround*0.62;
  return mix(gr,sky,smoothstep(-w,w,d.z+0.02));
}
// bandes adhésives, posées sur la peinture : bord net d'un pixel
float between(float v,float a,float b){
#ifdef GL_OES_standard_derivatives
  float w=max(fwidth(v),0.0004);
#else
  float w=0.006;
#endif
  return clamp((v-a)/w+0.5,0.0,1.0)*clamp((b-v)/w+0.5,0.0,1.0);
}
float decor(float fam){
  if(uBand<1.5) return between(abs(vL.y),0.055,0.245);
  if(uBand<2.5) return max(between(vL.y,0.150,0.420),between(vL.y,0.455,0.480));
  if(uBand<3.5){ float s=vL.x+vL.z*0.55; return max(between(vL.z,0.300,0.375)*between(s,-0.80,0.86),between(vL.z,0.394,0.408)*between(s,-0.80,0.62))*step(0.66,abs(vL.y)); }
  return step(9.5,fam);
}
void main(){
  if(uGlass>1.5&&vK.z<0.01&&gl_FrontFacing!=(uMirror>0.0)) discard;
  vec3 eye=uEye; eye.z*=uMirror;
  vec3 V=normalize(eye-vP), N=normalize(vN); float fam=vK.y;
  if(gl_FrontFacing!=(uMirror>0.0)) N=-N;
  float nv=clamp(dot(N,V),0.0,1.0), ao=mix(vK.x,max(vK.x,0.8),clamp(vK.z*1.4,0.0,1.0));
  vec3 col=vC.rgb*vC.rgb; col=mix(col,uPaint,vC.a);
  if(uBand>0.5) col=mix(col,uBandCol,decor(fam)*vC.a);
  float f0=vM.x, sharp=vM.y;
  if(fam>0.5&&fam<2.5&&uRim.w>=0.0){ col=uRim.rgb; f0=uRimF; sharp=uRim.w; }
  vec2 uv=fam<7.5?vec2(0.5-vL.y*2.0,0.5-(vL.z-0.7553)/0.107):vec2(0.5+vL.y*2.0,0.5-(vL.z-0.4205)/0.107); vec3 pl=texture2D(uPlate,uv).rgb; // lu hors du test : la finesse de la texture dépend des pixels voisins
  bool plate=fam>6.5&&fam<8.5; if(plate){ col=pl*pl; f0=0.015; }
  float h=N.z*0.5+0.5;
  vec3 irr=mix(uGround*0.42,mix(uSkyHor,uSkyTop,0.40)*uAmb,h*h*(3.0-2.0*h));
  float k=max(dot(N,uKeyDir)*0.88+0.12,0.0);
  irr=irr*ao+uKeyCol*k*smoothstep(0.15,0.75,ao);
  if(abs(fam-3.0)<0.5){ vec3 q=vL-vec3(-0.25,0.0,1.30); col=mix(col,vec3(0.085,0.080,0.076),uCabin); irr+=uCabin*vec3(1.0,0.80,0.55)*(0.35+0.65*max(N.z,0.0))*1.7/(1.0+1.8*dot(q,q)); } // plafonnier
  if(plate) irr=irr*1.45+(fam<7.5?uTail*vec3(1.0,0.94,0.82)*0.42:vec3(0.0)); // peinture réfléchissante, et l'éclaireur de plaque à l'arrière
  float fr=f0+(1.0-f0)*pow(1.0-nv,5.0)*smoothstep(0.0,0.04,f0)*(0.35+0.65*sharp);
  vec3 R=reflect(-V,N);
  vec3 spec=env(R,sharp)*smoothstep(0.0,0.55,ao+0.12);
  vec3 c=col*irr*(1.0-fr)+spec*fr;
  c+=vM.z*uHead*vec3(1.0,0.95,0.86)*2.6+vM.w*uTail*vec3(1.0,0.05,0.04)*0.9;
  float a=1.0;
  if(uGlass>0.5){
    float g=fam<3.5||fam>6.5?(vC.r>0.5?0.08:0.87):fam<4.5?uTint.x:fam<5.5?uTint.y:uTint.z;
    a=clamp(mix(g,1.0,fr*1.6),0.0,1.0); c=col*irr*0.35+spec*fr*1.15;
    if(fam>8.5&&fam<9.5){ c+=vec3(1.0,0.97,0.92)*uBack*1.5; a=max(a,uBack*0.9); }
    a=max(a,fr); c/=max(a,0.001); c=min(c,vec3(3.0));
  }
  if(uMirror<0.0){
    vec3 wp=vec3(vP.xy,-vP.z); vec3 b=backdrop(normalize(wp-uEye));
    c=mix(b,c,uRefl*exp(-vP.z*2.6)*a); a=1.0;
  }
  gl_FragColor=vec4(toScreen(c),a);
}
