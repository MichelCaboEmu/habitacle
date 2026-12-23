attribute vec2 aPos; uniform vec4 uRect; uniform mat4 uInv; varying vec2 vUV; varying vec3 vD;
void main(){
  vec2 p=mix(uRect.xy,uRect.zw,aPos); vUV=vec2(aPos.x,1.0-aPos.y);
  vec4 a=uInv*vec4(p,-1.0,1.0), b=uInv*vec4(p,1.0,1.0); vD=b.xyz/b.w-a.xyz/a.w;
  gl_Position=vec4(p,0.9999,1.0);
}
