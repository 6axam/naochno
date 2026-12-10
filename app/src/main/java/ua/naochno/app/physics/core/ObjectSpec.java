package ua.naochno.app.physics.core;

import java.util.*;

public final class ObjectSpec {
  public enum Capability { MOVE, ROTATE, DUPLICATE, LOCK }
  public final String typeId, labelUk, category, symbol, description, synonyms;
  public final List<PropertySpec> properties;
  public final Set<Capability> capabilities;
  public ObjectSpec(String typeId, String labelUk, String category, String symbol,
      String description, String synonyms, List<PropertySpec> properties,
      Set<Capability> capabilities) {
    this.typeId = typeId;
    this.labelUk = labelUk;
    this.category = category;
    this.symbol = symbol;
    this.description = description;
    this.synonyms = synonyms;
    this.properties = Collections.unmodifiableList(new ArrayList<>(properties));
    this.capabilities = Collections.unmodifiableSet(new HashSet<>(capabilities));
  }
  public PropertySpec property(String id) {
    for (PropertySpec property : properties)
      if (property.id.equals(id))
        return property;
    throw new IllegalArgumentException("Невідома властивість: " + id);
  }
  public Map<String, Object> defaults() {
    Map<String, Object> values = new LinkedHashMap<>();
    for (PropertySpec property : properties) values.put(property.id, property.defaultValue);
    return values;
  }
}
