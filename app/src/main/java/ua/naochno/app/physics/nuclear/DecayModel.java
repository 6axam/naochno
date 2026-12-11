package ua.naochno.app.physics.nuclear;
import ua.naochno.app.physics.core.Numbers;
/**
 * Statistical ensemble only: independent Bernoulli survival, no transport or reaction engineering.
 */
public final class DecayModel {
  public static final double LN2 = Math.log(2);
  private DecayModel() {}
  public static double probability(double halfLife, double dt) {
    if (!Numbers.finite(halfLife) || halfLife <= 0 || !Numbers.finite(dt) || dt < 0)
      throw new IllegalArgumentException("Період і час");
    return -Math.expm1(-LN2 * dt / halfLife);
  }
  public static double expected(double initial, double halfLife, double t) {
    if (initial < 0 || !Numbers.finite(initial))
      throw new IllegalArgumentException("Кількість");
    probability(halfLife, t);
    return initial * Math.exp(-LN2 * t / halfLife);
  }
  public static final class Rng {
    private int state;
    public Rng(int seed) {
      if (seed < 1 || seed >= 2147483647)
        throw new IllegalArgumentException("Seed 1…2147483646");
      state = seed;
    }
    public int state() {
      return state;
    }
    public double uniform() {
      state = (int) ((state * 16807L) % 2147483647L);
      return state / 2147483647.0;
    }
  }
  public static int survivors(int count, double halfLife, double dt, Rng rng) {
    if (count < 0 || count > 10000)
      throw new IllegalArgumentException("0…10000 ядер");
    double p = probability(halfLife, dt);
    int alive = count;
    for (int i = 0; i < count; i++)
      if (rng.uniform() < p)
        alive--;
    return alive;
  }
  /** Returns daughter {Z,A}; emitted alpha has Z=2,A=4, beta- has charge -1,A=0. */
  public static int[] daughter(int z, int n, int mode) {
    if (z < 1 || n < 0 || mode < 0 || mode > 2)
      throw new IllegalArgumentException("Схема ядра");
    if (mode == 0) {
      if (z < 2 || n < 2)
        throw new IllegalArgumentException("Потрібно Z,N ≥2");
      return new int[] {z - 2, z + n - 4};
    }
    if (mode == 1) {
      if (n < 1)
        throw new IllegalArgumentException("Потрібен нейтрон");
      return new int[] {z + 1, z + n};
    }
    return new int[] {z, z + n};
  }
}
