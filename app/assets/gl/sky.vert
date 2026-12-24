// Le ciel et le sol lointain : une voûte autour de la caméra, aux rangées serrées près de l'horizon.
attribute vec4 aPos; uniform mat4 uVP; uniform float uAz; varying mediump vec3 vC;
void main(){
  float a=uAz+aPos.x, r=sqrt(1.0-aPos.y*aPos.y); vec3 d=vec3(cos(a)*r,sin(a)*r,aPos.y); vC=toScreen(backdrop(d)); vec4 p=uVP*vec4(uEye+d*4.0,1.0); gl_Position=vec4(p.xy,p.w*0.99999,p.w);
}
