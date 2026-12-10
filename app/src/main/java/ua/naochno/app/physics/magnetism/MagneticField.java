package ua.naochno.app.physics.magnetism;

import java.util.*;
import ua.naochno.app.physics.core.*;

/** Quasistatic SI field sources; dipoles valid outside their finite display body. */
public final class MagneticField {
  public static final double MU0 = 4e-7 * Math.PI, CUTOFF = .025;
  private static final class Filament {
    String id;
    double x, y, z, dx, dy, dz, weight;
  }
  private final Scene scene;
  private final List<Filament> filaments = new ArrayList<>();
  public MagneticField(Scene scene) {
    this.scene = scene;
    for (SceneObject o : scene.objects)
      if (o.typeId.equals("loop") || o.typeId.equals("solenoid")) {
        int layers = o.typeId.equals("solenoid") ? 8 : 1, segments = 32;
        double nx = Math.cos(o.angle), ny = Math.sin(o.angle), ux = -ny, uy = nx,
               r = o.number("radius"),
               length = o.typeId.equals("solenoid") ? o.number("length") : 0;
        for (int layer = 0; layer < layers; layer++)
          for (int i = 0; i < segments; i++) {
            double t = (i + .5) * 2 * Math.PI / segments,
                   z = layers == 1 ? 0 : ((layer + .5) / layers - .5) * length;
            Filament f = new Filament();
            f.id = o.id;
            f.x = o.x + nx * z + r * Math.cos(t) * ux;
            f.y = o.y + ny * z + r * Math.cos(t) * uy;
            f.z = r * Math.sin(t);
            double dt = 2 * Math.PI / segments;
            f.dx = -r * Math.sin(t) * ux * dt;
            f.dy = -r * Math.sin(t) * uy * dt;
            f.dz = r * Math.cos(t) * dt;
            f.weight = MU0 / (4 * Math.PI) * o.number("current") * o.number("turns") / layers;
            filaments.add(f);
          }
      }
  }
  public void sample(double x, double y, String exclude, double[] out) {
    sample3D(x, y, 0, exclude, out);
  }
  public void sample3D(double x, double y, double z, String exclude, double[] out) {
    out[0] = out[1] = out[2] = 0;
    for (int i = 0; i < scene.objects.size(); i++) {
      SceneObject o = scene.objects.get(i);
      if (o.id.equals(exclude))
        continue;
      double dx = x - o.x, dy = y - o.y;
      if (o.typeId.equals("magnet")) {
        double r = Math.max(.12, Math.sqrt(dx * dx + dy * dy + z * z)),
               sign = (Boolean) o.properties.get("reversed") ? -1 : 1,
               m = o.number("moment") * sign, mx = m * Math.cos(o.angle),
               my = m * Math.sin(o.angle), dot = mx * dx + my * dy,
               f = MU0 / (4 * Math.PI) / (r * r * r), r2 = r * r;
        out[0] += f * (3 * dot * dx / r2 - mx);
        out[1] += f * (3 * dot * dy / r2 - my);
        out[2] += f * 3 * dot * z / r2;
      } else if (o.typeId.equals("wire")) {
        double r2 = Math.max(CUTOFF * CUTOFF, dx * dx + dy * dy),
               f = MU0 * o.number("current") / (2 * Math.PI * r2);
        out[0] -= f * dy;
        out[1] += f * dx;
      }
    }
    for (int i = 0; i < filaments.size(); i++) {
      Filament f = filaments.get(i);
      if (f.id.equals(exclude))
        continue;
      double x1 = x - f.x, y1 = y - f.y, z1 = z - f.z,
             r2 = Math.max(CUTOFF * CUTOFF, x1 * x1 + y1 * y1 + z1 * z1),
             factor = f.weight / (r2 * Math.sqrt(r2));
      out[0] += factor * (f.dy * z1 - f.dz * y1);
      out[1] += factor * (f.dz * x1 - f.dx * z1);
      out[2] += factor * (f.dx * y1 - f.dy * x1);
    }
  }
  /** Analytic check for loop/finite solenoid axis; positive z follows coil normal. */
  public static boolean sameSources(Scene a, Scene b) {
    if (a == null || b == null)
      return false;
    int i = 0, j = 0;
    while (true) {
      while (i < a.objects.size() && !isSource(a.objects.get(i))) i++;
      while (j < b.objects.size() && !isSource(b.objects.get(j))) j++;
      if (i == a.objects.size() || j == b.objects.size())
        return i == a.objects.size() && j == b.objects.size();
      if (a.objects.get(i) != b.objects.get(j))
        return false;
      i++;
      j++;
    }
  }
  public static boolean isSource(SceneObject o) {
    return o.typeId.equals("magnet") || o.typeId.equals("wire") || o.typeId.equals("loop")
        || o.typeId.equals("solenoid");
  }
  public static double axisField(
      double current, double turns, double radius, double length, double z) {
    if (length == 0)
      return MU0 * turns * current * radius * radius / (2 * Math.pow(radius * radius + z * z, 1.5));
    double a = z + length / 2, b = z - length / 2;
    return MU0 * turns * current / (2 * length)
        * (a / Math.sqrt(radius * radius + a * a) - b / Math.sqrt(radius * radius + b * b));
  }
  public double flux(SceneObject pickup) {
    double nx = Math.cos(pickup.angle), ny = Math.sin(pickup.angle), ux = -ny, uy = nx,
           radius = pickup.number("radius"), sum = 0;
    double[] b = new double[3];
    int radial = 4, angular = 12;
    for (int r = 0; r < radial; r++)
      for (int a = 0; a < angular; a++) {
        double radiusAt = radius * Math.sqrt((r + .5) / radial),
               theta = 2 * Math.PI * (a + .5) / angular;
        sample3D(pickup.x + radiusAt * Math.cos(theta) * ux,
            pickup.y + radiusAt * Math.cos(theta) * uy, radiusAt * Math.sin(theta), pickup.id, b);
        sum += b[0] * nx + b[1] * ny;
      }
    return sum / (radial * angular) * Math.PI * radius * radius;
  }
  public static double faraday(double turns, double previousFlux, double nextFlux, double dt) {
    if (!(dt > 0) || !Numbers.finite(dt))
      throw new IllegalArgumentException("Потрібен додатний dt");
    return -turns * (nextFlux - previousFlux) / dt;
  }
}
