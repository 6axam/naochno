package ua.naochno.app.physics.circuits;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.*;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;

public final class CircuitsUi implements LabUi {
  private static String nominal(double value, boolean voltage) {
    String unit = voltage ? "В" : "Ом";
    if (!voltage && Math.abs(value) >= 1e12) { value /= 1e12; unit = "ТОм"; }
    else if (!voltage && Math.abs(value) >= 1e9) { value /= 1e9; unit = "ГОм"; }
    else if (!voltage && Math.abs(value) >= 1e6) { value /= 1e6; unit = "МОм"; }
    else if (!voltage && Math.abs(value) >= 1e3) { value /= 1e3; unit = "кОм"; }
    String number = java.math.BigDecimal.valueOf(value)
        .round(new java.math.MathContext(8)).stripTrailingZeros().toPlainString();
    return " " + number + " " + unit;
  }
  private final CircuitRenderer renderer = new CircuitRenderer();
  private final WireTool wire = new WireTool();
  private final LightAngleTool lightAngle = new LightAngleTool();
  private boolean lightAngleSnap = true;
  public void setLightAngleSnapEnabled(boolean enabled) { lightAngleSnap = enabled; }
  /** Shared-scene proxies have their own visual body and no exposed circuit terminals. */
  public void setOverlayBodies(Set<String> ids) { renderer.overlayBodies = new HashSet<>(ids); }
  public void setExternalBodies(Set<String> ids) {
    renderer.externalBodies = new HashSet<>(ids);
  }
  @Override public void setSimulationRunning(boolean running) { renderer.simulationRunning=running; }
  public double snapMetres() {
    return .005;
  }
  public List<DisplayOption> displayOptions() {
    return Arrays.asList(new DisplayOption("flow-dots", "Рух зарядів", true),
        new DisplayOption("electrons", "Напрям електронів (вимкнено — умовний струм)", true),
        new DisplayOption("current", "Стрілки умовного струму", false));
  }
  public void setDisplayOption(String id, boolean enabled) {
    if (id.equals("current")) renderer.showCurrent = enabled;
    if (id.equals("flow-dots")) renderer.showDots = enabled;
    if (id.equals("electrons")) renderer.electrons = enabled;
  }
  public double rotationStepRadians() {
    return Math.PI / 2;
  }
  public LabRenderer renderer() {
    return renderer;
  }
  public List<LabTool> tools() {
    return Arrays.asList(wire, lightAngle, new WireMoveTool(), new SegmentTool(false), new SegmentTool(true));
  }
  public View inspectorSection(
      Context context, LabSession session, SceneObject selected, Runnable changed) {
    LinearLayout panel = new LinearLayout(context);
    panel.setOrientation(LinearLayout.VERTICAL);
    TextView note = new TextView(context);
    note.setText(
        "Провід: оберіть інструмент «Провід», потім торкніться двох контактів.\nЗамкніть коло двома проводами. I — сила струму, U — напруга.");
    note.setTextSize(14);
    panel.addView(note);
    Button rotate = new Button(context);
    rotate.setText("Повернути на 90°");
    rotate.setEnabled(!selected.locked);
    rotate.setOnClickListener(v -> {
      session.apply(Commands.move(selected.id, selected.x, selected.y, selected.angle + Math.PI / 2));
      changed.run();
    });
    panel.addView(rotate);
    Button cancel = new Button(context);
    cancel.setText("Скасувати незавершений провід");
    cancel.setOnClickListener(v -> {
      wire.cancel();
      changed.run();
    });
    panel.addView(cancel);
    for (Scene.Connection c : session.scene().connections)
      if (c.fromId.equals(selected.id) || c.toId.equals(selected.id)) {
        Button remove = new Button(context);
        remove.setText(
            "Видалити провід " + c.fromId + ":" + c.fromPort + " → " + c.toId + ":" + c.toPort);
        remove.setEnabled(!selected.locked);
        remove.setOnClickListener(v -> {
          session.apply(s -> CircuitGeometry.removeWire(s, c.id));
          changed.run();
        });
        panel.addView(remove);
      }
    return panel;
  }
  public View connectionInspector(
      Context context, LabSession session, Scene.Connection connection, Runnable changed) {
    LinearLayout panel = new LinearLayout(context);
    panel.setOrientation(LinearLayout.VERTICAL);
    Button straighten = new Button(context);
    straighten.setText("Автоматичний ортогональний маршрут");
    straighten.setOnClickListener(v -> {
      session.apply(scene -> {
        Map<String, Double> state = new LinkedHashMap<>(scene.state);
        state.put(connection.id + ".count", 0d);
        return new Scene(scene.objects, scene.connections, state);
      });
      changed.run();
    });
    panel.addView(straighten);
    Button bend = new Button(context);
    bend.setText("Задати кут маршруту…");
    bend.setOnClickListener(v -> {
      LinearLayout inputs = new LinearLayout(context);
      inputs.setOrientation(LinearLayout.VERTICAL);
      EditText x = new EditText(context), y = new EditText(context);
      x.setHint("x, м");
      y.setHint("y, м");
      x.setInputType(12290);
      y.setInputType(12290);
      inputs.addView(x);
      inputs.addView(y);
      android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(context)
                                           .setTitle("Кут проводу · сітка 5 см")
                                           .setView(inputs)
                                           .setNegativeButton("Скасувати", null)
                                           .setPositiveButton("Застосувати", null)
                                           .create();
      dialog.setOnShowListener(d -> dialog.getButton(-1).setOnClickListener(w -> {
        try {
          double px = CircuitGeometry.snap(
                     Double.parseDouble(x.getText().toString().replace(',', '.'))),
                 py = CircuitGeometry.snap(
                     Double.parseDouble(y.getText().toString().replace(',', '.')));
          if (!Numbers.finite(px) || !Numbers.finite(py))
            throw new IllegalArgumentException();
          session.apply(scene -> {
            Map<String, Double> state = new LinkedHashMap<>(scene.state);
            state.put(connection.id + ".count", 1d);
            state.put(connection.id + ".0x", px);
            state.put(connection.id + ".0y", py);
            return new Scene(scene.objects, scene.connections, state);
          });
          dialog.dismiss();
          changed.run();
        } catch (IllegalArgumentException ex) {
          x.setError("Потрібні скінченні координати");
        }
      }));
      dialog.show();
    });
    panel.addView(bend);
    return panel;
  }
  private final class LightAngleTool implements LabTool {
    private SceneObject selected;
    public String id() { return "light-angle"; }
    public String label() { return "Напрям світла"; }
    public boolean input(Input input, LabSession session) {
      if (input.action == Input.Action.DOWN) {
        if (input.handleId == null || !input.handleId.startsWith("light-angle:")) return false;
        selected = session.scene().object(input.handleId.substring("light-angle:".length()));
        if (selected.locked) { selected = null; return false; }
        return true;
      }
      if (selected == null) return false;
      double angle = RotationSnap.apply(Math.atan2(input.y - selected.y, input.x - selected.x), lightAngleSnap);
      renderer.preview = session.scene().replace(selected.transform(selected.x, selected.y, angle));
      if (input.action == Input.Action.UP) {
        session.apply(Commands.move(selected.id, selected.x, selected.y, angle));
        cancel();
      }
      return true;
    }
    public void cancel() { selected = null; renderer.preview = null; }
  }
  private final class WireTool implements LabTool {
    private String pending;
    private final List<double[]> corners = new ArrayList<>();
    private double x, y;
    private boolean down;
    public String id() {
      return "circuit-wire";
    }
    public String label() {
      return "Провід";
    }
    public boolean input(Input input, LabSession session) {
      if (input.action == Input.Action.DOWN) {
        down = true;
        x = input.x;
        y = input.y;
        String pin = input.handleId != null && input.handleId.startsWith("pin:")
            ? input.handleId.substring(4)
            : renderer.availablePin(session.scene(), x, y, renderer.pinTolerance());
        if (pending == null) {
          if (pin == null)
            return false;
          pending = pin;
          corners.clear();
          renderer.pendingStart = pending;
          renderer.previewX = CircuitGeometry.snap(x);
          renderer.previewY = CircuitGeometry.snap(y);
        }
        return true;
      }
      x = input.x;
      y = input.y;
      renderer.previewX = CircuitGeometry.snap(x);
      renderer.previewY = CircuitGeometry.snap(y);
      if (input.action == Input.Action.UP) {
        String target = renderer.availablePin(session.scene(), x, y, renderer.pinTolerance());
        if (target != null && !target.equals(pending)) {
          final String a = pending, b = target;
          final List<double[]> route = new ArrayList<>(corners);
          session.apply(s -> CircuitGeometry.connect(s, a, b, route));
          cancel();
        } else if (target == null) {
          if (corners.size() < 32)
            corners.add(new double[] {CircuitGeometry.snap(x), CircuitGeometry.snap(y)});
          renderer.previewCorners = new ArrayList<>(corners);
        }
        down = false;
      }
      return true;
    }
    public void cancel() {
      pending = null;
      corners.clear();
      down = false;
      renderer.pendingStart = null;
      renderer.previewCorners = Collections.emptyList();
    }
  }
  private final class WireMoveTool implements LabTool {
    String id; int segment=-1;
    public String id() { return "move-wire"; }
    public String label() { return "Перемістити провід"; }
    public boolean acceptsAutomaticHandles() { return false; }
    public boolean input(Input in, LabSession session) {
      if(in.action==Input.Action.DOWN) {
        double tolerance=renderer.pinTolerance();
        for(Scene.Connection c:session.scene().connections) {
          int hit=CircuitGeometry.nearSegment(session.scene(),c,in.x,in.y,tolerance);
          if(hit>=0) { id=c.id; segment=hit; return true; }
        }
        return false;
      }
      if(id==null) return false;
      renderer.preview=CircuitGeometry.moveSegment(session.scene(),id,segment,in.x,in.y);
      if(in.action==Input.Action.UP) {
        String wireId=id; int part=segment; double x=in.x,y=in.y;
        session.apply(s -> CircuitGeometry.moveSegment(s,wireId,part,x,y)); cancel();
      }
      return true;
    }
    public void cancel() { id=null; segment=-1; renderer.preview=null; }
  }
  private static final class SegmentTool implements LabTool {
    final boolean erase;
    private double x, y;
    SegmentTool(boolean erase) {
      this.erase = erase;
    }
    public String id() {
      return erase ? "erase-wire" : "junction-tool";
    }
    public String label() {
      return erase ? "Стерти провід" : "T-вузол";
    }
    public boolean input(Input in, LabSession session) {
      if (in.action == Input.Action.DOWN) {
        x = in.x;
        y = in.y;
        return CircuitGeometry.nearWire(session.scene(), x, y, .01) != null;
      }
      if (in.action == Input.Action.UP) {
        String id = CircuitGeometry.nearWire(session.scene(), in.x, in.y, .01);
        if (id != null)
          session.apply(s
              -> erase ? CircuitGeometry.removeWire(s, id)
                       : CircuitGeometry.split(s, id, in.x, in.y));
      }
      return true;
    }
    public void cancel() {}
  }
  private static final class CircuitRenderer implements LabRenderer {
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    Scene cached, preview;
    String lastSelected;
    final Map<String, double[][]> routes = new LinkedHashMap<>();
    final Map<String, String> labels = new LinkedHashMap<>();
    Map<String, WirePolarity.Pole> polarities = Collections.emptyMap();
    final Map<String, double[][]> pins = new LinkedHashMap<>();
    CircuitSolver.Result solved;
    boolean simulationRunning;
    boolean showCurrent, showDots=true, electrons=true;
    Map<String,Double> wireCurrents=Collections.emptyMap();
    final Map<String,Double> dotPhases=new HashMap<>();
    double lastAnimationTime=Double.NaN;
    Projection projection;
    double pinTolerance() { return projection == null ? .01 : projection.dp(22) / projection.pixelsPerMetre(); }
    Set<String> externalBodies = Collections.emptySet();
    Set<String> overlayBodies = Collections.emptySet();
    String availablePin(Scene scene, double x, double y, double tolerance) {
      if (externalBodies.isEmpty()) return CircuitGeometry.nearPin(scene, x, y, tolerance);
      List<SceneObject> visible = new ArrayList<>();
      for (SceneObject object : scene.objects)
        if (!externalBodies.contains(object.id)) visible.add(object);
      return CircuitGeometry.nearPin(new Scene(visible, Collections.emptyList(), Collections.emptyMap()), x, y, tolerance);
    }
    String pendingStart;
    double previewX, previewY;
    List<double[]> previewCorners = Collections.emptyList();
    void refresh(Scene scene) {
      if (cached == scene)
        return;
      cached = scene;
      routes.clear();
      labels.clear();
      pins.clear();
      solved = new CircuitSolver().solve(scene);
      wireCurrents = WireCurrents.calculate(scene, solved);
      polarities = WirePolarity.classify(scene);
      int index = 0;
      for (Scene.Connection c : scene.connections)
        routes.put(c.id, CircuitGeometry.route(scene, c));
      for (SceneObject o : scene.objects) {
        index++;
        String label =
            o.id.length() > 12 ? CircuitsLab.specification(o.typeId).symbol + index : o.id;
        String nominal = CircuitSolver.onePin(o) ? ""
            : o.typeId.equals("source")
            ? nominal(o.number("voltage"), true)
            : nominal(o.number("resistance"), false);
        labels.put(o.id, label + nominal);
        pins.put(o.id,
            CircuitSolver.onePin(o)
                ? new double[][] {CircuitGeometry.pin(o, "a")}
                : new double[][] {CircuitGeometry.pin(o, "a"), CircuitGeometry.pin(o, "b")});
      }
    }
    public void draw(Canvas c, Scene supplied, Projection p, String selected, boolean values) {
      projection = p;
      lastSelected = selected;
      Scene scene = preview == null ? supplied : preview;
      refresh(scene);
      paint.setStrokeWidth(p.dp(2));
      paint.setStyle(Paint.Style.STROKE);
      paint.setColor(0xff5a7eb5);
      for (Map.Entry<String, double[][]> entry : routes.entrySet()) {
        WirePolarity.Pole pole = polarities.get(entry.getKey());
        paint.setColor(pole == WirePolarity.Pole.POSITIVE ? 0xffcc3939
            : pole == WirePolarity.Pole.NEGATIVE ? 0xff222222 : 0xff8a8f98);
        double[][] points = entry.getValue();
        paint.setStrokeWidth(p.dp(("@connection:" + entry.getKey()).equals(selected) ? 4 : 2));
        for (int i = 1; i < points.length; i++)
          c.drawLine(p.x(points[i - 1][0]), p.y(points[i - 1][1]), p.x(points[i][0]),
              p.y(points[i][1]), paint);
      }
      double flowDt=0;
      if (showDots) {
        double now=p.animationTime();
        double dt=Double.isNaN(lastAnimationTime) || now<lastAnimationTime ? 0 : Math.min(.2,now-lastAnimationTime);
        lastAnimationTime=now; flowDt=dt;
        for (Map.Entry<String,double[][]> entry:routes.entrySet())
          drawFlow(c,p,"wire:"+entry.getKey(),entry.getValue(),wireCurrents.getOrDefault(entry.getKey(),0d),dt);
      } else lastAnimationTime=p.animationTime();
      if (pendingStart != null) {
        int k = pendingStart.lastIndexOf(':');
        try {
          double[] a = CircuitGeometry.pin(
              scene.object(pendingStart.substring(0, k)), pendingStart.substring(k + 1));
          float ax = p.x(a[0]), ay = p.y(a[1]);
          paint.setColor(0xffbb7b70);
          for (int i = 0; i < previewCorners.size(); i++) {
            double[] v = previewCorners.get(i);
            c.drawLine(ax, ay, p.x(v[0]), ay, paint);
            c.drawLine(p.x(v[0]), ay, p.x(v[0]), p.y(v[1]), paint);
            ax = p.x(v[0]);
            ay = p.y(v[1]);
          }
          c.drawLine(ax, ay, p.x(previewX), ay, paint);
          c.drawLine(p.x(previewX), ay, p.x(previewX), p.y(previewY), paint);
        } catch (IllegalArgumentException ignored) {
        }
      }
      for (int n = 0; n < scene.objects.size(); n++) {
        SceneObject o = scene.objects.get(n);
        if (externalBodies.contains(o.id)) {
          continue;
        }
        if (overlayBodies.contains(o.id)) {
          paint.setColor(0xff272b39); paint.setStyle(Paint.Style.FILL);
          for (String port : new String[]{"a", "b"}) {
            double[] pin = CircuitGeometry.pin(o, port);
            c.drawCircle(p.x(pin[0]), p.y(pin[1]), p.dp(3), paint);
          }
          continue;
        }
        float x = p.x(o.x), y = p.y(o.y), half = .01f * p.pixelsPerMetre(),
              body = .005f * p.pixelsPerMetre();
        paint.setColor(o.id.equals(selected) ? 0xff5a7eb5 : 0xff272b39);
        paint.setStrokeWidth(p.dp(o.id.equals(selected) ? 3 : 2));
        paint.setStyle(Paint.Style.STROKE);
        c.save();
        c.translate(x, y);
        c.rotate((float) Math.toDegrees(o.angle));
        if (CircuitSolver.onePin(o)) {
          if (o.typeId.equals("ground")) {
            c.drawLine(0, 0, 0, p.dp(12), paint);
            for (int j = 0; j < 3; j++)
              c.drawLine(
                  -p.dp(12 - j * 4), p.dp(12 + j * 5), p.dp(12 - j * 4), p.dp(12 + j * 5), paint);
          } else {
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(0, 0, p.dp(5), paint);
          }
        } else {
          boolean light = o.typeId.equals("lamp") || o.typeId.equals("laser") || o.typeId.equals("flashlight");
          if (!light) { c.drawLine(-half, 0, -body, 0, paint); c.drawLine(body, 0, half, 0, paint); }
          if (o.typeId.equals("source")) {
            c.drawLine(-body*.35f, -body, -body*.35f, body, paint);
            c.drawLine(body*.35f, -body*.6f, body*.35f, body*.6f, paint);
          } else if (o.typeId.equals("switch")) {
            c.drawLine(-body, 0, body, (Boolean) o.properties.get("closed") ? 0 : -body, paint);
          } else if (o.typeId.equals("laser")) {
            c.drawRoundRect(-body, -body * .45f, body, body * .45f, body*.2f, body*.2f, paint);
            c.drawLine(body*.55f, -body*.45f, body*.55f, body*.45f, paint);
          } else if (o.typeId.equals("flashlight")) {
            path.reset(); path.moveTo(-body, -body*.45f); path.lineTo(0, -body*.45f);
            path.lineTo(body, -body); path.lineTo(body, body); path.lineTo(0, body*.45f);
            path.lineTo(-body, body*.45f); path.close(); c.drawPath(path, paint);
          } else if (o.typeId.equals("lamp") || o.typeId.equals("ammeter")
              || o.typeId.equals("voltmeter")) {
            CircuitSolver.Reading r = solved.readings.get(o.id);
            if (o.typeId.equals("lamp") && r != null && simulationRunning) {
              paint.setStyle(Paint.Style.FILL);
              paint.setColor(Color.argb((int) Math.min(150, Math.abs(r.power) * 35), 245, 195, 50));
              c.drawCircle(0, 0, body, paint);
              paint.setColor(0xff272b39);
              paint.setStyle(Paint.Style.STROKE);
            }
            c.drawCircle(0, 0, body, paint);
            if (o.typeId.equals("lamp")) {
              c.drawLine(-body * .6f, -body * .6f, body * .6f, body * .6f, paint);
              c.drawLine(-body * .6f, body * .6f, body * .6f, -body * .6f, paint);
            } else {
              paint.setStyle(Paint.Style.FILL);
              paint.setTextSize(p.dp(16));
              c.drawText(o.typeId.equals("ammeter") ? "A" : "V", -p.dp(6), p.dp(6), paint);
            }
          } else if (o.typeId.equals("capacitor")) {
            c.drawLine(-body*.35f, -body, -body*.35f, body, paint);
            c.drawLine(body*.35f, -body, body*.35f, body, paint);
          } else if (o.typeId.equals("inductor")) {
            for (int j = 0; j < 4; j++)
              c.drawArc(-body + j * body * .5f, -body * .4f, -body + (j + 1) * body * .5f,
                  body * .4f, 180, 180, false, paint);
          } else
            c.drawRect(-body, -body*.5f, body, body*.5f, paint);
          paint.setStyle(Paint.Style.FILL);
          paint.setTextSize(p.dp(11));
          if (o.typeId.equals("source")) {
            boolean positiveA = o.number("voltage") >= 0;
            c.drawText(positiveA ? "+" : "−", -half - p.dp(4), -p.dp(10), paint);
            c.drawText(positiveA ? "−" : "+", half - p.dp(4), -p.dp(10), paint);
          }
        }
        if (showCurrent && !CircuitSolver.onePin(o)) {
          CircuitSolver.Reading reading = solved.readings.get(o.id);
          if (reading != null && Math.abs(reading.current) > 1e-12) {
            float sign = reading.current > 0 ? 1 : -1;
            paint.setColor(0xff5a7eb5);
            paint.setStyle(Paint.Style.STROKE);
            float yy = -p.dp(23);
            c.drawLine(-sign * body, yy, sign * body, yy, paint);
            c.drawLine(sign * body, yy, sign * (body - p.dp(6)), yy - p.dp(4), paint);
            c.drawLine(sign * body, yy, sign * (body - p.dp(6)), yy + p.dp(4), paint);
          }
        }
        c.restore();
        if (o.typeId.equals("lamp") || o.typeId.equals("laser") || o.typeId.equals("flashlight")) {
          paint.setColor(0xff272b39); paint.setStyle(Paint.Style.STROKE);
          c.drawLine(x, y-half, x, y-body, paint); c.drawLine(x, y+body, x, y+half, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(p.dp(14));
        paint.setColor(0xff272b39);
        if (values) {
          paint.setTextAlign(Paint.Align.CENTER);
          c.drawText(labels.get(o.id), x, y - Math.max(p.dp(24), body + p.dp(16)), paint);
          paint.setTextAlign(Paint.Align.LEFT);
        }
        if (o.id.equals(selected) && !o.locked && (o.typeId.equals("laser") || o.typeId.equals("flashlight"))) {
          paint.setColor(0xff5a7eb5); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(p.dp(2));
          c.drawCircle(x + (float)Math.cos(o.angle)*p.dp(42), y + (float)Math.sin(o.angle)*p.dp(42), p.dp(8), paint);
        }
        if (o.typeId.equals("lamp") || o.typeId.equals("laser") || o.typeId.equals("flashlight")) lampTerminals(c, p, pins.get(o.id));
        else for (int pinIndex = 0; pinIndex < pins.get(o.id).length; pinIndex++) {
          double[] v = pins.get(o.id)[pinIndex];
          paint.setColor(0xff5a7eb5);
          c.drawCircle(p.x(v[0]), p.y(v[1]), p.dp(4), paint);
        }
      }
      if (showDots) for (SceneObject object:scene.objects) {
        if (CircuitSolver.onePin(object) || externalBodies.contains(object.id)) continue;
        CircuitSolver.Reading reading=solved.readings.get(object.id);
        if(reading!=null) drawFlow(c,p,"object:"+object.id,pins.get(object.id),reading.current,flowDt);
      }
    }
    private void drawFlow(Canvas canvas, Projection p, String id, double[][] points, double current, double dt) {
      if(points==null || points.length<2) return;
      double sign=electrons?-1:1;
      double speed=Math.abs(current)<1e-12 ? 0 : Math.min(100,12+38*Math.log1p(Math.abs(current)*10));
      double phase=dotPhases.getOrDefault(id,0d)+Math.signum(current)*sign*speed*dt;
      phase=((phase%18)+18)%18; dotPhases.put(id,phase);
      float spacing=p.dp(18), offset=(float)(phase*p.dp(1)), total=0;
      for(int i=1;i<points.length;i++) total+=(float)Math.hypot(p.x(points[i][0])-p.x(points[i-1][0]),p.y(points[i][1])-p.y(points[i-1][1]));
      if(spacing<=0 || total<=0) return;
      paint.setStyle(Paint.Style.FILL); paint.setColor(0xffffc135);
      float accumulated=0; int drawn=0;
      for(int i=1;i<points.length;i++) {
        float ax=p.x(points[i-1][0]), ay=p.y(points[i-1][1]), bx=p.x(points[i][0]), by=p.y(points[i][1]);
        float length=(float)Math.hypot(bx-ax,by-ay); if(length<.01f) continue;
        float first=offset+(float)Math.ceil((accumulated-offset)/spacing)*spacing;
        for(float distance=first;distance<accumulated+length && drawn<300;distance+=spacing) {
          float t=(distance-accumulated)/length;
          canvas.drawCircle(ax+(bx-ax)*t,ay+(by-ay)*t,p.dp(2.5f),paint); drawn++;
        }
        accumulated+=length;
      }
    }
    private void lampTerminals(Canvas c, Projection p, double[][] terminals) {
      for (int i = 0; i < terminals.length; i++) {
        float x = p.x(terminals[i][0]), y = p.y(terminals[i][1]);
        paint.setStyle(Paint.Style.FILL); paint.setColor(Color.WHITE);
        c.drawCircle(x, y, p.dp(4), paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(p.dp(2));
        paint.setColor(0xff5a7eb5); c.drawCircle(x, y, p.dp(4), paint);
        paint.setStyle(Paint.Style.FILL); paint.setTextSize(p.dp(11));
        paint.setTextAlign(Paint.Align.CENTER); c.drawText(i == 0 ? "+" : "−", x + p.dp(10), y + p.dp(4), paint);
        paint.setTextAlign(Paint.Align.LEFT);
      }
    }
    static final String[] SINGLE = {"a"}, PAIR = {"a", "b"};
    public String hitTest(Scene scene, Projection p, float x, float y) {
      for (int i = scene.objects.size() - 1; i >= 0; i--) {
        SceneObject o = scene.objects.get(i);
        if (Math.hypot(x - p.x(o.x), y - p.y(o.y)) < Math.max(p.dp(18), p.pixelsPerMetre() * .01))
          return o.id;
      }
      return null;
    }
    public String hitConnection(Scene scene, Projection p, float x, float y) {
      return CircuitGeometry.nearWire(
          scene, p.worldX(x), p.worldY(y), p.dp(14) / p.pixelsPerMetre());
    }
    public Handle hitHandle(Scene scene, Projection p, float x, float y) {
      projection = p;
      for (SceneObject o : scene.objects)
        if (!o.locked && o.id.equals(lastSelected) && (o.typeId.equals("laser") || o.typeId.equals("flashlight"))
            && Math.hypot(x-p.x(o.x)-Math.cos(o.angle)*p.dp(42), y-p.y(o.y)-Math.sin(o.angle)*p.dp(42)) < p.dp(15))
          return new Handle("light-angle", "light-angle:" + o.id);
      String pin =
          availablePin(scene, p.worldX(x), p.worldY(y), p.dp(22) / p.pixelsPerMetre());
      return pin == null ? null : new Handle("circuit-wire", "pin:" + pin);
    }
  }
}
