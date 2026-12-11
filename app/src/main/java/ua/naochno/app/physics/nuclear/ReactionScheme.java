package ua.naochno.app.physics.nuclear;

/** Qualitative examples only: sums of charge and nucleon numbers. */
public final class ReactionScheme {
  public static final class Particle {
    public final String label;
    public final int z, a;
    public Particle(String label, int z, int a) {
      if (label == null || label.isEmpty() || z < 0 || a < 1 || z > a)
        throw new IllegalArgumentException("Некоректне ядро або частинка");
      this.label = label;
      this.z = z;
      this.a = a;
    }
  }

  public final Particle[] before, after;
  public ReactionScheme(Particle[] before, Particle[] after) {
    if (before == null || after == null || before.length == 0 || after.length == 0)
      throw new IllegalArgumentException("Порожня схема");
    this.before = before.clone();
    this.after = after.clone();
    if (sum(this.before, true) != sum(this.after, true)
        || sum(this.before, false) != sum(this.after, false))
      throw new IllegalArgumentException("Порушено баланс Z або A");
  }
  public static int sum(Particle[] particles, boolean charge) {
    int total = 0;
    for (Particle p : particles) {
      if (p == null) throw new IllegalArgumentException("Відсутня частинка");
      total = Math.addExact(total, charge ? p.z : p.a);
    }
    return total;
  }
  public static ReactionScheme example(int mode) {
    Particle n = new Particle("нейтрон", 0, 1);
    if (mode == 0)
      return new ReactionScheme(new Particle[] {new Particle("U-235", 92, 235), n},
          new Particle[] {new Particle("Ba-141", 56, 141), new Particle("Kr-92", 36, 92), n, n, n});
    if (mode == 1)
      return new ReactionScheme(new Particle[] {new Particle("дейтерій", 1, 2),
          new Particle("тритій", 1, 3)}, new Particle[] {new Particle("He-4", 2, 4), n});
    throw new IllegalArgumentException("Невідомий приклад");
  }
}
