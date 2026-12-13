package ua.naochno.app.physics.core.ui;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import ua.naochno.app.physics.lessons.CanvasContent;
import ua.naochno.app.SandboxViewport;
import ua.naochno.app.physics.core.*;

/** Touch preview is transient; a drag commits exactly one command on UP, none on CANCEL/pinch. */
final class PhysicsField extends View implements LabRenderer.Projection {
  interface Listener {
    void selected(String id);
    void activate(String id);
    void properties(String id);
    void changed();
    void error(String message);
    boolean movable(SceneObject object);
    boolean rotatable(SceneObject object);
    void editing();
    PropertySpec resizeProperty(SceneObject object, String property);
    String labId();
    double animationTime();
  }
  private final LabSession session;
  private final LabRenderer renderer;
  private final Listener listener;
  private final java.util.List<LabTool> moduleTools;
  private LabTool gestureTool;
  private String handleId;
  private final DoubleTapSequence taps=new DoubleTapSequence();
  private Runnable pendingActivation;
  private String pendingActivationId;
  private final SandboxViewport viewport = new SandboxViewport(.05f, 20f);
  private final ScaleGestureDetector zoom;
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final float density;
  private double metresPerUnit = 1;
  private double snap;
  private double labelStep = .01;
  private boolean cameraInitialized;
  private Scene preview;
  private SceneObject moving;
  private double rayStartX,rayStartY,rayEndX,rayEndY;
  private boolean drawingRay,rayInteraction,cameraGesture;
  boolean lessonTextInUi;
  private int selectedRay=-1,rayEndpoint=-1,pendingRayHit=-1;
  private double[] rayEdit;
  private float cameraFocusX,cameraFocusY;
  java.util.List<double[]> answerRays=java.util.Collections.emptyList();
  private SceneObject resizing;
  private ResizeGeometry.Handle resizeHandle;
  private SceneObject rotationCandidate, rotating;
  private int rotationPointerA, rotationPointerB;
  private double previousTouchAngle, totalTouchAngle;
  private boolean rotationChanged, consumeMultiTouch;
  String selectedId;
  LabTool tool = LabTool.SELECT;
  boolean grid = true, values = true, axes = true;
  private boolean multiple, moved;
  private float downX, downY, lastX, lastY;
  private float panStartX, panStartY;
  private String scaleLabel = "";
  PhysicsField(Context context, LabSession session, LabRenderer renderer,
      java.util.List<LabTool> moduleTools, Listener listener) {
    super(context);
    this.session = session;
    this.renderer = renderer;
    this.moduleTools = moduleTools;
    this.listener = listener;
    density = getResources().getDisplayMetrics().density;
    setContentDescription(
        "Поле фізичного досліду. Два пальці на об’єкті — поворот з кроком 22,5 градуса; "
        + "на порожньому полі — масштаб. Один палець — вибір і перетягування.");
    setFocusable(true);
    zoom =
        new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
          public boolean onScaleBegin(ScaleGestureDetector detector) {
            if (!consumeMultiTouch) cancelAllTools();
            multiple = true;
            return true;
          }
          public boolean onScale(ScaleGestureDetector detector) {
            viewport.zoomAround(
                detector.getScaleFactor(), detector.getFocusX(), detector.getFocusY());
            updateScale();
            invalidate();
            return true;
          }
        });
    zoom.setQuickScaleEnabled(false);
    updateScale();
  }
  public float dp(float n) {
    return density * n;
  }
  public double animationTime() { return listener.animationTime(); }
  public float pixelsPerMetre() {
    return (float) (dp(220) * viewport.getScale() / metresPerUnit);
  }
  private float cameraPixels(double metres) {
    double pixels = metres / metresPerUnit * dp(220);
    return (float) Math.max(-1e7, Math.min(1e7, pixels));
  }
  public float x(double m) {
    return viewport.worldToScreenX(cameraPixels(m));
  }
  public float y(double m) {
    return viewport.worldToScreenY(cameraPixels(m));
  }
  public double worldX(float x) {
    return viewport.screenToWorldX(x) / dp(220) * metresPerUnit;
  }
  public double worldY(float y) {
    return viewport.screenToWorldY(y) / dp(220) * metresPerUnit;
  }
  /** Prefer a vacant visible position near the centre instead of stacking catalogue additions. */
  double[] insertionPoint() {
    float cx = getWidth() * .35f, cy = getHeight() * .5f;
    for (int radius = 0; radius < 8; radius++) {
      for (int row = -radius; row <= radius; row++) {
        for (int col = -radius; col <= radius; col++) {
          if (radius != 0 && Math.abs(row) != radius && Math.abs(col) != radius)
            continue;
          float sx = cx + col * dp(90), sy = cy + row * dp(72);
          if (sx < dp(32) || sx > getWidth() - dp(80) || sy < dp(80) || sy > getHeight() - dp(72))
            continue;
          if (renderer.hitTest(session.scene(), this, sx, sy) == null
              && renderer.hitTest(session.scene(), this, sx + dp(60), sy) == null)
            return new double[] {worldX(sx), worldY(sy)};
        }
      }
    }
    return null;
  }
  void setSnap(double step) {
    snap = step;
    invalidate();
  }
  void setLabelStep(double step) { labelStep = step; invalidate(); }
  boolean snapsObject(String id) { return !session.scene().state.containsKey("ui.snap.off." + id); }
  boolean snapsRotation(String id) { return !session.scene().state.containsKey("ui.rotation.off." + id); }
  double snap(double value) {
    return snap > 0 ? Math.rint(value / snap) * snap : value;
  }
  double snap(double value, String typeId) {
    return snap(value);
  }
  double snapObject(double value, String id) { return snapsObject(id) ? snap(value) : value; }
  @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
    super.onSizeChanged(w, h, oldw, oldh);
    if (!cameraInitialized && w > 0 && h > 0) {
      viewport.zoomAround(10f, 0, 0);
      viewport.panBy(w * .65f, h * .5f);
      cameraInitialized = true;
      updateScale();
    }
  }
  void setMetresPerUnit(double value) {
    if (!Numbers.finite(value) || value < 1e-18 || value > 1e20)
      throw new IllegalArgumentException("Invalid physical scale");
    metresPerUnit = value;
    updateScale();
  }
  private void cancelActivation() { if(pendingActivation!=null)removeCallbacks(pendingActivation);pendingActivation=null;pendingActivationId=null; }
  void cancelAllTools() {
    cancelActivation();taps.clear();
    cancelTool();
    for (LabTool tool : moduleTools) tool.cancel();
    cancelPreview(); drawingRay=false;rayInteraction=false;rayEndpoint=-1;rayEdit=null;
    rotationCandidate = null;
    rotating = null;
    consumeMultiTouch = false;
    invalidate();
  }
  void lessonCamera() {
    cancelAllTools(); viewport.reset();
    viewport.zoomAround(10f,0,0);
    float panelWidth=Math.min(dp(380),getResources().getDisplayMetrics().widthPixels*.55f);
    viewport.panBy(panelWidth+(getWidth()-panelWidth)*.5f,Math.max(dp(175),getHeight()*.60f)); updateScale(); invalidate();
  }
  void resetCamera() {
    cancelAllTools();
    viewport.reset();
    viewport.zoomAround(10f, 0, 0);
    viewport.panBy(getWidth() * .65f, getHeight() * .5f);
    updateScale();
    invalidate();
  }
  private void updateScale() {
    scaleLabel = String.format(java.util.Locale.ROOT, "Масштаб ×%.2f", viewport.getScale());
  }
  void changed() {
    cancelTool();
    if (selectedId != null) {
      boolean found = false;
      if (selectedId.startsWith("@connection:"))
        for (Scene.Connection c : session.scene().connections)
          if (selectedId.equals("@connection:" + c.id))
            found = true;
      for (SceneObject o : session.scene().objects)
        if (o.id.equals(selectedId))
          found = true;
      if (!found)
        selectedId = null;
    }
    cancelPreview();
    invalidate();
  }
  private void cancelPreview() {
    preview = null;
    moving = null;
    resizing = null; resizeHandle = null;
  }
  private void cancelTool() {
    if (gestureTool != null)
      gestureTool.cancel();
    gestureTool = null;
    handleId = null;
  }
  private LabTool.Input input(LabTool.Input.Action action, float x, float y) {
    return new LabTool.Input(action, worldX(x), worldY(y), handleId);
  }
  private boolean overTrash(float x, float y) {
    return x > getWidth() - dp(90) && y > getHeight() - dp(70);
  }
  private double touchAngle(MotionEvent event, int a, int b) {
    return Math.atan2(event.getY(b) - event.getY(a), event.getX(b) - event.getX(a));
  }
  /** A gesture begun on an object rotates it; pinching empty space zooms the field. */
  private boolean rotateTouch(MotionEvent event) {
    int action = event.getActionMasked();
    if (action == MotionEvent.ACTION_POINTER_DOWN && rotating == null && !multiple
        && event.getPointerCount() == 2 && tool == LabTool.SELECT && rotationCandidate != null
        && !rotationCandidate.locked && listener.rotatable(rotationCandidate)) {
      SceneObject target = rotationCandidate;
      cancelAllTools();
      rotating = target;
      rotationPointerA = event.getPointerId(0);
      rotationPointerB = event.getPointerId(1);
      previousTouchAngle = touchAngle(event, 0, 1);
      totalTouchAngle = 0;
      rotationChanged = false;
      consumeMultiTouch = true;
      multiple = true;
      selectedId = target.id;
      invalidate();
      return true;
    }
    if (!consumeMultiTouch) return false;
    if (rotating != null && action == MotionEvent.ACTION_MOVE) {
      int a = event.findPointerIndex(rotationPointerA), b = event.findPointerIndex(rotationPointerB);
      if (a < 0 || b < 0 || event.getPointerCount() != 2) {
        rotating = null;
        cancelPreview();
      } else {
        double angle = touchAngle(event, a, b);
        double change = angle - previousTouchAngle;
        totalTouchAngle += Math.atan2(Math.sin(change), Math.cos(change));
        previousTouchAngle = angle;
        if (Math.abs(totalTouchAngle) >= Math.toRadians(5)) {
          double snapped = RotationSnap.apply(rotating.angle + totalTouchAngle, snapsRotation(rotating.id));
          preview = session.scene().replace(rotating.transform(rotating.x, rotating.y, snapped));
          rotationChanged = true;
        }
      }
      invalidate();
    } else if (rotating != null && action == MotionEvent.ACTION_POINTER_UP) {
      if (rotationChanged && preview != null) {
        SceneObject object = preview.object(rotating.id);
        if (object.angle != rotating.angle)
          session.apply(Commands.move(object.id, object.x, object.y, object.angle));
      }
      rotating = null;
      cancelPreview();
      if(rotationChanged) listener.changed();
      invalidate();
    } else if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN) {
      rotating = null;
      cancelPreview();
      invalidate();
    }
    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
      consumeMultiTouch = false;
      rotationCandidate = null;
      multiple = false;
    }
    return true;
  }
  @Override
  protected void onDraw(Canvas c) {
    super.onDraw(c);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(dp(1));
    paint.setColor(0xffe8eaec);
    float step = (float)(dp(220) * viewport.getScale() * (snap > 0 ? snap / metresPerUnit : .1));
    while (step < dp(2)) step *= 2;
    if (grid) {
      for (float x = viewport.getPanX() % step; x < getWidth(); x += step)
        c.drawLine(x, 0, x, getHeight(), paint);
      for (float y = viewport.getPanY() % step; y < getHeight(); y += step)
        c.drawLine(0, y, getWidth(), y, paint);
    }
    float originX=x(0), originY=y(0);
    paint.setColor(0xff9daabc);
    paint.setStrokeWidth(dp(1.5f));
    if (axes) {
    c.drawLine(0,originY,getWidth(),originY,paint);
    c.drawLine(originX,0,originX,getHeight(),paint);
    if (originY >= 0 && originY <= getHeight())
      for (float tick = viewport.getPanX() % step; tick < getWidth(); tick += step)
        c.drawLine(tick, originY-dp(3), tick, originY+dp(3), paint);
    if (originX >= 0 && originX <= getWidth())
      for (float tick = viewport.getPanY() % step; tick < getHeight(); tick += step)
        c.drawLine(originX-dp(3), tick, originX+dp(3), tick, paint);
    paint.setStyle(Paint.Style.FILL);
    paint.setColor(0xff62758d);
    paint.setTextSize(dp(10));
    if (originX >= 0 && originX <= getWidth() && originY >= 0 && originY <= getHeight())
      c.drawText("0 · см",originX+dp(5),originY+dp(16),paint);
    double left = worldX(0), right = worldX(getWidth());
    double top = worldY(0), bottom = worldY(getHeight());
    double largest = Math.max(Math.max(Math.abs(left), Math.abs(right)), Math.max(Math.abs(top), Math.abs(bottom)));
    float minimumLabelSpacing = Math.max(dp(20), paint.measureText("−" + axisNumber(largest)) + dp(4));
    double displayed = AxisSpacing.visibleInterval(labelStep, pixelsPerMetre(), minimumLabelSpacing);
    if (originY >= 0 && originY <= getHeight()) for (double value = Math.ceil(left / displayed) * displayed; value <= right; value += displayed) {
      if (Math.abs(value) < displayed * .001) continue;
      float px=x(value);
      c.drawLine(px, originY-dp(6), px, originY+dp(6), paint);
      c.drawText(axisNumber(value), px+dp(3), Math.min(getHeight()-dp(4), originY+dp(18)), paint);
    }
    if (originX >= 0 && originX <= getWidth()) for (double value = Math.ceil(top / displayed) * displayed; value <= bottom; value += displayed) {
      if (Math.abs(value) < displayed * .001) continue;
      float py=y(value);
      c.drawLine(originX-dp(6), py, originX+dp(6), py, paint);
      c.drawText(axisNumber(value), Math.min(getWidth()-dp(35), originX+dp(8)), py-dp(3), paint);
    }
    }
    paint.setStyle(Paint.Style.STROKE);
    renderer.draw(c, preview == null ? session.scene() : preview, this, selectedId, values);
    java.util.List<double[]> drawnRays=CanvasContent.rays(session.scene());
    for(int i=0;i<drawnRays.size();i++) drawUserRay(c,selectedRay==i && rayEdit!=null?rayEdit:drawnRays.get(i),0xffbd603b);
    if(selectedRay>=0 && selectedRay<drawnRays.size() && (tool==LabTool.RAY || tool==LabTool.SELECT)) {
      double[] r=rayEdit==null?drawnRays.get(selectedRay):rayEdit;
      for(int i=0;i<4;i+=2) {paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);c.drawCircle(x(r[i]),y(r[i+1]),dp(7),paint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));paint.setColor(0xffbd603b);c.drawCircle(x(r[i]),y(r[i+1]),dp(7),paint);}
    }
    for(double[] ray:answerRays) drawUserRay(c,ray,0xff268644);
    if(drawingRay) drawUserRay(c,new double[]{rayStartX,rayStartY,rayEndX,rayEndY},0xffbd603b);
    for(String id:CanvasContent.notes(session.scene())) {
      if(lessonTextInUi && id.equals("lesson"))continue;
      String prefix="canvas.note."+id+".";
      float nx=x(session.scene().state.get(prefix+"x")),ny=y(session.scene().state.get(prefix+"y"));
      android.text.TextPaint tp=new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);tp.setColor(0xff263c54);tp.setTextSize(dp(14));
      int width=(int)Math.min(dp(id.equals("lesson")?650:420),Math.max(dp(180),getWidth()-dp(75)));
      android.text.StaticLayout layout=new android.text.StaticLayout(CanvasContent.text(session.scene(),id),tp,width,android.text.Layout.Alignment.ALIGN_NORMAL,1.12f,0,false);
      paint.setStyle(Paint.Style.FILL);paint.setColor(0xf2e8f0fc);c.drawRoundRect(nx-dp(10),ny-dp(8),nx+width+dp(10),ny+layout.getHeight()+dp(8),dp(12),dp(12),paint);
      c.save();c.translate(nx,ny);layout.draw(c);c.restore();
    }
    if (tool == LabTool.RESIZE && selectedId != null && !selectedId.startsWith("@connection:")) {
      try {
        SceneObject object = (preview == null ? session.scene() : preview).object(selectedId);
        for (ResizeGeometry.Handle h : ResizeGeometry.handles(object, listener.labId())) {
          paint.setStyle(Paint.Style.FILL); paint.setColor(Color.WHITE); c.drawCircle(x(h.x), y(h.y), dp(7), paint);
          paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(2)); paint.setColor(0xff356eaf); c.drawCircle(x(h.x), y(h.y), dp(7), paint);
        }
      } catch (IllegalArgumentException ignored) {}
    }
    if (selectedId != null && !selectedId.startsWith("@connection:")) {
      try {
        SceneObject selected = (preview == null ? session.scene() : preview).object(selectedId);
        if (selected.typeId.equals("optics:flashlight") || selected.typeId.equals("optics:laser")
            || selected.typeId.equals("flashlight") || selected.typeId.equals("laser")) {
          paint.setColor(0xff385f99); paint.setStyle(Paint.Style.FILL);
          c.drawCircle(x(selected.x), y(selected.y), dp(3), paint);
        }
      } catch (IllegalArgumentException ignored) {}
    }
    paint.setColor(0xff272b39);
    paint.setStyle(Paint.Style.FILL);
    paint.setTextSize(dp(14));
    c.drawText(scaleLabel, dp(16), getHeight() - dp(16), paint);
    if (session.scene().objects.isEmpty())
      c.drawText("Відкрийте каталог і додайте об’єкт", dp(16), dp(82), paint);
    float tx = getWidth() - dp(42), ty = getHeight() - dp(42);
    paint.setColor(moving != null ? 0xff5a7eb5 : 0xff777d8f);
    paint.setStyle(Paint.Style.STROKE);
    c.drawRoundRect(tx - dp(10), ty - dp(8), tx + dp(10), ty + dp(12), dp(2), dp(2), paint);
    c.drawLine(tx - dp(14), ty - dp(12), tx + dp(14), ty - dp(12), paint);
    c.drawLine(tx - dp(4), ty - dp(16), tx + dp(4), ty - dp(16), paint);
    paint.setStyle(Paint.Style.FILL);
    paint.setTextSize(dp(12));
    c.drawText("Видалити", tx - dp(28), ty + dp(32), paint);
  }
  private void drawUserRay(Canvas c,double[] r,int color) {
    float ax=x(r[0]),ay=y(r[1]),bx=x(r[2]),by=y(r[3]);
    paint.setStyle(Paint.Style.STROKE);paint.setColor(color);paint.setStrokeWidth(dp(2.5f));c.drawLine(ax,ay,bx,by,paint);
    double angle=Math.atan2(by-ay,bx-ax);float mx=(ax+bx)/2,my=(ay+by)/2;
    c.drawLine(mx,my,mx-(float)Math.cos(angle-.5)*dp(8),my-(float)Math.sin(angle-.5)*dp(8),paint);
    c.drawLine(mx,my,mx-(float)Math.cos(angle+.5)*dp(8),my-(float)Math.sin(angle+.5)*dp(8),paint);
  }
  private String axisNumber(double metres) {
    double cm = metres * 100;
    if (Math.abs(cm) >= 1e7) return String.format(java.util.Locale.ROOT, "%.2e", cm);
    return java.math.BigDecimal.valueOf(cm).setScale(3, java.math.RoundingMode.HALF_UP)
        .stripTrailingZeros().toPlainString().replace('.', ',');
  }
  @Override
  public boolean onGenericMotionEvent(MotionEvent event) {
    if (event.getActionMasked() == MotionEvent.ACTION_SCROLL) {
      cancelAllTools();
      viewport.zoomAround((float) Math.pow(1.12, event.getAxisValue(MotionEvent.AXIS_VSCROLL)),
          event.getX(), event.getY());
      updateScale();
      invalidate();
      return true;
    }
    return super.onGenericMotionEvent(event);
  }
  @Override
  public boolean onTouchEvent(MotionEvent e) {
    float x = e.getX(), y = e.getY();
    try {
      if(e.getActionMasked()==MotionEvent.ACTION_POINTER_DOWN && (tool!=LabTool.SELECT || rotationCandidate==null)) {
        cancelAllTools();cameraGesture=true;cameraFocusX=(e.getX(0)+e.getX(1))*.5f;cameraFocusY=(e.getY(0)+e.getY(1))*.5f;
      }
      if(cameraGesture) {
        zoom.onTouchEvent(e);
        if(e.getActionMasked()==MotionEvent.ACTION_MOVE && e.getPointerCount()==2) {
          float fx=(e.getX(0)+e.getX(1))*.5f,fy=(e.getY(0)+e.getY(1))*.5f;
          viewport.panBy(fx-cameraFocusX,fy-cameraFocusY);cameraFocusX=fx;cameraFocusY=fy;invalidate();
        }
        if(e.getActionMasked()==MotionEvent.ACTION_UP || e.getActionMasked()==MotionEvent.ACTION_CANCEL) {cameraGesture=false;multiple=false;}
        return true;
      }
      if (rotateTouch(e)) return true;
      zoom.onTouchEvent(e);
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          rotationCandidate=null;
          if(tool==LabTool.RAY || tool==LabTool.SELECT) {
            java.util.List<double[]> rays=CanvasContent.rays(session.scene());
            if(selectedRay>=0 && selectedRay<rays.size()) {
              double[] r=rays.get(selectedRay);
              for(int end=0;end<4;end+=2) if(Math.hypot(x(r[end])-x,y(r[end+1])-y)<dp(18)) {
                rayEndpoint=end;rayEdit=r.clone();rayInteraction=true;return true;
              }
            }
            int hitRay=CanvasContent.hitRay(session.scene(),worldX(x),worldY(y),dp(12)/pixelsPerMetre());
            if(hitRay>=0 && tool==LabTool.SELECT) {selectedRay=hitRay;rayInteraction=true;rayEndpoint=-1;invalidate();return true;}
            pendingRayHit=hitRay;selectedRay=-1;
          }
          if(tool==LabTool.RAY) { drawingRay=true;rayStartX=rayEndX=snap(worldX(x));rayStartY=rayEndY=snap(worldY(y));return true; }
          if (tool == LabTool.RESIZE) {
            if (selectedId != null && !selectedId.startsWith("@connection:")) {
              try {
                SceneObject object = session.scene().object(selectedId);
                for (ResizeGeometry.Handle h : ResizeGeometry.handles(object, listener.labId()))
                  if (Math.hypot(x(h.x)-x, y(h.y)-y) <= dp(18)) {
                    resizing=object; resizeHandle=h; return true;
                  }
              } catch (IllegalArgumentException ignored) {}
            }
            selectedId=renderer.hitTest(session.scene(), this, x, y);
            invalidate(); return true;
          }
          rotationCandidate = null;
          if (tool == LabTool.SELECT) {
            String id = renderer.hitTest(session.scene(), this, x, y);
            if (id != null) rotationCandidate = session.scene().object(id);
          }
          multiple = false;
          moved = false;
          downX = lastX = x;
          downY = lastY = y;
          panStartX = viewport.getPanX();
          panStartY = viewport.getPanY();
          LabRenderer.Handle handle = tool.acceptsAutomaticHandles()
              ? renderer.hitHandle(session.scene(), this, x, y) : null;
          if (handle != null && !LabTool.allowsHandle(tool.id(), handle.toolId)) handle = null;
          LabTool candidate = tool;
          handleId = handle == null ? null : handle.handleId;
          if (handle != null)
            for (LabTool t : moduleTools)
              if (t.id().equals(handle.toolId)) {
                candidate = t;
                break;
              }
          if (candidate.input(input(LabTool.Input.Action.DOWN, x, y), session)) {
            gestureTool = candidate;
            return true;
          }
          String hit =
              tool == LabTool.SELECT ? renderer.hitTest(session.scene(), this, x, y) : null;
          moving = hit == null ? null : session.scene().object(hit);
          String wire = hit == null && tool == LabTool.SELECT
              ? renderer.hitConnection(session.scene(), this, x, y)
              : null;
          selectedId = hit != null ? hit : wire == null ? null : "@connection:" + wire;
          invalidate();
          return true;
        case MotionEvent.ACTION_POINTER_DOWN:
          cancelAllTools();
          multiple = true;
          invalidate();
          return true;
        case MotionEvent.ACTION_MOVE:
          if(rayInteraction) { if(rayEndpoint>=0 && rayEdit!=null) {rayEdit[rayEndpoint]=snap(worldX(x));rayEdit[rayEndpoint+1]=snap(worldY(y));invalidate();} return true; }
          if(tool==LabTool.RAY && drawingRay) { rayEndX=snap(worldX(x));rayEndY=snap(worldY(y));invalidate();return true; }
          if (tool == LabTool.RESIZE) {
            if (resizing != null && resizeHandle != null) {
              PropertySpec property=listener.resizeProperty(resizing, resizeHandle.property);
              double value=resizeHandle.value(resizing.number(resizeHandle.property),worldX(x),worldY(y),property);
              preview=session.scene().replace(resizing.property(resizeHandle.property,value)); invalidate();
            }
            return true;
          }
          if (multiple || e.getPointerCount() != 1)
            return true;
          if (gestureTool != null) {
            gestureTool.input(input(LabTool.Input.Action.MOVE, x, y), session);
            invalidate();
            return true;
          }
          if (Math.hypot(x - downX, y - downY) > dp(7)) {
            moved = true;cancelActivation();taps.clear();
          }
          if (moved) {
            if (moving != null) {
              if (!moving.locked && listener.movable(moving)) {
                try {
                  preview = session.scene().replace(
                      moving.transform(snapObject(moving.x + (x - downX) / pixelsPerMetre(), moving.id),
                          snapObject(moving.y + (y - downY) / pixelsPerMetre(), moving.id), moving.angle));
                } catch (IllegalArgumentException ignored) {
                  cancelPreview();
                  multiple = true;
                }
              }
            } else
              viewport.panBy(x - lastX, y - lastY);
            invalidate();
          }
          lastX = x;
          lastY = y;
          return true;
        case MotionEvent.ACTION_UP:
          if(rayInteraction) {
            if(rayEndpoint>=0 && rayEdit!=null && selectedRay<CanvasContent.rays(session.scene()).size() && !java.util.Arrays.equals(rayEdit,CanvasContent.rays(session.scene()).get(selectedRay)) && Math.hypot(rayEdit[2]-rayEdit[0],rayEdit[3]-rayEdit[1])>.001) {
              double[] r=rayEdit.clone();int index=selectedRay;session.apply(scene->CanvasContent.editRay(scene,index,r));listener.changed();
            }
            rayInteraction=false;rayEdit=null;rayEndpoint=-1;invalidate();return true;
          }
          if(tool==LabTool.RAY) {
            if(drawingRay && Math.hypot(rayEndX-rayStartX,rayEndY-rayStartY)>.001) {session.apply(scene->CanvasContent.ray(scene,rayStartX,rayStartY,rayEndX,rayEndY));selectedRay=-1;listener.changed();}
            if(drawingRay && Math.hypot(rayEndX-rayStartX,rayEndY-rayStartY)<=.001) selectedRay=pendingRayHit;
            pendingRayHit=-1;drawingRay=false;invalidate();return true;
          }
          if (tool == LabTool.RESIZE) {
            if (resizing != null && resizeHandle != null && preview != null) {
              PropertySpec property=listener.resizeProperty(resizing, resizeHandle.property);
              session.apply(Commands.property(resizing.id,property,preview.object(resizing.id).number(resizeHandle.property)));
              cancelPreview(); listener.changed();
            }
            resizing=null; resizeHandle=null; invalidate(); return true;
          }
          if (gestureTool != null) {
            Scene before=session.scene();
            gestureTool.input(input(LabTool.Input.Action.UP, x, y), session);
            gestureTool = null;
            handleId = null;
            if(session.scene()!=before) listener.changed();
            invalidate();
            return true;
          }
          if (!multiple) {
            if (moving != null && moved && !moving.locked && listener.movable(moving)) {
              try {
                if (overTrash(x, y))
                  session.apply(Commands.remove(moving.id));
                else if (preview != null) {
                  SceneObject o = preview.object(moving.id);
                  session.apply(Commands.move(o.id, o.x, o.y, o.angle));
                }
              } catch (IllegalArgumentException ex) {
                listener.error(ex.getMessage());
              }
              listener.changed();
            } else if (!moved) {
              performClick();
              String tapped=selectedId;
              boolean doubleTap=taps.tap(tapped,e.getEventTime(),x,y,ViewConfiguration.getDoubleTapTimeout(),ViewConfiguration.get(getContext()).getScaledDoubleTapSlop());
              if(pendingActivation!=null && !doubleTap && !java.util.Objects.equals(pendingActivationId,tapped))listener.activate(pendingActivationId);
              cancelActivation();
              listener.selected(tapped);
              if(doubleTap)listener.properties(tapped);
              else if(tapped!=null && !tapped.startsWith("@connection:")) {
                pendingActivationId=tapped;
                pendingActivation=()->{pendingActivation=null;pendingActivationId=null;if(java.util.Objects.equals(selectedId,tapped))listener.activate(tapped);};
                postDelayed(pendingActivation,ViewConfiguration.getDoubleTapTimeout());
              }
            }
          }
          cancelPreview();
          invalidate();
          return true;
        case MotionEvent.ACTION_CANCEL:
          if (!multiple)
            viewport.panBy(panStartX - viewport.getPanX(), panStartY - viewport.getPanY());
          cancelAllTools();
          multiple = false;
          invalidate();
          return true;
        default:
          return true;
      }
    } catch (IllegalArgumentException | IllegalStateException error) {
      cancelTool();
      cancelPreview();
      rotating = null;
      consumeMultiTouch = false;
      multiple = true;
      listener.error(error.getMessage());
      invalidate();
      return true;
    }
  }
  @Override
  protected void onDetachedFromWindow() {
    cancelAllTools();
    super.onDetachedFromWindow();
  }
  @Override
  public boolean performClick() {
    super.performClick();
    return true;
  }
}
