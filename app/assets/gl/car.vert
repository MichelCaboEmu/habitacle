attribute vec3 aPos; attribute vec4 aNrm; attribute vec4 aCol; attribute vec4 aMat;
uniform mat4 uVP; uniform mediump float uMirror; uniform float uScale;
varying vec3 vP,vN; varying vec4 vC,vM; varying float vAO;
void main(){
  vP=aPos*uScale; vN=aNrm.xyz; vAO=aNrm.w*0.5+0.5; vC=aCol; vM=aMat;
  vec3 p=vP; p.z*=uMirror;
  gl_Position=uVP*vec4(p,1.0);
}
