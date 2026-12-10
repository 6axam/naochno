package ua.naochno.app.physics.waves;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.*;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;

public final class WaveUi implements LabUi {
  private final Renderer renderer = new Renderer();
  public LabRenderer renderer() {
    return renderer;
  }
  public View inspectorSection(
      Context c, LabSession session, SceneObject selected, Runnable changed) {
    LinearLayout box = new LinearLayout(c);
    box.setOrientation(LinearLayout.VERTICAL);
    TextView formula = new TextView(c);
    formula.setText("λ = v/f · y₁₂ = y₁ + y₂\nСтруна: fₙ = nv/(2L)");
    formula.setTextSize(14);
    box.addView(formula);
    if (selected.typeId.equals("detector")) {
      SignalGraph graph = new SignalGraph(c, session, selected.id);
      box.addView(graph,
          new LinearLayout.LayoutParams(
              -1, (int) (160 * c.getResources().getDisplayMetrics().density)));
    }
    return box;
  }
  private static final class SignalGraph extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path trace = new Path();
    private final LabSession session;
    private final String id;
    SignalGraph(Context c, LabSession s, String id) {
      super(c);
      session = s;
      this.id = id;
      setContentDescription("Сигнал датчика: час у секундах, зміщення в метрах");
    }
    protected void onDraw(Canvas c) {
      super.onDraw(c);
      float d = getResources().getDisplayMetrics().density, w = getWidth(), h = getHeight();
      SceneObject selected;
      try {
        selected = session.scene().object(id);
      } catch (IllegalArgumentException ex) {
        return;
      }
      double max = .001;
      for (int i = 0; i < session.scene().objects.size(); i++) {
        SceneObject o = session.scene().objects.get(i);
        if (o.properties.containsKey("amplitude"))
          max += o.number("amplitude");
      }
      paint.setColor(0xff777d8f);
      paint.setStrokeWidth(d);
      c.drawLine(40 * d, 20 * d, 40 * d, h - 30 * d, paint);
      c.drawLine(40 * d, (h - 10 * d) / 2, w - 8 * d, (h - 10 * d) / 2, paint);
      paint.setTextSize(12 * d);
      paint.setStyle(Paint.Style.FILL);
      c.drawText("+A", 2 * d, 28 * d, paint);
      c.drawText("−A", 2 * d, h - 34 * d, paint);
      c.drawText("0", 28 * d, (h - 10 * d) / 2, paint);
      c.drawText("t−2 с", 40 * d, h - 8 * d, paint);
      c.drawText("t, с", w - 36 * d, h - 8 * d, paint);
      c.drawText("y, м · A=ΣAᵢ", 40 * d, 14 * d, paint);
      trace.reset();
      double now = WaveLab.time(session.scene());
      for (int i = 0; i <= 160; i++) {
        double time = now - 2 + 2.0 * i / 160;
        double value = WaveLab.signal(session.scene(), selected.x, selected.y, time);
        float x = 40 * d + (w - 48 * d) * i / 160,
              y = (h - 10 * d) / 2 - (float) (value / max) * (h - 60 * d) / 2;
        if (i == 0)
          trace.moveTo(x, y);
        else
          trace.lineTo(x, y);
      }
      paint.setColor(0xff5a7eb5);
      paint.setStrokeWidth(2 * d);
      paint.setStyle(Paint.Style.STROKE);
      c.drawPath(trace, paint);
      paint.setStyle(Paint.Style.FILL);
      postInvalidateDelayed(100);
    }
  }
  private static final class Renderer implements LabRenderer {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    public void draw(Canvas c, Scene scene, Projection p, String selected, boolean values) {
      double t = WaveLab.time(scene);
      boolean water = false;
      double total = 0;
      for (int i = 0; i < scene.objects.size(); i++) {
        SceneObject o = scene.objects.get(i);
        if (o.typeId.equals("water-source")) {
          water = true;
          total += o.number("amplitude");
        }
      }
      if (water) {
        for (int row = 0; row < 20; row++)
          for (int col = 0; col < 36; col++) {
            double value = WaveLab.signal(scene, col * .09, row * .09, t) / Math.max(.001, total);
            int a = (int) (50 * Math.min(1, Math.abs(value)));
            paint.setColor(value >= 0 ? Color.argb(a, 90, 126, 181) : Color.argb(a, 137, 100, 163));
            c.drawRect(
                p.x(col * .09), p.y(row * .09), p.x((col + 1) * .09), p.y((row + 1) * .09), paint);
          }
      }
      for (int index = 0; index < scene.objects.size(); index++) {
        SceneObject o = scene.objects.get(index);
        float x = p.x(o.x), y = p.y(o.y);
        paint.setColor(o.id.equals(selected) ? 0xff5a7eb5 : 0xff272b39);
        paint.setStrokeWidth(p.dp(2));
        paint.setStyle(Paint.Style.STROKE);
        if (o.typeId.equals("string")) {
          double length = o.number("length");
          path.reset();
          for (int j = 0; j <= 160; j++) {
            double q = length * j / 160.0;
            float px = p.x(o.x + q),
                  py = p.y(o.y
                      + WaveModel.standing(o.number("amplitude"), o.number("speed"), length,
                          (int) o.number("harmonic"), q, t, o.number("phase")));
            if (j == 0)
              path.moveTo(px, py);
            else
              path.lineTo(px, py);
          }
          c.drawPath(path, paint);
          c.drawLine(x, y - p.dp(18), x, y + p.dp(18), paint);
          c.drawLine(p.x(o.x + length), y - p.dp(18), p.x(o.x + length), y + p.dp(18), paint);
        } else if (o.typeId.equals("water-source") || o.typeId.equals("pulse")) {
          double lambda = o.typeId.equals("pulse")
              ? 100
              : WaveModel.wavelength(o.number("speed"), o.number("frequency"));
          double offset = o.typeId.equals("pulse")
              ? o.number("speed") * t
              : (o.number("speed") * t + o.number("phase") * lambda / (2 * Math.PI)) % lambda;
          paint.setColor(0xff9bb5da);
          for (int j = 0; j < (o.typeId.equals("pulse") ? 1 : 20); j++) {
            double radius = offset + j * lambda;
            if (radius > 0 && radius < 4)
              c.drawCircle(x, y, (float) radius * p.pixelsPerMetre(), paint);
          }
          paint.setColor(o.id.equals(selected) ? 0xff5a7eb5 : 0xff272b39);
          c.drawRect(x - p.dp(9), y - p.dp(12), x + p.dp(9), y + p.dp(12), paint);
          c.drawLine(x, y + p.dp(12), x, y + p.dp(26), paint);
        } else if (o.typeId.equals("speaker")) {
          path.reset();
          path.moveTo(x - p.dp(12), y - p.dp(10));
          path.lineTo(x, y - p.dp(10));
          path.lineTo(x + p.dp(18), y - p.dp(24));
          path.lineTo(x + p.dp(18), y + p.dp(24));
          path.lineTo(x, y + p.dp(10));
          path.lineTo(x - p.dp(12), y + p.dp(10));
          path.close();
          c.drawPath(path, paint);
          paint.setStyle(Paint.Style.FILL);
          for (int row = -2; row <= 2; row++)
            for (int col = 1; col < 35; col++) {
              double q = .1 + col * .07,
                     dx = WaveModel.travelling(o.number("amplitude"), o.number("frequency"),
                         o.number("speed"), q, t, o.number("phase"));
              c.drawCircle(p.x(o.x + q + dx), p.y(o.y + row * .07), p.dp(2), paint);
            }
          paint.setStyle(Paint.Style.STROKE);
        } else {
          c.drawCircle(x, y, p.dp(14), paint);
          c.drawLine(x - p.dp(20), y, x + p.dp(20), y, paint);
          c.drawLine(x, y - p.dp(20), x, y + p.dp(20), paint);
        }
        if (o.id.equals(selected))
          c.drawCircle(x, y, p.dp(28), paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(p.dp(14));
        if (values)
          c.drawText(o.typeId.equals("string")  ? "Струна"
                  : o.typeId.equals("speaker")  ? "Динамік · ↔"
                  : o.typeId.equals("detector") ? "Датчик"
                  : o.typeId.equals("pulse")    ? "Імпульс"
                                                : "Вібратор",
              x, y - p.dp(34), paint);
      }
      paint.setStyle(Paint.Style.FILL);
      paint.setTextSize(p.dp(14));
      paint.setColor(0xff777d8f);
      if (water)
        c.drawText("Карта зміщення: +A / 0 / −A", p.x(.05), p.y(1.65), paint);
    }
    public String hitTest(Scene scene, Projection p, float x, float y) {
      for (int i = scene.objects.size() - 1; i >= 0; i--) {
        SceneObject o = scene.objects.get(i);
        if (o.typeId.equals("string")) {
          if (x >= p.x(o.x) - p.dp(16) && x <= p.x(o.x + o.number("length")) + p.dp(16)
              && Math.abs(y - p.y(o.y)) < p.dp(34))
            return o.id;
        } else if (Math.hypot(x - p.x(o.x), y - p.y(o.y)) < p.dp(28))
          return o.id;
      }
      return null;
    }
  }
}
