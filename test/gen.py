import re,subprocess
src=open('app/src/com/habitacle/launcher/Scene.java').read()
consts=sorted(set(re.findall(r'GLES20\.(GL_\w+)',src)))
hdr=open('/usr/include/GLES2/gl2.h').read()
val={m[0]:m[1] for m in re.findall(r'#define (GL_\w+)\s+(0x[0-9A-Fa-f]+|\d+)',hdr)}
F={ # nom: (retour, args)  b=ByteBuffer/null  s=String  I=int[]+offset  f[]=float[]+offset
'glCreateProgram':('int',''),'glCreateShader':('int','i'),'glAttachShader':('void','ii'),'glCompileShader':('void','i'),'glLinkProgram':('void','i'),'glUseProgram':('void','i'),
'glEnable':('void','i'),'glDisable':('void','i'),'glClear':('void','i'),'glActiveTexture':('void','i'),'glBindTexture':('void','ii'),'glBindBuffer':('void','ii'),'glBlendFunc':('void','ii'),'glBlendFuncSeparate':('void','iiii'),'glDepthFunc':('void','i'),'glCullFace':('void','i'),'glUniform2f':('void','iff'),'glDepthMask':('void','z'),
'glTexParameteri':('void','iii'),'glPixelStorei':('void','ii'),'glDrawArrays':('void','iii'),'glEnableVertexAttribArray':('void','i'),'glDisableVertexAttribArray':('void','i'),
'glGenerateMipmap':('void','i'),'glFinish':('void',''),'glUniform1f':('void','if'),'glUniform3f':('void','ifff'),'glUniform4f':('void','iffff'),'glViewport':('void','iiii'),'glClearColor':('void','ffff'),'glColorMask':('void','zzzz')}
J={'i':'int','f':'float','z':'boolean'}; C={'i':'jint','f':'jfloat','z':'jboolean'}
j='package android.opengl;\nimport java.nio.Buffer;\npublic class GLES20 {\n static { System.load(new java.io.File("build/libgl.so").getAbsolutePath()); }\n public static native void init(int w,int h); public static native void read(int[] px,int w,int h); public static native String info(); public static native int glGetError();\n'
c='#include <jni.h>\n#include <EGL/egl.h>\n#include <EGL/eglext.h>\n#include <GLES3/gl3.h>\n#include <stdlib.h>\nstatic GLuint ms,rs;\n#define N(r,n) JNIEXPORT r JNICALL Java_android_opengl_GLES20_##n\n'
for k in consts: j+=f' public static final int {k}={val[k]};\n'
for n,(r,a) in F.items():
    j+=f' public static native {r} {n}('+','.join(f'{J[t]} a{i}' for i,t in enumerate(a))+');\n'
    c+=f'N({"jint" if r=="int" else "void"},{n})(JNIEnv*e,jclass k'+''.join(f',{C[t]} a{i}' for i,t in enumerate(a))+'){ '+('return ' if r=='int' else '')+f'{n}('+','.join(f'a{i}' for i in range(len(a)))+'); }\n'
