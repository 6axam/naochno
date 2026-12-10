package ua.naochno.app.physics.core.ui;

import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.measurement.*;

/** Integrator-owned registry: only implemented laboratories appear here. */
public final class PhysicsRegistry {
  private PhysicsRegistry() {}
  public static List<PhysicsLab> labs() {
    return Collections.singletonList(new SpringMeasurementLab());
  }
  public static LabUi ui(String id) {
    return () -> renderer(id);
  }
  private static LabRenderer renderer(String id) {
    if (id.equals("spring-measurement"))
      return new SpringRenderer();
    throw new IllegalArgumentException("Немає renderer: " + id);
  }
}
