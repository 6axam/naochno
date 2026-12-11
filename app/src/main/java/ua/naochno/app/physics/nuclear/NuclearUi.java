package ua.naochno.app.physics.nuclear;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.TextView;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;
public final class NuclearUi implements LabUi {
  private final Renderer renderer = new Renderer();
  public LabRenderer renderer() {
    return renderer;
  }
  public List<DisplayOption> displayOptions() {
    return Arrays.asList(new DisplayOption("ensemble", "Умовна карта ансамблю", true),
        new DisplayOption("radiation", "Схеми α / β⁻ / γ", true));
  }
  public void setDisplayOption(String id, boolean enabled) {
    if (id.equals("ensemble"))
      renderer.ensemble = enabled;
    if (id.equals("radiation"))
      renderer.radiation = enabled;
  }
  public List<PlotSpec> plots() {
    return Arrays.asList(new PlotSpec("n", "Фактичне число ядер", "Час показу, с", "N", "ядер"),
        new PlotSpec("mean", "Середня крива N₀exp(−λt)", "Час показу, с", "N̄", "ядер"),
        new PlotSpec("activity", "Активність", "Час показу, с", "A", "Бк"),
        new PlotSpec("events", "Випадкові події за крок", "Час показу, с", "Події", ""));
  }
  public double plotValue(LabSession session, String plot, String object) {
    SceneObject sample = NuclearLab.sampleFor(session.scene(), object);
    if (sample == null)
      return Double.NaN;
    if (plot.equals("n"))
      return NuclearLab.alive(session.scene(), sample);
    if (plot.equals("mean"))
      return NuclearLab.mean(session.scene(), sample);
    if (plot.equals("activity"))
      return DecayModel.LN2 / NuclearLab.halfLife(sample)
          * NuclearLab.alive(session.scene(), sample);
    Double events = session.scene().state.get(sample.id + "/events");
    return events == null ? 0 : events;
  }
  public View inspectorSection(Context c, LabSession s, SceneObject o, Runnable changed) {
    TextView text = new TextView(c);
    text.setTextSize(14);
    if (o.typeId.equals("shield"))
      text.setText("Якісна довідка, не розрахунок дози:\nα — зупиняється папером; β — "
          + "послаблюється тонким металом; γ — потребує значно більшого екранування. "
          + "Геометрія, енергія й товщина тут не моделюються; екран не змінює розпади.");
    else if (o.typeId.equals("reaction")) {
      ReactionScheme scheme = ReactionScheme.example((int) o.number("mode"));
      StringBuilder description = new StringBuilder("До:\n");
      for (ReactionScheme.Particle p : scheme.before)
        description.append(p.label).append(" · Z=").append(p.z).append(" A=").append(p.a).append('\n');
      description.append("Після:\n");
      for (ReactionScheme.Particle p : scheme.after)
        description.append(p.label).append(" · Z=").append(p.z).append(" A=").append(p.a).append('\n');
      description.append("Суми Z та A однакові. Це схема, не прогноз процесу.");
      text.setText(description.toString());
    } else if (o.typeId.equals("nucleus"))
      text.setText("α: (Z,A) → (Z−2,A−4) + (2,4)\nβ⁻: (Z,A) → (Z+1,A) + e⁻ + антинейтрино\nγ: Z,A "
          + "сталі; змінюється енергія\nЦе баланс, а не прогноз каналу розпаду.");
    else
      text.setText("p=1−exp(−λΔt), λ=ln2/T½\nN̄=N₀exp(−λt), A=λN\nВибірка випадкова; seed відтворює "
          + "вибірку. Графіки мають час показу на осі x; фізичний час наведено у показах. "
          + "T½: IAEA SSG-26 (2012), Appendix II.");
    return text;
  }
  private static final class Renderer implements LabRenderer {
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    boolean ensemble = true, radiation = true;
    public void draw(Canvas c, Scene s, Projection p, String selected, boolean values) {
      for (int i = 0; i < s.objects.size(); i++) {
        SceneObject o = s.objects.get(i);
        float x = p.x(o.x), y = p.y(o.y);
        paint.setStrokeWidth(p.dp(2));
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(o.id.equals(selected) ? 0xff5a7eb5 : 0xff272b39);
        if (NuclearLab.sample(o)) {
          c.drawRoundRect(
              x - p.dp(50), y - p.dp(50), x + p.dp(50), y + p.dp(50), p.dp(10), p.dp(10), paint);
          if (ensemble) {
            int initial = (int) o.number("count"), points = Math.min(100, initial),
                survivors = (int) Math.round(points * NuclearLab.alive(s, o) / (double) initial);
            paint.setStyle(Paint.Style.FILL);
            for (int j = 0; j < points; j++) {
              float markerX = x - p.dp(40) + (j % 10) * p.dp(9),
                    markerY = y - p.dp(40) + (j / 10) * p.dp(9);
              if (j < survivors) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xff5a7eb5);
                c.drawCircle(markerX, markerY, p.dp(3), paint);
              } else {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(p.dp(1.5f));
                paint.setColor(0xff777d8f);
                c.drawLine(markerX - p.dp(3), markerY - p.dp(3), markerX + p.dp(3),
                    markerY + p.dp(3), paint);
                c.drawLine(markerX - p.dp(3), markerY + p.dp(3), markerX + p.dp(3),
                    markerY - p.dp(3), paint);
              }
            }
          }
        } else if (o.typeId.equals("counter")) {
          c.drawRoundRect(
              x - p.dp(35), y - p.dp(28), x + p.dp(35), y + p.dp(28), p.dp(8), p.dp(8), paint);
          c.drawLine(x - p.dp(20), y + p.dp(12), x - p.dp(5), y + p.dp(12), paint);
          c.drawLine(x - p.dp(5), y + p.dp(12), x, y - p.dp(14), paint);
          c.drawLine(x, y - p.dp(14), x + p.dp(5), y + p.dp(12), paint);
          c.drawLine(x + p.dp(5), y + p.dp(12), x + p.dp(22), y + p.dp(12), paint);
        } else if (o.typeId.equals("shield")) {
          c.drawRect(x - p.dp(10), y - p.dp(55), x + p.dp(10), y + p.dp(55), paint);
          for (int j = -4; j <= 4; j++)
            c.drawLine(x - p.dp(10), y + p.dp(j * 10), x + p.dp(10), y + p.dp(j * 10 + 10), paint);
        } else if (o.typeId.equals("reaction")) {
          c.drawRoundRect(x - p.dp(125), y - p.dp(48), x + p.dp(125), y + p.dp(48),
              p.dp(8), p.dp(8), paint);
          paint.setStyle(Paint.Style.FILL);
          paint.setTextSize(p.dp(14));
          boolean fission = o.number("mode") == 0;
          c.drawText(fission ? "Поділ · Z/A" : "Синтез · Z/A", x - p.dp(110), y - p.dp(25), paint);
          c.drawText(fission ? "До: U-235 (92/235) + n (0/1)"
                             : "До: дейтерій (1/2) + тритій (1/3)", x - p.dp(110), y, paint);
          c.drawText(fission ? "Після: Ba-141 (56/141) + Kr-92 (36/92)"
                             : "Після: He-4 (2/4) + n (0/1)", x - p.dp(110), y + p.dp(20), paint);
          if (fission)
            c.drawText("+ 3 нейтрони (0/1 кожен)", x - p.dp(110), y + p.dp(40), paint);
        } else {
          paint.setStyle(Paint.Style.FILL);
          for (int j = 0; j < 24; j++) {
            double angle = j * 2.3999632297;
            float radius = p.dp(7) * (float) Math.sqrt(j);
            paint.setColor(j % 2 == 0 ? 0xff5a7eb5 : 0xff777d8f);
            c.drawCircle(x + (float) Math.cos(angle) * radius, y + (float) Math.sin(angle) * radius,
                p.dp(6), paint);
          }
          if (radiation) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(0xff5a7eb5);
            c.drawLine(x + p.dp(40), y, x + p.dp(90), y, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextSize(p.dp(18));
            c.drawText(o.number("mode") == 0 ? "α"
                    : o.number("mode") == 1  ? "β⁻"
                                             : "γ",
                x + p.dp(95), y + p.dp(6), paint);
          }
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0xff5a7eb5);
        if (o.id.equals(selected))
          c.drawCircle(x, y, p.dp(65), paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(p.dp(14));
        paint.setColor(0xff272b39);
        if (values)
          c.drawText(o.typeId.equals("co60")   ? "Co-60 · β⁻,γ"
                  : o.typeId.equals("c14")     ? "C-14 · β⁻"
                  : o.typeId.equals("counter") ? "Лічильник"
                  : o.typeId.equals("shield")  ? "Екран · якісно"
                  : o.typeId.equals("reaction") ? "Схема реакції"
                                               : "Ядро · p⁺ / n",
              x - p.dp(45), y - p.dp(72), paint);
      }
      paint.setStyle(Paint.Style.FILL);
      paint.setTextSize(p.dp(14));
      paint.setColor(0xff777d8f);
      c.drawText("● — залишились; × — розпались · масштабовано", p.x(.05), p.y(1.65), paint);
    }
    public String hitTest(Scene s, Projection p, float x, float y) {
      for (int i = s.objects.size() - 1; i >= 0; i--) {
        SceneObject o = s.objects.get(i);
        if (Math.hypot(x - p.x(o.x), y - p.y(o.y)) < p.dp(58))
          return o.id;
      }
      return null;
    }
  }
}
