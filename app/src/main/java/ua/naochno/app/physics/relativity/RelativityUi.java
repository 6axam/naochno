package ua.naochno.app.physics.relativity;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.*;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;
public final class RelativityUi implements LabUi {
  private final Renderer renderer = new Renderer();
  public LabRenderer renderer() {
    return renderer;
  }
  public List<DisplayOption> displayOptions() {
    return Arrays.asList(new DisplayOption("light", "Світлові імпульси", true),
        new DisplayOption("events", "Події та стрілки", true));
  }
  public void setDisplayOption(String id, boolean enabled) {
    if (id.equals("light"))
      renderer.light = enabled;
    if (id.equals("events"))
      renderer.events = enabled;
  }
  public List<PlotSpec> plots() {
    return Arrays.asList(
        new PlotSpec("t", "Координатний час платформи", "Час показу, с", "t", "нс"),
        new PlotSpec("tau", "Власний час поїзда", "Час показу, с", "τ", "нс"));
  }
  public double plotValue(LabSession s, String id, String object) {
    SceneObject train = RelativityLab.train(s.scene());
    if (train == null)
      return Double.NaN;
    return RelativityLab.time(s.scene()) * 1e9
        / (id.equals("tau") ? RelativityModel.gamma(train.number("beta")) : 1);
  }
  public View inspectorSection(Context c, LabSession s, SceneObject selected, Runnable changed) {
    LinearLayout box = new LinearLayout(c);
    box.setOrientation(LinearLayout.VERTICAL);
    TextView formula = new TextView(c);
    formula.setTextSize(14);
    formula.setText("γ=1/√(1−β²) · Δt=γΔτ · L=L₀/γ\nx′=γ(x−vt) · t′=γ(t−vx/c²)\nКоординати "
                    + "спалахів — повні події, не одночасний знімок.");
    box.addView(formula);
    SceneObject train = RelativityLab.train(s.scene());
    if (train != null) {
      TextView label = new TextView(c);
      label.setText("v/c: 0…0,99");
      label.setTextSize(14);
      box.addView(label);
      SeekBar seek = new SeekBar(c);
      seek.setMax(99);
      seek.setProgress((int) Math.round(train.number("beta") * 100));
      seek.setEnabled(!train.locked);
      seek.setContentDescription("Швидкість поїзда як частка швидкості світла");
      seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
        public void onStartTrackingTouch(SeekBar b) {}
        public void onProgressChanged(SeekBar b, int value, boolean user) {}
        public void onStopTrackingTouch(SeekBar b) {
          try {
            s.apply(Commands.property(
                train.id, RelativityLab.TRAIN.property("beta"), b.getProgress() / 100.0));
            changed.run();
          } catch (IllegalArgumentException ignored) {
          }
        }
      });
      box.addView(seek,
          new LinearLayout.LayoutParams(
              -1, (int) (48 * c.getResources().getDisplayMetrics().density)));
      Button frame = new Button(c);
      frame.setText("Змінити систему відліку");
      frame.setEnabled(!train.locked);
      frame.setOnClickListener(v -> {
        s.apply(Commands.property(train.id, RelativityLab.TRAIN.property("train-frame"),
            !(Boolean) train.properties.get("train-frame")));
        changed.run();
      });
      box.addView(frame);
    }
    return box;
  }
  private static final class Renderer implements LabRenderer {
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    boolean light = true, events = true;
    private double displayedX(SceneObject o, SceneObject train, double time, boolean frame) {
      double beta = train.number("beta"), gamma = RelativityModel.gamma(beta);
      if (o.typeId.equals("train"))
        return frame ? o.x : o.x + beta * RelativityModel.C * time;
      if (o.typeId.equals("light-clock"))
        return frame ? o.x : train.x + (o.x - train.x) / gamma + beta * RelativityModel.C * time;
      if (o.typeId.equals("flash"))
        return frame
            ? train.x + RelativityModel.transformedX(o.x - train.x, o.number("event-time"), beta)
            : o.x;
      return frame ? train.x + (o.x - train.x) / gamma - beta * RelativityModel.C * time / gamma
                   : o.x;
    }
    public void draw(Canvas c, Scene s, Projection p, String selected, boolean values) {
      SceneObject train = RelativityLab.train(s);
      if (train == null) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff777d8f);
        paint.setTextSize(p.dp(14));
        c.drawText("Додайте поїзд, що задає інерціальну систему", p.x(.1), p.y(.7), paint);
        return;
      }
      double beta = train.number("beta"), gamma = RelativityModel.gamma(beta),
             time = RelativityLab.time(s);
      boolean frame = (Boolean) train.properties.get("train-frame");
      for (int i = 0; i < s.objects.size(); i++) {
        SceneObject o = s.objects.get(i);
        double wx = displayedX(o, train, time, frame);
        float x = p.x(wx), y = p.y(o.y);
        paint.setStrokeWidth(p.dp(2));
        paint.setColor(o.id.equals(selected) ? 0xff5a7eb5 : 0xff272b39);
        paint.setStyle(Paint.Style.STROKE);
        if (o.typeId.equals("train")) {
          float half = (float) (o.number("length") / (frame ? 1 : gamma) / 2) * p.pixelsPerMetre();
          c.drawRoundRect(
              x - half, y - p.dp(38), x + half, y + p.dp(38), p.dp(12), p.dp(12), paint);
          for (int j = -1; j <= 1; j++)
            c.drawRect(x + j * half * .5f - p.dp(12), y - p.dp(22), x + j * half * .5f + p.dp(12),
                y + p.dp(7), paint);
          c.drawCircle(x - half * .65f, y + p.dp(46), p.dp(8), paint);
          c.drawCircle(x + half * .65f, y + p.dp(46), p.dp(8), paint);
          observer(c, p, x, y - p.dp(65));
        } else if (o.typeId.equals("platform")) {
          float width = p.pixelsPerMetre() * (float) (2.5 / (frame ? gamma : 1));
          c.drawLine(x - width / 2, y, x + width / 2, y, paint);
          for (int j = -5; j <= 5; j++)
            c.drawLine(x + j * width / 12, y, x + j * width / 12 - p.dp(8), y + p.dp(8), paint);
          observer(c, p, x, y - p.dp(20));
        } else if (o.typeId.equals("light-clock")) {
          float h = (float) train.number("height") * p.pixelsPerMetre();
          c.drawLine(x - p.dp(16), y, x + p.dp(16), y, paint);
          c.drawLine(x - p.dp(16), y + h, x + p.dp(16), y + h, paint);
          if (light) {
            float py = p.y(o.y + RelativityModel.lightClockY(time, beta, train.number("height")));
            double proper = time / gamma,
                   lastProper = Math.floor(RelativityModel.C * proper / train.number("height"))
                * train.number("height") / RelativityModel.C;
            double previousX = frame
                ? o.x
                : train.x + (o.x - train.x) / gamma + beta * RelativityModel.C * lastProper * gamma;
            float previousY = p.y(o.y
                + RelativityModel.lightClockY(lastProper * gamma, beta, train.number("height")));
            paint.setColor(0xff5a7eb5);
            c.drawLine(p.x(previousX), previousY, x, py, paint);
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(x, py, p.dp(5), paint);
          }
        } else if (o.typeId.equals("relativity-ruler")) {
          float length = p.pixelsPerMetre() / (float) (frame ? gamma : 1);
          c.drawLine(x, y, x + length, y, paint);
          for (int j = 0; j <= 10; j++)
            c.drawLine(
                x + length * j / 10, y - p.dp(j % 5 == 0 ? 12 : 6), x + length * j / 10, y, paint);
        } else if (events) {
          for (int j = 0; j < 8; j++) {
            double a = j * Math.PI / 4;
            c.drawLine(x + (float) Math.cos(a) * p.dp(7), y + (float) Math.sin(a) * p.dp(7),
                x + (float) Math.cos(a) * p.dp(22), y + (float) Math.sin(a) * p.dp(22), paint);
          }
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0xff5a7eb5);
        if (o.id.equals(selected))
          c.drawCircle(x, y, p.dp(32), paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff272b39);
        paint.setTextSize(p.dp(14));
        if (values)
          c.drawText(o.typeId.equals("train")      ? "Поїзд S′"
                  : o.typeId.equals("platform")    ? "Платформа S"
                  : o.typeId.equals("light-clock") ? "Світловий годинник"
                  : o.typeId.equals("flash")       ? "Подія (x,t)"
                                                   : "Лінійка · 1 м у S",
              x - p.dp(26), y - p.dp(o.typeId.equals("train") ? 90 : 40), paint);
      }
      paint.setStyle(Paint.Style.FILL);
      paint.setColor(0xff777d8f);
      paint.setTextSize(p.dp(14));
      c.drawText(
          frame ? "Система S′ поїзда · τ = t/γ" : "Система S платформи · світло має швидкість c",
          p.x(.05), p.y(1.7), paint);
    }
    private void observer(Canvas c, Projection p, float x, float y) {
      c.drawCircle(x, y - p.dp(12), p.dp(6), paint);
      c.drawLine(x, y - p.dp(6), x, y + p.dp(12), paint);
      c.drawLine(x, y + p.dp(2), x - p.dp(8), y + p.dp(8), paint);
      c.drawLine(x, y + p.dp(2), x + p.dp(8), y + p.dp(8), paint);
    }
    public String hitTest(Scene s, Projection p, float x, float y) {
      SceneObject train = RelativityLab.train(s);
      if (train == null) {
        for (SceneObject o : s.objects)
          if (Math.hypot(x - p.x(o.x), y - p.y(o.y)) < p.dp(32))
            return o.id;
        return null;
      }
      boolean frame = (Boolean) train.properties.get("train-frame");
      for (int i = s.objects.size() - 1; i >= 0; i--) {
        SceneObject o = s.objects.get(i);
        double wx = displayedX(o, train, RelativityLab.time(s), frame);
        if (o.typeId.equals("train")) {
          if (Math.abs(x - p.x(wx)) < o.number("length")
                      / (frame ? 1 : RelativityModel.gamma(train.number("beta"))) / 2
                      * p.pixelsPerMetre()
              && Math.abs(y - p.y(o.y)) < p.dp(40))
            return o.id;
        } else if (Math.hypot(x - p.x(wx), y - p.y(o.y)) < p.dp(35))
          return o.id;
      }
      return null;
    }
  }
}
