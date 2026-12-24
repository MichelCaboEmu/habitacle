varying vec3 vC; uniform sampler2D uTex;
void main(){ gl_FragColor=vec4(vC+(texture2D(uTex,gl_FragCoord.xy*0.015625).a-0.5)*0.005,1.0); }
