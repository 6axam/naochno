package ua.naochno.app.physics.unified;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;
import java.util.HashSet;
import java.util.Set;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;
import ua.naochno.app.physics.circuits.CircuitsUi;
import ua.naochno.app.physics.mechanics.MechanicsUi;
import ua.naochno.app.physics.mechanics.SpringGlyph;
import ua.naochno.app.physics.optics.OpticsUi;

/** Combines the existing native tools and renderers in a single workspace. */
public final class UnifiedUi implements LabUi {
  private final Map<String, LabUi> modules = new LinkedHashMap<>();
  private final List<LabTool> tools = new ArrayList<>();
  private final List<DisplayOption> options = new ArrayList<>();
  private final List<PlotSpec> plots = new ArrayList<>();
  private final CompositeRenderer renderer = new CompositeRenderer();
  private final AttachmentTool attachment = new AttachmentTool();
  private boolean simulationRunning;

  public UnifiedUi() {
    tools.add(attachment);
    for (PhysicsLab lab : UnifiedLab.modules()) {
      LabUi ui = PhysicsRegistry.ui(lab.id());
      modules.put(lab.id(), ui);
      for (LabTool tool : ui.tools()) tools.add(new ModuleTool(lab.id(), tool));
      for (DisplayOption option : ui.displayOptions())
        options.add(new DisplayOption(lab.id() + ":" + option.id,
            lab.title() + ": " + option.label, option.defaultEnabled));
      for (PlotSpec plot : ui.plots())
        plots.add(new PlotSpec(lab.id() + ":" + plot.id, lab.title() + ": " + plot.title,
            plot.xLabel, plot.yLabel, plot.unit));
    }
  }

  @Override public void setSimulationRunning(boolean running) {
    if(simulationRunning!=running) { simulationRunning=running; renderer.last=null; }
    for(LabUi ui:modules.values()) ui.setSimulationRunning(running);
  }
  @Override public LabRenderer renderer() { return renderer; }
  @Override public List<LabTool> tools() { return Collections.unmodifiableList(tools); }
  @Override public List<DisplayOption> displayOptions() { return Collections.unmodifiableList(options); }
  @Override public List<PlotSpec> plots() { return Collections.unmodifiableList(plots); }
  @Override public double plotValue(LabSession session, String plotId, String objectId) {
    int split = plotId.indexOf(':');
    if (split < 0) return Double.NaN;
    String lab = plotId.substring(0, split);
    if (objectId != null && !owner(session.scene().object(objectId)).equals(lab)) return Double.NaN;
    LabUi ui = modules.get(lab);
    return ui == null ? Double.NaN : ui.plotValue(((UnifiedSession) session).nativeSession(lab),
        plotId.substring(split + 1), objectId);
  }
  @Override public double plotXValue(LabSession session, String plotId, String objectId, double time) {
    int split = plotId.indexOf(':');
    if (split < 0) return Double.NaN;
    String lab = plotId.substring(0, split);
    if (objectId != null && !owner(session.scene().object(objectId)).equals(lab)) return Double.NaN;
    LabUi ui = modules.get(lab);
    return ui == null ? Double.NaN : ui.plotXValue(((UnifiedSession) session).nativeSession(lab),
        plotId.substring(split + 1), objectId, time);
  }
  @Override public void setDisplayOption(String id, boolean enabled) {
    int split = id.indexOf(':');
    if (split < 0) return;
    LabUi ui = modules.get(id.substring(0, split));
    if (ui != null) ui.setDisplayOption(id.substring(split + 1), enabled);
  }
  private static String owner(SceneObject object) {
    int separator = object.typeId.indexOf(':');
    return separator < 0 ? "" : object.typeId.substring(0, separator);
  }
  private static LabSession local(LabSession session, String lab) {
    return ((UnifiedSession) session).view(lab);
  }
  @Override public boolean showProperty(SceneObject object, PropertySpec property) {
    String lab = owner(object);
    LabUi ui = modules.get(lab);
    if (ui == null) return true;
    SceneObject nativeObject = ScenePartition.extract(
        Scene.empty().add(object), lab).object(object.id);
    return ui.showProperty(nativeObject, property);
  }
  @Override public View inspectorSection(Context context, LabSession session,
      SceneObject selected, Runnable changed) {
    String lab = owner(selected);
    LabUi ui = modules.get(lab);
    if (ui == null) return null;
    LabSession view = local(session, lab);
    View primary = ui.inspectorSection(context, view, view.scene().object(selected.id), changed);
    if (!selected.typeId.equals("optics:bulb")) return primary;
    LabSession circuit = local(session, "circuits");
    View electrical = modules.get("circuits").inspectorSection(context, circuit,
        circuit.scene().object(selected.id), changed);
    if (primary == null) return electrical;
    if (electrical == null) return primary;
    LinearLayout layout = new LinearLayout(context);
    layout.setOrientation(LinearLayout.VERTICAL);
    layout.addView(primary);
    layout.addView(electrical);
    return layout;
  }
  @Override public View connectionInspector(Context context, LabSession session,
      Scene.Connection connection, Runnable changed) {
    Scene scene = session.scene();
    if (CircuitBridge.isWire(scene, connection))
      return modules.get("circuits").connectionInspector(context, local(session, "circuits"),
          connection, changed);
    String lab = owner(scene.object(connection.fromId));
    if (!lab.equals(owner(scene.object(connection.toId)))) return null;
    LabUi ui = modules.get(lab);
    return ui == null ? null : ui.connectionInspector(context, local(session, lab), connection, changed);
  }

