package ua.naochno.app.physics.core;

import java.util.*;

/**
 * Module state remains module-owned; connections are identified endpoints, never a universal
 * solver.
 */
public final class Scene {
  public static final int SCHEMA_VERSION = 1, MAX_OBJECTS = 150, MAX_CONNECTIONS = 600;
  public static final class Connection {
    public final String id, fromId, fromPort, toId, toPort;
    public Connection(String id, String fromId, String fromPort, String toId, String toPort) {
      this.id = id;
      this.fromId = fromId;
      this.fromPort = fromPort;
      this.toId = toId;
      this.toPort = toPort;
    }
  }
  public final List<SceneObject> objects;
  public final List<Connection> connections;
  public final Map<String, Double> state;
  public Scene(List<SceneObject> objects, List<Connection> connections, Map<String, Double> state) {
    if (objects.size() > MAX_OBJECTS || connections.size() > MAX_CONNECTIONS)
      throw new IllegalArgumentException("Забагато об’єктів або зв’язків");
    Set<String> ids = new HashSet<>();
    for (SceneObject object : objects)
      if (!ids.add(object.id))
        throw new IllegalArgumentException("Duplicate object ID");
    Set<String> links = new HashSet<>();
    for (Connection c : connections)
      if (c.id == null || c.id.isEmpty() || !links.add(c.id) || !ids.contains(c.fromId)
          || !ids.contains(c.toId))
        throw new IllegalArgumentException("Invalid connection");
    for (Double value : state.values())
      if (value == null || !Numbers.finite(value))
        throw new IllegalArgumentException("Invalid state");
    this.objects = Collections.unmodifiableList(new ArrayList<>(objects));
    this.connections = Collections.unmodifiableList(new ArrayList<>(connections));
    this.state = Collections.unmodifiableMap(new LinkedHashMap<>(state));
  }
  public static Scene empty() {
    return new Scene(Collections.emptyList(), Collections.emptyList(), Collections.emptyMap());
  }
  public SceneObject object(String id) {
    for (int index = 0; index < objects.size(); index++) {
      SceneObject object = objects.get(index);
      if (object.id.equals(id))
        return object;
    }
    throw new IllegalArgumentException("Об’єкт не знайдено");
  }
  public Scene replace(SceneObject value) {
    object(value.id);
    List<SceneObject> next = new ArrayList<>(objects);
    for (int i = 0; i < next.size(); i++)
      if (next.get(i).id.equals(value.id))
        next.set(i, value);
    return new Scene(next, connections, state);
  }
  public Scene add(SceneObject value) {
    List<SceneObject> next = new ArrayList<>(objects);
    next.add(value);
    return new Scene(next, connections, state);
  }
  public Scene remove(String id) {
    List<SceneObject> next = new ArrayList<>();
    for (SceneObject o : objects)
      if (!o.id.equals(id))
        next.add(o);
    List<Connection> links = new ArrayList<>();
    for (Connection c : connections)
      if (!c.fromId.equals(id) && !c.toId.equals(id))
        links.add(c);
    return new Scene(next, links, state);
  }
}
