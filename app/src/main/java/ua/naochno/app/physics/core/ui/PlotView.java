package ua.naochno.app.physics.core.ui;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import ua.naochno.app.physics.core.*;
/** Compact plot with SI-derived values, labelled axes and finite adaptive bounds. */
final class PlotView extends View {
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path path = new Path();
  private final float density;
  private PlotSpec spec;
  private PlotBuffer data;
  private String yAxis = "";
  private String lowX = "0", highX = "1", lowY = "0", highY = "1";
  PlotView(Context context) {
    super(context);
    density = getResources().getDisplayMetrics().density;
    setBackgroundColor(Color.WHITE);
  }
  void bind(PlotSpec spec, PlotBuffer data) {
    this.spec = spec;
    yAxis = spec.unit.isEmpty() || spec.yLabel.contains(spec.unit)
        ? spec.yLabel
        : spec.yLabel + " · " + spec.unit;
    this.data = data;
    update();
  }
  void update() {
    if (data != null) {
      lowX = Units.format(data.minX);
      highX = Units.format(data.maxX);
      lowY = Units.format(data.minY);
      highY = Units.format(data.maxY);
    }
    invalidate();
  }
  private float dp(float n) {
    return n * density;
  }
  protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    if (spec == null || data == null)
      return;
    float l = dp(72), r = getWidth() - dp(24), top = dp(48), bottom = getHeight() - dp(68);
    if (r <= l || bottom <= top)
      return;
    paint.setColor(0xff272b39);
    paint.setTextSize(dp(14));
    paint.setStyle(Paint.Style.FILL);
    canvas.drawText(yAxis, dp(8), dp(24), paint);
    canvas.drawText(
        spec.xLabel, Math.max(l, r - paint.measureText(spec.xLabel)), getHeight() - dp(10), paint);
    canvas.drawText(lowX, l, bottom + dp(24), paint);
    canvas.drawText(highX, Math.max(l, r - paint.measureText(highX)), bottom + dp(24), paint);
    canvas.drawText(highY, dp(4), top + dp(5), paint);
    canvas.drawText(lowY, dp(4), bottom, paint);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(dp(1));
    paint.setColor(0xffe8eaec);
    for (int i = 0; i <= 4; i++) {
      float y = top + (bottom - top) * i / 4;
      canvas.drawLine(l, y, r, y, paint);
    }
    paint.setColor(0xff777d8f);
    canvas.drawLine(l, top, l, bottom, paint);
    canvas.drawLine(l, bottom, r, bottom, paint);
    if (data.size() < 2) {
      paint.setStyle(Paint.Style.FILL);
      canvas.drawText("Змініть параметри або запустіть дослід", l + dp(4), top + dp(40), paint);
      return;
    }
    path.reset();
    boolean connected = false;
    for (int i = 0; i < data.size(); i++) {
      if (!data.valid(i)) {
        connected = false;
        continue;
      }
      float x = l + (float) ((data.x(i) - data.minX) / (data.maxX - data.minX)) * (r - l);
      float y =
          bottom - (float) ((data.y(i) - data.minY) / (data.maxY - data.minY)) * (bottom - top);
      if (!connected) {
        path.moveTo(x, y);
        connected = true;
      } else
        path.lineTo(x, y);
    }
    paint.setColor(0xff5a7eb5);
    paint.setStrokeWidth(dp(2));
    canvas.drawPath(path, paint);
  }
}