  private final class ModuleTool implements LabTool {
    private final String lab;
    private final LabTool delegate;
    ModuleTool(String lab, LabTool delegate) { this.lab = lab; this.delegate = delegate; }
    public String id() { return lab + ":" + delegate.id(); }
    public String label() { return delegate.label(); }
    public boolean acceptsAutomaticHandles() { return delegate.acceptsAutomaticHandles(); }
    public boolean input(Input input, LabSession session) {
      if (lab.equals("optics") && delegate.id().equals("optics-angle")
          && input.action == Input.Action.DOWN && input.handleId != null && input.handleId.startsWith("angle:"))
        ((OpticsUi) modules.get("optics")).setAngleSnapEnabled(
            !session.scene().state.containsKey("ui.rotation.off." + input.handleId.substring(6)));
      if (lab.equals("circuits") && delegate.id().equals("light-angle")
          && input.action == Input.Action.DOWN && input.handleId != null && input.handleId.startsWith("light-angle:"))
        ((CircuitsUi) modules.get("circuits")).setLightAngleSnapEnabled(
            !session.scene().state.containsKey("ui.rotation.off." + input.handleId.substring("light-angle:".length())));
      return delegate.input(input, local(session, lab));
    }
    public void cancel() { delegate.cancel(); }
  }

  private final class AttachmentTool implements LabTool {
    private String from;
    private String down;
    private boolean dragging;
    private double pointerX, pointerY;
    public String id() { return "unified:attach"; }
    public String label() { return "Кріплення"; }
    public boolean acceptsAutomaticHandles() { return false; }
    public boolean input(Input input, LabSession session) {
      if (input.action == Input.Action.DOWN) {
        if (input.handleId != null && input.handleId.startsWith("attach:")) {
          from = input.handleId.substring(7);
          dragging = true;
          pointerX = input.x;
          pointerY = input.y;
          return true;
        }
        down = renderer.hitWorld(session.scene(), input.x, input.y);
        return true;
      }
      if (input.action == Input.Action.MOVE && dragging) {
        pointerX = input.x;
        pointerY = input.y;
        return true;
      }
      if (input.action == Input.Action.UP) {
        String selected = renderer.hitWorld(session.scene(), input.x, input.y);
        if (dragging) {
          dragging = false;
          String start = from;
          from = null;
          if (selected != null && !selected.equals(start)) connect(session, start, selected);
          return true;
        }
        if (down == null || !down.equals(selected)) { down = null; return true; }
        if (from == null) {
          from = selected;
        } else {
          final String start = from, end = selected;
          from = null;
          if (start.equals(end)) return true;
          connect(session, start, end);
        }
        down = null;
      }
      return true;
    }
    private void connect(LabSession session, String start, String end) {
          session.apply(scene -> {
            SceneObject first = scene.object(start), second = scene.object(end);
            boolean firstSupport = first.typeId.equals("mechanics:spring") || isBody(first);
            boolean secondSupport = second.typeId.equals("mechanics:spring") || isBody(second);
            if (!firstSupport && !secondSupport)
              throw new IllegalArgumentException("Оберіть пружину або механічне тіло");
            boolean useFirst = first.typeId.equals("mechanics:spring")
                || (!second.typeId.equals("mechanics:spring") && firstSupport);
            SceneObject a = useFirst ? first : second, b = useFirst ? second : first;
            if (owner(a).equals(owner(b)) && !(a.typeId.equals("mechanics:spring") && isBody(b)))
              throw new IllegalArgumentException("Оберіть пружину й тіло або об’єкт іншого розділу");
            boolean spring = a.typeId.equals("mechanics:spring");
            List<Scene.Connection> links = new ArrayList<>(scene.connections);
            for (Scene.Connection link : links)
              if (link.fromId.equals(a.id) && link.toId.equals(b.id)
                  && link.fromPort.equals(spring ? "anchor" : "mount"))
                throw new IllegalArgumentException("Ці об’єкти вже з’єднані");
            links.add(new Scene.Connection("attach-" + UUID.randomUUID(), a.id,
                spring ? "anchor" : "mount", b.id, spring ? "centre" : "mount"));
            return new Scene(scene.objects, links, scene.state);
          });
    }
    public void cancel() { from = null; down = null; dragging = false; }
  }
  private static boolean isBody(SceneObject o) {
    return o.typeId.equals("mechanics:block") || o.typeId.equals("mechanics:disc")
        || o.typeId.equals("mechanics:bar") || o.typeId.equals("mechanics:weight");
  }

