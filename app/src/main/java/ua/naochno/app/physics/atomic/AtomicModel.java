package ua.naochno.app.physics.atomic;
import ua.naochno.app.physics.core.Numbers;
/** Elementary ideal photoemission and Bohr energy levels; no electron orbit model. */
public final class AtomicModel {
  public static final double H = 6.62607015e-34, C = 299792458, E = 1.602176634e-19;
  private AtomicModel() {}
  public static double photonEnergy(double wavelength) {
    if (!Numbers.finite(wavelength) || wavelength <= 0)
      throw new IllegalArgumentException("Додатна довжина хвилі");
    return H * C / wavelength;
  }
  public static double kineticEnergy(double wavelength, double work) {
    if (!Numbers.finite(work) || work <= 0)
      throw new IllegalArgumentException("Додатна робота виходу");
    return Math.max(0, photonEnergy(wavelength) - work);
  }
  public static boolean emission(double wavelength, double work) {
    return photonEnergy(wavelength) >= work;
  }
  public static double stoppingPotential(double wavelength, double work) {
    return kineticEnergy(wavelength, work) / E;
  }
  public static double energyLevel(int n) {
    if (n < 1 || n > 20)
      throw new IllegalArgumentException("Рівень n=1…20");
    return -13.6 * E / (n * n);
  }
  public static double transitionEnergy(int from, int to) {
    if (from == to)
      throw new IllegalArgumentException("Різні рівні");
    return Math.abs(energyLevel(from) - energyLevel(to));
  }
  public static double transitionWavelength(int from, int to) {
    return H * C / transitionEnergy(from, to);
  }
  public static double idealCurrentDensity(
      double wavelength, double intensity, double work, double retardingVoltage) {
    if (!Numbers.finite(intensity) || intensity < 0 || !Numbers.finite(retardingVoltage)
        || retardingVoltage < 0)
      throw new IllegalArgumentException("Неприпустима інтенсивність або напруга");
    if (!emission(wavelength, work) || kineticEnergy(wavelength, work) <= E * retardingVoltage)
      return 0;
    return E * intensity / photonEnergy(wavelength);
  }
}
