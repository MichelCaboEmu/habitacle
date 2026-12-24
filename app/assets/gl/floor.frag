// prémultiplié : assombrit (alpha) et éclaire (rgb) en une seule passe
varying vec2 vUV; uniform sampler2D uTex; uniform vec4 uInk; uniform vec2 uPick;
void main(){ gl_FragColor=uInk*dot(texture2D(uTex,vUV).ra,uPick); }
