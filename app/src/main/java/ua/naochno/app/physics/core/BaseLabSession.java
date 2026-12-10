package ua.naochno.app.physics.core;
import java.util.*;
public abstract class BaseLabSession implements LabSession {
  private Scene current = Scene.empty(), initial = Scene.empty();
  private final Deque<Scene> past = new ArrayDeque<>(), future = new ArrayDeque<>();
  protected abstract void validate(Scene scene);
  public final Scene scene() {
    return current;
  }
  public final Scene snapshot() {
    return current;
  }
  public final Scene initialSnapshot() {
    return initial;
  }
  public final void restore(Scene baseline, Scene restored) {
    validate(baseline);
    validate(restored);
    initial = baseline;
    current = restored;
    past.clear();
    future.clear();
  }
  public final void apply(SceneCommand command) {
    Scene next = command.apply(current);
    validate(next);
    if (next == current)
      return;
    past.addLast(current);
    if (past.size() > 100)
      past.removeFirst();
    future.clear();
    current = next;
  }
  public final void open(Scene scene) {
    validate(scene);
    initial = scene;
    current = scene;
    past.clear();
    future.clear();
  }
  public final void reset() {
    current = initial;
    past.clear();
    future.clear();
  }
  public final boolean undo() {
    if (past.isEmpty())
      return false;
    future.addLast(current);
    current = past.removeLast();
    return true;
  }
  public final boolean redo() {
    if (future.isEmpty())
      return false;
    past.addLast(current);
    current = future.removeLast();
    return true;
  }
  public final boolean canUndo() {
    return !past.isEmpty();
  }
  public final boolean canRedo() {
    return !future.isEmpty();
  }
  public boolean timeDependent() {
    return false;
  }
  public void step(double dt) {
    if (!Numbers.finite(dt) || dt < 0)
      throw new IllegalArgumentException("Invalid dt");
  }
  public List<String> diagnostics() {
    return Collections.emptyList();
  }
  /** Timed solvers publish immutable results without polluting edit history. */
  protected final void publish(Scene scene) {
    validate(scene);
    current = scene;
  }
}
