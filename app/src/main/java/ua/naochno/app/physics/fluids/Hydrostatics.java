package ua.naochno.app.physics.fluids;

import java.util.*;
import ua.naochno.app.physics.core.Numbers;

/** Rectangular tanks, cubic bodies, identical-fluid communicating vessels and an ideal press. */
public final class Hydrostatics {
  private Hydrostatics() {}
  public static double gaugePressure(double density, double g, double depth) {
    if (density <= 0 || g < 0 || depth < 0 || !Numbers.finite(density * g * depth))
      throw new IllegalArgumentException("pressure input");
    return density * g * depth;
  }
  public static double buoyancy(double density, double g, double submergedVolume) {
    return gaugePressure(density, g, submergedVolume);
  }
  public static double floatingFraction(double mass, double volume, double density) {
    if (mass < 0 || volume <= 0 || density <= 0)
      throw new IllegalArgumentException("body input");
    return Math.min(1, mass / (volume * density));
  }
  public static double pressForce(double inputForce, double inputArea, double outputArea) {
    if (inputArea <= 0 || outputArea <= 0)
      throw new IllegalArgumentException("area");
    return inputForce * outputArea / inputArea;
  }
  public static double pressDisplacement(double stroke, double inputArea, double outputArea) {
    if (inputArea <= 0 || outputArea <= 0)
      throw new IllegalArgumentException("area");
    return stroke * inputArea / outputArea;
  }
  public static final class Tank {
    public final double x, y, width, height, depth, volume, density, g;
    public Tank(double x, double y, double width, double height, double depth, double volume,
        double density, double g) {
      if (width <= 0 || height <= 0 || depth <= 0 || volume < 0
          || volume > width * height * depth + 1e-9)
        throw new IllegalArgumentException("tank capacity");
      this.x = x;
      this.y = y;
      this.width = width;
      this.height = height;
      this.depth = depth;
      this.volume = volume;
      this.density = density;
      this.g = g;
    }
    public double area() {
      return width * depth;
    }
    public double bottom() {
      return y + height;
    }
  }
  public static final class Body {
    public final double x, y, mass, volume;
    public Body(double x, double y, double mass, double volume) {
      this.x = x;
      this.y = y;
      this.mass = mass;
      this.volume = volume;
    }
    public double side() {
      return Math.cbrt(volume);
    }
  }
  public static double immersedVolume(Body b, double level, double bottom) {
    double side = b.side();
    double immersed =
        Math.max(0, Math.min(b.y + side / 2, bottom) - Math.max(b.y - side / 2, level));
    return b.volume * Math.min(1, immersed / side);
  }
  public static double level(Tank tank, List<Body> bodies) {
    double lo = tank.y, hi = tank.bottom();
    for (int i = 0; i < 64; i++) {
      double level = (lo + hi) / 2, displaced = 0;
      for (Body b : bodies)
        if (b.x >= tank.x && b.x <= tank.x + tank.width)
          displaced += immersedVolume(b, level, tank.bottom());
      double liquid = tank.area() * (tank.bottom() - level) - displaced;
      if (liquid > tank.volume)
        lo = level;
      else
        hi = level;
    }
    return (lo + hi) / 2;
  }
  /** Solves a common absolute free surface; total volume is conserved, with dry vessels allowed. */
  public static double[] communicate(List<Tank> tanks) {
    double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY, total = 0, capacity = 0;
    for (Tank t : tanks) {
      lo = Math.min(lo, t.y);
      hi = Math.max(hi, t.bottom());
      total += t.volume;
      capacity += t.area() * t.height;
    }
    if (total > capacity + 1e-9)
      throw new IllegalArgumentException("overflow");
    for (int i = 0; i < 80; i++) {
      double middle = (lo + hi) / 2, volume = 0;
      for (Tank t : tanks)
        volume += t.area() * Math.max(0, Math.min(t.height, t.bottom() - middle));
      if (volume > total)
        lo = middle;
      else
        hi = middle;
    }
    double[] volumes = new double[tanks.size()];
    double surface = (lo + hi) / 2;
    for (int i = 0; i < tanks.size(); i++) {
      Tank t = tanks.get(i);
      volumes[i] = t.area() * Math.max(0, Math.min(t.height, t.bottom() - surface));
    }
    return volumes;
  }
  public static double equilibriumY(Tank tank, Body b, double surface) {
    double side = b.side(), fraction = floatingFraction(b.mass, b.volume, tank.density);
    if (fraction >= 1)
      return tank.bottom() - side / 2;
    return surface + side * (fraction - .5);
  }
}
