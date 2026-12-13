package ua.naochno.app.physics.core.ui;

import ua.naochno.app.physics.core.LabSession;

/** Module tools consume input before the generic object/pan fallback. Commit edits on UP only. */
public interface LabTool {
  String id();
  String label();
  boolean input(Input input, LabSession session);
  void cancel();
  /** Some explicit tools must receive object taps ahead of automatic handles. */
  default boolean acceptsAutomaticHandles() { return true; }
  /** Circuit contacts may start a wire only when the wire tool is selected. */
  static boolean allowsHandle(String selectedTool, String handleTool) {
    boolean wire = handleTool.equals("circuit-wire") || handleTool.endsWith(":circuit-wire");
    boolean selectedWire = selectedTool.equals("circuit-wire") || selectedTool.endsWith(":circuit-wire");
    return (!wire || handleTool.equals(selectedTool)) && (!selectedWire || wire);
  }

  final class Input {
    public enum Action { DOWN, MOVE, UP }
    public final Action action;
    public final double x, y;
    public final String handleId;
    public Input(Action action, double x, double y, String handleId) {
      this.action = action;
      this.x = x;
      this.y = y;
      this.handleId = handleId;
    }
  }
  LabTool SELECT = new Builtin("select", "Вибір");
  LabTool PAN = new Builtin("pan", "Переміщення");
  LabTool RAY = new Builtin("draw-ray", "Промінь");
  LabTool RESIZE = new Builtin("resize", "Зміна");
  final class Builtin implements LabTool {
    private final String id, label;
    Builtin(String id, String label) {
      this.id = id;
      this.label = label;
    }
    public String id() {
      return id;
    }
    public String label() {
      return label;
    }
    public boolean input(Input input, LabSession session) {
      return false;
    }
    public void cancel() {}
  }
}
