package ua.naochno.app.physics.unified;

import java.util.ArrayList;
import java.util.List;
import ua.naochno.app.physics.circuits.CircuitsLab;
import ua.naochno.app.physics.core.Scene;
import ua.naochno.app.physics.core.SceneObject;

/** Projects optical bulbs into the same DC circuit as electrical components. */
public final class CircuitBridge {
  private CircuitBridge() {}
  public static boolean isDevice(SceneObject object) {
    return object.typeId.startsWith("circuits:") || object.typeId.equals("optics:bulb");
  }
  public static boolean isWire(Scene scene, Scene.Connection link) {
    return isDevice(scene.object(link.fromId)) && isDevice(scene.object(link.toId))
        && isPin(link.fromPort) && isPin(link.toPort);
  }
  private static boolean isPin(String pin) { return pin.equals("a") || pin.equals("b"); }
  public static Scene project(Scene unified) {
    Scene circuit = ScenePartition.extract(unified, "circuits");
    List<SceneObject> objects = new ArrayList<>(circuit.objects);
    for (SceneObject object : unified.objects) {
      if (!object.typeId.equals("optics:bulb")) continue;
      SceneObject proxy = CircuitsLab.object(object.id, "lamp", object.x, object.y)
          .transform(object.x, object.y, object.angle).lock(object.locked);
      objects.add(proxy);
    }
    List<Scene.Connection> links = new ArrayList<>();
    for (Scene.Connection link : unified.connections)
      if (isWire(unified, link)) links.add(link);
    return new Scene(objects, links, circuit.state);
  }
  /** Apply a circuit edit without replacing optical objects with their electrical proxies. */
  public static Scene replace(Scene original, Scene circuit) {
    List<SceneObject> nativeObjects = new ArrayList<>();
    Scene modified = original;
    for (SceneObject object : circuit.objects) {
      boolean optical = false;
      try { optical = original.object(object.id).typeId.equals("optics:bulb"); }
      catch (IllegalArgumentException ignored) { }
      if (!optical) nativeObjects.add(object);
      else {
        SceneObject lamp = modified.object(object.id);
        modified = modified.replace(lamp.transform(object.x, object.y, object.angle).lock(object.locked));
      }
    }
    // Cross-module wires are installed in a single pass below, after object changes.
    Scene nativeScene = new Scene(nativeObjects, new ArrayList<>(), circuit.state);
    Scene changed = ScenePartition.replace(modified, "circuits", nativeScene);
    List<Scene.Connection> links = new ArrayList<>();
    for (Scene.Connection link : changed.connections)
      if (!isWire(changed, link)) links.add(link);
    links.addAll(circuit.connections);
    return new Scene(changed.objects, links, changed.state);
  }
}
