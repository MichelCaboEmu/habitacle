// Les deux plaques : une image, éclairée comme le reste. uPlate : sens et hauteur du centre.
attribute vec4 aPos, aNrm;
uniform mat4 uVP; uniform mat3 uTurn; uniform vec3 uShift; uniform float uScale, uOpen, uLamp; uniform vec2 uPlate; varying mediump vec3 vC; varying vec2 vUV;
void main(){
  vec3 q=aPos.xyz*uScale, p=uTurn*q+uShift, n=uTurn*aNrm.xyz; n.x=abs(n.x); /* réfléchissante : aussi claire à l'arrière qu'à l'avant */ vUV=vec2(0.5+uPlate.x*q.y*2.0,0.5-(q.z-uPlate.y)/0.107);
  vC=toScreen(daylight(n,max(aNrm.w*0.5+0.5,0.8*uOpen))*1.45+vec3(1.0,0.94,0.82)*(uLamp*0.42)); gl_Position=uVP*vec4(p,1.0);
}
