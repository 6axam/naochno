package ua.naochno.app.physics.core;
/** Bounded ring history. Missing/invalid samples are gaps, never printed as NaN. */
public final class PlotBuffer {
  public static final int CAPACITY = 600;
  private final double[] x = new double[CAPACITY], y = new double[CAPACITY];
  private final boolean[] valid = new boolean[CAPACITY];
  private int start, count;
  public double minX, maxX, minY, maxY;
  public void clear() {
    start = 0;
    count = 0;
    bounds();
  }
  public int size() {
    return count;
  }
  private int index(int i) {
    return (start + i) % CAPACITY;
  }
  public double x(int i) {
    return x[index(i)];
  }
  public double y(int i) {
    return y[index(i)];
  }
  public boolean valid(int i) {
    return valid[index(i)];
  }
  public void append(double time, double value) {
    if (!Numbers.finite(time))
      return;
    int at = (start + count) % CAPACITY;
    if (count == CAPACITY) {
      at = start;
      start = (start + 1) % CAPACITY;
    } else
      count++;
    x[at] = time;
    y[at] = Numbers.finite(value) ? value : 0;
    valid[at] = Numbers.finite(value);
    bounds();
  }
  private void bounds() {
    minX = Double.POSITIVE_INFINITY;
    maxX = Double.NEGATIVE_INFINITY;
    for (int i = 0; i < count; i++)
      if (valid(i)) {
        minX = Math.min(minX, x(i));
        maxX = Math.max(maxX, x(i));
      }
    if (!Numbers.finite(minX)) {
      minX = 0;
      maxX = 1;
    }
    if (maxX <= minX) {
      double pad = maxX == 0 ? 1 : Math.abs(maxX) * .1;
      minX -= pad;
      maxX += pad;
    }
    minY = Double.POSITIVE_INFINITY;
    maxY = Double.NEGATIVE_INFINITY;
    for (int i = 0; i < count; i++)
      if (valid(i)) {
        minY = Math.min(minY, y(i));
        maxY = Math.max(maxY, y(i));
      }
    if (!Numbers.finite(minY)) {
      minY = 0;
      maxY = 1;
    }
    if (maxY - minY < Math.max(1e-20, Math.abs(maxY) * 1e-8)) {
      double pad = maxY == 0 ? 1 : Math.max(Math.ulp(maxY) * 8, Math.abs(maxY) * .1);
      minY -= pad;
      maxY += pad;
    }
  }
}
