package ua.naochno.app.physics.core.ui;

import android.app.AlertDialog;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.unified.UnifiedLab;
import ua.naochno.app.physics.unified.ScenePartition;
import ua.naochno.app.physics.optics.OpticsUi;
import ua.naochno.app.physics.lessons.*;

/** Shared native host. No module calculation or module object drawing belongs here. */
public final class PhysicsWorkspace extends FrameLayout implements PhysicsField.Listener {
  private static final int BG = 0xffc8dcf9, INK = 0xff272b39, MUTED = 0xff777d8f, BLUE = 0xffeff5fd,
                           ACCENT = 0xff5a7eb5;
  private final PhysicsLab lab;
  private final LabUi ui;
  private final List<LabTool> moduleTools;
  private final Map<LabTool, TextView> toolButtons = new LinkedHashMap<>();
  private TextView toolMenuButton, gridButton, labelsButton, speedButton, gridVisibilityButton, axesButton;
  private double gridStep = .005, coordinateStep = .01;
  private final List<TextView> readings = new ArrayList<>();
  private final Map<String, TextView> propertyValues = new LinkedHashMap<>();
  private long lastReading;
  private final LabSession session;
  private final Map<String, Units.Unit> chosenUnits = new HashMap<>();
  private final Map<String, Boolean> displayValues = new LinkedHashMap<>();
  private final Map<String, PlotBuffer> plotBuffers = new LinkedHashMap<>();
  private final List<PlotSpec> plotSpecs;
  private ScrollView graphPanel;
  private ScrollView toolDrawer;
  private PlotView plotView;
  private TextView graphSelection;
  private int selectedPlot;
  private String plotObject;
  private double simulationTime, lastPlotTime, speed = 1;

  private final PhysicsField field;
  private final LinearLayout drawerBody, inspectorBody;
  private final ScrollView drawer, inspector;
  private final EditText search;
  private final LinearLayout items, categories;
  private final TextView play, undo, redo;
  private final FixedStepClock clock = new FixedStepClock();
  private String category = "Усі";
  private boolean inspectorDescription;
  private String inspectorObject;
  private final Set<String> expandedCatalogSections = new HashSet<>();
  private final Runnable exit;
  private long previousFrame;
  private Preset activePreset;
  private int lessonIndex=-1;
  private ScrollView lessonTextPanel;
  private TextView lessonText;
  private final Map<Integer,Scene> lessonScenes=new HashMap<>();
  private TextView slideLabel,slidePrevious,slideNext,slideCheck,rayButton;

