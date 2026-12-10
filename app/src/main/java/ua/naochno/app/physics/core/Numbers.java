package ua.naochno.app.physics.core;
/** Java/Android API 23 compatible finite-number guard. */
public final class Numbers {
  private Numbers() {}
  public static boolean finite(double value) {
    return !Double.isNaN(value) && !Double.isInfinite(value);
  }
}
