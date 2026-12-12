package ua.naochno.app.physics.circuits;

import java.util.*;
import ua.naochno.app.physics.core.Scene;
import ua.naochno.app.physics.core.SceneObject;

/** Marks wires connected directly to a source pole, including through a closed switch. */
public final class WirePolarity {
  public enum Pole { POSITIVE, NEGATIVE, UNDETERMINED }
  private WirePolarity() {}
  private static String root(Map<String, String> parents, String value) {
    if (!parents.containsKey(value)) parents.put(value, value);
    String parent = parents.get(value);
    if (!parent.equals(value)) parents.put(value, root(parents, parent));
    return parents.get(value);
  }
  private static void join(Map<String, String> parents, String a, String b) {
    parents.put(root(parents, a), root(parents, b));
  }
  private static String pin(String id, String port) { return id + ":" + port; }
  public static Map<String, Pole> classify(Scene scene) {
    Map<String, String> parents = new HashMap<>();
    for (Scene.Connection link : scene.connections)
      join(parents, pin(link.fromId, link.fromPort), pin(link.toId, link.toPort));
    for (SceneObject object : scene.objects)
      if (object.typeId.equals("switch") && Boolean.TRUE.equals(object.properties.get("closed")))
        join(parents, pin(object.id, "a"), pin(object.id, "b"));
    Map<String, Integer> poles = new HashMap<>();
    for (SceneObject object : scene.objects) if (object.typeId.equals("source")) {
      double voltage = object.number("voltage");
      if (voltage == 0) continue;
      String positive = root(parents, pin(object.id, voltage > 0 ? "a" : "b"));
      String negative = root(parents, pin(object.id, voltage > 0 ? "b" : "a"));
      poles.put(positive, poles.getOrDefault(positive, 0) | 1);
      poles.put(negative, poles.getOrDefault(negative, 0) | 2);
    }
    Map<String, Pole> result = new HashMap<>();
    for (Scene.Connection link : scene.connections) {
      int value = poles.getOrDefault(root(parents, pin(link.fromId, link.fromPort)), 0);
      result.put(link.id, value == 1 ? Pole.POSITIVE : value == 2 ? Pole.NEGATIVE : Pole.UNDETERMINED);
    }
    return result;
  }
}
