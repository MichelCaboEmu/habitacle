import com.habitacle.launcher.*; import java.util.*; import java.awt.image.*; import java.io.*;
public class Video { static Banc b; static OutputStream o; static void out() throws Exception { BufferedImage i=b.frame(); int[] p=((DataBufferInt)i.getRaster().getDataBuffer()).getData(); byte[] r=new byte[p.length*3]; for(int k=0;k<p.length;k++){ r[k*3]=(byte)(p[k]>>16); r[k*3+1]=(byte)(p[k]>>8); r[k*3+2]=(byte)p[k]; } o.write(r); }
 static float e(float t){ return t*t*(3-2*t); }
 public static void main(String[] a) throws Exception { b=new Banc(1280,720); b.demoApps(); b.scene.mesh(Banc.car(Banc.A+"aveo_detail.bin"),Banc.car(Banc.A+"aveo_leger.bin")); b.cal.set(Calendar.HOUR_OF_DAY,12); b.cal.set(Calendar.MINUTE,42); b.ui.time(b.cal);
  Process f=new ProcessBuilder("ffmpeg","-y","-loglevel","error","-f","rawvideo","-pix_fmt","rgb24","-s","1280x720","-r","30","-i","-","-c:v","libx264","-crf","18","-preset","fast","-pix_fmt","yuv420p","-movflags","+faststart",a[0]).redirectError(ProcessBuilder.Redirect.INHERIT).start(); o=new BufferedOutputStream(f.getOutputStream(),1<<20);
  for(int i=0;i<15;i++) out(); for(int i=1;i<=135;i++){ b.scene.yaw(33+360*e(i/135f)); out(); } b.scene.yaw(33);
  int[][] h={{17,18},{21,7}}; for(int[] x:h){ b.cal.set(Calendar.HOUR_OF_DAY,x[0]); b.cal.set(Calendar.MINUTE,x[1]); b.ui.time(b.cal); for(int i=0;i<36;i++) out(); }
  b.scene.instant=true; b.ui.leave(true); for(int i=1;i<=13;i++){ b.t+=17; b.scene.snapDive(i/13f); out(); } o.close(); f.waitFor(); } }
