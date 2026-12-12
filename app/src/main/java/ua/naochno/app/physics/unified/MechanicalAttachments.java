package ua.naochno.app.physics.unified;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import ua.naochno.app.physics.core.Scene;
import ua.naochno.app.physics.core.SceneObject;
import ua.naochno.app.physics.mechanics.MechanicsLab;
import ua.naochno.app.physics.optics.OpticsSolver;

/** Explicit cross-laboratory spring and rigid mounting links for the shared scene. */
public final class MechanicalAttachments {
  public static final String SPRING_PORT = "anchor", CENTRE_PORT = "centre", MOUNT_PORT = "mount";
  private static final String MECHANICS = "mechanics:", VELOCITY = "attachment.velocity.";
  private MechanicalAttachments() {}

  private static boolean mechanicalBody(SceneObject object) {
    return object.typeId.equals(MECHANICS + "block") || object.typeId.equals(MECHANICS + "disc")
        || object.typeId.equals(MECHANICS + "bar") || object.typeId.equals(MECHANICS + "weight");
  }
  private static boolean external(SceneObject object) {
    return !object.typeId.startsWith(MECHANICS);
  }
  public static boolean isAttachment(Scene.Connection link) {
    return (SPRING_PORT.equals(link.fromPort) && CENTRE_PORT.equals(link.toPort))
        || (MOUNT_PORT.equals(link.fromPort) && MOUNT_PORT.equals(link.toPort));
  }
  private static boolean springLink(Scene scene, Scene.Connection link) {
    return SPRING_PORT.equals(link.fromPort) && CENTRE_PORT.equals(link.toPort)
        && scene.object(link.fromId).typeId.equals(MECHANICS + "spring")
        && external(scene.object(link.toId));
  }
  private static boolean mountLink(Scene scene, Scene.Connection link) {
    return MOUNT_PORT.equals(link.fromPort) && MOUNT_PORT.equals(link.toPort)
        && mechanicalBody(scene.object(link.fromId)) && external(scene.object(link.toId));
  }
  /** Reject ambiguous constraints; several springs may pull the same free object. */
  public static void validate(Scene scene) {
    Set<String> springTargets = new HashSet<>(), mounts = new HashSet<>();
    Set<List<String>> pairs = new HashSet<>();
    for (Scene.Connection link : scene.connections) {
      if (springLink(scene, link)) {
        if (!pairs.add(java.util.Arrays.asList(link.fromId, link.toId)))
          throw new IllegalArgumentException("Ця пружина вже з’єднана з об’єктом");
        springTargets.add(link.toId);
      }
      else if (mountLink(scene, link)) {
        if (!mounts.add(link.toId))
          throw new IllegalArgumentException("Об’єкт уже має механічне кріплення");
      } else if (isAttachment(link)
          && (external(scene.object(link.fromId)) || external(scene.object(link.toId)))) {
        throw new IllegalArgumentException("Несумісні точки механічного з’єднання");
      }
    }
    for (String id : mounts)
      if (springTargets.contains(id))
        throw new IllegalArgumentException("Об’єкт не можна одночасно закріпити та підвісити");
  }

  /** Visible end of a spring at an optical object's outline; motion still uses its centre. */
  public static double[] visibleSpringEnd(SceneObject spring, SceneObject target) {
    String type = target.typeId;
    double[][] points;
    if (type.equals("optics:prism") || type.equals("optics:plate")) {
      points = OpticsSolver.vertices(new SceneObject(target.id, type.substring(7), target.x,
          target.y, target.angle, target.locked, target.properties));
    } else if (type.startsWith("optics:") && target.properties.containsKey("aperture")) {
      double half = target.number("aperture") / 2;
      double dx = -Math.sin(target.angle) * half, dy = Math.cos(target.angle) * half;
      points = new double[][] {{target.x - dx, target.y - dy}, {target.x + dx, target.y + dy}};
    } else return new double[] {target.x, target.y};
    double best = Double.POSITIVE_INFINITY, bx = target.x, by = target.y;
    int edges = points.length == 2 ? 1 : points.length;
    for (int i = 0; i < edges; i++) {
      double[] a = points[i], b = points[(i + 1) % points.length];
      double dx = b[0] - a[0], dy = b[1] - a[1], length = dx * dx + dy * dy;
      double t = length == 0 ? 0 : Math.max(0, Math.min(1,
          ((spring.x - a[0]) * dx + (spring.y - a[1]) * dy) / length));
      double x = a[0] + t * dx, y = a[1] + t * dy;
      double distance = Math.hypot(spring.x - x, spring.y - y);
      if (distance < best) { best = distance; bx = x; by = y; }
    }
    return new double[] {bx, by};
  }

