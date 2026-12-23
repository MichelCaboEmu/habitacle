varying vec2 vUV; varying vec3 vD; uniform sampler2D uTex; uniform vec4 uInk;
void main(){ float a=texture2D(uTex,vUV).a; gl_FragColor=vec4(uInk.rgb,uInk.a*a); }
