import com.habitacle.launcher.*; import com.sun.net.httpserver.*; import java.io.*; import java.net.*; import java.nio.file.*; import java.security.*;
public class MiseAJour { static int ok, ko; static byte[] apk=new byte[300000]; static String json; static int status=200; static boolean cut;
 static void t(String n, boolean v){ if(v) ok++; else { ko++; System.out.println("ECHEC "+n); } }
 static String sha(byte[] b) throws Exception { StringBuilder s=new StringBuilder(); for(byte x:MessageDigest.getInstance("SHA-256").digest(b)) s.append(String.format("%02x",x)); return s.toString(); }
 static String fiche(int code,String f,String h,long n){ return "{\"versionCode\":"+code+",\"versionName\":\"1.3\",\"fichier\":\""+f+"\",\"sha256\":\""+h+"\",\"taille\":"+n+"}"; }
 static String err(String base,int v){ try{ Update.check(base,v); return null; }catch(IOException e){ return String.valueOf(e.getMessage()); } }
 public static void main(String[] a) throws Exception { new java.util.Random(1).nextBytes(apk); HttpServer s=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  s.createContext("/version.json",x->{ byte[] b=json.getBytes("UTF-8"); x.sendResponseHeaders(status,b.length); x.getResponseBody().write(b); x.close(); });
  s.createContext("/Habitacle.apk",x->{ x.sendResponseHeaders(200,0); x.getResponseBody().write(apk,0,cut?1000:apk.length); x.close(); }); s.start(); String base="http://127.0.0.1:"+s.getAddress().getPort()+"/"; File f=File.createTempFile("maj",".apk");
  json=fiche(4,"Habitacle.apk",sha(apk),apk.length); Update u=Update.check(base,3); t("version plus récente trouvée",u!=null&&u.code==4&&u.name.equals("1.3")); t("même version ignorée",Update.check(base,4)==null); t("version plus ancienne ignorée",Update.check(base,5)==null); t("poids",u.weight().equals("0,3 Mo"));
  int[] last={-1}; u.download(base,f,p->{ t("progression croissante",p>last[0]); last[0]=p; }); t("fichier identique",java.util.Arrays.equals(Files.readAllBytes(f.toPath()),apk)); t("progression jusqu'à 100",last[0]==100);
  cut=true; try{ u.download(base,f,p->{}); t("coupure détectée",false); }catch(IOException e){ t("coupure détectée",!f.exists()); } cut=false;
  json=fiche(4,"Habitacle.apk",sha(new byte[1]),apk.length); try{ Update.check(base,3).download(base,f,p->{}); t("empreinte fausse refusée",false); }catch(IOException e){ t("empreinte fausse refusée",!f.exists()); }
  json=fiche(4,"Habitacle.apk",sha(apk),1000); try{ Update.check(base,3).download(base,f,p->{}); t("fichier trop long refusé",false); }catch(IOException e){ t("fichier trop long refusé",!f.exists()); }
  json=fiche(4,"../x.apk",sha(apk),9); t("chemin refusé",err(base,3)!=null); json="<html>"; t("fiche illisible",err(base,3).contains("invalide")); json=fiche(4,"Habitacle.apk",sha(apk),9); status=404; t("rien de publié",err(base,3).contains("Aucune")); status=503; t("serveur en panne",err(base,3).contains("503"));
  t("canal stable",Update.base("com.habitacle.launcher").endsWith("/habitacle/main/publication/")); t("canal expérimental",Update.base("com.habitacle.launcher.experimental").endsWith("/habitacle/experimental/publication-experimentale/"));
  if(a.length>0){ Update p=Update.parse(new String(Files.readAllBytes(Paths.get(a[0],"version.json")),"UTF-8")); byte[] b=Files.readAllBytes(Paths.get(a[0],p.file)); t("publication cohérente",b.length==p.size&&sha(b).equals(p.sha256)); }
  s.stop(0); System.out.println(ok+" vérifications réussies, "+ko+" échecs"); } }
