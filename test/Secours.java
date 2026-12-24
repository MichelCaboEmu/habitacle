import com.habitacle.launcher.*;
public class Secours { public static void main(String[] a) throws Exception { Banc b=new Banc(1280,720); b.demoApps(); b.ui.time(b.cal); b.scene.broken=true; b.shot("secours"); b.scene.broken=false; b.center=null; b.aveo(); b.ui.say("Ta voiture est en place"); b.shot("sans_app"); b.center=b.apps.get(0); b.p.slab=1; b.scene.yaw(142); b.ui.notice=""; b.t+=5000; b.shot("dalle"); 
 long t=System.nanoTime(); for(int i=0;i<20;i++) b.ui.draw(new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(1280,720,null))); System.out.println("ok"); } }
