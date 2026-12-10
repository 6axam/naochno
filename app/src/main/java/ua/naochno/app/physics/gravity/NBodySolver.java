package ua.naochno.app.physics.gravity;

import java.util.*;
import ua.naochno.app.physics.core.Numbers;

/** Newtonian point masses outside finite collision radii, integrated with velocity Verlet. */
public final class NBodySolver {
  public static final double G = 6.67430e-11;
  public static final class Body {
    public final String id;
    public final double mass, radius;
    public double x, y, vx, vy;
    public final boolean fixed;
    public Body(String id, double mass, double radius, double x, double y, double vx, double vy,
        boolean fixed) {
      if (mass <= 0 || radius <= 0 || !Numbers.finite(mass) || !Numbers.finite(radius))
        throw new IllegalArgumentException("mass/radius");
      this.id = id;
      this.mass = mass;
      this.radius = radius;
      this.x = x;
      this.y = y;
      this.vx = vx;
      this.vy = vy;
      this.fixed = fixed;
    }
  }
  public enum Result { OK, COLLISION, STEP_TOO_LARGE }
  private NBodySolver() {}
  public static double circularSpeed(double centralMass, double radius) {
    return Math.sqrt(G * centralMass / radius);
  }
  public static double period(double totalMass, double radius) {
    return 2 * Math.PI * Math.sqrt(radius * radius * radius / (G * totalMass));
  }
  public static double force(double m1, double m2, double radius) {
    return G * m1 * m2 / (radius * radius);
  }
  public static Result step(List<Body> bodies, double dt) {
    if (bodies.size() > 24 || !Numbers.finite(dt) || dt < 0)
      throw new IllegalArgumentException("step limit");
    double maxStep = dt;
    for (int i = 0; i < bodies.size(); i++)
      for (int j = i + 1; j < bodies.size(); j++) {
        Body a = bodies.get(i), b = bodies.get(j);
        double r = Math.hypot(b.x - a.x, b.y - a.y);
        if (r <= a.radius + b.radius)
          return Result.COLLISION;
        maxStep = Math.min(maxStep, .015 * Math.sqrt(r * r * r / (G * (a.mass + b.mass))));
      }
    int steps = maxStep <= 0 ? 1 : Math.max(1, (int) Math.ceil(dt / maxStep));
    if (steps > 256)
      return Result.STEP_TOO_LARGE;
    double h = dt / steps;
    double[] acceleration = new double[bodies.size() * 2], next = new double[bodies.size() * 2],
             before = new double[bodies.size() * 2];
    accelerations(bodies, acceleration);
    for (int sub = 0; sub < steps; sub++) {
      for (int i = 0; i < bodies.size(); i++) {
        Body b = bodies.get(i);
        before[i * 2] = b.x;
        before[i * 2 + 1] = b.y;
        if (!b.fixed) {
          b.x += b.vx * h + .5 * acceleration[i * 2] * h * h;
          b.y += b.vy * h + .5 * acceleration[i * 2 + 1] * h * h;
        }
      }
      for (int i = 0; i < bodies.size(); i++)
        for (int j = i + 1; j < bodies.size(); j++) {
          double ox = before[j * 2] - before[i * 2], oy = before[j * 2 + 1] - before[i * 2 + 1];
          double dx = (bodies.get(j).x - bodies.get(i).x) - ox,
                 dy = (bodies.get(j).y - bodies.get(i).y) - oy;
          double length2 = dx * dx + dy * dy,
                 u = length2 > 0 ? Math.max(0, Math.min(1, -(ox * dx + oy * dy) / length2)) : 0;
          if (Math.hypot(ox + u * dx, oy + u * dy) <= bodies.get(i).radius + bodies.get(j).radius)
            return Result.COLLISION;
        }
      accelerations(bodies, next);
      for (int i = 0; i < bodies.size(); i++) {
        Body b = bodies.get(i);
        if (!b.fixed) {
          b.vx += .5 * (acceleration[i * 2] + next[i * 2]) * h;
          b.vy += .5 * (acceleration[i * 2 + 1] + next[i * 2 + 1]) * h;
          if (!Numbers.finite(b.x + b.y + b.vx + b.vy))
            throw new IllegalStateException("Non-finite orbit");
        }
      }
      double[] swap = acceleration;
      acceleration = next;
      next = swap;
    }
    return Result.OK;
  }
  private static void accelerations(List<Body> bodies, double[] out) {
    Arrays.fill(out, 0);
    for (int i = 0; i < bodies.size(); i++)
      for (int j = i + 1; j < bodies.size(); j++) {
        Body a = bodies.get(i), b = bodies.get(j);
        double dx = b.x - a.x, dy = b.y - a.y, r = Math.hypot(dx, dy), factor = G / (r * r * r);
        out[i * 2] += factor * b.mass * dx;
        out[i * 2 + 1] += factor * b.mass * dy;
        out[j * 2] -= factor * a.mass * dx;
        out[j * 2 + 1] -= factor * a.mass * dy;
      }
  }
  public static double energy(List<Body> bodies) {
    double energy = 0;
    for (int i = 0; i < bodies.size(); i++) {
      Body b = bodies.get(i);
      energy += .5 * b.mass * (b.vx * b.vx + b.vy * b.vy);
      for (int j = i + 1; j < bodies.size(); j++) {
        Body other = bodies.get(j);
        energy -= G * b.mass * other.mass
            / Math.max(b.radius + other.radius, Math.hypot(other.x - b.x, other.y - b.y));
      }
    }
    return energy;
  }
  public static double momentumX(List<Body> bodies) {
    double p = 0;
    for (Body b : bodies) p += b.mass * b.vx;
    return p;
  }
  public static double momentumY(List<Body> bodies) {
    double p = 0;
    for (Body b : bodies) p += b.mass * b.vy;
    return p;
  }
}
