package ua.naochno.app.physics.measurement;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.*;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;
public final class MeasurementUi implements LabUi {
  private final Renderer renderer = new Renderer();
  private final JawTool jaw = new JawTool();
  private boolean reveal;
  public LabRenderer renderer() {
    return renderer;
  }
  public boolean showProperty(SceneObject o, PropertySpec property) {
    return !MeasurementModel.sample(o) || reveal;
  }
  public List<LabTool> tools() {
    return Collections.singletonList(jaw);
  }
  public List<DisplayOption> displayOptions() {
    return Arrays.asList(new DisplayOption("divisions", "Поділки приладів", true),
        new DisplayOption("contacts", "Ознаки прикладеного приладу", true));
  }
  public void setDisplayOption(String id, boolean enabled) {
    if (id.equals("divisions"))
      renderer.divisions = enabled;
    if (id.equals("contacts"))
      renderer.contacts = enabled;
  }
  private static TextView text(Context c, String value) {
    TextView t = new TextView(c);
    t.setTextSize(14);
    t.setTextColor(0xff272b39);
    t.setText(value);
    return t;
  }
  public View inspectorSection(
      Context c, LabSession session, SceneObject selected, Runnable changed) {
    LinearLayout box = new LinearLayout(c);
    box.setOrientation(LinearLayout.VERTICAL);
    if (!MeasurementModel.sample(selected)) {
      MeasurementModel.Reading reading = MeasurementModel.read(session.scene(), selected);
      box.addView(text(c, reading.message));
      Button record = new Button(c);
      record.setText("Записати вимірювання")
      ;
      record.setEnabled(reading.valid && !selected.locked)
      ;
      record.setOnClickListener(v -> {
        try {
          session.apply(MeasurementModel.record(selected.id));
          changed.run();
        } catch (IllegalArgumentException error) {
          Toast.makeText(c, error.getMessage(), Toast.LENGTH_SHORT).show();
        }
      })
      ;
      box.addView(record);
      if (reading.sampleId != null)
        addTable(box, c, session, reading.sampleId);
      return box;
    }
    Button check = new Button(c);
    check.setText(reveal ? "Приховати внутрішні значення" : "Перевірити");
    check.setOnClickListener(v -> {
      reveal = !reveal;
      changed.run();
    });
    box.addView(check);
    if (reveal)
      box.addView(text(c,
          "Внутрішня густина для перевірки: "
              + Units.format(MeasurementModel.density(
                  selected.number("mass"), MeasurementModel.volume(selected)))
              + " кг/м³"));
    else
      box.addView(text(c,
          "Внутрішні точні розміри, маса й об’єм приховані. Прикладіть прилад і запишіть "
              + "відліки."));
    addTable(box, c, session, selected.id);
    Button clear = new Button(c);
    clear.setText("Очистити таблицю цього тіла");
    clear.setOnClickListener(v
        -> new AlertDialog.Builder(c)
            .setTitle("Очистити вимірювання?")
            .setMessage("Записи цього тіла буде видалено. Дію можна скасувати.")
            .setNegativeButton("Скасувати", null)
            .setPositiveButton("Очистити",
                (d, w) -> {
                  session.apply(MeasurementModel.clear(selected.id));
                  changed.run();
                })
            .show());
    box.addView(clear);
    return box;
  }
  private void addTable(LinearLayout box, Context c, LabSession session, String sample) {
    for (String quantity : Arrays.asList("length", "mass", "volume")) {
      MeasurementModel.Summary summary =
          MeasurementModel.summary(session.scene(), sample, quantity);
      if (summary.count == 0)
        continue;
      double factor = quantity.equals("mass") ? 1000 : quantity.equals("volume") ? 1e6 : 1000;
      String unit = quantity.equals("mass") ? "г" : quantity.equals("volume") ? "мл" : "мм";
      box.addView(text(c,
          (quantity.equals("mass")            ? "Маса"
                  : quantity.equals("volume") ? "Об’єм"
                                              : "Довжина")
              + " · " + unit));
      LinearLayout header = new LinearLayout(c);
      header.addView(text(c, "№"), new LinearLayout.LayoutParams(0, -2, 1));
      header.addView(text(c, "Відлік"), new LinearLayout.LayoutParams(0, -2, 2));
      header.addView(text(c, "±Δ"), new LinearLayout.LayoutParams(0, -2, 2));
      box.addView(header);
      int row = 0;
      for (Scene.Connection link : session.scene().connections) {
        if (!link.fromId.equals(sample) || !link.fromPort.equals(quantity))
          continue;
        LinearLayout line = new LinearLayout(c);
        line.addView(text(c, Integer.toString(++row)), new LinearLayout.LayoutParams(0, -2, 1));
        line.addView(text(c, Units.format(session.scene().state.get(link.id + "/value") * factor)),
            new LinearLayout.LayoutParams(0, -2, 2));
        line.addView(
            text(c, Units.format(session.scene().state.get(link.id + "/uncertainty") * factor)),
            new LinearLayout.LayoutParams(0, -2, 2));
        box.addView(line);
      }
      box.addView(text(c,
          "Середнє: " + Units.format(summary.mean * factor) + " " + unit + "; ±"
              + Units.format(summary.absolute * factor) + " " + unit + " ("
              + (summary.mean == 0 ? "не визначена" : Units.format(summary.relative))
              + "%).\nΔ=max(піврозмах, інструментальна межа)."));
    }
  }
  private final class JawTool implements LabTool {
    private String id;
    private double candidate;
    public String id() {
      return "caliper-jaw";
    }
    public String label() {
      return "Губка";
    }
    public boolean input(Input in, LabSession session) {
      if (in.action == Input.Action.DOWN) {
        if (in.handleId == null || !in.handleId.startsWith("jaw:"))
          return false;
        id = in.handleId.substring(4);
        SceneObject o = session.scene().object(id);
        if (o.locked) {
          id = null;
          return false;
        }
        candidate = o.number("opening");
        renderer.previewId = id;
        renderer.preview = candidate;
        return true;
      }
      if (id == null)
        return false;
      SceneObject o = session.scene().object(id);
      candidate = Math.max(MeasurementModel.minimumJaw(session.scene(), o),
          Math.min(.2, (in.x - o.x) * Math.cos(o.angle) + (in.y - o.y) * Math.sin(o.angle)));
      renderer.preview = candidate;
      if (in.action == Input.Action.UP) {
        session.apply(Commands.property(id, MeasurementLab.CALIPER.property("opening"), candidate));
        cancel();
      }
      return true;
    }
    public void cancel() {
      id = null;
      renderer.previewId = null;
    }
  }
  private static final class Renderer implements LabRenderer {
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    boolean divisions = true, contacts = true;
    String previewId;
    double preview;
    Scene cache;
    final Map<String, String> readings = new HashMap<>();
    final String[] centimetres = new String[31], millilitres = new String[11];
    Renderer() {
      for (int i = 0; i < centimetres.length; i++) centimetres[i] = Integer.toString(i);
      for (int i = 0; i < millilitres.length; i++) millilitres[i] = Integer.toString(i * 10);
    }
    private void cache(Scene s) {
      if (cache == s)
        return;
      cache = s;
      readings.clear();
      for (int i = 0; i < s.objects.size(); i++) {
        SceneObject o = s.objects.get(i);
        if (MeasurementModel.sample(o))
          continue;
        MeasurementModel.Reading r = MeasurementModel.read(s, o);
        if (r.valid) {
          double factor = r.quantity.equals("mass") ? 1000
              : r.quantity.equals("volume")         ? 1e6
                                                    : 1000;
          readings.put(o.id,
              Units.format(r.value * factor)
                  + (r.quantity.equals("mass")          ? " г"
                          : r.quantity.equals("volume") ? " мл"
                                                        : " мм"));
        }
      }
    }
    public void draw(Canvas c, Scene s, Projection p, String selected, boolean values) {
      cache(s);
      for (int i = 0; i < s.objects.size(); i++) {
        SceneObject o = s.objects.get(i);
        float x = p.x(o.x), y = p.y(o.y);
        paint.setColor(o.id.equals(selected) ? 0xff5a7eb5 : 0xff272b39);
        paint.setStrokeWidth(p.dp(2));
        paint.setStyle(Paint.Style.STROKE);
        if (MeasurementModel.sample(o)) {
          c.save();
          c.translate(x, y);
          c.rotate((float) Math.toDegrees(o.angle));
          float length = (float) MeasurementModel.length(o) * p.pixelsPerMetre(),
                height = (float) MeasurementModel.height(o) * p.pixelsPerMetre();
          if (o.typeId.equals("sphere"))
            c.drawCircle(0, 0, length / 2, paint);
          else if (o.typeId.equals("block"))
            c.drawRect(-length / 2, -height / 2, length / 2, height / 2, paint);
          else if (o.typeId.equals("liquid")) {
            c.drawRect(-length / 2, -height / 2, length / 2, height / 2, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x905a7eb5);
            c.drawRect(-length / 2 + p.dp(2), -height / 5, length / 2 - p.dp(2),
                height / 2 - p.dp(2), paint);
          } else {
            path.reset();
            for (int vertex = 0; vertex < MeasurementModel.IRREGULAR_VERTICES; vertex++) {
              float vx = (float) (MeasurementModel.irregularX(vertex) * length),
                    vy = (float) (MeasurementModel.irregularY(vertex) * height);
              if (vertex == 0)
                path.moveTo(vx, vy);
              else
                path.lineTo(vx, vy);
            }
            path.close();
            c.drawPath(path, paint);
          }
          c.restore();
        } else if (o.typeId.equals("ruler") || o.typeId.equals("caliper")) {
          c.save();
          c.translate(x, y);
          c.rotate((float) Math.toDegrees(o.angle));
          float length =
              (float) (o.typeId.equals("ruler") ? o.number("range") : .2) * p.pixelsPerMetre();
          c.drawRect(0, 0, length, p.dp(20), paint);
          if (divisions && o.typeId.equals("ruler")) {
            RulerScale.draw(c, paint, p, o.number("range"), o.number("division"), 20);
          } else if (divisions) {
            double division = o.number("division"),
                   range = o.typeId.equals("ruler") ? o.number("range") : .2;
            int stride = Math.max(1, (int) Math.ceil(p.dp(3) / (division * p.pixelsPerMetre()))),
                count = (int) Math.floor(range / division);
            for (int tick = 0; tick <= count; tick += stride) {
              float tx = (float) (tick * division) * p.pixelsPerMetre();
              c.drawLine(tx, 0, tx, p.dp(tick % 10 == 0 ? 12 : 6), paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setTextSize(p.dp(12));
            for (int cm = 0; cm <= Math.floor(range * 100); cm += 2)
              c.drawText(centimetres[cm], cm * .01f * p.pixelsPerMetre(), p.dp(36), paint);
            paint.setStyle(Paint.Style.STROKE);
          }
          if (o.typeId.equals("caliper")) {
            float opening = (float) (o.id.equals(previewId) ? preview : o.number("opening"))
                * p.pixelsPerMetre();
            c.drawLine(0, 0, 0, -p.dp(40), paint);
            c.drawLine(opening, 0, opening, -p.dp(40), paint);
            c.drawCircle(opening, p.dp(10), p.dp(10), paint);
          }
          c.restore();
        } else if (o.typeId.equals("balance")) {
          float half = .045f * p.pixelsPerMetre(), panY = p.y(o.y - .025);
          c.drawLine(x - half, panY, x + half, panY, paint);
          c.drawLine(x, panY, x, y, paint);
          c.drawRoundRect(
              x - p.dp(36), y - p.dp(4), x + p.dp(36), y + p.dp(26), p.dp(5), p.dp(5), paint);
        } else {
          float half = .025f * p.pixelsPerMetre(), top = p.y(o.y - .1);
          double displaced = 0;
          MeasurementModel.Reading reading = MeasurementModel.read(s, o);
          if (reading.valid)
            displaced = MeasurementModel.volume(s.object(reading.sampleId));
          float water =
              p.y(o.y - (o.number("base-volume") + displaced) / MeasurementModel.CYLINDER_AREA);
          paint.setStyle(Paint.Style.FILL);
          paint.setColor(0x485a7eb5);
          c.drawRect(x - half, water, x + half, y, paint);
          paint.setStyle(Paint.Style.STROKE);
          paint.setColor(0xff272b39);
          c.drawLine(x - half, top, x - half, y, paint);
          c.drawLine(x + half, top, x + half, y, paint);
          c.drawLine(x - half, y, x + half, y, paint);
          if (divisions) {
            paint.setTextSize(p.dp(12));
            for (int ml = 0; ml <= 100; ml += 10) {
              float ty = p.y(o.y - ml * 1e-6 / MeasurementModel.CYLINDER_AREA);
              c.drawLine(x + half - p.dp(ml % 20 == 0 ? 12 : 6), ty, x + half, ty, paint);
              if (ml % 20 == 0) {
                paint.setStyle(Paint.Style.FILL);
                c.drawText(millilitres[ml / 10], x - half - p.dp(28), ty, paint);
                paint.setStyle(Paint.Style.STROKE);
              }
            }
          }
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0xff5a7eb5);
        if (o.id.equals(selected))
          c.drawCircle(x, y, p.dp(25), paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff272b39);
        paint.setTextSize(p.dp(14));
        if (values)
          c.drawText(MeasurementLab.type(o.typeId).labelUk, x - p.dp(25),
              y - p.dp(MeasurementModel.sample(o) ? 45 : 60), paint);
        String reading = readings.get(o.id);
        if (reading != null) {
          paint.setColor(0xff5a7eb5);
          c.drawText(reading, x + p.dp(contacts ? 20 : 0), y + p.dp(52), paint);
          if (contacts)
            c.drawText("✓", x - p.dp(20), y + p.dp(52), paint);
        }
      }
    }
    public String hitTest(Scene s, Projection p, float x, float y) {
      for (int i = s.objects.size() - 1; i >= 0; i--) {
        SceneObject o = s.objects.get(i);
        if (o.typeId.equals("ruler") || o.typeId.equals("caliper")) {
          double dx = p.worldX(x) - o.x, dy = p.worldY(y) - o.y,
                 along = dx * Math.cos(o.angle) + dy * Math.sin(o.angle),
                 across = -dx * Math.sin(o.angle) + dy * Math.cos(o.angle);
          if (along >= -.01 && along <= (o.typeId.equals("ruler") ? o.number("range") : .2)
              && Math.abs(across * p.pixelsPerMetre()) < p.dp(25))
            return o.id;
        } else if (o.typeId.equals("cylinder")) {
          if (Math.abs(x - p.x(o.x)) < .03 * p.pixelsPerMetre() && y >= p.y(o.y - .1)
              && y <= p.y(o.y) + p.dp(18))
            return o.id;
        } else if (MeasurementModel.sample(o)) {
          MeasurementModel.Bounds bounds = MeasurementModel.bounds(o);
          float padding = p.dp(12);
          if (x >= p.x(bounds.minX) - padding && x <= p.x(bounds.maxX) + padding
              && y >= p.y(bounds.minY) - padding && y <= p.y(bounds.maxY) + padding)
            return o.id;
        } else if (Math.hypot(x - p.x(o.x), y - p.y(o.y)) < p.dp(45))
          return o.id;
      }
      return null;
    }
    public Handle hitHandle(Scene s, Projection p, float x, float y) {
      for (int i = s.objects.size() - 1; i >= 0; i--) {
        SceneObject o = s.objects.get(i);
        if (!o.typeId.equals("caliper") || o.locked)
          continue;
        double open = o.number("opening");
        float hx = p.x(o.x + open * Math.cos(o.angle)),
              hy = p.y(o.y + open * Math.sin(o.angle)) + p.dp(10);
        if (Math.hypot(x - hx, y - hy) < p.dp(22))
          return new Handle("caliper-jaw", "jaw:" + o.id);
      }
      return null;
    }
  }
}
