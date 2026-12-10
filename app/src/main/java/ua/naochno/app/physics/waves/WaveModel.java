package ua.naochno.app.physics.waves;

import ua.naochno.app.physics.core.Numbers;

/** Analytic linear, nondispersive waves. It deliberately has no obstacle/diffraction solver. */
public final class WaveModel {
  private WaveModel() {}
  public static double wavelength(double speed, double frequency) {
    if (!Numbers.finite(speed) || !Numbers.finite(frequency) || speed <= 0 || frequency <= 0)
      throw new IllegalArgumentException("Додатні v і f");
    return speed / frequency;
  }
  public static double travelling(
      double amplitude, double frequency, double speed, double x, double time, double phase) {
    return amplitude * Math.sin(2 * Math.PI * frequency * (time - x / speed) + phase);
  }
  public static double standing(double amplitude, double speed, double length, int harmonic,
      double x, double time, double phase) {
    if (length <= 0 || harmonic < 1)
      throw new IllegalArgumentException("Неприпустима струна");
    if (x < 0 || x > length)
      return 0;
    return amplitude * Math.sin(harmonic * Math.PI * x / length)
        * Math.cos(harmonic * Math.PI * speed * time / length + phase);
  }
  public static double pulse(
      double amplitude, double speed, double distance, double time, double width) {
    double q = (distance - speed * time) / width;
    return amplitude * Math.exp(-q * q / 2);
  }
}
