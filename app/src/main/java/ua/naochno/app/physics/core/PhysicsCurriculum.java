package ua.naochno.app.physics.core;
import java.util.*;
/** Mapping independent of official Curriculum names and order. */
public final class PhysicsCurriculum {
  private PhysicsCurriculum() {}
  private static List<String> labs(String... ids) {
    return Collections.unmodifiableList(Arrays.asList(ids));
  }
  public static List<String> labIds(int grade, int topicIndex) {
    if (topicIndex < 0)
      return Collections.emptyList();
    switch (grade) {
      case 7:
        switch (topicIndex) {
          case 0:
            return labs("measurement");
          case 1:
            return labs("mechanics", "measurement", "gravity");
          case 2:
            return labs("mechanics", "fluids", "gravity", "spring-measurement");
        }
        break;
      case 8:
        switch (topicIndex) {
          case 0:
            return labs("mechanics", "measurement");
          case 1:
            return labs("thermal");
          case 2:
            return labs("circuits", "electrostatics");
        }
        break;
      case 9:
        switch (topicIndex) {
          case 0:
            return labs("circuits");
          case 1:
            return labs("magnetism");
          case 2:
            return labs("waves");
          case 3:
            return labs("optics");
          case 4:
            return labs("atomic", "nuclear");
        }
        break;
      case 10:
        switch (topicIndex) {
          case 0:
            return labs("mechanics", "fluids", "gravity");
          case 1:
            return labs("relativity");
          case 2:
            return labs("thermal");
          case 3:
            return labs("electrostatics");
        }
        break;
      case 11:
        switch (topicIndex) {
          case 0:
            return labs("circuits", "magnetism");
          case 1:
            return labs("waves", "circuits");
          case 2:
            return labs("optics");
          case 3:
            return labs("atomic", "nuclear");
        }
        break;
    }
    return Collections.emptyList();
  }
}
