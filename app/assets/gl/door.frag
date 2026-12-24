// ombre d'une porte ouverte : elle s'adoucit autour du trait charnière → bout de porte. uTall : demi-longueur du trait, en largeurs d'ombre.
varying vec2 vUV; uniform vec4 uInk; uniform float uTall;
void main(){ vec2 q=abs(vUV*2.0-1.0); q.x=max(q.x*(uTall+1.0)-uTall,0.0); float d=1.0-min(length(q),1.0); gl_FragColor=uInk*(d*d*(3.0-2.0*d)); }
