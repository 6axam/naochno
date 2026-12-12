package ua.naochno.app.physics.unified;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import ua.naochno.app.physics.core.Scene;
import ua.naochno.app.physics.core.SceneObject;

/** Converts namespaced objects and state to the native representation of a laboratory. */
public final class ScenePartition {
  private ScenePartition() {}

  public static String type(String lab, String nativeType) {
    if (lab.isEmpty() || nativeType.isEmpty() || lab.indexOf(':') >= 0 || nativeType.indexOf(':') >= 0)
      throw new IllegalArgumentException("Invalid laboratory or object type");
    return lab + ":" + nativeType;
  }

  public static SceneObject qualify(String lab, SceneObject object) {
    return copy(object, type(lab, object.typeId));
  }

  private static SceneObject copy(SceneObject object, String type) {
    return new SceneObject(object.id, type, object.x, object.y, object.angle, object.locked,
        object.properties);
  }

  public static Scene extract(Scene source, String lab) {
    String prefix = lab + ":";
    List<SceneObject> objects = new ArrayList<>();
    for (SceneObject object : source.objects)
      if (object.typeId.startsWith(prefix))
        objects.add(copy(object, object.typeId.substring(prefix.length())));
    List<Scene.Connection> connections = new ArrayList<>();
    for (Scene.Connection connection : source.connections)
      if (source.object(connection.fromId).typeId.startsWith(prefix)
          && source.object(connection.toId).typeId.startsWith(prefix)
          && !( !lab.equals("circuits") && CircuitBridge.isWire(source, connection)))
        connections.add(connection);
    Map<String, Double> state = new LinkedHashMap<>();
    for (Map.Entry<String, Double> entry : source.state.entrySet())
      if (entry.getKey().startsWith(prefix))
        state.put(entry.getKey().substring(prefix.length()), entry.getValue());
    return new Scene(objects, connections, state);
  }

  /** Replaces only the objects and local state of one module, preserving cross-module links. */
  public static Scene replace(Scene original, String lab, Scene updated) {
    String prefix = lab + ":";
    List<SceneObject> objects = new ArrayList<>();
    for (SceneObject object : original.objects)
      if (!object.typeId.startsWith(prefix)) objects.add(object);
    for (SceneObject object : updated.objects) objects.add(qualify(lab, object));
    Set<String> remaining = new HashSet<>();
    for (SceneObject object : objects) remaining.add(object.id);
    List<Scene.Connection> connections = new ArrayList<>();
    for (Scene.Connection link : original.connections) {
      boolean from = original.object(link.fromId).typeId.startsWith(prefix);
      boolean to = original.object(link.toId).typeId.startsWith(prefix);
      if ((!from || !to || (!lab.equals("circuits") && CircuitBridge.isWire(original, link)))
          && remaining.contains(link.fromId) && remaining.contains(link.toId))
        connections.add(link);
    }
    connections.addAll(updated.connections);
    Map<String, Double> state = new LinkedHashMap<>();
    for (Map.Entry<String, Double> entry : original.state.entrySet())
      if (!entry.getKey().startsWith(prefix)) state.put(entry.getKey(), entry.getValue());
    for (Map.Entry<String, Double> entry : updated.state.entrySet())
      state.put(prefix + entry.getKey(), entry.getValue());
    return new Scene(objects, connections, state);
  }
}
