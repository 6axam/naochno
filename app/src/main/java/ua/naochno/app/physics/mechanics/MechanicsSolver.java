package ua.naochno.app.physics.mechanics;

import java.util.*;
import ua.naochno.app.physics.core.Numbers;

/** Translation-only rigid discs with finite support segments and anchored damped springs. */
public final class MechanicsSolver {
  public static final class Body {
    public final String id;
    public double x, y, vx, vy, mass, radius, restitution, friction, fx, fy, g;
    public boolean fixed;
    private double previousX, previousY;
    public Body(String id, double x, double y, double mass, double radius) {
      if (mass <= 0 || radius <= 0 || !Numbers.finite(mass) || !Numbers.finite(radius))
        throw new IllegalArgumentException("mass/radius");
      this.id = id;
      this.x = x;
      this.y = y;
      this.previousX = x;
      this.previousY = y;
      this.mass = mass;
      this.radius = radius;
    }
    public double kinetic() {
      return .5 * mass * (vx * vx + vy * vy);
    }
  }
  public static final class Plane {
    public final double x, y, length, angle, friction;
    public Plane(double x, double y, double length, double angle, double friction) {
      this.x = x;
      this.y = y;
      this.length = length;
      this.angle = angle;
      this.friction = friction;
    }
  }
  public static final class Spring {
    public final String bodyId;
    public final double x, y, k, rest, damping;
    public Spring(String bodyId, double x, double y, double k, double rest, double damping) {
      this.bodyId = bodyId;
      this.x = x;
      this.y = y;
      this.k = k;
      this.rest = rest;
      this.damping = damping;
    }
  }
  private MechanicsSolver() {}
  public static double springForce(double k, double extension) {
    return -k * extension;
  }
  public static void step(List<Body> bodies, List<Plane> planes, List<Spring> springs, double dt) {
    if (!Numbers.finite(dt) || dt < 0 || dt > .1 || bodies.size() > 64)
      throw new IllegalArgumentException("step/resource limit");
    final int maxSubsteps = 512;
    long workPerStep = 3L * bodies.size() * (bodies.size() - 1) / 2
        + 3L * bodies.size() * planes.size() + 1L * bodies.size() * (springs.size() + 1);
    int budget = (int) Math.min(maxSubsteps, Math.max(1, 150000L / Math.max(1, workPerStep)));
    double[] forceX = new double[bodies.size()], forceY = new double[bodies.size()];
    double remaining = dt;
    int performed = 0;
    while (remaining > 1e-12) {
      double h = Math.min(.002, remaining), minimumRadius = Double.POSITIVE_INFINITY;
      for (int i = 0; i < bodies.size(); i++) {
        Body b = bodies.get(i);
        if (b.mass <= 0 || b.radius <= 0
            || !Numbers.finite(b.mass + b.radius + b.x + b.y + b.vx + b.vy))
          throw new IllegalArgumentException("Некоректний стан механічного тіла");
        minimumRadius = Math.min(minimumRadius, b.radius);
        if (b.fixed) {
          forceX[i] = forceY[i] = 0;
          continue;
        }
        double fx = b.fx, fy = b.fy + b.mass * b.g;
        for (Spring spring : springs)
          if (spring.bodyId.equals(b.id)) {
            double dx = b.x - spring.x, dy = b.y - spring.y, length = Math.hypot(dx, dy);
            if (length > 1e-9) {
              double radial = (b.vx * dx + b.vy * dy) / length;
              double force = -spring.k * (length - spring.rest) - spring.damping * radial;
              fx += force * dx / length;
              fy += force * dy / length;
            }
          }
        if (!Numbers.finite(fx) || !Numbers.finite(fy))
          throw new IllegalArgumentException("Завелика сила або жорсткість пружини");
        forceX[i] = fx;
        forceY[i] = fy;
      }
      if (bodies.size() > 1) {
        // The actual semi-implicit translation is bounded by |v|h+|a|h².
        // Recompute spring and external accelerations before every substep.
        double maximumTravel = minimumRadius * .25;
        for (int i = 0; i < bodies.size(); i++) {
          Body b = bodies.get(i);
          if (b.fixed)
            continue;
          double speed = Math.hypot(b.vx, b.vy),
                 acceleration = Math.hypot(forceX[i], forceY[i]) / b.mass;
          if (!Numbers.finite(acceleration))
            throw new IllegalArgumentException("Завелике прискорення тіла");
          if (acceleration > 0)
            h = Math.min(h,
                2 * maximumTravel
                    / (Math.hypot(speed, 2 * Math.sqrt(acceleration * maximumTravel)) + speed));
          else if (speed > 0)
            h = Math.min(h, maximumTravel / speed);
        }
      }
      if (!(h > 0) || !Numbers.finite(h) || Math.ceil(remaining / h - 1e-9) > budget - performed)
        throw new IllegalArgumentException("Завеликий рух для безпечного кроку: зменшіть "
                                           + "швидкість/силу/жорсткість або збільште радіус тіла");
      for (int i = 0; i < bodies.size(); i++) {
        Body b = bodies.get(i);
        b.previousX = b.x;
        b.previousY = b.y;
        if (b.fixed)
          continue;
        b.vx += forceX[i] / b.mass * h;
        b.vy += forceY[i] / b.mass * h;
        b.x += b.vx * h;
        b.y += b.vy * h;
      }
      for (int iteration = 0; iteration < 3; iteration++) {
        for (Body b : bodies)
          if (!b.fixed)
            for (Plane p : planes) contact(b, p, h);
        for (int i = 0; i < bodies.size(); i++)
          for (int j = i + 1; j < bodies.size(); j++) collide(bodies.get(i), bodies.get(j));
      }
      for (Body b : bodies)
        if (!Numbers.finite(b.x) || !Numbers.finite(b.y) || !Numbers.finite(b.vx)
            || !Numbers.finite(b.vy))
          throw new IllegalStateException("Non-finite dynamics");
      remaining -= h;
      performed++;
    }
  }
  private static void contact(Body b, Plane p, double h) {
    double tx = Math.cos(p.angle), ty = Math.sin(p.angle), nx = ty, ny = -tx;
    double distance = (b.x - p.x) * nx + (b.y - p.y) * ny;
    double before = (b.previousX - p.x) * nx + (b.previousY - p.y) * ny;
    // Sweep the centre against the contact offset, so fast bodies cannot skip a thin floor.
    if (before >= b.radius && distance < b.radius) {
      double fraction = (before - b.radius) / (before - distance);
      double cx = b.previousX + (b.x - b.previousX) * fraction,
             cy = b.previousY + (b.y - b.previousY) * fraction;
      double crossing = (cx - p.x) * tx + (cy - p.y) * ty;
      if (crossing >= -b.radius * .25 && crossing <= p.length + b.radius * .25) {
        b.x = cx;
        b.y = cy;
        distance = b.radius;
      }
    }
    double along = (b.x - p.x) * tx + (b.y - p.y) * ty;
    if (along < -b.radius * .25 || along > p.length + b.radius * .25 || distance > b.radius
        || distance < -b.radius * 2)
      return;
    double overlap = b.radius - distance;
    b.x += nx * overlap;
    b.y += ny * overlap;
    double vn = b.vx * nx + b.vy * ny, impulse = 0;
    if (vn < 0) {
      impulse = -(1 + b.restitution) * vn;
      b.vx += impulse * nx;
      b.vy += impulse * ny;
    }
    double vt = b.vx * tx + b.vy * ty, mu = Math.sqrt(b.friction * p.friction);
    double reduce = Math.min(Math.abs(vt), mu * impulse);
    b.vx -= Math.signum(vt) * reduce * tx;
    b.vy -= Math.signum(vt) * reduce * ty;
  }
  public static void collide(Body a, Body b) {
    double dx = b.x - a.x, dy = b.y - a.y, d = Math.hypot(dx, dy), r = a.radius + b.radius;
    if (d >= r)
      return;
    double nx = d > 1e-9 ? dx / d : 1, ny = d > 1e-9 ? dy / d : 0;
    double ia = a.fixed ? 0 : 1 / a.mass, ib = b.fixed ? 0 : 1 / b.mass, total = ia + ib;
    if (total == 0)
      return;
    double correction = (r - d) / total;
    a.x -= nx * correction * ia;
    a.y -= ny * correction * ia;
    b.x += nx * correction * ib;
    b.y += ny * correction * ib;
    double speed = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny;
    if (speed >= 0)
      return;
    double impulse = -(1 + Math.min(a.restitution, b.restitution)) * speed / total;
    a.vx -= impulse * nx * ia;
    a.vy -= impulse * ny * ia;
    b.vx += impulse * nx * ib;
    b.vy += impulse * ny * ib;
  }
}
