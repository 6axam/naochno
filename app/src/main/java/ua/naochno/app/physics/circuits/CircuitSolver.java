package ua.naochno.app.physics.circuits;

import java.util.*;
import ua.naochno.app.physics.core.*;

/** Modified nodal DC analysis. Topology comes only from identified pins and explicit wires. */
public final class CircuitSolver {
  public static final class Reading {
    public final double voltage, current, power;
    Reading(double u, double i) {
      voltage = u;
      current = i;
      power = u * i;
    }
  }
  public static final class Result {
    public final Map<String, Reading> readings = new LinkedHashMap<>();
    public final Map<String, Double> potentials = new LinkedHashMap<>();
    public final List<String> diagnostics = new ArrayList<>();
    public boolean valid = true;
  }
  private static final class Union {
    final Map<String, String> parent = new LinkedHashMap<>();
    String find(String a) {
      if (!parent.containsKey(a))
        parent.put(a, a);
      String p = parent.get(a);
      if (!p.equals(a)) {
        p = find(p);
        parent.put(a, p);
      }
      return p;
    }
    void join(String a, String b) {
      parent.put(find(a), find(b));
    }
  }
  public static String pin(String id, String port) {
    return id + ":" + port;
  }
  public static boolean onePin(SceneObject o) {
    return o.typeId.equals("junction") || o.typeId.equals("ground");
  }
  public static double resistance(SceneObject o) {
    if (o.typeId.equals("switch"))
      return (Boolean) o.properties.get("closed") ? o.number("resistance")
                                                  : Double.POSITIVE_INFINITY;
    if (o.typeId.equals("capacitor"))
      return Double.POSITIVE_INFINITY;
    return o.number("resistance");
  }
  private static boolean source(SceneObject o) {
    return o.typeId.equals("source");
  }
  private static boolean conducting(SceneObject o) {
    return source(o) || !onePin(o) && !Double.isInfinite(resistance(o));
  }
  public Result solve(Scene scene) {
    Result result = new Result();
    Union nets = new Union();
    for (SceneObject o : scene.objects) {
      nets.find(pin(o.id, "a"));
      if (!onePin(o))
        nets.find(pin(o.id, "b"));
    }
    for (Scene.Connection c : scene.connections)
      nets.join(pin(c.fromId, c.fromPort), pin(c.toId, c.toPort));
    Union islands = new Union();
    for (String p : nets.parent.keySet()) islands.find(nets.find(p));
    for (SceneObject o : scene.objects)
      if (conducting(o))
        islands.join(nets.find(pin(o.id, "a")), nets.find(pin(o.id, "b")));
    Map<String, List<SceneObject>> groups = new LinkedHashMap<>();
    for (SceneObject o : scene.objects) {
      String k = islands.find(nets.find(pin(o.id, "a")));
      if (!groups.containsKey(k))
        groups.put(k, new ArrayList<>());
      groups.get(k).add(o);
    }
    for (List<SceneObject> objects : groups.values()) solveIsland(objects, nets, result);
    if (groups.size() > 1)
      result.diagnostics.add(
          "Незалежні підмережі: " + groups.size() + "; кожна має власний відлік потенціалу.");
    return result;
  }
  private void solveIsland(List<SceneObject> objects, Union nets, Result result) {
    LinkedHashSet<String> nodeSet = new LinkedHashSet<>();
    List<SceneObject> sources = new ArrayList<>();
    String ground = null;
    for (SceneObject o : objects) {
      String a = nets.find(pin(o.id, "a"));
      nodeSet.add(a);
      if (!onePin(o) && conducting(o))
        nodeSet.add(nets.find(pin(o.id, "b")));
      if (o.typeId.equals("ground"))
        ground = a;
      if (source(o))
        sources.add(o);
    }
    // Open branches may bridge independent islands. They carry zero current, so omitted foreign
    // nodes are harmless.
    String reference = ground == null ? nodeSet.iterator().next() : ground;
    if (ground == null && !sources.isEmpty())
      result.diagnostics.add(
          "Плаваюча підмережа: напруги відносно довільного нуля; різниці потенціалів визначені.");
    Map<String, Integer> index = new LinkedHashMap<>();
    for (String n : nodeSet)
      if (!n.equals(reference))
        index.put(n, index.size());
    int nodeCount = index.size(), n = nodeCount + sources.size();
    double[][] a = new double[n][n];
    double[] b = new double[n];
    for (SceneObject o : objects) {
      if (onePin(o) || source(o))
        continue;
      double r = resistance(o);
      if (Double.isInfinite(r))
        continue;
      int i = node(index, nets.find(pin(o.id, "a"))), j = node(index, nets.find(pin(o.id, "b")));
      stampG(a, i, j, 1 / r);
    }
    for (int k = 0; k < sources.size(); k++) {
      SceneObject o = sources.get(k);
      int i = node(index, nets.find(pin(o.id, "a"))), j = node(index, nets.find(pin(o.id, "b"))),
          z = nodeCount + k;
      if (i >= 0) {
        a[i][z] += 1;
        a[z][i] += 1;
      }
      if (j >= 0) {
        a[j][z] -= 1;
        a[z][j] -= 1;
      }
      a[z][z] -= o.number("internal");
      b[z] = o.number("voltage");
    }
    double[] x = gaussian(a, b);
    if (x == null) {
      result.valid = false;
      result.diagnostics.add("Несумісні ідеальні джерела або коротке замикання ідеального джерела. "
          + "Додайте внутрішній опір / перевірте проводи.");
      for (SceneObject o : objects) result.readings.put(o.id, new Reading(0, 0));
      return;
    }
    for (String net : nodeSet) {
      int i = node(index, net);
      double v = i < 0 ? 0 : x[i];
      result.potentials.put(net, v);
    }
    for (SceneObject o : objects) {
      double u = voltage(index, x, nets.find(pin(o.id, "a")))
          - (onePin(o) ? 0 : voltage(index, x, nets.find(pin(o.id, "b"))));
      double current = 0;
      if (source(o))
        current = x[nodeCount + sources.indexOf(o)];
      else if (!onePin(o)) {
        double r = resistance(o);
        if (!Double.isInfinite(r))
          current = u / r;
      }
      result.readings.put(o.id, new Reading(u, current));
      if (source(o) && Math.abs(current) > 10)
        result.diagnostics.add("Великий струм джерела: можливе коротке замикання.");
    }
  }
  private static int node(Map<String, Integer> index, String net) {
    Integer i = index.get(net);
    return i == null ? -1 : i;
  }
  private static double voltage(Map<String, Integer> index, double[] x, String net) {
    int i = node(index, net);
    return i < 0 ? 0 : x[i];
  }
  private static void stampG(double[][] a, int i, int j, double g) {
    if (i >= 0)
      a[i][i] += g;
    if (j >= 0)
      a[j][j] += g;
    if (i >= 0 && j >= 0) {
      a[i][j] -= g;
      a[j][i] -= g;
    }
  }
  static double[] gaussian(double[][] input, double[] rhs) {
    int n = rhs.length;
    if (n == 0)
      return new double[0];
    double[][] a = new double[n][n + 1];
    for (int i = 0; i < n; i++) {
      System.arraycopy(input[i], 0, a[i], 0, n);
      a[i][n] = rhs[i];
    }
    for (int k = 0; k < n; k++) {
      int pivot = k;
      for (int i = k + 1; i < n; i++)
        if (Math.abs(a[i][k]) > Math.abs(a[pivot][k]))
          pivot = i;
      if (Math.abs(a[pivot][k]) < 1e-14)
        return null;
      double[] temp = a[k];
      a[k] = a[pivot];
      a[pivot] = temp;
      double scale = a[k][k];
      for (int j = k; j <= n; j++) a[k][j] /= scale;
      for (int i = 0; i < n; i++)
        if (i != k) {
          double factor = a[i][k];
          for (int j = k; j <= n; j++) a[i][j] -= factor * a[k][j];
        }
    }
    double[] x = new double[n];
    for (int i = 0; i < n; i++) {
      x[i] = a[i][n];
      if (!Numbers.finite(x[i]))
        return null;
    }
    return x;
  }
}
