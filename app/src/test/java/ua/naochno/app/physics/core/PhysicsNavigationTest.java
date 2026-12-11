package ua.naochno.app.physics.core;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;
import ua.naochno.app.Curriculum;
import ua.naochno.app.physics.core.ui.PhysicsRegistry;
public class PhysicsNavigationTest {
  @Test
  public void allOfficialTopicsMapOnlyToWorkingRegisteredLabs() {
    Set<String> ids = new HashSet<>();
    for (PhysicsLab lab : PhysicsRegistry.labs()) {
      assertTrue(ids.add(lab.id()));
      assertFalse(lab.presets().isEmpty());
    }
    for (int grade = 7; grade <= 11; grade++)
      for (int index = 0; index < Curriculum.topics(Curriculum.Subject.PHYSICS, grade).size();
          index++) {
        List<String> mapped = PhysicsCurriculum.labIds(grade, index);
        assertFalse(grade + "/" + index, mapped.isEmpty());
        assertTrue(ids.containsAll(mapped));
      }
    assertEquals(14, ids.size());
    assertTrue(PhysicsCurriculum.labIds(6, 0).isEmpty());
    assertTrue(PhysicsCurriculum.labIds(12, 0).isEmpty());
  }
}
