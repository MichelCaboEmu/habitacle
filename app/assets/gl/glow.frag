varying vec2 vUV; varying vec3 vD; uniform vec4 uInk;
void main(){ vec2 q=vUV*2.0-1.0; float r=dot(q,q); float g=max(0.0,1.0-r); g*=g; float a=uInk.a*(g*g*0.55+g*0.12); gl_FragColor=vec4(uInk.rgb*a,0.0); }
