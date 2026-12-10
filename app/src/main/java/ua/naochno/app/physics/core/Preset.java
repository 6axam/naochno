package ua.naochno.app.physics.core;
import java.util.*;
public final class Preset {
  public final String id, title, goal, expected;
  public final List<String> steps;
  public final Scene scene;
  public Preset(
      String id, String title, String goal, List<String> steps, String expected, Scene scene) {
    this.id = id;
    this.title = title;
    this.goal = goal;
    this.steps = Collections.unmodifiableList(new ArrayList<>(steps));
    this.expected = expected;
    this.scene = scene;
  }
}
