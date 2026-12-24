varying vec2 vUV; uniform vec4 uInk;
void main(){ vec2 q=vUV*2.0-1.0; float g=max(0.0,1.0-dot(q,q)); g*=g; gl_FragColor=vec4(uInk.rgb*(uInk.a*(g*g*0.55+g*0.12)),0.0); }
