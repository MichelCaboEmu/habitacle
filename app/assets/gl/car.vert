attribute vec3 aPos; attribute vec4 aNrm; attribute vec4 aCol; attribute vec4 aMat; attribute vec2 aPart;
uniform mat4 uVP; uniform mediump float uMirror; uniform float uScale;
uniform vec4 uMove[7];   // pièces mobiles : charnière (deux coordonnées), sinus, cosinus
uniform vec4 uWheel;     // jante rapportée : position du moyeu, puis côté (0 = la voiture elle-même)
uniform float uBare;     // 1 : les rayons d'origine cèdent la place à d'autres
varying vec3 vP,vN,vL,vK; varying vec4 vC,vM;   // vL : position portes fermées ; vK : ombre, famille, ouverture
void main(){
  vec3 p=aPos*uScale, n=aNrm.xyz; float open=0.0;
  if(uWheel.w!=0.0){ p=vec3(p.xy*uWheel.w,p.z)+uWheel.xyz; n.xy*=uWheel.w; }
  vL=p; int k=int(aPart.x+0.5);
  if(k>0){
    vec4 m=uMove[k]; open=1.0-m.w;
    if(k<5){ vec2 d=p.xy-m.xy; p.xy=m.xy+vec2(d.x*m.w-d.y*m.z,d.x*m.z+d.y*m.w); n.xy=vec2(n.x*m.w-n.y*m.z,n.x*m.z+n.y*m.w); }
    else { vec2 d=p.xz-m.xy; p.xz=m.xy+vec2(d.x*m.w+d.y*m.z,d.y*m.w-d.x*m.z); n.xz=vec2(n.x*m.w+n.z*m.z,n.z*m.w-n.x*m.z); }
  }
  vP=p; vN=n; vC=aCol; vM=aMat; vK=vec3(aNrm.w*0.5+0.5,aPart.y,open);
  p.z*=uMirror; gl_Position=uVP*vec4(p,1.0);
  if(uBare>0.5&&uWheel.w==0.0&&abs(aPart.y-1.0)<0.25) gl_Position=vec4(2.0,2.0,2.0,1.0);
}
