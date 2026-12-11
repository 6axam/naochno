package ua.naochno.app.physics.fluids;
/** Exact three-segment route used to draw the pipe below two vessel ports. */
public final class LinkGeometry {
  private LinkGeometry() {}
  public static boolean pipeHit(double x, double y, double ax, double ay, double bx, double by,
      double drop, double tolerance) {
    double bottom = Math.max(ay, by) + drop;
    return segment(x, y, ax, ay, ax, bottom, tolerance)
        || segment(x, y, ax, bottom, bx, bottom, tolerance)
        || segment(x, y, bx, bottom, bx, by, tolerance);
  }
  private static boolean segment(
      double x, double y, double ax, double ay, double bx, double by, double tolerance) {
    double dx = bx - ax, dy = by - ay, length = dx * dx + dy * dy;
    double t = length == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / length));
    return Math.hypot(x - ax - t * dx, y - ay - t * dy) <= tolerance;
  }
}
