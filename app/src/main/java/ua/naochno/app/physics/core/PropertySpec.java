package ua.naochno.app.physics.core;

/** Values stored in the scene are SI; displayFactor converts SI to the displayed unit. */
public final class PropertySpec {
  public enum ValueType { NUMBER, BOOLEAN }
  public final String id, labelUk, unit;
  public final ValueType valueType;
  public final double min, max, step, displayFactor;
  public final Object defaultValue;
  public final boolean editable;
  public PropertySpec(String id, String labelUk, String unit, double min, double max,
      double defaultValue, double step, double displayFactor, boolean editable) {
    if (!Numbers.finite(min) || !Numbers.finite(max) || min > max || !Numbers.finite(step)
        || step <= 0 || !Numbers.finite(displayFactor) || displayFactor <= 0)
      throw new IllegalArgumentException("Invalid property range");
    this.id = id;
    this.labelUk = labelUk;
    this.unit = unit;
    this.min = min;
    this.max = max;
    this.step = step;
    this.displayFactor = displayFactor;
    this.editable = editable;
    valueType = ValueType.NUMBER;
    this.defaultValue = validate(defaultValue);
  }
  public PropertySpec(String id, String labelUk, boolean defaultValue) {
    this.id = id;
    this.labelUk = labelUk;
    unit = "";
    min = 0;
    max = 1;
    step = 1;
    displayFactor = 1;
    valueType = ValueType.BOOLEAN;
    this.defaultValue = defaultValue;
    editable = true;
  }
  public Object validate(Object value) {
    if (valueType == ValueType.BOOLEAN) {
      if (!(value instanceof Boolean))
        throw new IllegalArgumentException("Потрібне логічне значення");
      return value;
    }
    if (!(value instanceof Number))
      throw new IllegalArgumentException("Потрібне число");
    double number = ((Number) value).doubleValue();
    if (!Numbers.finite(number) || number < min || number > max)
      throw new IllegalArgumentException("Значення поза діапазоном");
    return number;
  }
  public double parseDisplay(String input) {
    return (Double) validate(Double.parseDouble(input.trim().replace(',', '.')) / displayFactor);
  }
}
