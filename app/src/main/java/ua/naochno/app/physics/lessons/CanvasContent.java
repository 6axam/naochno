package ua.naochno.app.physics.lessons;
import java.util.*;
import ua.naochno.app.physics.core.*;
/** Text and drawn rays travel with a scene and use its existing persistence format. */
public final class CanvasContent {
  private CanvasContent() {}
  public static Scene note(Scene scene,String id,String text,double x,double y) {
    Map<String,Double> s=new LinkedHashMap<>(scene.state); String p="canvas.note."+id+".";
    s.keySet().removeIf(k->k.startsWith(p)); s.put(p+"x",x); s.put(p+"y",y);
    s.put(p+"length",(double)Math.min(1000,text.length()));
    for(int i=0;i<Math.min(1000,text.length());i++) s.put(p+"c"+i,(double)text.charAt(i));
    return new Scene(scene.objects,scene.connections,s);
  }
  public static List<String> notes(Scene scene) {
    List<String> ids=new ArrayList<>();
    for(String key:scene.state.keySet()) if(key.startsWith("canvas.note.") && key.endsWith(".length")) ids.add(key.substring(12,key.length()-7));
    return ids;
  }
  public static String text(Scene scene,String id) {
    String p="canvas.note."+id+"."; int n=(int)(double)scene.state.getOrDefault(p+"length",0d); StringBuilder out=new StringBuilder();
    for(int i=0;i<Math.min(1000,n);i++) out.append((char)(int)(double)scene.state.getOrDefault(p+"c"+i,32d)); return out.toString();
  }
  public static Scene ray(Scene scene,double x1,double y1,double x2,double y2) {
    Map<String,Double>s=new LinkedHashMap<>(scene.state); int n=(int)(double)s.getOrDefault("canvas.rays",0d);
    if(n>=50) return scene;
    String p="canvas.ray."+n+"."; s.put(p+"x1",x1);s.put(p+"y1",y1);s.put(p+"x2",x2);s.put(p+"y2",y2);s.put("canvas.rays",(double)n+1);
    return new Scene(scene.objects,scene.connections,s);
  }
  public static List<double[]> rays(Scene scene) {
    List<double[]>out=new ArrayList<>(); int n=(int)(double)scene.state.getOrDefault("canvas.rays",0d);
    for(int i=0;i<Math.min(n,50);i++) { String p="canvas.ray."+i+"."; out.add(new double[]{scene.state.getOrDefault(p+"x1",0d),scene.state.getOrDefault(p+"y1",0d),scene.state.getOrDefault(p+"x2",0d),scene.state.getOrDefault(p+"y2",0d)}); }return out;
  }
  public static boolean matches(List<double[]> actual,List<double[]> expected,double tolerance) {
    if(actual.size()!=expected.size()) return false;
    boolean[] used=new boolean[actual.size()];
    for(double[] target:expected) { boolean found=false; for(int i=0;i<actual.size();i++) if(!used[i]) {
      double[] r=actual.get(i);
      if(Math.hypot(r[0]-target[0],r[1]-target[1])<=tolerance && Math.hypot(r[2]-target[2],r[3]-target[3])<=tolerance) {used[i]=true;found=true;break;}
    } if(!found)return false; }return true;
  }
}
