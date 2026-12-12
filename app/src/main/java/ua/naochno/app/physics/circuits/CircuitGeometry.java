package ua.naochno.app.physics.circuits;
import java.util.*;
import ua.naochno.app.physics.core.*;

/** Wire geometry is independent of the stable electrical netlist. */
public final class CircuitGeometry {
  private CircuitGeometry() {}
  public static double[] pin(SceneObject o, String port) {
    double offset = CircuitSolver.onePin(o) ? 0 : (port.equals("a") ? -.01 : .01);
    boolean light = o.typeId.equals("lamp") || o.typeId.equals("laser") || o.typeId.equals("flashlight");
    if (light) return new double[] {o.x, o.y + offset};
    double dx = offset, dy = 0;
    return new double[] {o.x + dx * Math.cos(o.angle) - dy * Math.sin(o.angle),
        o.y + dx * Math.sin(o.angle) + dy * Math.cos(o.angle)};
  }
  public static double snap(double x) {
    return Math.rint(x / .005) * .005;
  }
  public static String nearPin(Scene scene, double x, double y, double tolerance) {
    String hit = null;
    double nearest = tolerance * tolerance;
    for (SceneObject o : scene.objects)
      for (String p : CircuitSolver.onePin(o) ? new String[] {"a"} : new String[] {"a", "b"}) {
        double[] v = pin(o, p);
        double d = (x - v[0]) * (x - v[0]) + (y - v[1]) * (y - v[1]);
        if (d < nearest) {
          nearest = d;
          hit = o.id + ":" + p;
        }
      }
    return hit;
  }
  public static double[][] route(Scene scene, Scene.Connection c) {
    double[] a = pin(scene.object(c.fromId), c.fromPort), b = pin(scene.object(c.toId), c.toPort);
    List<double[]> points = new ArrayList<>();
    points.add(a);
    int count =
        (int) (double) (scene.state.containsKey(c.id + ".count") ? scene.state.get(c.id + ".count")
                                                                 : 0d);
    count = Math.max(0, Math.min(32, count));
    if (count > 0) {
      for (int i = 0; i < count; i++) {
        String key = c.id + "." + i;
        if (scene.state.containsKey(key + "x") && scene.state.containsKey(key + "y"))
          points.add(new double[] {scene.state.get(key + "x"), scene.state.get(key + "y")});
      }
    } else if (Math.abs(a[1] - b[1]) < 1e-8) {
      double offset = snap(a[1] + (c.fromPort.equals("a") ? -.015 : .015));
      points.add(new double[] {a[0], offset});
      points.add(new double[] {b[0], offset});
    } else if (Math.abs(a[1] - b[1]) > 1e-8) {
      double mid = snap((a[0] + b[0]) * .5);
      points.add(new double[] {mid, a[1]});
      points.add(new double[] {mid, b[1]});
    }
    points.add(b);
    // Every adjacent pair is made orthogonal, even after a component moves/rotates.
    List<double[]> orthogonal = new ArrayList<>();
    orthogonal.add(points.get(0));
    for (int i = 1; i < points.size(); i++) {
      double[] prev = orthogonal.get(orthogonal.size() - 1), next = points.get(i);
      if (Math.abs(prev[0] - next[0]) > 1e-8 && Math.abs(prev[1] - next[1]) > 1e-8)
        orthogonal.add(new double[] {next[0], prev[1]});
      orthogonal.add(next);
    }
    return orthogonal.toArray(new double[0][]);
  }
  public static String nearWire(Scene scene, double x, double y, double tolerance) {
    for (Scene.Connection c : scene.connections) {
      double[][] pts = route(scene, c);
      for (int i = 1; i < pts.length; i++)
        if (distance(x, y, pts[i - 1], pts[i]) < tolerance)
          return c.id;
    }
    return null;
  }
  private static double distance(double x, double y, double[] a, double[] b) {
    double dx = b[0] - a[0], dy = b[1] - a[1], s = dx * dx + dy * dy,
           t = s == 0 ? 0 : Math.max(0, Math.min(1, ((x - a[0]) * dx + (y - a[1]) * dy) / s));
    return Math.hypot(x - a[0] - t * dx, y - a[1] - t * dy);
  }
  public static Scene connect(Scene scene, String start, String end, List<double[]> corners) {
    int i = start.lastIndexOf(':'), j = end.lastIndexOf(':');
    if (i < 0 || j < 0 || start.equals(end))
      return scene;
    if (scene.object(start.substring(0, i)).locked || scene.object(end.substring(0, j)).locked)
      throw new IllegalArgumentException("Вивід заблоковано");
    String id = "w" + UUID.randomUUID();
    Scene linked = CircuitsLab.wire(scene, id, start.substring(0, i), start.substring(i + 1),
        end.substring(0, j), end.substring(j + 1));
    Map<String, Double> state = new LinkedHashMap<>(linked.state);
    state.put(id + ".count", (double) corners.size());
    for (int n = 0; n < corners.size(); n++) {
      state.put(id + "." + n + "x", snap(corners.get(n)[0]));
      state.put(id + "." + n + "y", snap(corners.get(n)[1]));
    }
    return new Scene(linked.objects, linked.connections, state);
  }
  public static Scene removeWire(Scene scene, String id) {
    List<Scene.Connection> links = new ArrayList<>();
    for (Scene.Connection c : scene.connections)
      if (!c.id.equals(id))
        links.add(c);
    Map<String, Double> state = new LinkedHashMap<>();
    for (Map.Entry<String, Double> e : scene.state.entrySet())
      if (!e.getKey().startsWith(id + "."))
        state.put(e.getKey(), e.getValue());
    return new Scene(scene.objects, links, state);
  }
  public static Scene split(Scene scene, String wireId, double x, double y) {
    Scene.Connection old = null;
    for (Scene.Connection c : scene.connections)
      if (c.id.equals(wireId))
        old = c;
    if (old == null)
      return scene;
    String id = "J" + UUID.randomUUID();
    Scene next =
        removeWire(scene, wireId).add(CircuitsLab.object(id, "junction", snap(x), snap(y)));
    next = CircuitsLab.wire(next, wireId + "a", old.fromId, old.fromPort, id, "a");
    return CircuitsLab.wire(next, wireId + "b", id, "a", old.toId, old.toPort);
  }
}
