import com.habitacle.launcher.*; import java.util.*;
public class Tailles { public static void main(String[] a) throws Exception { int w=Integer.parseInt(a[0]),h=Integer.parseInt(a[1]); Banc b=new Banc(w,h); b.demoApps(); b.aveo(); b.cal.set(Calendar.HOUR_OF_DAY,Integer.parseInt(a[2])); b.ui.time(b.cal); b.shot(w+"x"+h); if(a.length>3){ b.ui.go(Ui.SETTINGS); b.shot(w+"x"+h+"_r"); } } }
