package ua.naochno.app.physics.core;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;
public class WorkspaceServicesTest {
  @Test
  public void unitChoicesRoundTripSIAndValidateComma() {
    PropertySpec length = new PropertySpec("l", "Довжина", "см", 0, 100, .1, .01, 100, true);
    for (Units.Unit unit : Units.choices(length))
      assertEquals(.1, unit.toSI(Double.toString(unit.fromSI(.1))), 1e-12);
    assertEquals(.125, new Units.Unit("см", 100, 0).toSI("12,5"), 0);
    PropertySpec temperature = new PropertySpec("t", "Температура", "К", 0, 1000, 300, 1, 1, true);
    Units.Unit celsius = Units.choices(temperature).get(1);
    assertEquals(0, celsius.fromSI(273.15), 0);
    assertEquals(273.15, celsius.toSI("0"), 0);
    for (String invalid : Arrays.asList("NaN", "Infinity", "abc")) try {
        celsius.toSI(invalid);
        fail(invalid);
      } catch (IllegalArgumentException expected) {
      }
  }
  @Test
  public void plotHistoryIsBoundedAndNonFiniteSamplesAreGaps() {
    PlotBuffer buffer = new PlotBuffer();
    buffer.append(0, Double.NaN);
    assertFalse(buffer.valid(0));
    assertTrue(Numbers.finite(buffer.minY));
    for (int i = 1; i <= 700; i++) buffer.append(i, i * i);
    assertEquals(PlotBuffer.CAPACITY, buffer.size());
    assertEquals(101, buffer.x(0), 0);
    assertEquals(700, buffer.maxX, 0);
    assertEquals(490000, buffer.maxY, 0);
    buffer.clear();
    assertEquals(0, buffer.size());
  }
  @Test
  public void astronomicalCoordinatesAndScaledDuplicationStayInSI() {
    Scene scene = Scene.empty().add(
        new SceneObject("planet", "body", 1.5e11, 2e10, 0, false, Collections.emptyMap()));
    Scene next = Commands.duplicate("planet", "copy", 1e9).apply(scene);
    assertEquals(1.51e11, next.object("copy").x, 0);
    assertEquals(2.1e10, next.object("copy").y, 0);
    assertEquals(1.5e11, scene.object("planet").x, 0);
  }
  @Test
  public void rejectsFiniteButUnrenderableExtremeTransforms() {
    try {
      new SceneObject("bad", "source", 1e308, 0, 0, false, Collections.emptyMap());
      fail();
    } catch (IllegalArgumentException expected) {
    }
    SceneObject astronomical =
        new SceneObject("orbit", "body", 1e13, -1e13, 0, false, Collections.emptyMap());
    assertEquals(1e13, astronomical.x, 0);
  }
}
