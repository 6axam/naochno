package ua.naochno.app.physics.measurement;

import android.graphics.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.LabRenderer;

public final class SpringRenderer implements LabRenderer {
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path path = new Path();
  private static final int INK = 0xff272b39, ACCENT = 0xff5a7eb5;
  public void draw(Canvas c, Scene scene, Projection p, String selected, boolean values) {
    for (int index = 0; index < scene.objects.size(); index++) {
      SceneObject o = scene.objects.get(index);
      float x = p.x(o.x), y = p.y(o.y),
            length = (float) (.65 + o.number("extension")) * p.pixelsPerMetre();
      c.save();
      c.translate(x, y);
      c.rotate((float) Math.toDegrees(o.angle));
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(p.dp(o.id.equals(selected) ? 3 : 2));
      paint.setColor(o.id.equals(selected) ? ACCENT : INK);
      c.drawLine(0, -p.dp(30), 0, p.dp(30), paint);
      for (int i = -2; i <= 2; i++)
        c.drawLine(-p.dp(10), p.dp(i * 10 - 5), 0, p.dp(i * 10 + 5), paint);
      path.reset();
      path.moveTo(0, 0);
      path.lineTo(length * .1f, 0);
      for (int i = 0; i < 15; i++)
        path.lineTo(length * (.13f + i * .05f), (i == 14 ? 0 : (i % 2 == 0 ? -1 : 1)) * p.dp(12));
      path.lineTo(length, 0);
      c.drawPath(path, paint);
      c.drawCircle(length, 0, p.dp(8), paint);
      if (o.id.equals(selected)) {
        c.drawCircle(0, 0, p.dp(5), paint);
        c.drawCircle(length, 0, p.dp(16), paint);
      }
      c.restore();
      paint.setStyle(Paint.Style.FILL);
      paint.setColor(INK);
      paint.setTextSize(p.dp(14));
      c.drawText(o.locked ? "Пружина · заблоковано" : "Пружина", x, y - p.dp(42), paint);
      if (values)
        c.drawText("F = k·Δℓ", x, y + p.dp(44), paint);
    }
  }
  public String hitTest(Scene scene, Projection p, float x, float y) {
    for (int i = scene.objects.size() - 1; i >= 0; i--) {
      SceneObject o = scene.objects.get(i);
      double dx = x - p.x(o.x), dy = y - p.y(o.y);
      double localX = dx * Math.cos(o.angle) + dy * Math.sin(o.angle);
      double localY = -dx * Math.sin(o.angle) + dy * Math.cos(o.angle);
      if (localX >= -p.dp(24)
          && localX <= (.65 + o.number("extension")) * p.pixelsPerMetre() + p.dp(24)
          && Math.abs(localY) < p.dp(34))
        return o.id;
    }
    return null;
  }
}