  private final class CompositeRenderer implements LabRenderer {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Projection projection;
    private Scene last;
    private String selectedObject;
    private final Map<String, Scene> parts = new LinkedHashMap<>();
    private Scene optical;
    private void prepare(Scene scene) {
      if (last == scene) return;
      last = scene;
      parts.clear();
      for (String lab : modules.keySet()) parts.put(lab, lab.equals("circuits")
          ? CircuitBridge.project(scene) : lab.equals("magnetism") ? MagneticCircuit.project(scene) : ScenePartition.extract(scene, lab));
      Set<String> opticalBulbs = new HashSet<>();
      Set<String> electricalSources = new HashSet<>();
      Set<String> magneticDevices = new HashSet<>();
      for (SceneObject object : scene.objects) {
        if (object.typeId.equals("optics:bulb")) opticalBulbs.add(object.id);
        if (object.typeId.equals("circuits:laser") || object.typeId.equals("circuits:flashlight")) electricalSources.add(object.id);
        if (CircuitBridge.isMagneticDevice(object)) magneticDevices.add(object.id);
      }
      ((CircuitsUi) modules.get("circuits")).setExternalBodies(opticalBulbs);
      ((CircuitsUi) modules.get("circuits")).setOverlayBodies(magneticDevices);
      ((OpticsUi) modules.get("optics")).setHiddenSourceBodies(electricalSources);
      Set<String> attachedSprings = new HashSet<>();
      for (Scene.Connection link : scene.connections)
        if (scene.object(link.fromId).typeId.equals("mechanics:spring") && cross(scene, link))
          attachedSprings.add(link.fromId);
      ((MechanicsUi) modules.get("mechanics")).setExternallyConnectedSprings(attachedSprings);
      optical = ElectricLight.opticalScene(scene,simulationRunning);
    }
    private Scene part(String lab) { return parts.get(lab); }
    private boolean cross(Scene scene, Scene.Connection link) {
      return !CircuitBridge.isWire(scene, link)
          && !owner(scene.object(link.fromId)).equals(owner(scene.object(link.toId)));
    }
    @Override public void draw(Canvas canvas, Scene scene, Projection p, String selected, boolean values) {
      projection = p;
      selectedObject = selected;
      prepare(scene);
      // Draw optics first so light remains visible around the other objects.
      if (!optical.objects.isEmpty() && modules.containsKey("optics"))
        modules.get("optics").renderer().draw(canvas, optical, p, selected, values);
      for (Map.Entry<String, LabUi> entry : modules.entrySet()) {
        if (entry.getKey().equals("optics")) continue;
        Scene slice = part(entry.getKey());
        if (!slice.objects.isEmpty()) entry.getValue().renderer().draw(canvas, slice, p, selected, values);
      }
      paint.setStyle(Paint.Style.STROKE);
      paint.setPathEffect(new DashPathEffect(new float[] {p.dp(6), p.dp(4)}, 0));
      for (Scene.Connection link : scene.connections) {
        if (!cross(scene, link)) continue;
        SceneObject a = scene.object(link.fromId), b = scene.object(link.toId);
        paint.setColor(0xff865ca6);
        paint.setStrokeWidth(p.dp(("@connection:" + link.id).equals(selected) ? 4 : 2));
        if (a.typeId.equals("mechanics:spring") && link.fromPort.equals("anchor")) {
          paint.setPathEffect(null);
          double[] end = MechanicalAttachments.visibleSpringEnd(a, b);
          SpringGlyph.draw(canvas, paint, p.x(a.x), p.y(a.y), p.x(end[0]), p.y(end[1]), p.dp(7));
          paint.setPathEffect(new DashPathEffect(new float[] {p.dp(6), p.dp(4)}, 0));
        } else canvas.drawLine(p.x(a.x), p.y(a.y), p.x(b.x), p.y(b.y), paint);
      }
      paint.setPathEffect(null);
      if (selected != null && !selected.startsWith("@connection:")) {
        SceneObject object = null;
        try { object = scene.object(selected); } catch (IllegalArgumentException ignored) {}
        if (object != null && (object.typeId.equals("mechanics:spring") || isBody(object))) {
          float hx = p.x(object.x) + p.dp(30), hy = p.y(object.y) - p.dp(30);
          paint.setStyle(Paint.Style.FILL);
          paint.setColor(0xff865ca6);
          canvas.drawCircle(hx, hy, p.dp(12), paint);
          paint.setColor(0xffffffff);
          paint.setStrokeWidth(p.dp(2));
          canvas.drawLine(hx - p.dp(5), hy, hx + p.dp(5), hy, paint);
          canvas.drawLine(hx, hy - p.dp(5), hx, hy + p.dp(5), paint);
          paint.setStyle(Paint.Style.STROKE);
        }
      }
      if (attachment.dragging && attachment.from != null) {
        SceneObject source = scene.object(attachment.from);
        paint.setColor(0xff865ca6);
        paint.setStrokeWidth(p.dp(2));
        paint.setPathEffect(new DashPathEffect(new float[] {p.dp(6), p.dp(4)}, 0));
        canvas.drawLine(p.x(source.x), p.y(source.y), p.x(attachment.pointerX), p.y(attachment.pointerY), paint);
        paint.setPathEffect(null);
        String target = hitWorld(scene, attachment.pointerX, attachment.pointerY);
        if (target != null && !target.equals(source.id)) {
          SceneObject object = scene.object(target);
          canvas.drawCircle(p.x(object.x), p.y(object.y), p.dp(18), paint);
        }
      }
      if (attachment.from != null) {
        SceneObject a;
        try { a = scene.object(attachment.from); } catch (IllegalArgumentException ignored) { return; }
        paint.setColor(0xff865ca6);
        paint.setStrokeWidth(p.dp(2));
        canvas.drawCircle(p.x(a.x), p.y(a.y), p.dp(18), paint);
      }
    }
    @Override public String hitTest(Scene scene, Projection p, float x, float y) {
      prepare(scene);
      List<Map.Entry<String, LabUi>> entries = new ArrayList<>(modules.entrySet());
      Collections.reverse(entries);
      for (Map.Entry<String, LabUi> entry : entries) {
        Scene slice = part(entry.getKey());
        if (slice.objects.isEmpty()) continue;
        String hit = entry.getValue().renderer().hitTest(slice, p, x, y);
        if (hit != null) return hit;
      }
      return null;
    }
    String hitWorld(Scene scene, double x, double y) {
      return projection == null ? null : hitTest(scene, projection, projection.x(x), projection.y(y));
    }
    @Override public String hitConnection(Scene scene, Projection p, float x, float y) {
      prepare(scene);
      for (Scene.Connection link : scene.connections) if (cross(scene, link)) {
        SceneObject a = scene.object(link.fromId), b = scene.object(link.toId);
        double[] end = a.typeId.equals("mechanics:spring") && link.fromPort.equals("anchor")
            ? MechanicalAttachments.visibleSpringEnd(a, b) : new double[] {b.x, b.y};
        double ax = p.x(a.x), ay = p.y(a.y), bx = p.x(end[0]), by = p.y(end[1]);
        double dx = bx - ax, dy = by - ay, length2 = dx * dx + dy * dy;
        double t = length2 == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / length2));
        if (Math.hypot(x - ax - t * dx, y - ay - t * dy) <= p.dp(12)) return link.id;
      }
      for (Map.Entry<String, LabUi> entry : modules.entrySet()) {
        Scene slice = part(entry.getKey());
        if (slice.objects.isEmpty()) continue;
        String hit = entry.getValue().renderer().hitConnection(slice, p, x, y);
        if (hit != null) return hit;
      }
      return null;
    }
    @Override public Handle hitHandle(Scene scene, Projection p, float x, float y) {
      prepare(scene);
      for (Map.Entry<String, LabUi> entry : modules.entrySet()) {
        Scene slice = part(entry.getKey());
        if (slice.objects.isEmpty()) continue;
        Handle hit = entry.getValue().renderer().hitHandle(slice, p, x, y);
        if (hit != null) return new Handle(entry.getKey() + ":" + hit.toolId, hit.handleId);
      }
      if (selectedObject != null && !selectedObject.startsWith("@connection:")) {
        try {
          SceneObject object = scene.object(selectedObject);
          if ((object.typeId.equals("mechanics:spring") || isBody(object))
              && Math.hypot(x - (p.x(object.x) + p.dp(30)), y - (p.y(object.y) - p.dp(30))) <= p.dp(20))
            return new Handle("unified:attach", "attach:" + object.id);
        } catch (IllegalArgumentException ignored) {}
      }
      return null;
    }
  }
}
