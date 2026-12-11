package ua.naochno.app.physics.atomic;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.TextView;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;
public final class AtomicUi implements LabUi {
  private final Renderer renderer = new Renderer();
  public LabRenderer renderer() {
    return renderer;
  }
  public List<DisplayOption> displayOptions() {
    return Arrays.asList(new DisplayOption("photons", "Пучки світла", true),
        new DisplayOption("electrons", "Умовні фотоелектрони", true),
        new DisplayOption("levels", "Енергетичні рівні", true));
  }
  public void setDisplayOption(String id, boolean enabled) {
    if (id.equals("photons"))
      renderer.photons = enabled;
    if (id.equals("electrons"))
      renderer.electrons = enabled;
    if (id.equals("levels"))
      renderer.levels = enabled;
  }
  public View inspectorSection(
      Context c, LabSession session, SceneObject selected, Runnable changed) {
    TextView label = new TextView(c);
    label.setTextSize(14);
    label.setText(selected.typeId.equals("hydrogen") || selected.typeId.equals("energy-levels")
                || selected.typeId.equals("spectroscope")
            ? "Eₙ = −13,6/n² еВ\nλ = hc/|E₂−E₁|\nСтрілка вгору — поглинання, вниз — "
              + "випромінювання. Хмара не є орбітою."
            : "Kmax = max(0, hc/λ−A)\nUз = Kmax/e\nЗі збільшенням інтенсивності Kmax не "
              + "змінюється. Точки e⁻ умовні.");
    return label;
  }
  private static final class Renderer implements LabRenderer {
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    boolean photons = true, electrons = true, levels = true;
    final String[] levelNames = {"n=1", "n=2", "n=3", "n=4", "n=5", "n=6", "n=7", "n=8"};
    public void draw(Canvas c, Scene s, Projection p, String selected, boolean values) {
      for (int index = 0; index < s.objects.size(); index++) {
        SceneObject o = s.objects.get(index);
        float x = p.x(o.x), y = p.y(o.y);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(p.dp(2));
        paint.setColor(o.id.equals(selected) ? 0xff5a7eb5 : 0xff272b39);
        if (o.typeId.equals("monochromatic")) {
          c.drawCircle(x, y, p.dp(16), paint);
          c.drawLine(x - p.dp(12), y + p.dp(20), x + p.dp(12), y + p.dp(20), paint);
          c.save();
          c.translate(x, y);
          c.rotate((float) Math.toDegrees(o.angle));
          c.drawLine(0, 0, p.dp(34), 0, paint);
          c.drawLine(p.dp(34), 0, p.dp(26), -p.dp(6), paint);
          c.drawLine(p.dp(34), 0, p.dp(26), p.dp(6), paint);
          if (photons) {
            paint.setColor(spectrumColor(o.number("wavelength") * 1e9));
            paint.setStrokeWidth(p.dp(2));
            c.drawLine(p.dp(35), 0, p.pixelsPerMetre() * 1.8f, 0, paint);
          }
          c.restore();
        } else if (o.typeId.equals("metal-plate")) {
          c.drawLine(x, y - p.dp(34), x, y + p.dp(34), paint);
          c.drawLine(x + p.dp(8), y - p.dp(34), x + p.dp(8), y + p.dp(34), paint);
          c.drawRoundRect(
              x - p.dp(16), y - p.dp(42), x + p.dp(32), y + p.dp(42), p.dp(10), p.dp(10), paint);
          SceneObject light = AtomicLab.lightFor(s, o);
          if (electrons && light != null
              && AtomicModel.idealCurrentDensity(light.number("wavelength"),
                     light.number("intensity"), o.number("work"), o.number("voltage"))
                  > 0) {
            int count = Math.min(20, (int) Math.ceil(light.number("intensity") / 50));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff5a7eb5);
            for (int j = 0; j < count; j++)
              c.drawCircle(
                  p.x(o.x + .15 + (j % 5) * .11), p.y(o.y + ((j / 5) - 1.5) * .07), p.dp(3), paint);
            paint.setTextSize(p.dp(14));
            c.drawText("e⁻ · умовно", p.x(o.x + .15), p.y(o.y + .26), paint);
          }
        } else if (o.typeId.equals("hydrogen")) {
          paint.setStyle(Paint.Style.FILL);
          paint.setColor(0x245a7eb5);
          c.drawCircle(x, y, p.dp(38), paint);
          paint.setColor(0x405a7eb5);
          c.drawCircle(x, y, p.dp(25), paint);
          paint.setColor(0xff5a7eb5);
          c.drawCircle(x, y, p.dp(6), paint);
        } else if (o.typeId.equals("spectroscope")) {
          c.drawRoundRect(
              x - p.dp(18), y - p.dp(24), x + p.dp(18), y + p.dp(24), p.dp(4), p.dp(4), paint);
          SceneObject h = AtomicLab.nearest(s, o, "hydrogen");
          float left = x - p.dp(85), top = y + p.dp(45), width = p.dp(170);
          paint.setStyle(Paint.Style.FILL);
          for (int j = 0; j <= 80; j++) {
            paint.setColor(spectrumColor(400 + j * 5));
            c.drawRect(
                left + j * width / 81, top, left + (j + 1) * width / 81, top + p.dp(16), paint);
          }
          paint.setColor(0xff272b39);
          paint.setTextSize(p.dp(14));
          c.drawText("400", left, top + p.dp(36), paint);
          c.drawText("800 нм", left + width - p.dp(50), top + p.dp(36), paint);
          if (h != null) {
            double lambda =
                AtomicModel.transitionWavelength((int) h.number("from"), (int) h.number("to"))
                * 1e9;
            if (lambda >= 400 && lambda <= 800) {
              float line = left + (float) (lambda - 400) / 400 * width;
              paint.setStrokeWidth(p.dp(3));
              c.drawLine(line, top - p.dp(12), line, top + p.dp(20), paint);
            } else
              c.drawText(lambda < 400 ? "Лінія в УФ" : "Лінія в ІЧ", left, top - p.dp(8), paint);
          }
        } else if (o.typeId.equals("energy-levels")) {
          SceneObject h = AtomicLab.nearest(s, o, "hydrogen");
          if (levels) {
            float top = y - p.dp(75), height = p.dp(140);
            for (int n = 1; n <= 8; n++) {
              float ly = top + height / (n * n);
              paint.setColor(0xff777d8f);
              paint.setStyle(Paint.Style.STROKE);
              c.drawLine(x - p.dp(40), ly, x + p.dp(40), ly, paint);
              paint.setStyle(Paint.Style.FILL);
              paint.setTextSize(p.dp(12));
              c.drawText(levelNames[n - 1], x + p.dp(45), ly + p.dp(4), paint);
            }
            if (h != null) {
              int from = (int) h.number("from"), to = (int) h.number("to");
              float fy = top + height / (from * from), ty = top + height / (to * to);
              paint.setColor(0xff5a7eb5);
              paint.setStrokeWidth(p.dp(3));
              c.drawLine(x, fy, x, ty, paint);
              float direction = ty > fy ? -1 : 1;
              c.drawLine(x, ty, x - p.dp(5), ty + direction * p.dp(8), paint);
              c.drawLine(x, ty, x + p.dp(5), ty + direction * p.dp(8), paint);
            }
          }
        } else {
          c.drawCircle(x, y, p.dp(24), paint);
          paint.setTextSize(p.dp(18));
          paint.setStyle(Paint.Style.FILL);
          c.drawText("I", x - p.dp(3), y + p.dp(6), paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0xff5a7eb5);
        if (o.id.equals(selected))
          c.drawCircle(x, y, p.dp(o.typeId.equals("energy-levels") ? 55 : 45), paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff272b39);
        paint.setTextSize(p.dp(14));
        if (values)
          c.drawText(o.typeId.equals("monochromatic") ? "Світло →"
                  : o.typeId.equals("metal-plate")    ? "Фотоелемент"
                  : o.typeId.equals("hydrogen")       ? "Водень · хмара"
                  : o.typeId.equals("spectroscope")   ? "Спектроскоп"
                  : o.typeId.equals("energy-levels")  ? "Eₙ, еВ"
                                                      : "Детектор",
              x - p.dp(25), y - p.dp(o.typeId.equals("energy-levels") ? 100 : 55), paint);
      }
    }
    private int spectrumColor(double nm) {
      if (nm < 380 || nm > 780)
        return 0xff777d8f;
      double r = 0, g = 0, b = 0;
      if (nm < 440) {
        r = (440 - nm) / 60;
        b = 1;
      } else if (nm < 490) {
        g = (nm - 440) / 50;
        b = 1;
      } else if (nm < 510) {
        g = 1;
        b = (510 - nm) / 20;
      } else if (nm < 580) {
        r = (nm - 510) / 70;
        g = 1;
      } else if (nm < 645) {
        r = 1;
        g = (645 - nm) / 65;
      } else
        r = 1;
      return Color.rgb((int) (r * 210), (int) (g * 190), (int) (b * 210));
    }
    public String hitTest(Scene s, Projection p, float x, float y) {
      for (int i = s.objects.size() - 1; i >= 0; i--) {
        SceneObject o = s.objects.get(i);
        if (Math.hypot(x - p.x(o.x), y - p.y(o.y))
            < p.dp(o.typeId.equals("energy-levels") ? 75 : 40))
          return o.id;
      }
      return null;
    }
  }
}
