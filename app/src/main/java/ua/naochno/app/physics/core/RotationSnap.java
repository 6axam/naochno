package ua.naochno.app.physics.core;

/** Optional absolute 22.5-degree rotation increments. */
public final class RotationSnap {
  private RotationSnap() {}
  public static double apply(double angle, boolean enabled) {
    double step = Math.PI / 8;
    return enabled ? Math.round(angle / step) * step : angle;
  }
}
