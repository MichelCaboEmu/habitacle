// Lumière du moment, calculée aux sommets : l'autoradio n'a plus qu'à l'étaler entre eux.
uniform mediump vec3 uSkyTop, uSkyHor; // partagés avec car.frag : même précision des deux côtés
uniform vec3 uGround, uGroundFar, uKeyCol, uKeyDir, uEye; uniform float uAmb;
vec3 backdrop(vec3 d){
  float up=clamp(d.z*3.2,0.0,1.0), g=clamp(-d.z*5.0,0.0,1.0);
  return mix(mix(uGroundFar,uGround,sqrt(g)),mix(uSkyHor,uSkyTop,1.0-(1.0-up)*(1.0-up)),smoothstep(-0.012,0.012,d.z));
}
vec3 toScreen(vec3 c){ c=max(c,0.0); c=c*(1.0+c*0.10)/(1.0+c*0.22); return pow(c,vec3(0.4545)); }
vec3 daylight(vec3 n,float ao){
  float h=n.z*0.5+0.5;
  return mix(uGround*0.42,mix(uSkyHor,uSkyTop,0.40)*uAmb,h*h*(3.0-2.0*h))*ao+uKeyCol*(max(dot(n,uKeyDir)*0.88+0.12,0.0)*smoothstep(0.15,0.75,ao));
}
