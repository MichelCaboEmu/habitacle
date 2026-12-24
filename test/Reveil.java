import com.habitacle.launcher.*;
/** Veille et réveil : quand l'animation est-elle due ? Les deux horloges d'Android sont simulées ; la veille profonde n'arrête que la seconde. */
public class Reveil {
 static int ok, bad; static long t, up; static Wake w;
 static void t(String s, boolean v){ if(v) ok++; else { bad++; System.out.println("ÉCHEC : "+s); } }
 static void neuf(){ w=new Wake(); t=up=600000; w.lit(t,up); } static void passe(long ms){ t+=ms; up+=ms; } static void dort(long ms){ t+=ms; up+=20; }
 static void noir(){ w.off(t,up,Wake.DARK); } static void contact(){ w.off(t,up,Wake.KEY); } static boolean on(){ return w.on(t,up); } static boolean joue(){ if(!w.take(t)) return false; w.shown(t); return true; }
 public static void main(String[] q){
  neuf(); t("rien au départ",!w.asleep()&&!w.waiting(t)&&!on()&&!w.take(t)); t("annonce sans veille",!on());
  neuf(); noir(); t("endormi",w.asleep()&&w.how()==Wake.DARK); passe(30000); t("réveil",on()&&!w.asleep()); t("animation due",joue()); t("une seule fois",!joue()); t("l'annonce suivante ne compte pas",!on()&&!joue()); t("30 s d'écran éteint : pas forcément un arrêt",!w.stopped());
  neuf(); noir(); passe(130000); on(); t("deux minutes : un arrêt",w.stopped()); neuf(); contact(); passe(5000); t("contact seul",on()&&w.stopped()&&joue());
  neuf(); noir(); contact(); passe(20000); on(); t("écran et contact : un arrêt",w.stopped()); neuf(); noir(); dort(20000); on(); t("veille profonde : un arrêt",w.stopped()&&joue());
  neuf(); noir(); passe(1000); t("clignement",!on()&&!w.asleep()&&!joue());
  neuf(); noir(); passe(3600000); on(); joue(); passe(20000); contact(); passe(1500); t("coup de démarreur, écran allumé",!on()&&!joue()); passe(1000); noir(); passe(1500); t("coup de démarreur, animation finie",!on()&&!joue());
  neuf(); noir(); passe(3600000); on(); joue(); passe(2500); noir(); passe(1500); t("coup de démarreur, animation coupée : elle recommence",on()&&joue());
  neuf(); noir(); contact(); passe(3600000); on(); passe(300); noir(); t("pas encore jouée : la veille continue",w.asleep()&&!w.waiting(t)); passe(1200); t("et l'animation reste due",on()&&w.stopped()&&joue());
  neuf(); noir(); contact(); passe(3600000); on(); passe(300); contact(); t("contact coupé : on attend",!joue()); passe(1200); t("contact revenu",on()&&joue());
  neuf(); noir(); passe(3600000); on(); passe(16000); t("trop tard",!w.waiting(t)&&!joue()); noir(); passe(1000); t("et la veille d'avant est oubliée",!on());
  neuf(); noir(); passe(3600000); on(); joue(); passe(30000); noir(); passe(5000); t("écran éteint un instant, animation récente",!on()&&!joue()); passe(60000); noir(); passe(5000); t("animation plus ancienne",on()&&joue());
  neuf(); passe(60000); dort(3600000); t("aucune annonce : vue après coup",w.lit(t,up)&&w.stopped()&&joue()&&!w.asleep()); t("puis plus rien",!w.lit(t,up)); passe(59000); t("ni à la minute suivante",!w.lit(t,up));
  neuf(); passe(60000); dort(3600000); t("vue par l'annonce elle-même",on()&&w.stopped()&&joue()); neuf(); contact(); passe(9000); t("contact coupé, écran allumé : pas un réveil",!w.lit(t,up)&&w.asleep()); dort(600000); t("mais la veille profonde, si",w.lit(t,up)&&joue());
  neuf(); long a=t,b=up; passe(4000); dort(28800000); passe(3000); Wake v=w; w=new Wake(); w.restore(a,b,Wake.DARK,t,up); t("appli fermée en veille : elle reprend",w.asleep()&&(w.how()&Wake.DEEP)!=0&&w.lit(t,up)&&w.stopped()&&joue());
  neuf(); a=t; b=up; passe(5000); w=new Wake(); w.restore(a,b,Wake.KEY,t,up); t("fermée contact coupé, écran allumé",w.asleep()&&w.how()==Wake.KEY&&!w.lit(t,up)); passe(20000); t("puis contact mis",on()&&joue()); w.forget(); t("oubli",!w.asleep()&&w.how()==0&&!on());
  neuf(); w=new Wake(); t("première mesure : pas de fausse veille",!w.lit(t+90000,up)); // l'autoradio a déjà dormi avant le lancement
  // toutes les suites possibles d'événements : jamais deux animations pour un réveil, jamais une animation endormi
  java.util.Random r=new java.util.Random(7); int films=0, reveils=0; for(int k=0;k<20000;k++){ neuf(); boolean dormi=false; for(int i=0;i<12;i++){ switch(r.nextInt(6)){ case 0: noir(); dormi=true; break; case 1: contact(); dormi=true; break; case 2: if(on()){ reveils++; if(!dormi) t("réveil sans veille",false); } break; case 3: passe(1+r.nextInt(30000)); break; case 4: if(w.asleep()&&(w.how()&Wake.DARK)!=0) dort(1+r.nextInt(300000)); break; case 5: if(w.lit(t,up)) reveils++; boolean dort=w.asleep(); if(joue()){ films++; if(dort) t("animation endormi",false); if(!dormi) t("animation sans veille",false); dormi=false; } break; } } }
  t("des animations, jamais plus que de réveils",films>1000&&films<=reveils);
  System.out.println("Réveil : "+ok+" vérifications, "+bad+" échec(s), "+films+" animations pour "+reveils+" réveils"); if(bad>0) System.exit(1);
 }
}
