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

/** Shared native host. No module calculation or module object drawing belongs here. */
public final class PhysicsWorkspace extends FrameLayout implements PhysicsField.Listener {
  private static final int BG = 0xfff9f9f7, INK = 0xff272b39, MUTED = 0xff777d8f, BLUE = 0xffe8f0fb,
                           ACCENT = 0xff5a7eb5;
  private final PhysicsLab lab;
  private final LabUi ui;
  private final List<LabTool> moduleTools;
  private final List<TextView> readings = new ArrayList<>();
  private long lastReading;
  private final LabSession session;
  private final PhysicsField field;
  private final LinearLayout drawerBody, inspectorBody;
  private final ScrollView drawer, inspector;
  private final EditText search;
  private final LinearLayout items, categories;
  private final TextView play, undo, redo;
  private final FixedStepClock clock = new FixedStepClock();
  private String category = "Усі";
  private final Runnable exit;
  private long previousFrame;
  private Preset activePreset;
  private final Runnable frame = new Runnable() {
    public void run() {
      if (!clock.running())
        return;
      long now = SystemClock.elapsedRealtime();
      clock.advance((now - previousFrame) / 1000.0, session);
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
    setBackgroundColor(BG);
    LinearLayout base = column();
    base.setPadding(dp(16), dp(10), dp(16), dp(12));
    addView(base, new LayoutParams(-1, -1));
    field = new PhysicsField(context, session, ui.renderer(), moduleTools, this);
    field.setBackground(shape(0xffffffff, 20));
    field.setClipToOutline(true);
    LinearLayout header = row();
    base.addView(header, new LinearLayout.LayoutParams(-1, dp(48)));
    View catalog = new SearchIcon(context);
    catalog.setContentDescription("Відкрити каталог");
    catalog.setBackground(shape(BLUE, 12));
    catalog.setOnClickListener(v -> toggleDrawer());
    header.addView(catalog, new LinearLayout.LayoutParams(dp(48), dp(48)));
    addButton(header, "‹", () -> back());
    TextView title = text(lab.title(), 19, true);
    title.setSingleLine(true);
    title.setEllipsize(TextUtils.TruncateAt.END);
    header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
    addButton(header, "Досліди", this::presets);
    play = button("Пуск", () -> {
      clock.running(!clock.running());
      playState();
    });
    if (session.timeDependent())
      header.addView(play, new LinearLayout.LayoutParams(-2, dp(48)));
    addButton(header, "Скинути", () -> {
      pause();
      session.reset();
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
    TextView select = button("Вибір", () -> field.tool = LabTool.SELECT),
             pan = button("Переміщення", () -> field.tool = LabTool.PAN);
    select.setOnClickListener(v -> {
      field.tool = LabTool.SELECT;
      select.setTextColor(ACCENT);
      pan.setTextColor(MUTED);
    });
    pan.setOnClickListener(v -> {
      field.tool = LabTool.PAN;
      pan.setTextColor(ACCENT);
      select.setTextColor(MUTED);
    });
    select.setTextColor(ACCENT);
    tools.addView(select);
    tools.addView(pan);
    undo = button("↶", () -> {
      session.undo();
      changed();
    });
    undo.setContentDescription("Скасувати");
    tools.addView(undo);
    redo = button("↷", () -> {
      session.redo();
      changed();
    });
    redo.setContentDescription("Повторити");
    tools.addView(redo);
    for (LabTool tool : moduleTools)
      tools.addView(button(tool.label(), () -> {
        field.tool = tool;
        select.setTextColor(MUTED);
        pan.setTextColor(MUTED);
      }));
    LayoutParams tp = new LayoutParams(-2, dp(48), Gravity.TOP | Gravity.LEFT);
    tp.setMargins(dp(6), dp(6), 0, 0);
    canvas.addView(tools, tp);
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
    categories = column();
    drawerBody.addView(categories);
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
    drawerParams.setMargins(dp(16), dp(68), 0, dp(12));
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
    ip.setMargins(0, dp(68), dp(16), dp(12));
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
    out.putString("preset", activePreset == null ? "" : activePreset.id);
    out.putString("category", category);
    out.putString("search", search.getText().toString());
    return out;
  }
  public void restoreState(android.os.Bundle saved) {
    if (saved == null)
      return;
    try {
      Scene restored = SceneJson.decode(lab.id(), saved.getString("scene"));
      Scene baseline = SceneJson.decode(lab.id(), saved.getString("baseline"));
      activePreset = null;
      for (Preset p : lab.presets())
        if (p.id.equals(saved.getString("preset")))
          activePreset = p;
      session.restore(baseline, restored);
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
    if (label.equals("‹"))
      t.setContentDescription("Назад");
    if (label.equals("×"))
      t.setContentDescription("Закрити панель");
    t.setGravity(Gravity.CENTER);
    t.setPadding(dp(10), 0, dp(10), 0);
    t.setMinWidth(dp(48));
    t.setMinHeight(dp(48));
    t.setBackground(shape(0xffffffff, 12));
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
  private void toggleDrawer() {
    inspector.setVisibility(GONE);
    drawer.setVisibility(drawer.getVisibility() == VISIBLE ? GONE : VISIBLE);
  }
  public boolean closePanel() {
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
  private void populateCatalog() {
    categories.removeAllViews();
    Set<String> names = new LinkedHashSet<>();
    names.add("Усі");
    for (ObjectSpec s : lab.catalog()) names.add(s.category);
    for (String name : names) {
      TextView b = button((name.equals(category) ? "✓ " : "") + name, () -> {
        category = name;
        populateCatalog();
      });
      categories.addView(b);
    }
    items.removeAllViews();
    String query = search.getText().toString().toLowerCase(Locale.ROOT).trim();
    for (ObjectSpec s : lab.catalog()) {
      if (!category.equals("Усі") && !category.equals(s.category))
        continue;
      if (!(s.labelUk + " " + s.synonyms).toLowerCase(Locale.ROOT).contains(query))
        continue;
      TextView entry = button(s.symbol + " · " + s.labelUk + "\n" + s.description, () -> {
        drawer.setVisibility(GONE);
        hideKeyboard();
        double[] point = field.insertionPoint();
        if (point == null)
          error("Немає вільного місця. Перемістіть камеру.");
        else
          add(s, point[0], point[1]);
      });
      entry.setGravity(Gravity.CENTER_VERTICAL);
      entry.setPadding(dp(10), dp(10), dp(10), dp(10));
      entry.setOnLongClickListener(v -> {
        ClipData data = ClipData.newPlainText("physics-object", s.typeId);
        boolean started = android.os.Build.VERSION.SDK_INT >= 24
            ? v.startDragAndDrop(data, new View.DragShadowBuilder(v), s, 0)
            : v.startDrag(data, new View.DragShadowBuilder(v), s, 0);
        if (started) {
          drawer.setVisibility(GONE);
          hideKeyboard();
        }
        return started;
      });
      items.addView(entry, new LinearLayout.LayoutParams(-1, -2));
    }
    if (items.getChildCount() == 0)
      items.addView(text("Нічого не знайдено", 16, false));
  }
  private void add(ObjectSpec spec, double x, double y) {
    try {
      String id = UUID.randomUUID().toString();
      session.apply(
          Commands.add(new SceneObject(id, spec.typeId, x, y, 0, false, spec.defaults())));
      field.selectedId = id;
      changed();
    } catch (IllegalArgumentException ex) {
      error(ex.getMessage());
    }
  }
  public void selected(String id) {
    field.selectedId = id;
    drawer.setVisibility(GONE);
    hideKeyboard();
    if (id == null)
      inspector.setVisibility(GONE);
    else
      showInspector();
  }
  public void changed() {
    field.changed();
    undo.setEnabled(session.canUndo());
    redo.setEnabled(session.canRedo());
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
      session.apply(command);
      changed();
    } catch (IllegalArgumentException ex) {
      error(ex.getMessage());
    }
  }
  private void showInspector() {
    inspectorBody.removeAllViews();
    readings.clear();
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
    LinearLayout heading = row();
    heading.addView(text("Властивості", 19, true), new LinearLayout.LayoutParams(0, -2, 1));
    addButton(heading, "×", () -> inspector.setVisibility(GONE));
    inspectorBody.addView(heading);
    inspectorBody.addView(text(spec.labelUk, 16, true));
    for (PropertySpec p : spec.properties) {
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
      inspectorBody.addView(text(p.labelUk + " · " + p.unit, 14, true));
      LinearLayout controls = row();
      TextView minus = button(
          "−", () -> edit(Commands.property(o.id, p, Math.max(p.min, o.number(p.id) - p.step))));
      minus.setEnabled(!o.locked && p.editable);
      controls.addView(minus);
      TextView value = button(format(o.number(p.id) * p.displayFactor), () -> numberDialog(o, p));
      value.setEnabled(!o.locked && p.editable);
      controls.addView(value, new LinearLayout.LayoutParams(0, dp(48), 1));
      TextView plus = button(
          "+", () -> edit(Commands.property(o.id, p, Math.min(p.max, o.number(p.id) + p.step))));
      plus.setEnabled(!o.locked && p.editable);
      controls.addView(plus);
      inspectorBody.addView(controls);
      inspectorBody.addView(text(
          format(p.min * p.displayFactor) + "…" + format(p.max * p.displayFactor) + " " + p.unit,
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
      TextView rotate = button(
          "Повернути на 15°", () -> edit(Commands.move(o.id, o.x, o.y, o.angle + Math.PI / 12)));
      rotate.setEnabled(!o.locked);
      inspectorBody.addView(rotate);
    }
    if (spec.capabilities.contains(ObjectSpec.Capability.DUPLICATE)) {
      TextView duplicate =
          button("Дублювати", () -> edit(Commands.duplicate(o.id, UUID.randomUUID().toString())));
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
  public boolean movable(SceneObject object) {
    return spec(object.typeId).capabilities.contains(ObjectSpec.Capability.MOVE);
  }
  private void refreshReadings() {
    if (inspector.getVisibility() != VISIBLE || field.selectedId == null
        || field.selectedId.startsWith("@connection:"))
      return;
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
  private static String format(double value) {
    if (value != 0 && (Math.abs(value) < .001 || Math.abs(value) >= 1e6))
      return String.format(Locale.ROOT, "%.3g", value);
    return String.format(Locale.ROOT, "%.3f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
  }
  private void numberDialog(SceneObject o, PropertySpec p) {
    EditText input = new EditText(getContext());
    input.setSingleLine(true);
    input.setText(format(o.number(p.id) * p.displayFactor));
    input.selectAll();
    input.setTextSize(16);
    input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
        | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
    AlertDialog dialog = new AlertDialog.Builder(getContext())
                             .setTitle(p.labelUk + " · " + p.unit)
                             .setView(input)
                             .setNegativeButton("Скасувати", null)
                             .setPositiveButton("Застосувати", null)
                             .create();
    dialog.setOnShowListener(
        d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
          try {
            Object valid = p.parseDisplay(input.getText().toString());
            session.apply(Commands.property(o.id, p, valid));
            dialog.dismiss();
            changed();
          } catch (IllegalArgumentException ex) {
            input.setError("Введіть число від " + format(p.min * p.displayFactor) + " до "
                + format(p.max * p.displayFactor));
          }
        }));
    dialog.show();
  }
  private void presets() {
    pause();
    LinearLayout cards = column();
    cards.addView(button("Вільний дослід", () -> {
      activePreset = null;
      session.open(Scene.empty());
      field.selectedId = null;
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
    field.selectedId = null;
    field.resetCamera();
    closePanel();
    changed();
    if (presetDialog != null)
      presetDialog.dismiss();
  }
  private void more() {
    String[] labels = {"Довідка", "Показати", "Мета досліду", "Очистити поле", "Зберегти сцену",
        "Завантажити сцену"};
    new AlertDialog.Builder(getContext())
        .setTitle("Ще")
        .setItems(labels,
            (d, i) -> {
              switch (i) {
                case 0:
                  info("Довідка", lab.help());
                  break;
                case 1:
                  new AlertDialog.Builder(getContext())
                      .setTitle("Показати")
                      .setMultiChoiceItems(new String[] {"Сітка", "Підписи"},
                          new boolean[] {field.grid, field.values},
                          (a, n, b) -> {
                            if (n == 0)
                              field.grid = b;
                            else
                              field.values = b;
                            field.invalidate();
                          })
                      .setPositiveButton("Готово", null)
                      .show();
                  break;
                case 2:
                  info("Мета досліду",
                      activePreset == null
                          ? "Вільний дослід: додайте об’єкт із каталогу."
                          : activePreset.goal + "\n\n" + TextUtils.join("\n", activePreset.steps)
                              + "\n\n" + activePreset.expected);
                  break;
                case 3:
                  if (!session.scene().objects.isEmpty())
                    new AlertDialog.Builder(getContext())
                        .setTitle("Очистити поле?")
                        .setMessage("Усі об’єкти буде видалено. Дію можна скасувати.")
                        .setNegativeButton("Скасувати", null)
                        .setPositiveButton("Очистити", (a, b) -> edit(Commands.clear()))
                        .show();
                  break;
                case 4:
                  save();
                  break;
                case 5:
                  load();
                  break;
              }
            })
        .show();
  }
  private SharedPreferences storage() {
    return getContext().getSharedPreferences("physics-scenes", 0);
  }
  private void save() {
    try {
      String encoded = SceneJson.encode(lab.id(), session.snapshot());
      storage().edit().putString(lab.id(), encoded).apply();
      error("Сцену збережено на цьому пристрої");
    } catch (Exception ex) {
      error("Не вдалося зберегти сцену");
    }
  }
  private void load() {
    String saved = storage().getString(lab.id(), null);
    if (saved == null) {
      error("Збереженої сцени ще немає");
      return;
    }
    new AlertDialog.Builder(getContext())
        .setTitle("Завантажити збережену сцену?")
        .setMessage("Поточний дослід буде замінено.")
        .setNegativeButton("Скасувати", null)
        .setPositiveButton("Завантажити",
            (d, w) -> {
              try {
                Scene loaded = SceneJson.decode(lab.id(), saved);
                session.open(loaded);
                activePreset = null;
                pause();
                field.selectedId = null;
                field.resetCamera();
                closePanel();
                changed();
              } catch (Exception ex) {
                error("Сцена пошкоджена або несумісна");
              }
            })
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
