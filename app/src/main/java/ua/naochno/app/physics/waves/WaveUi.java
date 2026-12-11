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
  public List<DisplayOption> displayOptions() {
    return Arrays.asList(new DisplayOption("fronts", "Фронти хвиль", true),
        new DisplayOption("map", "Карта знака зміщення", true),
        new DisplayOption("air", "Поздовжні точки повітря", true));
  }
  public void setDisplayOption(String id, boolean enabled) {
    if (id.equals("fronts"))
      renderer.fronts = enabled;
    if (id.equals("map"))
      renderer.map = enabled;
    if (id.equals("air"))
      renderer.air = enabled;
  }
  public List<PlotSpec> plots() {
    return Collections.singletonList(new PlotSpec("signal", "Сигнал датчика", "t, с", "y", "м"));
  }
  public double plotValue(LabSession s, String id, String selected) {
    SceneObject detector = null;
    if (selected != null)
      try {
        SceneObject o = s.scene().object(selected);
        if (o.typeId.equals("detector"))
          detector = o;
      } catch (IllegalArgumentException ignored) {
      }
    if (detector == null)
      for (int i = 0; i < s.scene().objects.size(); i++) {
        SceneObject o = s.scene().objects.get(i);
        if (o.typeId.equals("detector")) {
          detector = o;
          break;
        }
      }
    return detector == null
        ? Double.NaN
        : WaveLab.signal(s.scene(), detector.x, detector.y, WaveLab.time(s.scene()));
  }
  public View inspectorSection(
      Context c, LabSession session, SceneObject selected, Runnable changed) {
    LinearLayout box = new LinearLayout(c);
    box.setOrientation(LinearLayout.VERTICAL);
    TextView formula = new TextView(c);
    formula.setText("λ = v/f · y₁₂ = y₁ + y₂\nСтруна: fₙ = nv/(2L)");
    formula.setTextSize(14);
    box.addView(formula);
    TextView hint = new TextView(c);
    hint.setTextSize(14);
    hint.setText("Оберіть датчик і відкрийте «Ще → Графіки»: сигнал y(t), метри та секунди.");
    box.addView(hint);
    return box;
  }
  private static final class Renderer implements LabRenderer {
    boolean fronts = true, map = true, air = true;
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
      if (water && map) {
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
          for (int j = 0; fronts && j < (o.typeId.equals("pulse") ? 1 : 20); j++) {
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
          for (int row = -2; air && row <= 2; row++)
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
