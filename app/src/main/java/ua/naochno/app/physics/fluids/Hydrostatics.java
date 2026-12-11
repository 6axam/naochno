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
  /** Compatibility overload for empty vessels. */
  public static double[] communicate(List<Tank> tanks) {
    return communicate(tanks, Collections.emptyList());
  }
  /** Open vessels share one free surface, accounting for body displacement at current positions. */
  public static double[] communicate(List<Tank> tanks, List<Body> bodies) {
    double[] result = new double[tanks.size()];
    if (tanks.isEmpty())
      return result;
    Tank reference = tanks.get(0);
    double lo = Double.NEGATIVE_INFINITY, hi = Double.NEGATIVE_INFINITY, total = 0;
    for (int i = 0; i < tanks.size(); i++) {
      Tank tank = tanks.get(i);
      if (Math.abs(tank.density - reference.density) > .01 || Math.abs(tank.g - reference.g) > 1e-9)
        throw new IllegalArgumentException("Сполучені посудини потребують однакових ρ та g");
      result[i] = tank.volume;
      total += tank.volume;
      // Surface cannot be above any open rim: overflow is outside this model.
      lo = Math.max(lo, tank.y);
      hi = Math.max(hi, tank.bottom());
    }
    if (reference.g == 0)
      return result;
    double capacity = 0;
    for (Tank tank : tanks) capacity += liquidAtSurface(tank, bodies, lo);
    if (total > capacity + 1e-9)
      throw new IllegalArgumentException(
          "Спільний рівень спричиняє перелив: зменшіть об’єм або підніміть край посудини");
    for (int iteration = 0; iteration < 80; iteration++) {
      double surface = (lo + hi) / 2, volume = 0;
      for (Tank tank : tanks) volume += liquidAtSurface(tank, bodies, surface);
      if (volume > total)
        lo = surface;
      else
        hi = surface;
    }
    double surface = (lo + hi) / 2;
    for (int i = 0; i < tanks.size(); i++)
      result[i] = liquidAtSurface(tanks.get(i), bodies, surface);
    return result;
  }
  private static double liquidAtSurface(Tank tank, List<Body> bodies, double surface) {
    double level = Math.max(tank.y, Math.min(tank.bottom(), surface));
    double volume = tank.area() * (tank.bottom() - level);
    for (Body body : bodies)
      if (body.x >= tank.x && body.x <= tank.x + tank.width)
        volume -= immersedVolume(body, level, tank.bottom());
    return Math.max(0, volume);
  }
  public static double equilibriumY(Tank tank, Body b, double surface) {
    double side = b.side(), fraction = floatingFraction(b.mass, b.volume, tank.density);
    if (fraction >= 1)
      return tank.bottom() - side / 2;
    return surface + side * (fraction - .5);
  }
}
