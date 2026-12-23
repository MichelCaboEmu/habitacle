varying vec2 vUV; varying vec3 vD;
float hash(vec2 p){ return fract(sin(dot(p,vec2(12.9898,78.233)))*43758.5453); }
void main(){ vec3 c=toScreen(backdrop(normalize(vD))); c+=(hash(gl_FragCoord.xy)-0.5)/200.0; gl_FragColor=vec4(c,1.0); }
