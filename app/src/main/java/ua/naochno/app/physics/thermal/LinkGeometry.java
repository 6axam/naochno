package ua.naochno.app.physics.thermal;
/** Contact links are selected against their drawn straight screen-space segment. */
public final class LinkGeometry {
  private LinkGeometry() {}
  public static boolean contactHit(
      double x, double y, double ax, double ay, double bx, double by, double tolerance) {
    return segment(x, y, ax, ay, bx, by, tolerance);
  }
  private static boolean segment(
      double x, double y, double ax, double ay, double bx, double by, double tolerance) {
    double dx = bx - ax, dy = by - ay, length = dx * dx + dy * dy;
    double t = length == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / length));
    return Math.hypot(x - ax - t * dx, y - ay - t * dy) <= tolerance;
  }
}
