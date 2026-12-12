package ua.naochno.app.physics.core;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class AxisSpacingTest {
  @Test public void labelsKeepRequestedSpacingWhenThereIsRoomAndCoarsenWhenZoomedOut() {
    assertEquals(.01, AxisSpacing.visibleInterval(.01, 2200, 20), 1e-12);
    assertEquals(.02, AxisSpacing.visibleInterval(.01, 1100, 20), 1e-12);
    assertEquals(.16, AxisSpacing.visibleInterval(.01, 220, 20), 1e-12);
  }
}
