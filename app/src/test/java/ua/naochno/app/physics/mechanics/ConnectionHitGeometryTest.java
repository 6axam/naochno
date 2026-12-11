package ua.naochno.app.physics.mechanics;

import static org.junit.Assert.*;

import org.junit.Test;

public class ConnectionHitGeometryTest {
  @Test
  public void springMatchesZigzagVerticesAndNotItsUndrawnCentreline() {
    assertTrue(LinkGeometry.springHit(10, -7, 0, 0, 160, 0, 7, .2));
    assertFalse(LinkGeometry.springHit(10, 0, 0, 0, 160, 0, 7, .2));
    assertTrue(LinkGeometry.springHit(80, 20, 0, 0, 160, 0, 7, 24));
    assertFalse(LinkGeometry.springHit(80, 40, 0, 0, 160, 0, 7, 24));
  }
  @Test
  public void pipeMatchesThreeDrawnSegmentsNotDiagonalShortcut() {
    assertTrue(ua.naochno.app.physics.fluids.LinkGeometry.pipeHit(0, 40, 0, 10, 100, 40, 25, 1));
    assertTrue(ua.naochno.app.physics.fluids.LinkGeometry.pipeHit(50, 65, 0, 10, 100, 40, 25, 1));
    assertTrue(ua.naochno.app.physics.fluids.LinkGeometry.pipeHit(100, 60, 0, 10, 100, 40, 25, 1));
    assertFalse(ua.naochno.app.physics.fluids.LinkGeometry.pipeHit(50, 25, 0, 10, 100, 40, 25, 1));
    assertFalse(ua.naochno.app.physics.fluids.LinkGeometry.pipeHit(50, 91, 0, 10, 100, 40, 25, 24));
  }
  @Test
  public void heatContactUsesSegmentDistanceWithFiniteEndpoints() {
    assertTrue(ua.naochno.app.physics.thermal.LinkGeometry.contactHit(50, 50, 0, 0, 100, 100, 1));
    assertTrue(ua.naochno.app.physics.thermal.LinkGeometry.contactHit(50, 70, 0, 0, 100, 100, 24));
    assertFalse(ua.naochno.app.physics.thermal.LinkGeometry.contactHit(50, 90, 0, 0, 100, 100, 24));
    assertFalse(
        ua.naochno.app.physics.thermal.LinkGeometry.contactHit(130, 130, 0, 0, 100, 100, 24));
    assertTrue(ua.naochno.app.physics.thermal.LinkGeometry.contactHit(3, 4, 0, 0, 0, 0, 5));
  }
}
