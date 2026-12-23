import com.habitacle.launcher.*; import java.util.*;
public class Aveo { static Banc b; static void h(int H){ b.cal.set(Calendar.HOUR_OF_DAY,H); b.cal.set(Calendar.MINUTE,7); b.ui.time(b.cal); }
 public static void main(String[] a) throws Exception { b=new Banc(1280,720); b.demoApps(); b.scene.mesh(Banc.car(Banc.A+"aveo_detail.bin"),Banc.car(Banc.A+"aveo_leger.bin"));
  h(21); b.shot("a_nuit"); b.scene.yaw(8); b.shot("a_face"); b.scene.yaw(205); b.shot("a_arriere"); b.scene.yaw(90); h(12); b.shot("a_profil"); b.scene.yaw(33); h(17); b.shot("a_soir"); b.scene.snapDive(1f); h(12); b.shot("a_bord"); b.scene.snapDive(0); b.ui.go(Ui.SETTINGS); b.shot("a_reg"); b.ui.go(Ui.HOME);
  // en mouvement : version légère, puis retour à la version détaillée
  b.scene.instant=false; b.scene.more=new Runnable(){ public void run(){ n++; } }; b.scene.onSlow=new Runnable(){ public void run(){ System.out.println("allègement automatique déclenché"); } }; do { n=0; b.frame(); } while(n>0); n=0; for(int i=0;i<30;i++) b.frame(); System.out.println("au repos, images redemandées sur 30 : "+n);
  b.scene.fling(90); int k=0; do { n=0; b.frame(); k++; if(k==3) b.shot("a_mouv"); } while(n>0&&k<400); System.out.println("mouvement : "+k+" images puis arrêt"); b.scene.yaw(33); } static int n; }
