package ua.naochno.app.physics.thermal;

import ua.naochno.app.physics.core.Numbers;

/** Ideal-gas equilibrium states and exact two-lump heat exchange, not molecular dynamics. */
public final class Thermodynamics {
  public static final double R = 8.31446261815324;
  private Thermodynamics() {}
  public static double pressure(double n, double t, double v) {
    if (n <= 0 || t <= 0 || v <= 0 || !Numbers.finite(n * t / v))
      throw new IllegalArgumentException("n,T,V must be positive");
    return n * R * t / v;
  }
  public static double equilibriumTemperature(double c1, double t1, double c2, double t2) {
    if (c1 <= 0 || c2 <= 0)
      throw new IllegalArgumentException("heat capacity");
    return (c1 * t1 + c2 * t2) / (c1 + c2);
  }
  public static final class GasStep {
    public final double temperature, volume, heat, work, deltaU;
    GasStep(double t, double v, double q, double a, double u) {
      temperature = t;
      volume = v;
      heat = q;
      work = a;
      deltaU = u;
    }
  }
  /** Q>0 into gas; A>0 work done by gas. Therefore ΔU=Q−A. */
  public static GasStep heatGas(double n, double t, double v, double cv, double power, double dt,
      boolean freePiston, boolean thermostat, double externalPressure) {
    if (n <= 0 || t <= 0 || v <= 0 || cv <= 0 || dt < 0 || !Numbers.finite(power * dt))
      throw new IllegalArgumentException("gas input");
    double nextT = t, nextV = v, q = power * dt, work = 0;
    if (thermostat) {
      if (freePiston) {
        if (externalPressure <= 0)
          throw new IllegalArgumentException("external pressure");
        nextV = n * R * t / externalPressure;
        work = n * R * t * Math.log(nextV / v);
      }
      q = work;
    } else if (freePiston) {
      if (externalPressure <= 0)
        throw new IllegalArgumentException("external pressure");
      nextT = (n * cv * t + q + externalPressure * v) / (n * (cv + R));
      nextV = n * R * nextT / externalPressure;
      work = externalPressure * (nextV - v);
    } else
      nextT = t + q / (n * cv);
    if (nextT <= 0 || nextV <= 0 || !Numbers.finite(nextT + nextV + work))
      throw new IllegalArgumentException("Nonphysical gas state");
    return new GasStep(nextT, nextV, q, work, n * cv * (nextT - t));
  }
  /** Positive return value is heat received by body 1; no overshoot even for a long dt. */
  public static double exchangedHeat(
      double c1, double t1, double c2, double t2, double conductance, double dt) {
    if (c1 <= 0 || c2 <= 0 || conductance < 0 || dt < 0)
      throw new IllegalArgumentException("thermal contact");
    double inverse = 1 / c1 + 1 / c2;
    return (t2 - t1) * (-Math.expm1(-conductance * inverse * dt)) / inverse;
  }
}
