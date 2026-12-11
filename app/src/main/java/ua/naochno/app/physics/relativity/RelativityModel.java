package ua.naochno.app.physics.relativity;
import ua.naochno.app.physics.core.Numbers;
/** One-dimensional inertial Lorentz transformations, SI units. */
public final class RelativityModel {
  public static final double C = 299792458;
  private RelativityModel() {}
  public static double gamma(double beta) {
    if (!Numbers.finite(beta) || Math.abs(beta) >= 1)
      throw new IllegalArgumentException("Потрібно |v/c| < 1");
    return 1 / Math.sqrt((1 - beta) * (1 + beta));
  }
  public static double transformedX(double x, double t, double beta) {
    return gamma(beta) * (x - beta * C * t);
  }
  public static double transformedT(double x, double t, double beta) {
    return gamma(beta) * (t - beta * x / C);
  }
  public static double interval(double x, double t) {
    return C * C * t * t - x * x;
  }
  public static double dilated(double proper, double beta) {
    return gamma(beta) * proper;
  }
  public static double contracted(double restLength, double beta) {
    if (!Numbers.finite(restLength) || restLength <= 0)
      throw new IllegalArgumentException("Додатна довжина");
    return restLength / gamma(beta);
  }
  public static double lightClockY(double time, double beta, double height) {
    if (height <= 0 || !Numbers.finite(height) || time < 0 || !Numbers.finite(time))
      throw new IllegalArgumentException("Годинник");
    double distance = C * time / gamma(beta), phase = distance % (2 * height);
    return phase <= height ? phase : 2 * height - phase;
  }
}
