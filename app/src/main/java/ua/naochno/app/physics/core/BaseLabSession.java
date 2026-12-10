package ua.naochno.app.physics.core;
import java.util.*;
public abstract class BaseLabSession implements LabSession {
  private Scene current = Scene.empty(), initial = Scene.empty();
  private final Deque<Scene> past = new ArrayDeque<>(), future = new ArrayDeque<>();
  protected abstract void validate(Scene scene);
  /** Called after user/history/load/reset changes, not after simulation publication. */
  protected void onSceneChanged(Scene previous, Scene current) {}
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
    Scene previous = current;
    initial = baseline;
    current = restored;
    onSceneChanged(previous, current);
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
    Scene previous = current;
    current = next;
    onSceneChanged(previous, current);
  }
  public final void open(Scene scene) {
    validate(scene);
    Scene previous = current;
    initial = scene;
    current = scene;
    onSceneChanged(previous, current);
    past.clear();
    future.clear();
  }
  public final void reset() {
    Scene previous = current;
    current = initial;
    onSceneChanged(previous, current);
    past.clear();
    future.clear();
  }
  public final boolean undo() {
    if (past.isEmpty())
      return false;
    future.addLast(current);
    Scene previous = current;
    current = past.removeLast();
    onSceneChanged(previous, current);
    return true;
  }
  public final boolean redo() {
    if (future.isEmpty())
      return false;
    past.addLast(current);
    Scene previous = current;
    current = future.removeLast();
    onSceneChanged(previous, current);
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
