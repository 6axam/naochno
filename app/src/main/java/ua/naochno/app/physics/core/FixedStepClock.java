package ua.naochno.app.physics.core;
/** Bounded catch-up; caller supplies monotonic elapsed seconds and pauses on background. */
public final class FixedStepClock {
  public static final double DT = 1.0 / 120;
  private double accumulator;
  private boolean running;
  public void running(boolean value) {
    running = value;
    accumulator = 0;
  }
  public boolean running() {
    return running;
  }
  public int advance(double elapsed, LabSession session) {
    if (!running || !session.timeDependent())
      return 0;
    if (!Numbers.finite(elapsed) || elapsed < 0)
      return 0;
    accumulator += Math.min(elapsed, DT * 12);
    int count = 0;
    while (accumulator + 1e-12 >= DT && count < 12) {
      session.step(DT);
      accumulator -= DT;
      count++;
    }
    return count;
  }
}
