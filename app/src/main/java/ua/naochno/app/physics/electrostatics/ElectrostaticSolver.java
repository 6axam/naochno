package ua.naochno.app.physics.electrostatics;
import ua.naochno.app.physics.core.*;

/** Superposition of 3D charges sampled in a 2D slice. Finite-radius regularization is explicit. */
public final class ElectrostaticSolver {
  public static final double K = 8.9875517923e9, CUTOFF = .02;
  private ElectrostaticSolver() {}
  public static double epsilon(Scene scene) {
    for (SceneObject o : scene.objects)
      if (o.typeId.equals("dielectric"))
        return o.number("epsilon");
    return 1;
  }
  /** out[0]=Ex, out[1]=Ey, out[2]=V. No test-charge self/feedback contribution. */
  public static void field(Scene scene, double x, double y, String exclude, double[] out) {
    out[0] = out[1] = out[2] = 0;
    double k = K / epsilon(scene);
    for (int i = 0; i < scene.objects.size(); i++) {
      SceneObject o = scene.objects.get(i);
      if (o.id.equals(exclude))
        continue;
      if (o.typeId.equals("positive") || o.typeId.equals("negative")) {
        double dx = x - o.x, dy = y - o.y, r = Math.hypot(dx, dy), q = o.number("charge");
        double distance = Math.max(r, CUTOFF), factor = k * q / (distance * distance * distance);
        out[0] += factor * dx;
        out[1] += factor * dy;
        out[2] += r >= CUTOFF
            ? k * q / r
            : k * q * (3 * CUTOFF * CUTOFF - r * r) / (2 * CUTOFF * CUTOFF * CUTOFF);
      } else if (o.typeId.equals("plates")) {
        double nx = Math.cos(o.angle), ny = Math.sin(o.angle),
               local = (x - o.x) * nx + (y - o.y) * ny, d = o.number("separation"),
               e = o.number("voltage") / d;
        if (Math.abs(local) < d / 2) {
          out[0] += e * nx;
          out[1] += e * ny;
        }
        out[2] -= e * Math.max(-d / 2, Math.min(d / 2, local));
      }
    }
  }
}
