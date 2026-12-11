package ua.naochno.app.physics.mechanics;
/** Pure screen-space geometry shared by drawn spring selection tests. */
public final class LinkGeometry {
  private LinkGeometry() {}
  public static boolean springHit(double x, double y, double ax, double ay, double bx, double by,
      double amplitude, double tolerance) {
    double dx = bx - ax, dy = by - ay, len = Math.hypot(dx, dy), lastX = ax, lastY = ay;
    for (int j = 1; j <= 16; j++) {
      double fraction = j / 16.0, offset = j == 16 ? 0 : (j % 2 == 0 ? 1 : -1) * amplitude;
      double nextX = ax + dx * fraction + (len > 0 ? -dy / len * offset : 0),
             nextY = ay + dy * fraction + (len > 0 ? dx / len * offset : 0);
      if (segment(x, y, lastX, lastY, nextX, nextY, tolerance))
        return true;
      lastX = nextX;
      lastY = nextY;
    }
    return false;
  }
  private static boolean segment(
      double x, double y, double ax, double ay, double bx, double by, double tolerance) {
    double dx = bx - ax, dy = by - ay, length = dx * dx + dy * dy;
    double t = length == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / length));
    return Math.hypot(x - ax - t * dx, y - ay - t * dy) <= tolerance;
  }
}
