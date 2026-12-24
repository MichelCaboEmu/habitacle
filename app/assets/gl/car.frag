// Tout en demi-précision, sans test ni puissance : c'est ici que se joue la fluidité.
varying vec4 vN, vV, vC; uniform sampler2D uStudio; uniform vec3 uSkyTop, uSkyHor, uFloor, uBox;
void main(){
  vec3 N=normalize(vN.xyz); float d=dot(N,vV.xyz), x=1.0-clamp(d,0.0,1.0), y=x*x, f=vN.w+vV.w*(y*y*x);
  vec3 R=N*(d*2.0)-vV.xyz; vec2 m=R.xy*(0.49*inversesqrt(2.0*max(R.z,-0.98)+2.0))+0.5;
#ifdef GLASS
  vec3 e=texture2D(uStudio,vec2(m.x,m.y*0.25)).rgb; float a=min(mix(vC.w,1.0,f*1.6),1.0);
  vec3 c=(vC.rgb+mix(uFloor,mix(uSkyHor,uSkyTop,e.g)+uBox*e.b,e.r)*(f*1.15))/a;
#else
  vec3 e=texture2D(uStudio,vec2(m.x,m.y*0.25+vC.w)).rgb; const float a=1.0;
  vec3 c=mix(vC.rgb,mix(uFloor,mix(uSkyHor,uSkyTop,e.g)+uBox*e.b,e.r),f);
#endif
  vec3 s=sqrt(c); gl_FragColor=vec4(s*(1.2152+s*(s*0.0814-0.3463)),a);
}
