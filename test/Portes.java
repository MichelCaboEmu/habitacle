import com.habitacle.launcher.*; import java.util.*;
/** Apprentissage des portes face à des boîtiers simulés : chacun parle à sa façon, avec du bruit autour. */
public class Portes { static int ok, ko; static void t(String n, boolean v){ if(v) ok++; else { ko++; System.out.println("ECHEC "+n); } }
 static final int[] ORDRE={1,2,3,4,5,6,0}; static long T; static Random R;
 interface Boitier { void dit(Can c, int etat, boolean change); }
 static byte[] b(int... v){ byte[] o=new byte[v.length]; for(int i=0;i<v.length;i++) o[i]=(byte)v[i]; return o; }
 static byte[] raise(int cmd,int... p){ byte[] o=new byte[p.length+4]; o[0]=0x2E; o[1]=(byte)cmd; o[2]=(byte)p.length; int s=cmd+p.length; for(int i=0;i<p.length;i++){ o[i+3]=(byte)p[i]; s+=p[i]; } o[o.length-1]=(byte)(~s&255); return o; }
 static byte[] hiworld(int h1,int h2,int cmd,int... p){ byte[] o=new byte[p.length+5]; o[0]=(byte)h1; o[1]=(byte)h2; o[2]=(byte)p.length; o[3]=(byte)cmd; int s=cmd+p.length; for(int i=0;i<p.length;i++){ o[i+4]=(byte)p[i]; s+=p[i]; } o[o.length-1]=(byte)(s-1); return o; }
 static byte[] fd(int type,int... p){ byte[] o=new byte[p.length+4]; o[0]=(byte)0xFD; o[1]=(byte)(p.length+3); o[2]=(byte)type; int s=p.length+3+type; for(int i=0;i<p.length;i++){ o[i+3]=(byte)p[i]; s+=p[i]; } o[o.length-1]=(byte)s; return o; }
 static int n(int e,int... bits){ int v=0; for(int i=0;i<bits.length;i++) if(bits[i]>=0&&(e>>i&1)==1) v|=1<<bits[i]; return v; }
 /** joue une ouverture ou une fermeture pendant `ms`, un pas toutes les 50 ms */
 static void vit(Can c, Boitier x, int e, int ms){ boolean first=true; for(int k=0;k<ms;k+=50){ T+=50; x.dit(c,e,first); first=false; c.tick(T); } }
 static Can apprend(String nom, Boitier x, int transmis, int attente){ Can c=new Can(); vit(c,x,0,1000); c.prepare(); vit(c,x,0,500); c.begin(T); vit(c,x,0,5500); t(nom+" : prêt",c.step==Can.OPEN);
  for(int p:ORDRE){ t(nom+" : bonne pièce "+p,c.piece==p&&c.step==Can.OPEN); vit(c,x,0,attente); if((transmis>>p&1)==0){ vit(c,x,1<<p,3000); vit(c,x,0,1500); if(c.piece==p&&c.step<Can.NOTED) c.skip(T); else { t(nom+" : pièce muette "+p,false); } continue; }
   vit(c,x,1<<p,2600); t(nom+" : ouverture vue "+p,c.step==Can.CLOSE&&c.piece==p); vit(c,x,0,1700); t(nom+" : fermeture vue "+p,c.step==Can.NOTED||c.piece!=p||c.step==Can.DONE); vit(c,x,0,1000); }
  t(nom+" : fini",c.step==Can.DONE); c.stop(); return c; }
 static void verifie(String nom, Can c, Boitier x, int transmis){ Can d=new Can(); d.load(c.save()); t(nom+" : mémoire",d.save().equals(c.save())); for(int e=0;e<128;e+=e<8?1:5){ if((e&~transmis)!=0) continue; vit(d,x,e,300); t(nom+" : état "+e+" lu "+(d.state()&127),(d.state()&127)==e); } vit(d,x,0,300); }
 public static void main(String[] a){
  int G=a.length>0?Integer.parseInt(a[0]):6; for(int graine=1;graine<=G;graine++){ R=new Random(graine); final Random r=R;
   // Raise : portes répétées sans arrêt, compteur et régime bruyants, « une porte ouverte » en plus
   Boitier un=(c,e,ch)->{ byte[] p=raise(0x24,n(e,-1,7,6,5,4,3,2)|((e&30)!=0?1:0),0); c.raw("m",p,p.length,T); p=raise(0x7D,r.nextInt(256),r.nextInt(256)); c.raw("m",p,p.length,T); p=raise(0x26,(e&1)*8,0,0x40); c.raw("m",p,p.length,T); };
   Can c=apprend("raise",un,127,900); t("raise : toutes",c.known()==7&&c.needsFrames()); verifie("raise",c,un,127);
   // Hiworld : ne parle qu'aux changements, trames coupées en deux paquets, capot jamais transmis
   int sans=127&~(1<<6); Boitier deux=(c2,e,ch)->{ if(ch&&T>1200||r.nextInt(40)==0&&T>1e12){ byte[] p=hiworld(0x5A,0xA5,0x12,0,0,n(e,-1,7,6,5,4,3),e&1); byte[] g=Arrays.copyOf(p,5),h=Arrays.copyOfRange(p,5,p.length); c2.raw("m",g,g.length,T); c2.raw("m",h,h.length,T+4); } if(r.nextInt(9)==0){ byte[] q=hiworld(0x5A,0xA5,0x32,r.nextInt(256),r.nextInt(4)); c2.raw("m",q,q.length,T+9); } };
   T=2000; Can c2=apprend("hiworld",deux,sans,700); t("hiworld : six",c2.known()==6&&!c2.knows(6)); verifie("hiworld",c2,deux,sans);
   // FD, et valeur inversée (0 = ouvert)
   Boitier trois=(c3,e,ch)->{ byte[] p=fd(0x30,~n(e,-1,0,1,2,3,4,5)&0x3F,r.nextInt(2)==0?7:7,e&1); c3.raw("m",p,p.length,T); }; Can c3=apprend("fd inversé",trois,127,300); t("fd : toutes",c3.known()==7); verifie("fd inversé",c3,trois,127);
   // diffusions d'Android : un nombre par porte, marche arrière annoncée à part
   Boitier quatre=(c4,e,ch)->{ if(ch){ for(int i=1;i<5;i++) c4.feed("a:doordata/porte"+i,b(0,0,0,e>>i&1),T); c4.reverse((e&1)==1,T); } if(r.nextInt(3)==0) c4.feed("a:regime/x",b(0,0,r.nextInt(9),r.nextInt(256)),T); }; Can c4=apprend("diffusions",quatre,31,400); t("diffusions : cinq, sans trames",c4.known()==5&&!c4.needsFrames()); verifie("diffusions",c4,quatre,31);
   // un seul signal pour toutes les portes
   Boitier cinq=(c5,e,ch)->{ byte[] p=raise(0x41,(e&30)!=0?1:0); c5.raw("m",p,p.length,T); }; Can c5=apprend("une porte",cinq,30,400); vit(c5,cinq,4,300); t("une porte : "+c5.state(),c5.state()==1<<Can.UNE&&Can.tell(c5.state())[0].equals("Une porte")); vit(c5,cinq,0,300); t("une porte refermée",c5.state()==0);
   // un clignotant ou un bouton ne doit pas passer pour une porte
   Boitier six=(c6,e,ch)->{ byte[] p=raise(0x24,n(e,-1,7,6,5,4,3,2),(T/50)%30<4?16:0); c6.raw("m",p,p.length,T); }; Can c6=apprend("bouton",six,126,2000); t("bouton : six",c6.known()==6); verifie("bouton",c6,six,126);
   // boîtier muet
   Boitier rien=(c7,e,ch)->{}; Can c7=apprend("muet",rien,0,300); t("muet",c7.known()==0&&c7.state()==0&&c7.save().length()==0);
  }
  // octets quelconques : jamais d'exception, mémoire bornée
  Can z=new Can(); R=new Random(7); z.prepare(); z.begin(0); for(int i=0;i<200000;i++){ byte[] q=new byte[R.nextInt(40)]; R.nextBytes(q); if(q.length>1&&R.nextBoolean()) q[0]=(byte)new int[]{0x2E,0x5A,0xAA,0xFD}[R.nextInt(4)]; z.raw("x"+R.nextInt(3),q,R.nextInt(45),i*(R.nextInt(5)==0?90:7)); z.tick(i*7L); if(z.step==Can.DONE){ z.prepare(); z.begin(i*7L); } } t("bruit pur",z.total>0); z.load("1 x 1 a\n9 3 1 b\n2 9999 1 c\nabc\n\n3 12 0 #2E 24"); t("mémoire abîmée",z.known()==1&&z.knows(3)); z.load(""); t("mémoire vide",z.known()==0);
  z.reverse(true,1000); t("recul",z.state()==1&&!z.expire(60000)&&z.expire(200000)&&z.state()==0); 
  String[][] w={{"2","Porte conducteur","ouverte"},{"6","2 portes","ouvertes"},{"32","Coffre","ouvert"},{"64","Capot","ouvert"},{"96","Coffre et capot","ouverts"},{"34","1 porte et coffre","ouverts"},{"126","4 portes, coffre et capot","ouverts"},{"66","1 porte et capot","ouverts"},{"3","Marche arrière",""},{"128","Une porte","ouverte"}}; for(String[] k:w){ String[] g=Can.tell(Integer.parseInt(k[0])); t("texte "+k[0]+" : "+g[0]+" "+g[1],g[0].equals(k[1])&&g[1].equals(k[2])); } t("rien à dire",Can.tell(0)==null);
  System.out.println(ok+" vérifications réussies, "+ko+" échecs"); } }
