import com.habitacle.launcher.*; import java.util.*;
public class Gestes { static int ok, ko; static void t(String n, boolean v){ if(v) ok++; else { ko++; System.out.println("ECHEC "+n); } }
 static void settle(Banc b){ for(int i=0;i<400;i++){ b.t+=16; b.ui.draw(new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(4,4,null))); } }
 static String last(Banc b){ return b.log.isEmpty()?"":b.log.get(b.log.size()-1); }
 public static void main(String[] a) throws Exception { new java.io.File("/tmp/s").mkdirs(); Banc b=new Banc(1280,720); b.demoApps(); b.ui.time(b.cal); b.scene.instant=false; settle(b);
  b.tap(640,632); t("bouton CarPlay", last(b).equals("openCenter")); b.log.clear(); b.tap(620,400); t("toucher la voiture", last(b).equals("openCenter")); b.log.clear();
  float y0=b.scene.yaw(); b.ui.touch(0,700,400); for(int i=1;i<12;i++){ b.t+=16; b.ui.touch(2,700-i*20,400); } b.t+=16; b.ui.touch(1,480,400); t("glisser tourne la voiture", b.scene.yaw()!=y0); t("glisser n'ouvre pas CarPlay", !b.log.contains("openCenter")); 
  b.tap(1105,632); t("ouvre les apps", b.ui.mode()==Ui.APPS); settle(b); b.tap(160,900*0+180); t("ouvre une app", last(b).equals("openApp ZLink")); 
  // appui long
  b.ui.touch(0,360,180); for(int i=0;i<40;i++){ b.t+=16; b.ui.draw(new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(4,4,null))); } b.ui.touch(1,360,180); settle(b); b.tap(640,370); t("ajout raccourci", b.p.favs.size()==1 && b.p.shortcuts && last(b).equals("changed favs")); settle(b);
  t("retour ferme", b.ui.back() && b.ui.mode()==Ui.HOME); t("retour sur l'accueil sans effet", !b.ui.back()); settle(b); b.log.clear(); b.tap(1105,530); t("raccourci accueil", last(b).startsWith("openApp Radio"));
  b.tap(1200,632); t("ouvre réglages", b.ui.mode()==Ui.SETTINGS); settle(b); b.ui.carSettings=true; settle(b); b.log.clear(); b.tap(900,150); t("réglages de la voiture en premier", last(b).equals("act "+Ui.CAR_SETTINGS) && b.ui.mode()==Ui.SETTINGS); b.ui.carSettings=false; settle(b); b.tap(1200,302); t("bascule toucher voiture", !b.p.carTap); b.tap(1200,302); t("rebascule", b.p.carTap); b.tap(1177,470); t("lumière nuit", b.p.light==Light.NUIT && b.ui.light.dark); b.tap(719,470); t("lumière auto", b.p.light==Light.AUTO);
  b.tap(900,150); t("choix de l'app", b.ui.mode()==Ui.PICK); settle(b); b.tap(360,180); t("app choisie", b.p.center.equals("demo.app1/Main") && b.ui.mode()==Ui.SETTINGS); settle(b);
  b.ui.touch(0,900,600); for(int i=1;i<10;i++){ b.t+=16; b.ui.touch(2,900,600-i*40); } b.t+=16; b.ui.touch(1,900,240); settle(b); b.scene.instant=true; b.shot("reglages_bas"); 
  for(int i=0;i<8;i++){ b.ui.touch(0,900,600); for(int k=1;k<10;k++){ b.t+=16; b.ui.touch(2,900,600-k*50); } b.t+=16; b.ui.touch(1,900,150); b.scene.instant=false; settle(b);} b.scene.instant=true; b.shot("reglages_fin"); b.log.clear(); b.tap(900,560); t("dernière ligne atteinte", last(b).equals("act 5")); b.log.clear(); b.tap(900,408); t("ligne de mise à jour", last(b).equals("act "+Ui.UPDATE));
  b.tap(200,400); t("toucher la scène ferme", b.ui.mode()==Ui.HOME); 
  // toutes les minutes d'une année type : aucune couleur invalide, contraste suffisant
  double worst=99; for(int d=1;d<366;d+=7) for(int m=0;m<1440;m+=5){ Light l=new Light(); l.set(0,d,m/60.0,d>85&&d<300?1:0); double k=contrast(l.slab,l.slabText); worst=Math.min(worst,k); worst=Math.min(worst,contrast(l.panel,l.panelInk)); for(float f:l.top) t("couleur",f>=0&&f<=1); } System.out.printf("contraste minimal des textes : %.1f:1%n",worst); t("contraste",worst>=7);
  System.out.println(ok+" vérifications réussies, "+ko+" échecs"); }
 static double lum(int c){ double[] v=new double[3]; for(int i=0;i<3;i++){ double x=((c>>(16-8*i))&255)/255.0; v[i]=x<=.03928?x/12.92:Math.pow((x+.055)/1.055,2.4);} return .2126*v[0]+.7152*v[1]+.0722*v[2]; }
 static double contrast(int a,int b){ double x=lum(a),y=lum(b); return (Math.max(x,y)+.05)/(Math.min(x,y)+.05); } }
