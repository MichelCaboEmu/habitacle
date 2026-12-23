attribute vec2 aPos; uniform mat4 uVP; uniform vec4 uRect; varying vec2 vUV; varying vec2 vW;
void main(){ vW=mix(vec2(-3.6,-3.0),vec2(8.5,3.0),aPos); vUV=(vW-uRect.xy)/(uRect.zw-uRect.xy); gl_Position=uVP*vec4(vW,0.0,1.0); }
