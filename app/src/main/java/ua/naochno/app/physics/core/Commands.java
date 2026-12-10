package ua.naochno.app.physics.core;
public final class Commands {
  private Commands() {}
  private static SceneObject editable(Scene scene, String id) {
    SceneObject o = scene.object(id);
    if (o.locked)
      throw new IllegalArgumentException("Об’єкт заблоковано");
    return o;
  }
  public static SceneCommand add(SceneObject object) {
    return scene -> scene.add(object);
  }
  public static SceneCommand move(String id, double x, double y, double angle) {
    return scene -> scene.replace(editable(scene, id).transform(x, y, angle));
  }
  public static SceneCommand property(String id, PropertySpec spec, Object value) {
    if (!spec.editable)
      throw new IllegalArgumentException("Лише для читання");
    Object valid = spec.validate(value);
    return scene -> scene.replace(editable(scene, id).property(spec.id, valid));
  }
  public static SceneCommand remove(String id) {
    return scene -> {
      editable(scene, id);
      return scene.remove(id);
    };
  }
  public static SceneCommand lock(String id, boolean locked) {
    return scene -> scene.replace(scene.object(id).lock(locked));
  }
  public static SceneCommand duplicate(String id, String newId) {
    return duplicate(id, newId, .15);
  }
  public static SceneCommand duplicate(String id, String newId, double offset) {
    return scene -> {
      SceneObject o = editable(scene, id);
      return scene.add(new SceneObject(
          newId, o.typeId, o.x + offset, o.y + offset, o.angle, false, o.properties));
    };
  }
  public static SceneCommand removeConnection(String id) {
    return scene -> {
      java.util.List<Scene.Connection> links = new java.util.ArrayList<>();
      for (Scene.Connection c : scene.connections)
        if (!c.id.equals(id))
          links.add(c);
      return new Scene(scene.objects, links, scene.state);
    };
  }
  public static SceneCommand clear() {
    return scene -> Scene.empty();
  }
}
