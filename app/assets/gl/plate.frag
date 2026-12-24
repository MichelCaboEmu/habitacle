varying vec3 vC; varying vec2 vUV; uniform sampler2D uTex;
void main(){ gl_FragColor=vec4(texture2D(uTex,vUV).rgb*vC,1.0); }
