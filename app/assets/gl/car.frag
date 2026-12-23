varying vec3 vP,vN; varying vec4 vC,vM; varying float vAO;
uniform vec3 uPaint; uniform mediump float uMirror; uniform float uHead,uTail,uGlass,uRefl,uAmb;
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
void main(){
  vec3 eye=uEye; eye.z*=uMirror;
  vec3 V=normalize(eye-vP), N=normalize(vN);
  if(!gl_FrontFacing) N=-N;
  float nv=clamp(dot(N,V),0.0,1.0), ao=vAO;
  vec3 col=vC.rgb*vC.rgb; col=mix(col,uPaint,vC.a);
  float h=N.z*0.5+0.5;
  vec3 irr=mix(uGround*0.42,mix(uSkyHor,uSkyTop,0.40)*uAmb,h*h*(3.0-2.0*h));
  float k=max(dot(N,uKeyDir)*0.88+0.12,0.0);
  irr=irr*ao+uKeyCol*k*smoothstep(0.15,0.75,ao);
  float f0=vM.x, sharp=vM.y;
  float fr=f0+(1.0-f0)*pow(1.0-nv,5.0)*smoothstep(0.0,0.04,f0)*(0.35+0.65*sharp);
  vec3 R=reflect(-V,N);
  vec3 spec=env(R,sharp)*smoothstep(0.0,0.55,ao+0.12);
  vec3 c=col*irr*(1.0-fr)+spec*fr;
  c+=vM.z*uHead*vec3(1.0,0.95,0.86)*2.6+vM.w*uTail*vec3(1.0,0.05,0.04)*0.9;
  float a=1.0;
  if(uGlass>0.5){ a=clamp(mix(vC.a<0.5&&vC.r>0.5?0.08:0.87,1.0,fr*1.6),0.0,1.0); c=col*irr*0.35+spec*fr*1.15; c+=0.0; a=max(a,fr); c/=max(a,0.001); c=min(c,vec3(3.0)); }
  if(uMirror<0.0){
    vec3 wp=vec3(vP.xy,-vP.z); vec3 b=backdrop(normalize(wp-uEye));
    c=mix(b,c,uRefl*exp(-vP.z*2.6)*a); a=1.0;
  }
  gl_FragColor=vec4(toScreen(c),a);
}
