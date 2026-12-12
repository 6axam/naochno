package ua.naochno.app.physics.fluids;

import java.util.ArrayList;
import java.util.List;
import ua.naochno.app.physics.core.Scene;
import ua.naochno.app.physics.core.SceneObject;

/** A branch references an existing pipe but retains vessel endpoints for flow calculations. */
public final class PipeTopology {
  public static final String PIPE = "@pipe:", BRANCH = "branch:";
  private PipeTopology() {}
  public static Scene.Connection find(Scene scene, String id) {
    for (Scene.Connection link : scene.connections) if (link.id.equals(id)) return link;
    return null;
  }
  private static String[] candidates(Scene scene, String selection) {
    if (!selection.startsWith(PIPE)) return new String[] {selection};
    Scene.Connection pipe = find(scene, selection.substring(PIPE.length()));
    if (pipe == null) throw new IllegalArgumentException("Трубу не знайдено");
    return new String[] {pipe.fromId, pipe.toId};
  }
  public static Scene connect(Scene scene, String first, String second, String id) {
    if (first.equals(second)) throw new IllegalArgumentException("Оберіть різні посудини або труби");
    String a = null, b = null;
    for (String left : candidates(scene, first)) {
      for (String right : candidates(scene, second)) if (!left.equals(right)) { a = left; b = right; break; }
      if (a != null) break;
    }
    if (a == null) throw new IllegalArgumentException("Потрібні різні посудини");
    SceneObject left = scene.object(a), right = scene.object(b);
    if (!FluidsLab.isTank(left) || !FluidsLab.isTank(right)) throw new IllegalArgumentException("Потрібні посудини або труби");
    if (Math.abs(left.number("rho") - right.number("rho")) > .01)
      throw new IllegalArgumentException("У сполучених посудинах має бути однакова рідина");
    List<Scene.Connection> links = new ArrayList<>(scene.connections);
    links.add(new Scene.Connection(id, a, first.startsWith(PIPE) ? BRANCH + first.substring(PIPE.length()) : "bottom",
        b, second.startsWith(PIPE) ? BRANCH + second.substring(PIPE.length()) : "bottom"));
    return new Scene(scene.objects, links, scene.state);
  }
}
