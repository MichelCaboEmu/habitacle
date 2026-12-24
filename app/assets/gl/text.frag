varying vec2 vUV; uniform sampler2D uTex; uniform vec4 uInk;
void main(){ gl_FragColor=vec4(uInk.rgb,uInk.a*texture2D(uTex,vUV).a); }
