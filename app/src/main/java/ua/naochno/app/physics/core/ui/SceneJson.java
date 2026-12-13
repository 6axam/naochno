package ua.naochno.app.physics.core.ui;

import java.util.*;
import org.json.*;
import ua.naochno.app.physics.core.*;

/** Shared, versioned persistence envelope. Parsing never mutates the active session. */
public final class SceneJson {
  private SceneJson() {}
  public static String encode(String labId, Scene scene) throws JSONException {
    JSONObject root = new JSONObject().put("version", Scene.SCHEMA_VERSION).put("lab", labId);
    JSONArray objects = new JSONArray(), links = new JSONArray();
    for (SceneObject o : scene.objects)
      objects.put(new JSONObject()
              .put("id", o.id)
              .put("type", o.typeId)
              .put("x", o.x)
              .put("y", o.y)
              .put("angle", o.angle)
              .put("locked", o.locked)
              .put("properties", new JSONObject(o.properties)));
    for (Scene.Connection c : scene.connections)
      links.put(new JSONObject()
              .put("id", c.id)
              .put("from", c.fromId)
              .put("fromPort", c.fromPort)
              .put("to", c.toId)
              .put("toPort", c.toPort));
    return root.put("objects", objects)
        .put("connections", links)
        .put("state", new JSONObject(scene.state))
        .toString();
  }
  public static Scene decode(String labId, String input) throws JSONException {
    if (input == null || input.length() > 1_000_000)
      throw new IllegalArgumentException("Завеликий файл");
    JSONObject root = new JSONObject(input);
    if (root.getInt("version") != Scene.SCHEMA_VERSION || !root.getString("lab").equals(labId))
      throw new IllegalArgumentException("Несумісна версія або лабораторія");
    JSONArray values = root.getJSONArray("objects"), links = root.getJSONArray("connections");
    if (values.length() > Scene.MAX_OBJECTS || links.length() > Scene.MAX_CONNECTIONS)
      throw new IllegalArgumentException("Забагато об’єктів");
    List<SceneObject> objects = new ArrayList<>();
    List<Scene.Connection> connections = new ArrayList<>();
    for (int i = 0; i < values.length(); i++) {
      JSONObject o = values.getJSONObject(i), p = o.getJSONObject("properties");
      Map<String, Object> properties = new LinkedHashMap<>();
      for (Iterator<String> it = p.keys(); it.hasNext();) {
        String key = it.next();
        properties.put(key, p.get(key));
      }
      if ((o.getString("type").equals("optics:obstacle") || (labId.equals("optics") && o.getString("type").equals("obstacle"))) && !properties.containsKey("width")) properties.put("width",.005);
      objects.add(new SceneObject(o.getString("id"), o.getString("type"), o.getDouble("x"),
          o.getDouble("y"), o.getDouble("angle"), o.getBoolean("locked"), properties));
    }
    for (int i = 0; i < links.length(); i++) {
      JSONObject c = links.getJSONObject(i);
      connections.add(new Scene.Connection(c.getString("id"), c.getString("from"),
          c.getString("fromPort"), c.getString("to"), c.getString("toPort")));
    }
    JSONObject s = root.getJSONObject("state");
    Map<String, Double> state = new LinkedHashMap<>();
    for (Iterator<String> it = s.keys(); it.hasNext();) {
      String key = it.next();
      state.put(key, s.getDouble(key));
    }
    return new Scene(objects, connections, state);
  }
}
