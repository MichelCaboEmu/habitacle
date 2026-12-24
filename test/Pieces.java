import com.habitacle.launcher.*; import java.util.*;
/** planches de contrôle : pièces mobiles, animation */
public class Pieces { static Banc b; static void h(int H){ b.cal.set(Calendar.HOUR_OF_DAY,H); b.cal.set(Calendar.MINUTE,7); b.ui.time(b.cal); }
 public static void main(String[] a) throws Exception { b=new Banc(1280,720); b.demoApps(); b.aveo(); String q=a.length>0?a[0]:"";
  if(q.equals("")||q.contains("base")){ h(12); b.shot("p_jour"); h(21); b.shot("p_nuit"); b.scene.yaw(205); h(12); b.shot("p_arr"); b.scene.yaw(33); }
  if(q.equals("")||q.contains("portes")){ int[] m={2,4,8,16,32,64,2|4,2|4|8|16|32|64}; h(12); for(int i=0;i<m.length;i++){ b.scene.doors(m[i]); b.shot("p_o"+i); } h(21); b.scene.doors(2); b.shot("p_n0"); b.scene.doors(32); b.shot("p_n1"); b.scene.doors(0); b.scene.reverse(true); b.shot("p_recul"); h(12); b.shot("p_recul_jour"); b.scene.reverse(false); }
  if(q.contains("film")){ b.scene.instant=false; b.scene.more=new Runnable(){ public void run(){} }; int H=q.contains("nuit")?21:12; h(H); b.scene.film(0); int n=0; for(int i=0;i<340;i++){ java.awt.image.BufferedImage im=b.frame(); if(i%9==0&&i<180) javax.imageio.ImageIO.write(im,"png",new java.io.File(String.format("/tmp/s/f_%02d.png",n++))); b.t-=16; } System.out.println("fini : "+!b.scene.filming()+" "+n); }
 } }