j+=''' public static native void glShaderSource(int s,String t); public static native void glBindAttribLocation(int p,int i,String n); public static native int glGetUniformLocation(int p,String n);
 public static native String glGetString(int n); public static native String glGetProgramInfoLog(int p); public static native String glGetShaderInfoLog(int p);
 public static native void glGetProgramiv(int p,int w,int[] o,int k); public static native void glGetShaderiv(int p,int w,int[] o,int k); public static native void glGenBuffers(int n,int[] o,int k); public static native void glGenTextures(int n,int[] o,int k); public static native void glDeleteBuffers(int n,int[] o,int k);
 public static native void glBufferData(int t,int n,Buffer b,int u); public static native void glTexImage2D(int t,int l,int f,int w,int h,int b,int g,int y,Buffer d);
 public static native void glUniformMatrix4fv(int l,int n,boolean t,float[] v,int o); public static native void glUniformMatrix3fv(int l,int n,boolean t,float[] v,int o); public static native void glUniform4fv(int l,int n,float[] v,int o); public static native void glVertexAttribPointer(int i,int n,int t,boolean z,int s,int o); public static native void glDrawElements(int m,int n,int t,int o);
}
'''
c+='''
N(void,glShaderSource)(JNIEnv*e,jclass k,jint s,jstring t){const char*x=(*e)->GetStringUTFChars(e,t,0);glShaderSource(s,1,&x,0);(*e)->ReleaseStringUTFChars(e,t,x);}
N(void,glBindAttribLocation)(JNIEnv*e,jclass k,jint p,jint i,jstring t){const char*x=(*e)->GetStringUTFChars(e,t,0);glBindAttribLocation(p,i,x);(*e)->ReleaseStringUTFChars(e,t,x);}
N(jint,glGetUniformLocation)(JNIEnv*e,jclass k,jint p,jstring t){const char*x=(*e)->GetStringUTFChars(e,t,0);jint r=glGetUniformLocation(p,x);(*e)->ReleaseStringUTFChars(e,t,x);return r;}
N(jstring,glGetProgramInfoLog)(JNIEnv*e,jclass k,jint p){char b[8192]={0};glGetProgramInfoLog(p,8191,0,b);return (*e)->NewStringUTF(e,b);}
N(jstring,glGetShaderInfoLog)(JNIEnv*e,jclass k,jint p){char b[8192]={0};glGetShaderInfoLog(p,8191,0,b);return (*e)->NewStringUTF(e,b);}
#define OUT(n,call) {jint v[8]={0};call;(*e)->SetIntArrayRegion(e,o,q,n,v);}
N(void,glGetProgramiv)(JNIEnv*e,jclass k,jint p,jint w,jintArray o,jint q)OUT(1,glGetProgramiv(p,w,v))
N(void,glGetShaderiv)(JNIEnv*e,jclass k,jint p,jint w,jintArray o,jint q)OUT(1,glGetShaderiv(p,w,v))
N(void,glGenBuffers)(JNIEnv*e,jclass k,jint n,jintArray o,jint q)OUT(n,glGenBuffers(n,(GLuint*)v))
N(void,glGenTextures)(JNIEnv*e,jclass k,jint n,jintArray o,jint q)OUT(n,glGenTextures(n,(GLuint*)v))
N(void,glDeleteBuffers)(JNIEnv*e,jclass k,jint n,jintArray o,jint q){jint v[8];(*e)->GetIntArrayRegion(e,o,q,n,v);glDeleteBuffers(n,(GLuint*)v);}
N(void,glBufferData)(JNIEnv*e,jclass k,jint t,jint n,jobject b,jint u){glBufferData(t,n,b?(*e)->GetDirectBufferAddress(e,b):0,u);}
N(void,glTexImage2D)(JNIEnv*e,jclass k,jint t,jint l,jint f,jint w,jint h,jint b,jint g,jint y,jobject d){glTexImage2D(t,l,f,w,h,b,g,y,d?(*e)->GetDirectBufferAddress(e,d):0);}
N(void,glUniformMatrix4fv)(JNIEnv*e,jclass k,jint l,jint n,jboolean t,jfloatArray v,jint o){jfloat m[16];(*e)->GetFloatArrayRegion(e,v,o,16,m);glUniformMatrix4fv(l,n,t,m);}
N(void,glUniformMatrix3fv)(JNIEnv*e,jclass k,jint l,jint n,jboolean t,jfloatArray v,jint o){jfloat m[9];(*e)->GetFloatArrayRegion(e,v,o,9,m);glUniformMatrix3fv(l,n,t,m);}
N(void,glUniform4fv)(JNIEnv*e,jclass k,jint l,jint n,jfloatArray v,jint o){jfloat m[64];(*e)->GetFloatArrayRegion(e,v,o,4*n,m);glUniform4fv(l,n,m);}
N(void,glVertexAttribPointer)(JNIEnv*e,jclass k,jint i,jint n,jint t,jboolean z,jint s,jint o){glVertexAttribPointer(i,n,t,z,s,(void*)(long)o);}
N(void,glDrawElements)(JNIEnv*e,jclass k,jint m,jint n,jint t,jint o){glDrawElements(m,n,t,(void*)(long)o);}
N(jint,glGetError)(JNIEnv*e,jclass k){return glGetError();}
N(jstring,glGetString)(JNIEnv*e,jclass k,jint n){return (*e)->NewStringUTF(e,(const char*)glGetString(n));}
N(jstring,info)(JNIEnv*e,jclass k){return (*e)->NewStringUTF(e,(const char*)glGetString(GL_VERSION));}
N(void,init)(JNIEnv*e,jclass k,jint w,jint h){
 PFNEGLGETPLATFORMDISPLAYEXTPROC gp=(void*)eglGetProcAddress("eglGetPlatformDisplayEXT"); EGLDisplay d=gp(0x31DD,EGL_DEFAULT_DISPLAY,0); eglInitialize(d,0,0); eglBindAPI(EGL_OPENGL_ES_API);
 EGLint a[]={EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_DEPTH_SIZE,24,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES2_BIT,EGL_SAMPLE_BUFFERS,1,EGL_SAMPLES,4,EGL_NONE}; EGLConfig c;EGLint n=0; eglChooseConfig(d,a,&c,1,&n); if(!n){a[13]=0;a[15]=0;eglChooseConfig(d,a,&c,1,&n);}
 EGLint s[]={EGL_WIDTH,w,EGL_HEIGHT,h,EGL_NONE}; EGLint x[]={EGL_CONTEXT_CLIENT_VERSION,2,EGL_NONE}; EGLSurface sf=eglCreatePbufferSurface(d,c,s); EGLContext cx=eglCreateContext(d,c,0,x); eglMakeCurrent(d,sf,sf,cx);
 GLuint r[3]; glGenRenderbuffers(3,r); glGenFramebuffers(1,&ms); glGenFramebuffers(1,&rs);
 glBindRenderbuffer(GL_RENDERBUFFER,r[2]); glRenderbufferStorage(GL_RENDERBUFFER,GL_RGBA8,w,h); glBindFramebuffer(GL_FRAMEBUFFER,rs); glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_RENDERBUFFER,r[2]);
 glBindRenderbuffer(GL_RENDERBUFFER,r[0]); glRenderbufferStorageMultisample(GL_RENDERBUFFER,4,GL_RGBA8,w,h); glBindRenderbuffer(GL_RENDERBUFFER,r[1]); glRenderbufferStorageMultisample(GL_RENDERBUFFER,4,GL_DEPTH_COMPONENT24,w,h);
 glBindFramebuffer(GL_FRAMEBUFFER,ms); glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_RENDERBUFFER,r[0]); glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_RENDERBUFFER,r[1]); }
N(void,read)(JNIEnv*e,jclass k,jintArray p,jint w,jint h){unsigned char*b=malloc(w*h*4);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,rs);glBlitFramebuffer(0,0,w,h,0,0,w,h,GL_COLOR_BUFFER_BIT,GL_NEAREST);glBindFramebuffer(GL_FRAMEBUFFER,rs);glReadPixels(0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,b);glBindFramebuffer(GL_FRAMEBUFFER,ms);jint*o=malloc(w*h*4);for(int y=0;y<h;y++)for(int x=0;x<w;x++){unsigned char*q=b+((h-1-y)*w+x)*4;o[y*w+x]=0xFF000000|q[0]<<16|q[1]<<8|q[2];}(*e)->SetIntArrayRegion(e,p,0,w*h,o);free(b);free(o);}
'''
open('test/shim/android/opengl/GLES20.java','w').write(j); open('build/gl.c','w').write(c)
