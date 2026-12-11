package ua.naochno.app.physics.core.ui;
import android.content.Context;
import android.graphics.*;
import android.view.View;
/** Vector laboratory pictograms, shared palette; no raster or emoji assets. */
public final class PhysicsLabIcon extends View {
  private final String id;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path path = new Path();
  public PhysicsLabIcon(Context context, String id) {
    super(context);
    this.id = id;
    setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  }
  private void line(Canvas c, float a, float b, float x, float y) {
    c.drawLine(a, b, x, y, p);
  }
  protected void onDraw(Canvas c) {
    c.save();
    c.scale(getWidth() / 64f, getHeight() / 64f);
    p.setColor(0xff5a7eb5);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(2.4f);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setTextSize(14);
    switch (id) {
      case "circuits":
        line(c, 6, 32, 18, 32);
        c.drawRect(18, 23, 46, 41, p);
        line(c, 46, 32, 58, 32);
        line(c, 8, 12, 56, 12);
        line(c, 8, 12, 8, 32);
        line(c, 56, 12, 56, 32);
        break;
      case "optics":
        c.drawOval(29, 8, 39, 56, p);
        line(c, 3, 16, 29, 27);
        line(c, 3, 32, 29, 32);
        line(c, 3, 48, 29, 37);
        line(c, 39, 27, 59, 32);
        line(c, 39, 32, 59, 32);
        line(c, 39, 37, 59, 32);
        break;
      case "mechanics":
      case "spring-measurement":
        line(c, 10, 7, 10, 56);
        path.reset();
        path.moveTo(10, 31);
        for (int i = 0; i < 12; i++) path.lineTo(15 + i * 2, (i % 2 == 0 ? 24 : 38));
        path.lineTo(44, 31);
        c.drawPath(path, p);
        c.drawRoundRect(44, 21, 60, 41, 3, 3, p);
        break;
      case "fluids":
        path.reset();
        path.moveTo(10, 8);
        path.lineTo(10, 55);
        path.lineTo(53, 55);
        path.lineTo(53, 8);
        c.drawPath(path, p);
        line(c, 12, 29, 51, 29);
        line(c, 18, 44, 26, 44);
        line(c, 22, 40, 22, 48);
        c.drawCircle(39, 38, 5, p);
        break;
      case "electrostatics":
        c.drawCircle(16, 32, 10, p);
        c.drawCircle(49, 32, 10, p);
        line(c, 10, 32, 22, 32);
        line(c, 16, 26, 16, 38);
        line(c, 43, 32, 55, 32);
        line(c, 27, 23, 38, 16);
        line(c, 27, 41, 38, 48);
        break;
      case "magnetism":
        c.drawRoundRect(7, 22, 57, 42, 4, 4, p);
        line(c, 32, 23, 32, 41);
        p.setStyle(Paint.Style.FILL);
        c.drawText("N", 12, 37, p);
        c.drawText("S", 39, 37, p);
        p.setStyle(Paint.Style.STROKE);
        c.drawOval(4, 8, 60, 55, p);
        break;
      case "thermal":
        c.drawCircle(31, 47, 10, p);
        c.drawRoundRect(26, 6, 36, 40, 5, 5, p);
        line(c, 31, 18, 31, 47);
        line(c, 42, 13, 49, 13);
        line(c, 42, 23, 47, 23);
        break;
      case "waves":
        path.reset();
        path.moveTo(3, 32);
        for (int i = 0; i <= 60; i++)
          path.lineTo(3 + i, 32 + (float) Math.sin(i * Math.PI / 15) * 17);
        c.drawPath(path, p);
        break;
      case "gravity":
        c.drawOval(5, 15, 59, 49, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(26, 32, 8, p);
        c.drawCircle(51, 21, 4, p);
        break;
      case "atomic":
        line(c, 9, 49, 56, 49);
        line(c, 9, 27, 56, 27);
        line(c, 9, 15, 56, 15);
        line(c, 33, 17, 33, 47);
        line(c, 33, 47, 28, 40);
        line(c, 33, 47, 38, 40);
        break;
      case "nuclear":
        for (int i = 0; i < 7; i++) {
          float x = i == 0 ? 32 : 32 + (float) Math.cos(i * Math.PI / 3) * 12,
                y = i == 0 ? 32 : 32 + (float) Math.sin(i * Math.PI / 3) * 12;
          c.drawCircle(x, y, 8, p);
        }
        break;
      case "relativity":
        c.drawRoundRect(5, 18, 59, 45, 5, 5, p);
        c.drawRect(12, 24, 26, 34, p);
        c.drawRect(36, 24, 50, 34, p);
        c.drawCircle(17, 49, 5, p);
        c.drawCircle(47, 49, 5, p);
        line(c, 2, 57, 62, 57);
        break;
      case "measurement":
        c.drawRoundRect(4, 18, 60, 46, 3, 3, p);
        for (int i = 0; i < 8; i++) line(c, 10 + i * 6, 19, 10 + i * 6, i % 2 == 0 ? 34 : 28);
        break;
      default:
        c.drawCircle(32, 32, 22, p);
    }
    c.restore();
  }
}
