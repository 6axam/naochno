package ua.naochno.app.physics.core.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.math.BigDecimal;
import java.math.MathContext;

/** A ruler's positions are physical metres; the displayed labels are centimetres. */
public final class RulerScale {
  private RulerScale() {}
  private static double niceStep(double minimum) {
    double power = Math.pow(10, Math.floor(Math.log10(minimum)));
    double scaled = minimum / power;
    return (scaled <= 1 ? 1 : scaled <= 2 ? 2 : scaled <= 5 ? 5 : 10) * power;
  }
  public static void draw(Canvas canvas, Paint paint, LabRenderer.Projection p,
      double rangeMetres, double minimumDivision, float heightDp) {
    double pixels = p.pixelsPerMetre();
    if (!(pixels > 0) || !(rangeMetres > 0)) return;
    double tickStep = minimumDivision * niceStep(Math.max(1, p.dp(4) / (pixels * minimumDivision)));
    double labelStep = tickStep * niceStep(Math.max(1, p.dp(34) / (pixels * tickStep)));
    int tickCount = Math.min(2000, (int) Math.floor(rangeMetres / tickStep + 1e-8));
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(p.dp(1));
    for (int i = 0; i <= tickCount; i++) {
      double position = i * tickStep;
      boolean major = Math.abs(position / labelStep - Math.rint(position / labelStep)) < 1e-6;
      float x = (float) (position * pixels);
      canvas.drawLine(x, 0, x, p.dp(major ? 9 : 5), paint);
    }
    paint.setStyle(Paint.Style.FILL);
    paint.setTextSize(p.dp(10));
    paint.setTextAlign(Paint.Align.CENTER);
    int labels = Math.min(2000, (int) Math.floor(rangeMetres / labelStep + 1e-8));
    for (int i = 0; i <= labels; i++) {
      double position = i * labelStep;
      String label = BigDecimal.valueOf(position * 100).round(new MathContext(4))
          .stripTrailingZeros().toPlainString();
      canvas.drawText(label, (float) (position * pixels), p.dp(heightDp + 12), paint);
    }
    paint.setTextAlign(Paint.Align.LEFT);
    canvas.drawText("см", (float) (rangeMetres * pixels) + p.dp(5), p.dp(heightDp + 12), paint);
    paint.setStyle(Paint.Style.STROKE);
  }
}