  private final Runnable frame = new Runnable() {
    public void run() {
      if (!clock.running())
        return;
      long now = SystemClock.elapsedRealtime();
      try {
        int steps = clock.advance((now - previousFrame) / 1000.0 * speed, session);
        simulationTime += steps * FixedStepClock.DT;
      } catch (RuntimeException exception) {
        pause();
        error("Розрахунок зупинено: " + exception.getMessage());
        return;
      }
      recordPlots();
      previousFrame = now;
      field.invalidate();
      if (now - lastReading >= 100) {
        refreshReadings();
        lastReading = now;
      }
      postDelayed(this, 16);
    }
  };
  public PhysicsWorkspace(Context context, PhysicsLab lab, Runnable exit) {
    this(context, lab, PhysicsRegistry.ui(lab.id()), exit);
  }
  public PhysicsWorkspace(Context context, PhysicsLab lab, LabUi ui, Runnable exit) {
    super(context);
    this.lab = lab;
    this.ui = ui;
    moduleTools = new ArrayList<>(ui.tools());
    this.exit = exit;
    session = lab.createSession();
    plotSpecs = new ArrayList<>(ui.plots());
    for (PlotSpec plot : plotSpecs) plotBuffers.put(plot.id, new PlotBuffer());
    for (DisplayOption option : ui.displayOptions()) {
      displayValues.put(option.id, option.defaultEnabled);
      ui.setDisplayOption(option.id, option.defaultEnabled);
    }

    setBackgroundColor(BG);
    setOnApplyWindowInsetsListener((view, insets) -> {
      view.setPadding(0, insets.getSystemWindowInsetTop(), 0, 0);
      return insets;
    });
    LinearLayout base = column();
    base.setPadding(dp(16), dp(13), dp(16), dp(12));
    addView(base, new LayoutParams(-1, -1));
    field = new PhysicsField(context, session, ui.renderer(), moduleTools, this);
    field.setMetresPerUnit(lab.metresPerWorldUnit());
    field.setSnap(gridStep);
    field.setLabelStep(coordinateStep);
    field.setBackground(shape(0xffffffff, 20));
    field.setClipToOutline(true);
    LinearLayout header = row();
    HorizontalScrollView headerScroll = new HorizontalScrollView(context);
    headerScroll.setHorizontalScrollBarEnabled(false);
    headerScroll.setFillViewport(true);
    headerScroll.addView(header);
    base.addView(headerScroll, new LinearLayout.LayoutParams(-1, dp(48)));
    addButton(header, "‹", () -> back());
    TextView catalog = text("⌕  Каталог об’єктів", 14, true);
    catalog.setGravity(Gravity.CENTER);
    catalog.setPadding(dp(10), 0, dp(10), 0);
    catalog.setContentDescription("Відкрити каталог");
    catalog.setBackground(shape(BLUE, 12));
    catalog.setOnClickListener(v -> toggleDrawer());
    LinearLayout.LayoutParams catalogParams = new LinearLayout.LayoutParams(-2, dp(48));
    catalogParams.leftMargin = dp(6);
    header.addView(catalog, catalogParams);
    toolMenuButton = button("Інструменти", () -> {
      if (field.tool != LabTool.SELECT && field.tool != LabTool.PAN && field.tool != LabTool.RESIZE) {
        field.cancelAllTools(); field.tool = LabTool.SELECT; refreshToolButtons();
      } else showToolMenu();
    });
    addSpaced(header, toolMenuButton);
    header.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1));
    addButton(header, "Свої досліди", this::myExperiments);
    addButton(header, "Досліди", this::presets);
    play = button("Пуск", () -> {
      clock.running(!clock.running());
      playState();
    });
    addSpaced(header, play);
    play.setVisibility(session.timeDependent() ? VISIBLE : GONE);
    addButton(header, "Скинути", () -> {
      pause();
      session.reset();
      resetPlots();
      field.selectedId = null;
      field.resetCamera();
      changed();
    });
    addButton(header, "Ще", this::more);
    FrameLayout canvas = new FrameLayout(context);
    LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, 0, 1);
    cp.topMargin = dp(10);
    base.addView(canvas, cp);
    canvas.addView(field, new LayoutParams(-1, -1));
    LinearLayout tools = row();
    tools.setBackground(shape(BG, 12));
    TextView resize = button("Зміна", () -> {});
    TextView select = button("Вибір", () -> field.tool = LabTool.SELECT),
             pan = button("Переміщення", () -> field.tool = LabTool.PAN);
    select.setOnClickListener(v -> {
      field.cancelAllTools();
      field.tool = LabTool.SELECT;
      refreshToolButtons();
    });
    resize.setOnClickListener(v -> { field.cancelAllTools(); field.tool = LabTool.RESIZE; hideResizePanels(); refreshToolButtons(); field.invalidate(); });
    pan.setOnClickListener(v -> {
      field.cancelAllTools();
      field.tool = LabTool.PAN;
      refreshToolButtons();
    });
    toolButtons.put(LabTool.SELECT, select);
    toolButtons.put(LabTool.RESIZE, resize);
    toolButtons.put(LabTool.PAN, pan);
    addSpaced(tools, select);
    addSpaced(tools, resize);
    addSpaced(tools, pan);
    undo = button("↶", () -> {
      field.cancelAllTools();
      session.undo();
      changed();
    });
    undo.setContentDescription("Скасувати");
    addSpaced(tools, undo);
    redo = button("↷", () -> {
      field.cancelAllTools();
      session.redo();
      changed();
    });
    redo.setContentDescription("Повторити");
    addSpaced(tools, redo);
    gridButton = button("Сітка: 5 мм", () -> chooseSpacing(true));
    labelsButton = button("Підписи: 1 см", () -> chooseSpacing(false));
    addSpaced(tools, button("◀", () -> adjustSpeed(-.25)));
    speedButton = button("1×", () -> {});
    speedButton.setContentDescription("Швидкість часу");
    addSpaced(tools, speedButton);
    addSpaced(tools, button("▶", () -> adjustSpeed(.25)));
    addSpaced(tools,button("Текст",this::textCard));
    rayButton=button("Промінь",()->{field.cancelAllTools();field.tool=LabTool.RAY;refreshToolButtons();});
    toolButtons.put(LabTool.RAY,rayButton);addSpaced(tools,rayButton);
    slidePrevious=button("‹ Слайд",()->changeSlide(-1));addSpaced(tools,slidePrevious);
    slideLabel=button("",()->{if(lessonIndex>=0)info(LightLesson.TITLES[lessonIndex],LightLesson.TEXT[lessonIndex]);});addSpaced(tools,slideLabel);
    slideNext=button("Слайд ›",()->changeSlide(1));addSpaced(tools,slideNext);
    slideCheck=button("Перевірити",this::checkLightTask);addSpaced(tools,slideCheck);
    updateLessonControls();
    refreshToolButtons();
    LayoutParams tp = new LayoutParams(-2, dp(48), Gravity.TOP | Gravity.LEFT);
    tp.setMargins(dp(6), dp(6), 0, 0);
    HorizontalScrollView toolsScroll = new HorizontalScrollView(context);
    toolsScroll.setHorizontalScrollBarEnabled(false);
    toolsScroll.addView(tools);
    tp.width = -1;
    tp.rightMargin = dp(6);
    canvas.addView(toolsScroll, tp);
    LinearLayout coordinateSettings = column();
    gridVisibilityButton = button("Сітка: увімкнена", () -> {
      field.grid = !field.grid;
      updateGridVisibilityButton();
      field.invalidate();
    });
    coordinateSettings.addView(gridVisibilityButton, new LinearLayout.LayoutParams(-1, dp(40)));
    axesButton = button("Осі: увімкнені", () -> { field.axes = !field.axes; updateAxesButton(); field.invalidate(); });
    LinearLayout.LayoutParams axesParams = new LinearLayout.LayoutParams(-1, dp(40)); axesParams.topMargin = dp(6);
    coordinateSettings.addView(axesButton, axesParams);
    LinearLayout.LayoutParams gridParams = new LinearLayout.LayoutParams(-1, dp(40));
    gridParams.topMargin = dp(6);
    coordinateSettings.addView(gridButton, gridParams);
    LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(-1, dp(40));
    labelsParams.topMargin = dp(6);
    coordinateSettings.addView(labelsButton, labelsParams);
    LayoutParams coordinatesParams = new LayoutParams(-2, -2, Gravity.TOP | Gravity.RIGHT);
    coordinatesParams.setMargins(0, dp(60), dp(6), 0);
    canvas.addView(coordinateSettings, coordinatesParams);
    lessonTextPanel=new ScrollView(context);
    lessonTextPanel.setBackground(shape(BLUE,12));lessonTextPanel.setElevation(dp(3));
    lessonTextPanel.setVisibility(GONE);lessonTextPanel.setFillViewport(false);
    lessonText=text("",18,false);lessonText.setPadding(dp(12),dp(10),dp(12),dp(10));
    lessonText.setTextIsSelectable(true);lessonText.setLineSpacing(dp(3),1);
    lessonTextPanel.addView(lessonText,new ScrollView.LayoutParams(-1,-2));
    int lessonTextWidth=Math.min(dp(380),(int)(getResources().getDisplayMetrics().widthPixels*.55f));
    LayoutParams lessonTextParams=new LayoutParams(lessonTextWidth,-1,Gravity.TOP|Gravity.LEFT);
    lessonTextParams.setMargins(dp(8),dp(60),0,dp(8));canvas.addView(lessonTextPanel,lessonTextParams);
    drawer = new ScrollView(context);
    drawer.setFillViewport(true);
    drawer.setBackground(shape(BG, 20));
    drawer.setElevation(dp(8));
    drawer.setVisibility(GONE);
    drawerBody = column();
    drawerBody.setPadding(dp(10), dp(8), dp(10), dp(8));
    drawer.addView(drawerBody);
    LinearLayout drawerHeader = row();
    drawerHeader.addView(text("Каталог", 19, true), new LinearLayout.LayoutParams(0, -2, 1));
    addButton(drawerHeader, "×", () -> drawer.setVisibility(GONE));
    drawerBody.addView(drawerHeader);
    search = new EditText(context);
    search.setSingleLine(true);
    search.setTextSize(16);
    search.setHint("Пошук назви або синоніма");
    search.setContentDescription("Пошук у каталозі");
    drawerBody.addView(search, new LinearLayout.LayoutParams(-1, dp(48)));
    categories = row();
    HorizontalScrollView categoryScroll = new HorizontalScrollView(context);
    categoryScroll.setHorizontalScrollBarEnabled(false);
    categoryScroll.addView(categories);
    drawerBody.addView(categoryScroll);
    items = column();
    drawerBody.addView(items);
    search.addTextChangedListener(new TextWatcher() {
      public void beforeTextChanged(CharSequence s, int a, int c, int f) {}
      public void onTextChanged(CharSequence s, int a, int b, int c) {
        populateCatalog();
      }
      public void afterTextChanged(Editable e) {}
    });
    int width = Math.min(dp(380), (int) (getResources().getDisplayMetrics().widthPixels * .55f));
    LayoutParams drawerParams = new LayoutParams(width, -1, Gravity.LEFT | Gravity.TOP);
    drawerParams.setMargins(dp(16), dp(71), 0, dp(12));
    addView(drawer, drawerParams);
    inspector = new ScrollView(context);
    inspector.setBackground(shape(BG, 20));
    inspector.setElevation(dp(8));
    inspector.setVisibility(GONE);
    inspectorBody = column();
    inspectorBody.setPadding(dp(16), dp(8), dp(16), dp(10));
    inspector.addView(inspectorBody);
    LayoutParams ip = new LayoutParams(
        Math.min(dp(340), (int) (getResources().getDisplayMetrics().widthPixels * .65f)), -1,
        Gravity.RIGHT | Gravity.TOP);
    ip.setMargins(0, dp(71), dp(16), dp(12));
    addView(inspector, ip);
    field.setOnDragListener((v, e) -> {
      if (e.getAction() == DragEvent.ACTION_DRAG_STARTED)
        return e.getLocalState() instanceof ObjectSpec;
      if (e.getAction() == DragEvent.ACTION_DROP && e.getLocalState() instanceof ObjectSpec) {
        add((ObjectSpec) e.getLocalState(), field.worldX(e.getX()), field.worldY(e.getY()));
        return true;
      }
      return true;
    });
    graphPanel = new ScrollView(context);
    graphPanel.setBackground(shape(BG, 20));
    graphPanel.setElevation(dp(8));
    graphPanel.setVisibility(GONE);
    LinearLayout graphBody = column();
    graphBody.setPadding(dp(10), dp(8), dp(10), dp(10));
    graphPanel.addView(graphBody);
    LinearLayout graphHeader = row();
    graphSelection = button("Графік", this::choosePlot);
    graphHeader.addView(graphSelection, new LinearLayout.LayoutParams(0, dp(48), 1));
    addButton(graphHeader, "×", () -> graphPanel.setVisibility(GONE));
    graphBody.addView(graphHeader);
    plotView = new PlotView(context);
    graphBody.addView(plotView, new LinearLayout.LayoutParams(-1, dp(260)));
    LayoutParams gp = new LayoutParams(
        Math.min(dp(480), (int) (getResources().getDisplayMetrics().widthPixels * .65f)), -2,
        Gravity.END | Gravity.BOTTOM);
    gp.setMargins(0, dp(68), dp(16), dp(12));
    addView(graphPanel, gp);
    bindPlot();
    populateCatalog();
    changed();
  }
  public android.os.Bundle saveState() {
    android.os.Bundle out = new android.os.Bundle();
    try {
      out.putString("scene", SceneJson.encode(lab.id(), session.snapshot()));
      out.putString("baseline", SceneJson.encode(lab.id(), session.initialSnapshot()));
    } catch (Exception ignored) {
    }
    out.putInt("lightLesson",lessonIndex);out.putInt("lightLessonRevision",2);
    if(lessonIndex>=0) {lessonScenes.put(lessonIndex,session.snapshot());for(Map.Entry<Integer,Scene> entry:lessonScenes.entrySet())try{out.putString("lessonSlide"+entry.getKey(),SceneJson.encode(lab.id(),entry.getValue()));}catch(Exception ignored){} }
    out.putString("preset", activePreset == null ? "" : activePreset.id);
    out.putString("category", category);
    out.putString("search", search.getText().toString());
    out.putDouble("time", simulationTime);
    out.putDouble("speed", speed);
    out.putDouble("gridStep", gridStep);
    out.putDouble("coordinateStep", coordinateStep);
    out.putBoolean("gridVisible", field.grid);
    out.putBoolean("axesVisible", field.axes);
    for (Map.Entry<String, Boolean> option : displayValues.entrySet())
      out.putBoolean("overlay:" + option.getKey(), option.getValue());
    return out;
  }
  public void restoreState(android.os.Bundle saved) {
    if (saved == null)
      return;
    if(saved.getInt("lightLesson",-1)>=0 && saved.getInt("lightLessonRevision",1)!=2) {lessonScenes.clear();startLightLesson();return;}
    try {
      lessonIndex=saved.getInt("lightLesson",-1);updateLessonControls();
      for(int i=0;i<LightLesson.TITLES.length;i++) if(saved.containsKey("lessonSlide"+i))lessonScenes.put(i,SceneJson.decode(lab.id(),saved.getString("lessonSlide"+i)));
      Scene restored = SceneJson.decode(lab.id(), saved.getString("scene"));
      Scene baseline = SceneJson.decode(lab.id(), saved.getString("baseline"));
      activePreset = null;
      for (Preset p : lab.presets())
        if (p.id.equals(saved.getString("preset")))
          activePreset = p;
      session.restore(baseline, restored);
      resetPlots();
      simulationTime = saved.getDouble("time", 0);
      speed = saved.getDouble("speed", 1);
      speedButton.setText(format(speed) + "×");
      gridStep = saved.getDouble("gridStep", .005);
      coordinateStep = saved.getDouble("coordinateStep", .01);
      field.grid = saved.getBoolean("gridVisible", true);
      updateGridVisibilityButton();
      field.axes = saved.getBoolean("axesVisible", true);
      updateAxesButton();
      field.setSnap(gridStep);
      field.setLabelStep(coordinateStep);
      gridButton.setText("Сітка: " + spacingText(gridStep));
      labelsButton.setText("Підписи: " + spacingText(coordinateStep));
      for (DisplayOption option : ui.displayOptions()) {
        boolean enabled = saved.getBoolean("overlay:" + option.id, option.defaultEnabled);
        displayValues.put(option.id, enabled);
        ui.setDisplayOption(option.id, enabled);
      }
      category = saved.getString("category", "Усі");
      search.setText(saved.getString("search", ""));
      populateCatalog();
      changed();
    } catch (Exception ex) {
      error("Не вдалося відновити сцену");
    }
  }
  private int dp(float n) {
    return (int) (n * getResources().getDisplayMetrics().density + .5f);
  }
  private GradientDrawable shape(int color, int radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(dp(radius));
    return d;
  }
  private LinearLayout column() {
    LinearLayout l = new LinearLayout(getContext());
    l.setOrientation(LinearLayout.VERTICAL);
    return l;
  }
  private LinearLayout row() {
    LinearLayout l = new LinearLayout(getContext());
    l.setGravity(Gravity.CENTER_VERTICAL);
    return l;
  }
  private TextView text(String value, int sp, boolean bold) {
    TextView t = new TextView(getContext());
    t.setText(value);
    t.setTextSize(sp);
    t.setTextColor(INK);
    t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
    return t;
  }
  private TextView button(String label, Runnable action) {
    TextView t = text(label, 14, true);
    if (label.equals("‹")) {
      t.setTextSize(42);
      t.setContentDescription("Назад");
    }
    if (label.equals("×"))
      t.setContentDescription("Закрити панель");
    t.setGravity(Gravity.CENTER);
    t.setPadding(dp(10), 0, dp(10), 0);
    t.setMinWidth(dp(48));
    t.setMinHeight(dp(48));
    t.setBackground(shape(BLUE, 12));
    t.setOnClickListener(v -> action.run());
    t.setFocusable(true);
    return t;
  }
  private void addButton(LinearLayout row, String label, Runnable action) {
    TextView b = button(label, action);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(48));
    p.leftMargin = dp(6);
    row.addView(b, p);
  }
  private void addSpaced(LinearLayout row, View button) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(48));
    if (row.getChildCount() > 0) p.leftMargin = dp(6);
    row.addView(button, p);
  }
  public void startLightLesson() { lessonIndex=0;category="Усі";populateCatalog();openLessonSlide(); }
  private void updateLessonControls() {
    field.lessonTextInUi=lessonIndex>=0;
    if(lessonTextPanel!=null){lessonTextPanel.setVisibility(lessonIndex<0?GONE:VISIBLE);if(lessonIndex>=0)lessonText.setText(LightLesson.TEXT[lessonIndex]);}
    if(slideLabel==null)return;
    for(TextView view:new TextView[]{slideLabel,slidePrevious,slideNext,slideCheck}) view.setVisibility(lessonIndex<0?GONE:VISIBLE);
    if(lessonIndex>=0) { slideLabel.setText((lessonIndex+1)+" / "+LightLesson.TITLES.length+" ⓘ");slideLabel.setContentDescription("Номер слайда. Натисніть для повного пояснення або інструкції");slidePrevious.setEnabled(lessonIndex>0);slideNext.setEnabled(lessonIndex<LightLesson.TITLES.length-1);slideCheck.setVisibility(LightLesson.isTask(lessonIndex)?VISIBLE:GONE); }
  }
  private void updateLessonText() {
    if(lessonTextPanel==null || lessonIndex<0)return;
    String value=session.scene().state.containsKey("canvas.note.lesson.length")?CanvasContent.text(session.scene(),"lesson"):LightLesson.TEXT[lessonIndex];
    if(!value.contentEquals(lessonText.getText()))lessonText.setText(value);
  }
  private void changeSlide(int delta) {
    if(lessonIndex<0)return;int next=lessonIndex+delta;if(next<0 || next>=LightLesson.TITLES.length)return;
    lessonScenes.put(lessonIndex,session.snapshot());lessonIndex=next;openLessonSlide();
  }
  private void openLessonSlide() {
    pause();field.cancelAllTools();field.tool=LabTool.SELECT;field.selectedId=null;field.answerRays=Collections.emptyList();
    session.open(lessonScenes.getOrDefault(lessonIndex,LightLesson.scene(lessonIndex)));
    boolean showRays=!LightLesson.isTask(lessonIndex);
    ui.setDisplayOption("optics:rays",showRays);ui.setDisplayOption("optics:virtual",showRays);
    displayValues.put("optics:rays",showRays);displayValues.put("optics:virtual",showRays);
    hideResizePanels();resetPlots();updateLessonControls();refreshToolButtons();
    if(lessonTextPanel!=null)lessonTextPanel.scrollTo(0,0);
    post(()->{field.lessonCamera(); if(!session.scene().state.containsKey("canvas.note.lesson.length")) {
      session.apply(scene->CanvasContent.note(scene,"lesson",LightLesson.TEXT[lessonIndex],field.worldX(dp(24)),field.worldY(dp(65))));
    } updateLessonText();field.invalidate();});
  }
  private void checkLightTask() {
    if(!LightLesson.isTask(lessonIndex))return;
    List<double[]> expected=LightLesson.answer(lessonIndex);
    boolean correct=CanvasContent.matches(CanvasContent.rays(session.scene()),expected,.008);
    field.answerRays=expected;field.invalidate();
    info(correct?"Правильно!":"Порівняй побудову",(correct?"Побудову виконано правильно. ":"Перевір кількість відрізків, точки й напрямки. ")+LightLesson.feedback(lessonIndex));
  }
  private void textCard() {
    pause(); List<String> ids=CanvasContent.notes(session.scene()); List<String> names=new ArrayList<>();names.add("Додати текст");
    for(String id:ids) names.add(CanvasContent.text(session.scene(),id).split("\n")[0]);
    new AlertDialog.Builder(getContext()).setTitle("Текст на полотні").setItems(names.toArray(new String[0]),(dialog,index)->{
      String id=index==0?UUID.randomUUID().toString():ids.get(index-1); EditText input=new EditText(getContext());input.setMinLines(3);input.setMaxLines(10);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1000)});
      input.setText(index==0?"":CanvasContent.text(session.scene(),id));
      new AlertDialog.Builder(getContext()).setTitle("Текстова плашка").setView(input).setNegativeButton("Скасувати",null).setPositiveButton("Зберегти",(a,b)->{
        String prefix="canvas.note."+id+".";double x=session.scene().state.getOrDefault(prefix+"x",field.worldX(dp(24))), y=session.scene().state.getOrDefault(prefix+"y",field.worldY(dp(70+ids.size()*32)));
        edit(scene->CanvasContent.note(scene,id,input.getText().toString(),x,y));
      }).show();
    }).setNegativeButton("Закрити",null).show();
  }
  private void hideResizePanels() { drawer.setVisibility(GONE); inspector.setVisibility(GONE); }
  private void updateTaskHints() {
    if(rayButton==null || slideCheck==null)return;
    boolean task=LightLesson.isTask(lessonIndex);
    boolean drawing=field.tool==LabTool.RAY;
    GradientDrawable rayShape=shape(drawing?0xff82aee5:task?0xffffedb8:BLUE,12);
    if(task)rayShape.setStroke(dp(2),0xffbb7c15);
    rayButton.setBackground(rayShape);
    boolean ready=task && CanvasContent.rays(session.scene()).size()>=LightLesson.answer(lessonIndex).size();
    GradientDrawable checkShape=shape(ready?0xffffd582:task?0xfffff1cf:BLUE,12);
    if(task)checkShape.setStroke(dp(ready?3:2),0xffbb7c15);
    slideCheck.setBackground(checkShape);
    rayButton.setContentDescription(task?"Потрібний інструмент задачі: Промінь":"Промінь");
    slideCheck.setContentDescription(ready?"Наступна дія: перевірити побудову":"Перевірити побудову після проведення променів");
  }
  private void refreshToolButtons() {
    for (Map.Entry<LabTool, TextView> entry : toolButtons.entrySet()) {
      boolean active = entry.getKey() == field.tool;
      entry.getValue().setBackground(shape(active ? 0xff82aee5 : BLUE, 12));
      entry.getValue().setTextColor(active ? 0xff173c6b : INK);
    }
    if (toolMenuButton != null) {
      boolean active = field.tool != LabTool.SELECT && field.tool != LabTool.PAN && field.tool != LabTool.RESIZE;
      toolMenuButton.setText(active ? field.tool.label() : "Інструменти");
      toolMenuButton.setBackground(shape(active ? 0xff82aee5 : BLUE, 12));
    }
    updateTaskHints();
  }
  private String toolGroup(LabTool tool) {
    String id = tool.id();
    if (id.startsWith("unified:")) return "Спільні";
    if (id.startsWith("mechanics:")) return "Механіка";
    if (id.startsWith("circuits:")) return "Електрика";
    if (id.startsWith("optics:")) return "Оптика";
    int split = id.indexOf(':');
    return split > 0 ? id.substring(0, split) : lab.title();
  }
  private void showToolMenu() {
    if (toolDrawer != null && toolDrawer.getVisibility() == VISIBLE) {
      toolDrawer.setVisibility(GONE); return;
    }
    drawer.setVisibility(GONE);
    inspector.setVisibility(GONE);
    if (graphPanel != null) graphPanel.setVisibility(GONE);
    if (toolDrawer != null) removeView(toolDrawer);
    LinearLayout content = column();
    content.setPadding(dp(16), dp(8), dp(16), dp(12));
    toolDrawer = new ScrollView(getContext());
    toolDrawer.setFillViewport(true);
    toolDrawer.setBackground(shape(BG, 20));
    toolDrawer.setElevation(dp(9));
    toolDrawer.addView(content);
    LayoutParams params = new LayoutParams(Math.min(dp(380),
        (int)(getResources().getDisplayMetrics().widthPixels * .55f)), -1, Gravity.LEFT | Gravity.TOP);
    params.setMargins(dp(16), dp(74), 0, dp(12));
    addView(toolDrawer, params);
    LinearLayout heading = row();
    heading.addView(text("Інструменти", 19, true), new LinearLayout.LayoutParams(0, -2, 1));
    addButton(heading, "×", () -> toolDrawer.setVisibility(GONE));
    content.addView(heading);
    Map<String, List<LabTool>> groups = new LinkedHashMap<>();
    for (LabTool tool : moduleTools) {
      String group = toolGroup(tool);
      if (!groups.containsKey(group)) groups.put(group, new ArrayList<>());
      groups.get(group).add(tool);
    }
    for (Map.Entry<String, List<LabTool>> group : groups.entrySet()) {
      TextView title = text(group.getKey(), 16, true);
      title.setPadding(dp(8), dp(12), dp(8), dp(6));
      content.addView(title);
      for (LabTool tool : group.getValue()) {
        TextView choice = button(tool.label(), () -> {
          field.cancelAllTools(); field.tool = tool; refreshToolButtons(); toolDrawer.setVisibility(GONE);
          Toast.makeText(getContext(), toolHint(tool.label()), Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(48));
        p.bottomMargin = dp(6); content.addView(choice, p);
      }
    }
  }
  private void chooseSpacing(boolean gridSpacing) {
    String[] names = {"5 мм", "1 см", "2 см", "5 см", "10 см", "20 см", "50 см", "1 м"};
    double[] values = {.005, .01, .02, .05, .1, .2, .5, 1};
    new AlertDialog.Builder(getContext()).setTitle(gridSpacing ? "Розмір клітинки" : "Інтервал підписів")
        .setItems(names, (dialog, index) -> {
          if (gridSpacing) { gridStep = values[index]; field.setSnap(gridStep); gridButton.setText("Сітка: " + names[index]); }
          else { coordinateStep = values[index]; field.setLabelStep(coordinateStep); labelsButton.setText("Підписи: " + names[index]); }
        }).setNegativeButton("Скасувати", null).show();
  }
  private void adjustSpeed(double delta) {
    speed = Math.max(.25, Math.min(2, Math.round((speed + delta) * 4) / 4.0));
    speedButton.setText(format(speed) + "×");
  }
  private void updateGridVisibilityButton() {
    gridVisibilityButton.setText(field.grid ? "Сітка: увімкнена" : "Сітка: вимкнена");
  }
  private void updateAxesButton() { axesButton.setText(field.axes ? "Осі: увімкнені" : "Осі: вимкнені"); }
  private String spacingText(double metres) {
    return metres < .01 ? format(metres * 1000) + " мм"
        : metres < 1 ? format(metres * 100) + " см" : format(metres) + " м";
  }
  private String toolHint(String label) {
    switch (label) {
      case "Кріплення": return "Торкніться двох об’єктів для кріплення";
      case "Швидкість": return "Проведіть від тіла, щоб задати швидкість";
      case "Сила": return "Проведіть від тіла, щоб задати силу";
      case "З’єднати": return "Торкніться пружини, потім механічного тіла";
      case "Провід": return "З’єднайте два електричні контакти";
      case "T-вузол": return "Торкніться проводу, щоб додати вузол";
      case "Стерти провід": return "Торкніться проводу, щоб видалити його";
      case "Кут": return "Перетягніть позначку кута оптичного об’єкта";
      default: return "Оберіть об’єкт на полі: " + label;
    }
  }
  private void toggleDrawer() {
    if (toolDrawer != null) toolDrawer.setVisibility(GONE);
    if (graphPanel != null)
      graphPanel.setVisibility(GONE);
    inspector.setVisibility(GONE);
    drawer.setVisibility(drawer.getVisibility() == VISIBLE ? GONE : VISIBLE);
  }
  public boolean closePanel() {
    if (toolDrawer != null && toolDrawer.getVisibility() == VISIBLE) {
      toolDrawer.setVisibility(GONE);
      return true;
    }
    if (graphPanel != null && graphPanel.getVisibility() == VISIBLE) {
      graphPanel.setVisibility(GONE);
      return true;
    }
    if (drawer.getVisibility() == VISIBLE) {
      drawer.setVisibility(GONE);
      hideKeyboard();
      return true;
    }
    if (inspector.getVisibility() == VISIBLE) {
      inspector.setVisibility(GONE);
      return true;
    }
    return false;
  }
  private void back() {
    if (!closePanel()) {
      pause();
      exit.run();
    }
  }
  private void hideKeyboard() {
    ((android.view.inputmethod.InputMethodManager) getContext().getSystemService(
         Context.INPUT_METHOD_SERVICE))
        .hideSoftInputFromWindow(search.getWindowToken(), 0);
    search.clearFocus();
  }
  private ObjectSpec spec(String type) {
    for (ObjectSpec s : lab.catalog())
      if (s.typeId.equals(type))
        return s;
    throw new IllegalArgumentException("Невідомий тип");
  }
  private String catalogTopic(ObjectSpec spec) {
    int separator = spec.category.indexOf(" · ");
    return separator < 0 ? spec.category : spec.category.substring(0, separator);
  }
  private LinearLayout catalogSection(LinearLayout parent, String key, String title, boolean searching) {
    LinearLayout content = column();
    boolean expanded = searching || expandedCatalogSections.contains(key);
    TextView heading = text((expanded ? "▾  " : "▸  ") + title, 16, true);
    heading.setPadding(dp(8), dp(10), dp(8), dp(10));
    heading.setMinHeight(dp(48));
    heading.setGravity(Gravity.CENTER_VERTICAL);
    heading.setFocusable(true);
    content.setVisibility(expanded ? VISIBLE : GONE);
    heading.setContentDescription(title + (expanded ? ", згорнути" : ", розгорнути"));
    heading.setOnClickListener(v -> {
      boolean open = content.getVisibility() != VISIBLE;
      content.setVisibility(open ? VISIBLE : GONE);
      if (open) expandedCatalogSections.add(key); else expandedCatalogSections.remove(key);
      heading.setText((open ? "▾  " : "▸  ") + title);
      heading.setContentDescription(title + (open ? ", згорнути" : ", розгорнути"));
    });
    parent.addView(heading);
    parent.addView(content);
    return content;
  }
  private void populateCatalog() {
    categories.removeAllViews();
    Set<String> names = new LinkedHashSet<>();
    names.add("Усі");
    for (ObjectSpec s : lab.catalog()) if (visibleInCatalog(s)) names.add(catalogTopic(s));
    // Restore selections saved before the shared catalogue gained topic tabs.
    if (!names.contains(category)) {
      int separator = category.indexOf(" · ");
      category = separator < 0 ? "Усі" : category.substring(0, separator);
      if (!names.contains(category)) category = "Усі";
    }
    for (String name : names) {
      TextView b = button((name.equals(category) ? "✓ " : "") + name, () -> {
        category = name;
        populateCatalog();
      });
      b.setContentDescription("Розділ: " + name);
      categories.addView(b);
    }
    items.removeAllViews();
    String query = search.getText().toString().toLowerCase(Locale.ROOT).trim();
    Map<String, List<ObjectSpec>> groups = new LinkedHashMap<>();
    for (ObjectSpec s : lab.catalog()) {
      if (!visibleInCatalog(s)) continue;
      if (!category.equals("Усі") && !category.equals(catalogTopic(s))) continue;
      if (!(s.labelUk + " " + s.synonyms + " " + s.category + " " + s.description)
               .toLowerCase(Locale.ROOT).contains(query)) continue;
      if (!groups.containsKey(s.category)) groups.put(s.category, new ArrayList<>());
      groups.get(s.category).add(s);
    }
    Map<String, LinearLayout> topicContents = new LinkedHashMap<>();
    for (List<ObjectSpec> group : groups.values()) {
      ObjectSpec first = group.get(0);
      String topic = catalogTopic(first);
      LinearLayout topicContent = topicContents.get(topic);
      if (topicContent == null) {
        topicContent = catalogSection(items, "topic:" + topic, topic, !query.isEmpty());
        topicContents.put(topic, topicContent);
      }
      for (ObjectSpec s : group) {
        LinearLayout entry = row();
        entry.setPadding(dp(6), dp(5), dp(8), dp(5));
        entry.setBackground(shape(0xffffffff, 12));
        entry.setContentDescription(s.labelUk + ". " + s.description);
        entry.setFocusable(true);
        entry.addView(new CatalogIcon(getContext(), s), new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout labels = column();
        labels.setPadding(dp(10), 0, 0, 0);
        TextView label = text(s.labelUk, 14, true);
        label.setMaxLines(2);
        labels.addView(label);
        TextView description = text(s.description, 12, false);
        description.setTextColor(MUTED);
        description.setMaxLines(2);
        description.setEllipsize(TextUtils.TruncateAt.END);
        labels.addView(description);
        entry.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        entry.setOnClickListener(v -> {
          drawer.setVisibility(GONE);
          hideKeyboard();
          double[] point = field.insertionPoint();
          if (point == null) error("Немає вільного місця. Перемістіть камеру.");
          else add(s, point[0], point[1]);
        });
        entry.setOnLongClickListener(v -> {
          ClipData data = ClipData.newPlainText("physics-object", s.typeId);
          boolean started = android.os.Build.VERSION.SDK_INT >= 24
              ? v.startDragAndDrop(data, new View.DragShadowBuilder(v), s, 0)
              : v.startDrag(data, new View.DragShadowBuilder(v), s, 0);
          if (started) { drawer.setVisibility(GONE); hideKeyboard(); }
          return started;
        });
        LinearLayout.LayoutParams entryParams = new LinearLayout.LayoutParams(-1, -2);
        entryParams.bottomMargin = dp(4);
        topicContent.addView(entry, entryParams);
      }
    }
    if (groups.isEmpty()) items.addView(text("Нічого не знайдено", 16, false));
  }
  private boolean visibleInCatalog(ObjectSpec spec) {
    return (lessonIndex<0 || LightLesson.catalogType(spec.typeId)) && CatalogVisibility.visible(lab.id(), spec.typeId);
  }
  private void add(ObjectSpec spec, double x, double y) {
    try {
      String id = UUID.randomUUID().toString();
      SceneObject created = lab.createObject(spec, id, field.snap(x, spec.typeId), field.snap(y, spec.typeId));
      session.apply(Commands.add(PhysicsObjectSizing.forNewObject(lab.id(), created)));
      field.selectedId = id;
      changed();
    } catch (IllegalArgumentException ex) {
      error(ex.getMessage());
    }
  }
  public void activate(String id) {
    try {
    if(id!=null && !id.startsWith("@connection:")) {
      SceneObject object=session.scene().object(id);
      String property=object.typeId.equals("circuits:switch") || (lab.id().equals("circuits") && object.typeId.equals("switch"))?"closed":null;
      if((object.typeId.startsWith("optics:") || lab.id().equals("optics")) && object.properties.containsKey("enabled")) property="enabled";
      if(property!=null && !object.locked) { String key=property;session.apply(Commands.property(id,spec(object.typeId).property(key),!Boolean.TRUE.equals(object.properties.get(key))));field.invalidate(); }
    }
    } catch(IllegalArgumentException ignored) {}
  }
  public void properties(String id) {
    field.selectedId=id;
    if(id!=null)showInspector();
  }
  public void selected(String id) {
    if (!java.util.Objects.equals(inspectorObject, id)) { inspectorDescription = false; inspectorObject = id; }
    field.selectedId = id;
    if (id != null && !id.startsWith("@connection:")) {
      plotObject = id;
      resetPlots();
    }
    if (graphPanel != null)
      graphPanel.setVisibility(GONE);
    drawer.setVisibility(GONE);
    hideKeyboard();
    inspector.setVisibility(GONE);
  }
  public void changed() {
    play.setVisibility(session.timeDependent() ? VISIBLE : GONE);
    if (clock.running())
      pause();
    field.changed();
    updateLessonText();
    updateTaskHints();
    undo.setEnabled(session.canUndo());
    redo.setEnabled(session.canRedo());
    undo.setAlpha(session.canUndo() ? 1f : .4f);
    redo.setAlpha(session.canRedo() ? 1f : .4f);
    if (graphPanel != null) {
      lastPlotTime = -1;
      recordPlots();
    }
    if (inspector.getVisibility() == VISIBLE) {
      if (field.selectedId == null)
        inspector.setVisibility(GONE);
      else
        showInspector();
    }
  }
  public void error(String message) {
    Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
  }
  private void edit(SceneCommand command) {
    try {
      pause();
      session.apply(command);
      changed();
    } catch (IllegalArgumentException ex) {
      error(ex.getMessage());
    }
  }
  private void showInspector() {
    inspectorBody.removeAllViews();
    readings.clear();
    propertyValues.clear();
    if (field.selectedId == null)
      return;
    if (field.selectedId.startsWith("@connection:")) {
      for (Scene.Connection connection : session.scene().connections)
        if (field.selectedId.equals("@connection:" + connection.id)) {
          LinearLayout heading = row();
          heading.addView(text("З’єднання", 19, true), new LinearLayout.LayoutParams(0, -2, 1));
          addButton(heading, "×", () -> inspector.setVisibility(GONE));
          inspectorBody.addView(heading);
          inspectorBody.addView(text(connection.fromId + " · " + connection.fromPort + " → "
                  + connection.toId + " · " + connection.toPort,
              14, false));
          View custom = ui.connectionInspector(getContext(), session, connection, this::changed);
          if (custom != null)
            inspectorBody.addView(custom);
          inspectorBody.addView(
              button("Видалити з’єднання", () -> edit(Commands.removeConnection(connection.id))));
          inspector.setVisibility(VISIBLE);
          return;
        }
      inspector.setVisibility(GONE);
      return;
    }
    SceneObject o = session.scene().object(field.selectedId);
    ObjectSpec spec = spec(o.typeId);
    if (ui instanceof OpticsUi) ((OpticsUi) ui).setAngleSnapEnabled(field.snapsRotation(o.id));
    LinearLayout heading = row();
    heading.addView(text("Властивості", 19, true), new LinearLayout.LayoutParams(0, -2, 1));
    addButton(heading, "×", () -> inspector.setVisibility(GONE));
    inspectorBody.addView(heading);
    inspectorBody.addView(text(spec.labelUk, 16, true));
    LinearLayout sections = row();
    TextView propertiesTab = button("Властивості", () -> { inspectorDescription = false; showInspector(); });
    TextView descriptionTab = button("Опис", () -> { inspectorDescription = true; showInspector(); });
    propertiesTab.setBackground(shape(!inspectorDescription ? 0xffa7c6ed : BLUE, 12));
    descriptionTab.setBackground(shape(inspectorDescription ? 0xffa7c6ed : BLUE, 12));
    sections.addView(propertiesTab, new LinearLayout.LayoutParams(0, dp(48), 1));
    LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(0, dp(48), 1);
    descriptionParams.leftMargin = dp(6); sections.addView(descriptionTab, descriptionParams);
    LinearLayout.LayoutParams sectionParams = new LinearLayout.LayoutParams(-1, dp(48));
    sectionParams.topMargin = dp(8); sectionParams.bottomMargin = dp(8);
    inspectorBody.addView(sections, sectionParams);
    if (inspectorDescription) {
      TextView description = text(PhysicsDescriptions.describe(spec), 16, false);
      description.setPadding(dp(12), dp(12), dp(12), dp(12));
      description.setBackground(shape(BLUE, 12));
      inspectorBody.addView(description);
      TextView detail = text(PhysicsDescriptions.detailed(spec), 15, false);
      detail.setPadding(dp(12), dp(12), dp(12), dp(12));
      detail.setBackground(shape(BLUE, 12));
      LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(-1, -2);
      detailParams.topMargin = dp(8); inspectorBody.addView(detail, detailParams);
      inspector.setVisibility(VISIBLE);
      return;
    }
    LinearLayout tabs = row();
    LinearLayout.LayoutParams tabsParams = new LinearLayout.LayoutParams(-1, dp(48));
    tabsParams.topMargin = dp(10);
    tabsParams.bottomMargin = dp(10);
    inspectorBody.addView(tabs, tabsParams);
    boolean snapEnabled = field.snapsObject(o.id);
    TextView snapToggle = button(snapEnabled ? "Сітка ✓" : "Сітка ○", () -> edit(scene -> {
      Map<String, Double> state = new LinkedHashMap<>(scene.state);
      String key = "ui.snap.off." + o.id;
      if (state.containsKey(key)) state.remove(key); else state.put(key, 1d);
      return new Scene(scene.objects, scene.connections, state);
    }));
    snapToggle.setContentDescription("Прив’язка об’єкта до сітки: " + (snapEnabled ? "увімкнена" : "вимкнена"));
    tabs.addView(snapToggle, new LinearLayout.LayoutParams(0, dp(48), 1));
    boolean angleEnabled = field.snapsRotation(o.id);
    TextView angleToggle = button(angleEnabled ? "Кут ✓" : "Кут ○", () -> edit(scene -> {
      Map<String, Double> state = new LinkedHashMap<>(scene.state);
      String key = "ui.rotation.off." + o.id;
      if (state.containsKey(key)) state.remove(key); else state.put(key, 1d);
      return new Scene(scene.objects, scene.connections, state);
    }));
    angleToggle.setContentDescription("Прив’язка повороту до 22,5 градуса: " + (angleEnabled ? "увімкнена" : "вимкнена"));
    LinearLayout.LayoutParams angleParams = new LinearLayout.LayoutParams(0, dp(48), 1);
    angleParams.leftMargin = dp(5); tabs.addView(angleToggle, angleParams);
    for (int i = 0; i < 2; i++) {
      TextView placeholder = button("—", () -> {});
      placeholder.setEnabled(false); placeholder.setAlpha(.45f);
      placeholder.setContentDescription("Місце для майбутньої функції");
      LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(48), 1);
      p.leftMargin = dp(5); tabs.addView(placeholder, p);
    }
    for (PropertySpec p : spec.properties) {
      if (!ui.showProperty(o, p))
        continue;
      if (p.valueType == PropertySpec.ValueType.BOOLEAN) {
        Switch toggle = new Switch(getContext());
        toggle.setText(p.labelUk);
        toggle.setChecked((Boolean) o.properties.get(p.id));
        toggle.setEnabled(!o.locked && p.editable);
        toggle.setMinHeight(dp(48));
        toggle.setOnCheckedChangeListener((b, v) -> edit(Commands.property(o.id, p, v)));
        inspectorBody.addView(toggle);
        continue;
      }
      Units.Unit unit = unitFor(o, p);
      TextView unitLabel = button(propertyLabel(p) + " · " + unit.symbol, () -> chooseUnit(o, p));
      unitLabel.setGravity(Gravity.CENTER_VERTICAL);
      LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(-1, dp(48));
      labelParams.topMargin = dp(10);
      inspectorBody.addView(unitLabel, labelParams);
      LinearLayout controls = row();
      TextView minus = button("−", () -> adjustProperty(o.id, p, -p.step));
      minus.setTag("decrement:" + p.id);
      minus.setContentDescription("Зменшити " + p.labelUk);
      minus.setEnabled(!o.locked && p.editable);
      controls.addView(minus);
      TextView value =
          button(format(unitFor(o, p).fromSI(o.number(p.id))), () -> numberDialog(o, p));
      value.setTag("property:" + p.id);
      propertyValues.put(p.id, value);
      value.setEnabled(!o.locked && p.editable);
      LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(0, dp(48), 1);
      valueParams.leftMargin = dp(5); valueParams.rightMargin = dp(5);
      controls.addView(value, valueParams);
      TextView plus = button("+", () -> adjustProperty(o.id, p, p.step));
      plus.setTag("increment:" + p.id);
      plus.setContentDescription("Збільшити " + p.labelUk);
      plus.setEnabled(!o.locked && p.editable);
      controls.addView(plus);
      LinearLayout.LayoutParams controlParams = new LinearLayout.LayoutParams(-1, dp(48));
      controlParams.topMargin = dp(5); inspectorBody.addView(controls, controlParams);
      inspectorBody.addView(
          text(format(unit.fromSI(p.min)) + "…" + format(unit.fromSI(p.max)) + " " + unit.symbol,
              14, false));
    }
    View custom = ui.inspectorSection(getContext(), session, o, this::changed);
    if (custom != null)
      inspectorBody.addView(custom);
    for (Measurement m : session.measurements(o.id)) {
      TextView reading = text(m.label + " = " + format(m.value) + " " + m.unit, 16, true);
      readings.add(reading);
      inspectorBody.addView(reading);
    }
    for (String diagnostic : session.diagnostics())
      inspectorBody.addView(text(diagnostic, 14, false));
    if (spec.capabilities.contains(ObjectSpec.Capability.ROTATE)) {
      TextView rotate =
          button("Повернути на 22,5°",
              () -> rotateObject(o.id));
      rotate.setEnabled(!o.locked);
      inspectorBody.addView(rotate);
    }
    if (spec.capabilities.contains(ObjectSpec.Capability.DUPLICATE)) {
      TextView duplicate = button("Дублювати",
          ()
              -> edit(Commands.duplicate(
                  o.id, UUID.randomUUID().toString(), lab.metresPerWorldUnit() * .15)));
      duplicate.setEnabled(!o.locked);
      inspectorBody.addView(duplicate);
    }
    if (spec.capabilities.contains(ObjectSpec.Capability.LOCK))
      inspectorBody.addView(button(
          o.locked ? "Розблокувати" : "Заблокувати", () -> edit(Commands.lock(o.id, !o.locked))));
    TextView remove = button("Видалити об’єкт", () -> edit(Commands.remove(o.id)));
    remove.setEnabled(!o.locked);
    inspectorBody.addView(remove);
    inspector.setVisibility(VISIBLE);
  }
  private String propertyLabel(PropertySpec property) {
    switch (property.id) {
      case "mass": return property.labelUk + " (інертність)";
      case "g": return property.labelUk + " (вниз)";
      case "k": return property.labelUk + " (пружина)";
      case "rest": return property.labelUk + " (без навантаження)";
      case "focal": return property.labelUk + " (фокус)";
      default: return property.labelUk;
    }
  }
  public void editing() {
    if (clock.running())
      pause();
  }
  public PropertySpec resizeProperty(SceneObject object, String property) { return spec(object.typeId).property(property); }
  public String labId() { return lab.id(); }
  public double animationTime() { return simulationTime; }
  public boolean movable(SceneObject object) {
    return spec(object.typeId).capabilities.contains(ObjectSpec.Capability.MOVE);
  }
  public boolean rotatable(SceneObject object) {
    return spec(object.typeId).capabilities.contains(ObjectSpec.Capability.ROTATE);
  }
  private void refreshReadings() {
    if (inspector.getVisibility() != VISIBLE || field.selectedId == null
        || field.selectedId.startsWith("@connection:"))
      return;
    SceneObject current = session.scene().object(field.selectedId);
    for (Map.Entry<String, TextView> entry : propertyValues.entrySet()) {
      PropertySpec property = spec(current.typeId).property(entry.getKey());
      entry.getValue().setText(
          format(unitFor(current, property).fromSI(current.number(property.id))));
    }
    List<Measurement> values = session.measurements(field.selectedId);
    if (values.size() != readings.size()) {
      showInspector();
      return;
    }
    for (int i = 0; i < values.size(); i++) {
      Measurement m = values.get(i);
      readings.get(i).setText(m.label + " = " + format(m.value) + " " + m.unit);
    }
  }
  private void adjustProperty(String id, PropertySpec property, double delta) {
    editing();
    try {
      SceneObject current = session.scene().object(id);
      edit(Commands.property(id, property,
          Math.max(property.min, Math.min(property.max, current.number(property.id) + delta))));
    } catch (IllegalArgumentException error) {
      error(error.getMessage());
    }
  }
  private void rotateObject(String id) {
    editing();
    try {
      SceneObject current = session.scene().object(id);
      edit(Commands.move(id, current.x, current.y,
          RotationSnap.apply(current.angle + Math.PI / 8, field.snapsRotation(id))));
    } catch (IllegalArgumentException error) {
      error(error.getMessage());
    }
  }
  private Units.Unit unitFor(SceneObject object, PropertySpec property) {
    String key = object.typeId + ":" + property.id;
    Units.Unit unit = chosenUnits.get(key);
    return unit == null ? new Units.Unit(property.unit, property.displayFactor, 0) : unit;
  }
  private void chooseUnit(SceneObject object, PropertySpec property) {
    List<Units.Unit> options = Units.choices(property);
    String[] labels = new String[options.size()];
    for (int i = 0; i < labels.length; i++) labels[i] = options.get(i).symbol;
    new AlertDialog.Builder(getContext())
        .setTitle("Одиниці · " + property.labelUk)
        .setItems(labels,
            (d, i) -> {
              chosenUnits.put(object.typeId + ":" + property.id, options.get(i));
              showInspector();
            })
        .show();
  }
  private static String format(double value) {
    if (value != 0 && (Math.abs(value) < .001 || Math.abs(value) >= 1e6))
      return String.format(Locale.ROOT, "%.3g", value);
    return String.format(Locale.ROOT, "%.3f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
  }
  private void numberDialog(SceneObject selected, PropertySpec p) {
    editing();
    SceneObject o = session.scene().object(selected.id);
    EditText input = new EditText(getContext());
    input.setSingleLine(true);
    input.setText(format(unitFor(o, p).fromSI(o.number(p.id))));
    input.selectAll();
    input.setTextSize(16);
    input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
        | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
    AlertDialog dialog = new AlertDialog.Builder(getContext())
                             .setTitle(p.labelUk + " · " + unitFor(o, p).symbol)
                             .setView(input)
                             .setNegativeButton("Скасувати", null)
                             .setPositiveButton("Застосувати", null)
                             .create();
    dialog.setOnShowListener(
        d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
          try {
            Object valid = p.validate(unitFor(o, p).toSI(input.getText().toString()));
            session.apply(Commands.property(o.id, p, valid));
            dialog.dismiss();
            changed();
          } catch (IllegalArgumentException ex) {
            input.setError("Введіть число від " + format(unitFor(o, p).fromSI(p.min)) + " до "
                + format(unitFor(o, p).fromSI(p.max)));
          }
        }));
    dialog.show();
  }
  private void myExperiments() {
    pause();
    new AlertDialog.Builder(getContext()).setTitle("Свої досліди")
        .setItems(new String[] {"Зберегти поточний дослід", "Відкрити або видалити збережений"},
            (dialog, item) -> { if (item == 0) save(); else load(); })
        .setNegativeButton("Закрити", null).show();
  }
  private void presets() {
    pause();
    LinearLayout cards = column();
    cards.addView(button("Вільний дослід", () -> {
      activePreset = null;
      session.open(Scene.empty());
      resetPlots();
      field.selectedId = null;
      field.setMetresPerUnit(lab.metresPerWorldUnit());
      field.resetCamera();
      closePanel();
      changed();
      if (presetDialog != null)
        presetDialog.dismiss();
    }));
    for (Preset p : lab.presets()) {
      TextView detail =
          text(p.title + "\n" + p.goal + "\n" + TextUtils.join("\n", p.steps) + "\n" + p.expected,
              16, false);
      detail.setPadding(dp(16), dp(16), dp(16), dp(6));
      cards.addView(detail);
      cards.addView(button("Відкрити дослід", () -> openPreset(p)));
    }
    ScrollView scroll = new ScrollView(getContext());
    scroll.addView(cards);
    presetDialog = new AlertDialog.Builder(getContext())
                       .setTitle("Досліди")
                       .setView(scroll)
                       .setNegativeButton("Закрити", null)
                       .show();
  }
  private AlertDialog presetDialog;
  private void openPreset(Preset p) {
    activePreset = p;
    session.open(p.scene);
    resetPlots();
    field.selectedId = null;
    double scale = lab.metresPerWorldUnit();
    if (lab instanceof UnifiedLab && p.id.contains(":"))
      scale = UnifiedLab.module(p.id.substring(0, p.id.indexOf(':'))).metresPerWorldUnit();
    field.setMetresPerUnit(scale);
    field.resetCamera();
    closePanel();
    changed();
    if (presetDialog != null)
      presetDialog.dismiss();
  }
  private void more() {
    List<String> labels = new ArrayList<>(Arrays.asList("Довідка", "Показати", "Мета досліду",
        "Очистити поле", "Зберегти сцену", "Завантажити сцену"));
    if (lab instanceof UnifiedLab) labels.add("Масштаб поля");
    if (session.timeDependent()) {
      labels.add("Крок");
      labels.add("Швидкість відтворення");
    }
    if (!plotSpecs.isEmpty())
      labels.add("Графіки");
    new AlertDialog.Builder(getContext())
        .setTitle("Ще")
        .setItems(labels.toArray(new String[0]),
            (d, i) -> {
              String action = labels.get(i);
              if (action.equals("Довідка"))
                info("Довідка", lab.help());
              else if (action.equals("Показати"))
                displayOptions();
              else if (action.equals("Мета досліду"))
                info("Мета досліду",
                    activePreset == null
                        ? "Вільний дослід: додайте об’єкт із каталогу."
                        : activePreset.goal + "\n\n" + TextUtils.join("\n", activePreset.steps)
                            + "\n\n" + activePreset.expected);
              else if (action.equals("Очистити поле")) {
                if (!session.scene().objects.isEmpty())
                  new AlertDialog.Builder(getContext())
                      .setTitle("Очистити поле?")
                      .setMessage("Усі об’єкти буде видалено. Дію можна скасувати.")
                      .setNegativeButton("Скасувати", null)
                      .setPositiveButton("Очистити",
                          (a, b) -> {
                            pause();
                            edit(Commands.clear());
                            resetPlots();
                          })
                      .show();
              } else if (action.equals("Зберегти сцену"))
                save();
              else if (action.equals("Завантажити сцену"))
                load();
              else if (action.equals("Масштаб поля"))
                new AlertDialog.Builder(getContext())
                    .setTitle("Масштаб поля")
                    .setItems(new String[] {"Лабораторний · 1 м", "Вимірювання · 10 см",
                            "Астрономічний · 1 000 000 км"}, (dialog, index) -> {
                      field.setMetresPerUnit(new double[] {1, .1, 1e9}[index]);
                      field.resetCamera();
                      field.invalidate();
                    }).setNegativeButton("Скасувати", null).show();
              else if (action.equals("Крок")) {
                pause();
                try {
                  session.step(FixedStepClock.DT);
                  simulationTime += FixedStepClock.DT;
                  recordPlots();
                  field.invalidate();
                  refreshReadings();
                } catch (RuntimeException e) {
                  error(e.getMessage());
                }
              } else if (action.equals("Швидкість відтворення"))
                new AlertDialog.Builder(getContext())
                    .setTitle(action)
                    .setSingleChoiceItems(new String[] {"0,25×", "1×", "2×"},
                        speed == .25     ? 0
                            : speed == 1 ? 1
                                         : 2,
                        (a, n) -> {
                          speed = new double[] {.25, 1, 2}[n];
                          speedButton.setText(format(speed) + "×");
                          a.dismiss();
                        })
                    .setNegativeButton("Закрити", null)
                    .show();
              else if (action.equals("Графіки")) {
                closePanel();
                graphPanel.setVisibility(VISIBLE);
                bindPlot();
              }
            })
        .show();
  }
  private void displayOptions() {
    List<DisplayOption> module = ui.displayOptions();
    String[] labels = new String[module.size() + 2];
    boolean[] enabled = new boolean[labels.length];
    labels[0] = "Сітка";
    labels[1] = "Значення / підписи";
    enabled[0] = field.grid;
    enabled[1] = field.values;
    for (int i = 0; i < module.size(); i++) {
      DisplayOption option = module.get(i);
      labels[i + 2] = option.label;
      enabled[i + 2] = displayValues.get(option.id);
    }
    new AlertDialog.Builder(getContext())
        .setTitle("Показати")
        .setMultiChoiceItems(labels, enabled,
            (a, n, b) -> {
              if (n == 0) {
                field.grid = b;
                updateGridVisibilityButton();
              } else if (n == 1)
                field.values = b;
              else {
                String id = module.get(n - 2).id;
                displayValues.put(id, b);
                ui.setDisplayOption(id, b);
              }
              field.invalidate();
            })
        .setPositiveButton("Готово", null)
        .show();
  }
  private void resetPlots() {
    simulationTime = 0;
    lastPlotTime = -1;
    for (PlotBuffer buffer : plotBuffers.values()) buffer.clear();
    if (plotView != null)
      plotView.update();
  }
  private void recordPlots() {
    if (simulationTime - lastPlotTime < 1.0 / 30 && lastPlotTime >= 0)
      return;
    lastPlotTime = simulationTime;
    String object = plotObject;
    boolean found = false;
    for (SceneObject o : session.scene().objects)
      if (o.id.equals(object))
        found = true;
    if (!found)
      object = session.scene().objects.isEmpty() ? null : session.scene().objects.get(0).id;
    for (PlotSpec plot : plotSpecs) {
      double value;
      try {
        value = ui.plotValue(session, plot.id, object);
      } catch (RuntimeException ignored) {
        value = Double.NaN;
      }
      double x;
      try {
        x = ui.plotXValue(session, plot.id, object, simulationTime);
      } catch (RuntimeException ignored) {
        x = Double.NaN;
      }
      plotBuffers.get(plot.id).append(x, value);
    }
    if (plotView != null && graphPanel.getVisibility() == VISIBLE)
      plotView.update();
  }
  private void choosePlot() {
    String[] labels = new String[plotSpecs.size()];
    for (int i = 0; i < labels.length; i++) labels[i] = plotSpecs.get(i).title;
    new AlertDialog.Builder(getContext())
        .setTitle("Графіки")
        .setItems(labels,
            (d, i) -> {
              selectedPlot = i;
              bindPlot();
            })
        .show();
  }
  private void bindPlot() {
    if (plotView == null || plotSpecs.isEmpty())
      return;
    PlotSpec spec = plotSpecs.get(selectedPlot);
    graphSelection.setText(spec.title);
    plotView.bind(spec, plotBuffers.get(spec.id));
  }
  private SharedPreferences storage() {
    return getContext().getSharedPreferences("physics-scenes", 0);
  }
  private String scenePrefix() {
    return lab.id() + ".scene.";
  }
  private Map<String, String> savedScenes() {
    Map<String, String> result = new TreeMap<>();
    for (String key : storage().getAll().keySet())
      if (key.startsWith(scenePrefix())) {
        String id = key.substring(scenePrefix().length());
        result.put(storage().getString(lab.id() + ".name." + id, "Дослід"), key);
      }
    if (storage().contains(lab.id()))
      result.put("Збережена сцена (0.10)", lab.id());
    return result;
  }
  private void save() {
    EditText name = new EditText(getContext());
    name.setSingleLine(true);
    name.setTextSize(16);
    name.setFilters(new InputFilter[] {new InputFilter.LengthFilter(60)});
    name.setText(activePreset == null ? "Мій дослід" : activePreset.title);
    name.selectAll();
    AlertDialog dialog = new AlertDialog.Builder(getContext())
                             .setTitle("Назва сцени")
                             .setView(name)
                             .setNegativeButton("Скасувати", null)
                             .setPositiveButton("Зберегти", null)
                             .create();
    dialog.setOnShowListener(
        d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
          String label = name.getText().toString().trim();
          if (label.isEmpty()) {
            name.setError("Введіть назву");
            return;
          }
          Map<String, String> scenes = savedScenes();
          String existing = scenes.get(label);
          if (existing != null) {
            new AlertDialog.Builder(getContext())
                .setTitle("Замінити збережену сцену?")
                .setMessage(label)
                .setNegativeButton("Скасувати", null)
                .setPositiveButton("Замінити",
                    (a, b) -> {
                      writeScene(label, existing);
                      dialog.dismiss();
                    })
                .show();
          } else if (scenes.size() >= 30)
            name.setError("Збережено вже 30 сцен. Видаліть непотрібну.");
          else {
            writeScene(label, null);
            dialog.dismiss();
          }
        }));
    dialog.show();
  }
  private void writeScene(String name, String existing) {
    try {
      String id = existing != null && existing.startsWith(scenePrefix())
          ? existing.substring(scenePrefix().length())
          : UUID.randomUUID().toString();
      storage()
          .edit()
          .putString(scenePrefix() + id, SceneJson.encode(lab.id(), session.snapshot()))
          .putString(lab.id() + ".name." + id, name)
          .apply();
      error("Сцену збережено на цьому пристрої");
    } catch (Exception e) {
      error("Не вдалося зберегти сцену");
    }
  }
  private void load() {
    Map<String, String> scenes = savedScenes();
    if (lab instanceof UnifiedLab) {
      for (PhysicsLab old : UnifiedLab.modules()) {
        String prefix = old.id() + ".scene.";
        for (String key : storage().getAll().keySet())
          if (key.startsWith(prefix)) {
            String name = storage().getString(old.id() + ".name." + key.substring(prefix.length()), "Дослід");
            scenes.put(old.title() + " · " + name, key);
          }
        if (storage().contains(old.id()))
          scenes.put(old.title() + " · сцена 0.10", old.id());
      }
    }
    if (scenes.isEmpty()) {
      error("Збережених сцен ще немає");
      return;
    }
    String[] names = scenes.keySet().toArray(new String[0]);
    new AlertDialog.Builder(getContext())
        .setTitle("Збережені сцени")
        .setItems(names,
            (d, i) -> {
              String name = names[i], key = scenes.get(name);
              new AlertDialog.Builder(getContext())
                  .setTitle(name)
                  .setItems(new String[] {"Відкрити сцену", "Видалити збереження"},
                      (a, action) -> {
                        if (action == 0)
                          new AlertDialog.Builder(getContext())
                              .setTitle("Завантажити сцену?")
                              .setMessage("Поточний дослід буде замінено.")
                              .setNegativeButton("Скасувати", null)
                              .setPositiveButton("Завантажити",
                                  (dialog, which) -> {
                                    try {
                                      String sceneLab = lab.id();
                                      if (lab instanceof UnifiedLab && !key.startsWith(scenePrefix())
                                          && !key.equals(lab.id())) {
                                        int dot = key.indexOf(".scene.");
                                        sceneLab = dot < 0 ? key : key.substring(0, dot);
                                      }
                                      Scene loaded = SceneJson.decode(sceneLab, storage().getString(key, null));
                                      if (!sceneLab.equals(lab.id())) {
                                        loaded = ScenePartition.replace(Scene.empty(), sceneLab, loaded);
                                        field.setMetresPerUnit(UnifiedLab.module(sceneLab).metresPerWorldUnit());
                                      } else field.setMetresPerUnit(lab.metresPerWorldUnit());
                                      session.open(loaded);
                                      activePreset = null;
                                      pause();
                                      resetPlots();
                                      field.selectedId = null;
                                      field.resetCamera();
                                      closePanel();
                                      changed();
                                    } catch (Exception e) {
                                      error("Сцена пошкоджена або несумісна");
                                    }
                                  })
                              .show();
                        else
                          new AlertDialog.Builder(getContext())
                              .setTitle("Видалити збереження?")
                              .setMessage(name)
                              .setNegativeButton("Скасувати", null)
                              .setPositiveButton("Видалити",
                                  (dialog, which) -> {
                                    SharedPreferences.Editor edit = storage().edit().remove(key);
                                    if (key.startsWith(scenePrefix()))
                                      edit.remove(lab.id() + ".name."
                                          + key.substring(scenePrefix().length()));
                                    else if (lab instanceof UnifiedLab && key.contains(".scene.")) {
                                      int dot = key.indexOf(".scene.");
                                      edit.remove(key.substring(0, dot) + ".name." + key.substring(dot + 7));
                                    }
                                    edit.apply();
                                  })
                              .show();
                      })
                  .show();
            })
        .setNegativeButton("Закрити", null)
        .show();
  }
  private void info(String title, String body) {
    new AlertDialog.Builder(getContext())
        .setTitle(title)
        .setMessage(body)
        .setPositiveButton("Закрити", null)
        .show();
  }
  private void playState() {
    ui.setSimulationRunning(clock.running());
    field.invalidate();
    play.setText(clock.running() ? "Пауза" : "Пуск");
    removeCallbacks(frame);
    if (clock.running()) {
      previousFrame = SystemClock.elapsedRealtime();
      post(frame);
    }
  }
  public void pause() {
    clock.running(false);
    playState();
  }
  @Override
  protected void onDetachedFromWindow() {
    pause();
    super.onDetachedFromWindow();
  }
  private static final class SearchIcon extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    SearchIcon(Context c) {
      super(c);
    }
    protected void onDraw(Canvas c) {
      float d = getResources().getDisplayMetrics().density;
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(2 * d);
      paint.setColor(ACCENT);
      c.drawCircle(21 * d, 21 * d, 8 * d, paint);
      c.drawLine(27 * d, 27 * d, 34 * d, 34 * d, paint);
    }
  }
}
