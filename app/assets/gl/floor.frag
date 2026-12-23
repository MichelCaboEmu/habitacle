varying vec2 vUV,vW; uniform sampler2D uTex; uniform float uHead,uShade; uniform vec3 uShadow;
float pool(vec2 p,float y){ vec2 d=vec2(p.x-1.95,p.y-y); float x=max(d.x,0.0); float w=0.16+x*0.30;
  return exp(-d.y*d.y/(w*w))*smoothstep(0.0,0.9,d.x)*exp(-x*0.62); }
void main(){
  float s=texture2D(uTex,vUV).a*uShade;
  float l=uHead*(pool(vW,0.62)+pool(vW,-0.62));
  l*=smoothstep(2.9,1.6,abs(vW.y))*smoothstep(8.3,5.0,vW.x);
  vec3 add=vec3(1.0,0.93,0.80)*l*0.30;
  // prémultiplié : assombrit (alpha) et éclaire (rgb) en une seule passe
  gl_FragColor=vec4(uShadow*s+add,s);
}
