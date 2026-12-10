package ua.naochno.app.physics.core;

import java.util.*;

/** Immutable transform uses metres, radians, and a downward-positive scene y axis. */
public final class SceneObject {
  public final String id, typeId;
  public final double x, y, angle;
  public final boolean locked;
  public final Map<String, Object> properties;
  public SceneObject(String id, String typeId, double x, double y, double angle, boolean locked,
      Map<String, Object> properties) {
    if (id == null || id.isEmpty() || typeId == null || typeId.isEmpty() || !Numbers.finite(x)
        || !Numbers.finite(y) || !Numbers.finite(angle) || Math.abs(x) > 10000
        || Math.abs(y) > 10000)
      throw new IllegalArgumentException("Invalid object transform");
    this.id = id;
    this.typeId = typeId;
    this.x = x;
    this.y = y;
    this.angle = angle;
    this.locked = locked;
    for (Object value : properties.values())
      if (!(value instanceof Boolean)
          && (!(value instanceof Number) || !Numbers.finite(((Number) value).doubleValue())))
        throw new IllegalArgumentException("Invalid property value");
    Map<String, Object> copy = new LinkedHashMap<>();
    for (Map.Entry<String, Object> entry : properties.entrySet())
      copy.put(entry.getKey(),
          entry.getValue() instanceof Number ? ((Number) entry.getValue()).doubleValue()
                                             : entry.getValue());
    this.properties = Collections.unmodifiableMap(copy);
  }
  public double number(String id) {
    return ((Number) properties.get(id)).doubleValue();
  }
  public SceneObject transform(double x, double y, double angle) {
    return new SceneObject(id, typeId, x, y, angle, locked, properties);
  }
  public SceneObject property(String name, Object value) {
    Map<String, Object> next = new LinkedHashMap<>(properties);
    next.put(name, value);
    return new SceneObject(id, typeId, x, y, angle, locked, next);
  }
  public SceneObject lock(boolean value) {
    return new SceneObject(id, typeId, x, y, angle, value, properties);
  }
}
