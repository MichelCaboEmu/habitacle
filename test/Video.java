import com.habitacle.launcher.*; import java.util.*; import java.awt.*; import java.awt.image.*; import java.io.*;
/** Filme une démonstration : test/run.sh Video PARTIE fichier.mp4 (contact, garage, plaque, portes ou nuit). */
public class Video { static Banc b; static OutputStream o; static float tx,ty,ta; static byte porte;
 static void out() throws Exception { byte[] d={porte}; b.ui.can.feed("demo",d,b.t); BufferedImage i=b.frame(); if(ta>0){ Graphics2D g=i.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON); g.setColor(new Color(1f,1f,1f,.55f*ta)); int r=(int)(34-10*ta); g.fillOval((int)tx-r,(int)ty-r,2*r,2*r); g.setColor(new Color(0f,0f,0f,.30f*ta)); g.setStroke(new BasicStroke(2f)); g.drawOval((int)tx-r,(int)ty-r,2*r,2*r); ta-=.09f; }
  int[] p=((DataBufferInt)i.getRaster().getDataBuffer()).getData(); byte[] r=new byte[p.length*3]; for(int k=0;k<p.length;k++){ r[k*3]=(byte)(p[k]>>16); r[k*3+1]=(byte)(p[k]>>8); r[k*3+2]=(byte)p[k]; } o.write(r); }
 static void hold(double s) throws Exception { for(int i=0;i<s*30;i++) out(); }
 static void tap(float x,float y,double s) throws Exception { tx=x; ty=y; ta=1; b.tap(x,y); hold(s); }
 static void h(int H,int m){ b.cal.set(Calendar.HOUR_OF_DAY,H); b.cal.set(Calendar.MINUTE,m); b.ui.time(b.cal); }
 static void key(char k,double s) throws Exception { String[] q={"1234567890","AZERTYUIOP","QSDFGHJKLM","WXCVBN-"}; for(int r=0;r<4;r++){ int i=q[r].indexOf(k); if(i>=0) tap(688+54.4f*(i+.5f),361+82*r,s); } }
 public static void main(String[] a) throws Exception { b=new Banc(1280,720); b.demoApps(); b.scene.mesh(Banc.car(Banc.A+"aveo_detail.bin"),Banc.car(Banc.A+"aveo_leger.bin")); h(9,41); b.p.sense=true; b.ui.can.load("1 0 1 demo\n0 1 1 demo\n5 5 1 demo\n"); b.frame(); b.scene.instant=false;
  Process f=new ProcessBuilder("ffmpeg","-y","-loglevel","error","-f","rawvideo","-pix_fmt","rgb24","-s","1280x720","-r","30","-i","-","-threads","1","-c:v","libx264","-crf","20","-preset","veryfast","-pix_fmt","yuv420p",a[1]).redirectError(ProcessBuilder.Redirect.INHERIT).start(); o=new BufferedOutputStream(f.getOutputStream(),1<<20); String q=a[0];
  if(q.equals("contact")){ b.scene.film(0); for(int i=0;i<240&&b.scene.filming();i++) out(); hold(1.1); }
  if(q.equals("garage")){ b.ui.go(Ui.GARAGE); hold(.7); tap(797,146,.7); tap(892,278,.7); tap(1005,502,.9); tap(960,146,.5); tap(824,476,.8); tap(1069,146,.5); tap(851,292,1.3); }
  if(q.equals("plaque")){ b.p.rim=2; b.p.rimPaint=3; b.p.tint=2; b.p.band=1; b.look(); b.ui.go(Ui.GARAGE); hold(.5); tap(1178,146,1.2); for(int i=0;i<4;i++) tap(1200,607,.08); for(char k:"MON NOM".toCharArray()) if(k==' ') tap(1111,607,.16); else key(k,.16); hold(.8); tap(1240,60,1.2); }
  if(q.equals("portes")){ b.p.rim=2; b.p.rimPaint=3; b.p.tint=2; b.p.band=1; b.p.plate="MON NOM"; b.changed("plate"); b.look(); hold(.5); porte=(byte)128; hold(1.7); porte=(byte)(128|4); hold(1.6); porte=0; hold(1.1); }
  if(q.equals("nuit")){ b.p.rim=2; b.p.rimPaint=3; b.p.tint=2; b.p.band=1; b.p.plate="MON NOM"; b.changed("plate"); b.look(); h(22,14); hold(.6); porte=64; hold(2); porte=0; hold(.9); b.p.night=1; b.t+=20000; hold(2.2); }
  o.close(); f.waitFor(); } }
