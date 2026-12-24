attribute vec4 aPos; uniform vec4 uRect; uniform float uDepth; varying vec2 vUV;
void main(){ vUV=vec2(aPos.x,1.0-aPos.y); gl_Position=vec4(mix(uRect.xy,uRect.zw,aPos.xy),uDepth,1.0); }
