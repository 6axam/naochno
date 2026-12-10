package ua.naochno.app.physics.core;
public final class Measurement {
  public final String label, unit;
  public final double value;
  public Measurement(String label, double value, String unit) {
    if (!Numbers.finite(value))
      throw new IllegalArgumentException("Non-finite measurement");
    this.label = label;
    this.value = value;
    this.unit = unit;
  }
}
