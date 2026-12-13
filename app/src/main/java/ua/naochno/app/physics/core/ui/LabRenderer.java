package ua.naochno.app.physics.core.ui;

import android.graphics.Canvas;
import ua.naochno.app.physics.core.Scene;

/** Android-only rendering boundary. Coordinates, hit tolerance and labels use Projection. */
public interface LabRenderer {
  void draw(Canvas canvas, Scene scene, Projection projection, String selectedId, boolean values);
  String hitTest(Scene scene, Projection projection, float screenX, float screenY);
  default String hitConnection(Scene scene, Projection projection, float screenX, float screenY) {
    return null;
  }
  /** Handles/ports have priority over objects, including when another tool is active. */
  default Handle hitHandle(Scene scene, Projection projection, float screenX, float screenY) {
    return null;
  }
  final class Handle {
    public final String toolId, handleId;
    public Handle(String toolId, String handleId) {
      this.toolId = toolId;
      this.handleId = handleId;
    }
  }
  interface Projection {
    float x(double metres);
    float y(double metres);
    double worldX(float screenX);
    double worldY(float screenY);
    float pixelsPerMetre();
    float dp(float value);
    default double animationTime() { return 0; }
  }
}
