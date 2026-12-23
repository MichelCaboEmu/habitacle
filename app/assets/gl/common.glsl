uniform vec3 uSkyTop, uSkyHor, uGround, uGroundFar, uKeyCol, uKeyDir, uEye;
uniform float uBox;
vec3 backdrop(vec3 d){
  float up=clamp(d.z*3.2,0.0,1.0);
  vec3 sky=mix(uSkyHor,uSkyTop,1.0-(1.0-up)*(1.0-up));
  float g=clamp(-d.z*5.0,0.0,1.0);
  vec3 gr=mix(uGroundFar,uGround,sqrt(g));
  return mix(gr,sky,smoothstep(-0.012,0.012,d.z));
}
vec3 toScreen(vec3 c){ c=max(c,0.0); c=c*(1.0+c*0.10)/(1.0+c*0.22); return pow(c,vec3(0.4545)); }
