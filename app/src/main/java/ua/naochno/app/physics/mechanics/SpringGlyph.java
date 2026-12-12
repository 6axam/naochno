package ua.naochno.app.physics.mechanics;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Draw a coiled spring between two screen-space attachment points. */
public final class SpringGlyph {
  private SpringGlyph() {}
  public static void draw(Canvas canvas, Paint paint, float ax, float ay, float bx, float by,
      float amplitude) {
    float dx = bx - ax, dy = by - ay, length = (float) Math.hypot(dx, dy);
    if (length < 1) return;
    float nx = -dy / length, ny = dx / length;
    Path path = new Path();
    path.moveTo(ax, ay);
    path.lineTo(ax + dx * .08f, ay + dy * .08f);
    for (int i = 0; i < 12; i++) {
      float start = .08f + .84f * i / 12f, end = .08f + .84f * (i + 1) / 12f;
      float middle = (start + end) / 2, side = (i % 2 == 0 ? 1 : -1) * amplitude * 2;
      path.quadTo(ax + dx * middle + nx * side, ay + dy * middle + ny * side,
          ax + dx * end, ay + dy * end);
    }
    path.lineTo(bx, by);
    canvas.drawPath(path, paint);
  }
}
