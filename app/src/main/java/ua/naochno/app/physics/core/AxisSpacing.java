package ua.naochno.app.physics.core;

/** Coarsen labels by powers of two while keeping them on the requested interval. */
public final class AxisSpacing {
  private AxisSpacing() {}
  public static double visibleInterval(double requested, double pixelsPerMetre, double minimumPixels) {
    if (!(requested > 0) || !(pixelsPerMetre > 0) || !(minimumPixels > 0))
      throw new IllegalArgumentException("Invalid axis spacing");
    double result = requested;
    while (result * pixelsPerMetre < minimumPixels) result *= 2;
    return result;
  }
}