  /**
   * Create a mechanical scene for one step. A spring-mounted external device uses a
   * 1 kg translational body; its velocity is retained in the mechanical scene state.
   */
  public static Scene project(Scene scene) {
    validate(scene);
    Scene nativeScene = ScenePartition.extract(scene, "mechanics");
    List<SceneObject> objects = new ArrayList<>(nativeScene.objects);
    List<Scene.Connection> connections = new ArrayList<>(nativeScene.connections);
    Set<String> made = new HashSet<>();
    for (Scene.Connection link : scene.connections) {
      if (!springLink(scene, link)) continue;
      SceneObject target = scene.object(link.toId);
      if (made.add(target.id)) {
        SceneObject proxy = MechanicsLab.object("weight", target.id, target.x, target.y)
            .transform(target.x, target.y, target.angle)
            .lock(target.locked)
            .property("vx", velocity(nativeScene, target.id, "vx"))
            .property("vy", velocity(nativeScene, target.id, "vy"));
        objects.add(proxy);
      }
      connections.add(link);
    }
    return new Scene(objects, connections, nativeScene.state);
  }
  private static double velocity(Scene scene, String id, String axis) {
    Double value = scene.state.get(VELOCITY + id + "." + axis);
    return value == null ? 0 : value;
  }

  /** Apply a stepped mechanical scene, moving external devices along with their mounts. */
  public static Scene merge(Scene original, Scene stepped) {
    validate(original);
    Set<String> proxies = new HashSet<>();
    for (Scene.Connection link : original.connections)
      if (springLink(original, link)) proxies.add(link.toId);
    List<SceneObject> nativeObjects = new ArrayList<>();
    Map<String, SceneObject> movedProxies = new HashMap<>();
    Map<String, Double> nativeState = new java.util.LinkedHashMap<>(stepped.state);
    java.util.Iterator<String> keys = nativeState.keySet().iterator();
    while (keys.hasNext())
      if (keys.next().startsWith(VELOCITY)) keys.remove();
    for (SceneObject object : stepped.objects) {
      if (proxies.contains(object.id)) {
        movedProxies.put(object.id, object);
        nativeState.put(VELOCITY + object.id + ".vx", object.number("vx"));
        nativeState.put(VELOCITY + object.id + ".vy", object.number("vy"));
      } else nativeObjects.add(object);
    }
    List<Scene.Connection> nativeLinks = new ArrayList<>();
    for (Scene.Connection link : stepped.connections)
      if (!proxies.contains(link.fromId) && !proxies.contains(link.toId)) nativeLinks.add(link);
    Scene result = ScenePartition.replace(original, "mechanics",
        new Scene(nativeObjects, nativeLinks, nativeState));
    for (SceneObject proxy : movedProxies.values()) {
      SceneObject target = result.object(proxy.id);
      result = result.replace(target.transform(proxy.x, proxy.y, proxy.angle));
    }
    return followMounts(original, result);
  }

  /** Preserve rigid mounts during direct moves as well as simulation steps. */
  public static Scene followMounts(Scene before, Scene after) {
    Scene result = after;
    for (Scene.Connection link : before.connections) {
      if (!mountLink(before, link)) continue;
      boolean stillConnected = false;
      for (Scene.Connection current : result.connections)
        if (current.id.equals(link.id)) stillConnected = true;
      if (!stillConnected) continue;
      SceneObject oldBody = before.object(link.fromId), body = result.object(link.fromId);
      SceneObject target = result.object(link.toId);
      SceneObject oldTarget = before.object(link.toId);
      if (target.x != oldTarget.x || target.y != oldTarget.y || target.angle != oldTarget.angle)
        continue;
      double delta = body.angle - oldBody.angle, cos = Math.cos(delta), sin = Math.sin(delta);
      double dx = target.x - oldBody.x, dy = target.y - oldBody.y;
      result = result.replace(target.transform(body.x + cos * dx - sin * dy,
          body.y + sin * dx + cos * dy, target.angle + delta));
    }
    return result;
  }
}
