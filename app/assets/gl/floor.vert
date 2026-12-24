// Un morceau de sol : centre, puis demi-axes. L'image s'étire dessus.
attribute vec4 aPos; uniform mat4 uVP; uniform vec4 uRect; uniform vec2 uSide; varying vec2 vUV;
void main(){ vec2 q=aPos.xy*2.0-1.0; vUV=aPos.xy; gl_Position=uVP*vec4(uRect.xy+uRect.zw*q.x+uSide*q.y,-0.004,1.0); }
