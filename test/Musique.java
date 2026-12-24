import android.graphics.*; import com.habitacle.launcher.*; import java.util.*;
/** Le lecteur de musique : emplacements, pochette, titres longs. Les captures vont dans /tmp/s ; « captures » en argument pour les faire. */
public class Musique { static int ok, ko; static void t(String n, boolean v){ if(v) ok++; else { ko++; System.out.println("ECHEC "+n); } }
 static Bitmap art() { Bitmap b=Bitmap.createBitmap(300,300,null); Canvas c=new Canvas(b); Paint q=new Paint(1); q.setColor(0xFFD9573F); RectF r=new RectF(); r.set(0,0,300,300); c.drawRoundRect(r,34,34,q); q.setColor(0xFFF6D9A8); c.drawCircle(150,150,88,q); q.setColor(0xFF2B2140); c.drawCircle(150,150,36,q); return b; }
 static void draw(Banc b){ b.ui.draw(new Canvas(Bitmap.createBitmap(4,4,null))); }
 static void play(Banc b,String ti,String ar){ b.ui.title=ti; b.ui.artist=ar; b.ui.playing=true; b.ui.player.length=214000; b.ui.player.position=81000; b.ui.player.at=b.t; }
 static final String LONG="Bohemian Rhapsody (Remastered 2011, Live Aid)";
 public static void main(String[] a) throws Exception { new java.io.File("/tmp/s").mkdirs(); int w=a.length>1?Integer.parseInt(a[1]):1280,h=a.length>2?Integer.parseInt(a[2]):720; Banc b=new Banc(w,h); b.demoApps(); b.p.music=true; b.ui.time(b.cal);
  if(a.length>0){ String z=a.length>1?"_"+w:""; b.scene.mesh(Banc.car(Banc.A+"aveo_detail.bin"),Banc.car(Banc.A+"aveo_leger.bin")); play(b,LONG,"Queen"); b.ui.player.cover=art(); 
   for(int i=0;i<3;i++){ b.p.spot=i; b.shot("m_"+i+z); } b.t+=5500; b.p.spot=0; b.p.speed=true; b.ui.kmh=87; b.shot("m_vitesse"+z); b.p.spot=2; b.p.shortcuts=true; for(int k:new int[]{1,6,4}) b.p.favs.add("demo.app"+k+"/Main"); b.shot("m_raccourcis"+z);
   b.p.speed=b.p.shortcuts=false; b.cal.set(Calendar.HOUR_OF_DAY,22); b.ui.time(b.cal); b.p.spot=1; b.shot("m_nuit"+z); b.p.cover=false; b.p.spot=0; b.shot("m_sans"+z); b.p.cover=true; b.ui.title=""; b.shot("m_vide"+z); play(b,LONG,"Queen"); b.cal.set(Calendar.HOUR_OF_DAY,12); b.ui.time(b.cal); b.ui.go(Ui.SETTINGS); Gestes.settle(b); for(int i=0;i<8;i++){ b.ui.touch(0,w*.7f,h*.83f); for(int k=1;k<10;k++){ b.t+=16; b.ui.touch(2,w*.7f,h*.83f-k*50); } b.t+=200; b.ui.touch(1,w*.7f,100); Gestes.settle(b); } b.ui.touch(0,w*.7f,h*.4f); for(int k=1;k<8;k++){ b.t+=16; b.ui.touch(2,w*.7f,h*.4f+k*50*h/720f); } b.t+=200; b.ui.touch(1,w*.7f,h*.4f+350*h/720f); b.shot("m_reglages"+z); return; }
  // chaque emplacement garde ses trois commandes, y compris avec tout le reste affiché
  play(b,LONG,"Queen"); b.ui.player.cover=art(); int[][] at={{64,142,212},{780,850,920},{1078,1148,1218}}; for(int s=0;s<3;s++) for(int full=0;full<2;full++){ b.p.spot=s; b.p.speed=b.p.shortcuts=full==1; draw(b); boolean[] vu=new boolean[3]; b.log.clear(); for(int y=280;y<575;y+=12) for(int x:at[s]) b.tap(x,y); for(int i=0;i<3;i++) t("emplacement "+s+", commande "+i+", complet "+full, b.log.contains("media "+i)); }
  b.p.speed=b.p.shortcuts=false;
  // un titre long demande des images tant qu'il bouge, un titre court non
  b.p.spot=0; b.ui.player.length=0; b.ui.title="Autre "+LONG; draw(b); b.wake=0; draw(b); t("attend avant de défiler", b.wake-b.t>1000); b.t+=3000; b.wake=0; draw(b); t("défile", b.wake>b.t&&b.wake-b.t<=33); b.ui.title="Court"; b.wake=0; draw(b); t("un titre court ne coûte rien", b.wake==0);
  b.ui.player.length=200000; b.wake=0; draw(b); t("avancement chaque seconde", b.wake-b.t==1000); b.ui.playing=false; b.wake=0; draw(b); t("en pause, rien ne bouge", b.wake==0);
  // réglages : l'emplacement se choisit au doigt, un appui long sur l'accueil ne déplace rien
  b.ui.touch(0,142,532); b.t+=1500; draw(b); b.ui.touch(1,142,532); t("appui long sans effet", b.p.spot==0);
  Set<Integer> seen=new HashSet<>(); boolean pochette=false; java.lang.reflect.Field d=Ui.class.getDeclaredField("scroll"); d.setAccessible(true); b.p.spot=1;
  for(int sc=0;sc<2400;sc+=200) for(int y=130;y<700;y+=40) for(int x:new int[]{780,960,1140}){ b.scene.cut(); if(b.ui.mode()!=Ui.SETTINGS) b.ui.go(Ui.SETTINGS); b.p.music=true; draw(b); d.setFloat(b.ui,sc); draw(b); b.log.clear(); b.tap(x,y); if(b.log.contains("changed spot")) seen.add(b.p.spot); pochette|=b.log.contains("changed toggle12"); }
  t("trois emplacements dans les réglages "+seen, seen.size()==3); t("réglage de la pochette", pochette);
  System.out.println(ok+" vérifications réussies, "+ko+" échecs"); } }
