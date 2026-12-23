varying vec2 vUV,vW; uniform sampler2D uTex; uniform float uHead,uShade,uBack; uniform vec3 uShadow; uniform vec4 uDoor[4],uAjar;
float pool(vec2 p,float y){ vec2 d=vec2(p.x-1.95,p.y-y); float x=max(d.x,0.0); float w=0.16+x*0.30;
  return exp(-d.y*d.y/(w*w))*smoothstep(0.0,0.9,d.x)*exp(-x*0.62); }
// ombre d'une porte ouverte : distance au segment charnière → bout de porte
float leaf(vec4 s){ vec2 d=s.zw-s.xy, q=vW-s.xy; float l=length(q-d*clamp(dot(q,d)/dot(d,d),0.0,1.0)); return smoothstep(0.46,0.0,l); }
void main(){
  float s=texture2D(uTex,vUV).a*uShade;
  if(dot(uAjar,vec4(1.0))>0.0){ vec4 k=uAjar*vec4(leaf(uDoor[0]),leaf(uDoor[1]),leaf(uDoor[2]),leaf(uDoor[3])); s=1.0-(1.0-s)*(1.0-0.5*uShade*max(max(k.x,k.y),max(k.z,k.w))); }
  float l=uHead*(pool(vW,0.62)+pool(vW,-0.62));
  l*=smoothstep(2.9,1.6,abs(vW.y))*smoothstep(8.3,5.0,vW.x);
  vec3 add=vec3(1.0,0.93,0.80)*l*0.30;
  if(uBack>0.0){ float x=max(-1.95-vW.x,0.0), w=0.55+x*0.45; add+=vec3(0.95,0.97,1.0)*uBack*0.22*exp(-vW.y*vW.y/(w*w))*smoothstep(0.0,0.8,x)*exp(-x*0.75)*smoothstep(6.4,4.5,-vW.x); }
  // prémultiplié : assombrit (alpha) et éclaire (rgb) en une seule passe
  gl_FragColor=vec4(uShadow*s+add,s);
}
