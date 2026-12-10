package ua.naochno.app.physics.core;

import java.util.*;
/** Explicit partial coverage; official Curriculum titles and order remain untouched. */
public final class PhysicsCurriculum {
  private PhysicsCurriculum() {}
  public static List<String> labIds(int grade, int topicIndex) {
    if (grade == 7 && (topicIndex == 0 || topicIndex == 2))
      return Collections.singletonList("spring-measurement");
    return Collections.emptyList();
  }
}
