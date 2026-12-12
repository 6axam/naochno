package ua.naochno.app.physics.electrostatics;
import java.util.*;
import ua.naochno.app.physics.core.*;
public final class ElectrostaticsLab implements PhysicsLab {
  private static PropertySpec n(String id, String title, String unit, double min, double max,
      double def, double step, double factor) {
    return new PropertySpec(id, title, unit, min, max, def, step, factor, true);
  }
  private static ObjectSpec spec(
      String id, String label, String category, String symbol, String note, PropertySpec... p) {
    return new ObjectSpec(id, label, category, symbol, note, id + " заряд поле потенціал кулон",
        Arrays.asList(p), EnumSet.allOf(ObjectSpec.Capability.class));
  }
  private static PropertySpec[] charge(double value) {
    return new PropertySpec[] {n("charge", "Заряд", "нКл", -100e-9, 100e-9, value, 1e-9, 1e9),
        n("mass", "Маса", "мг", 1e-6, 1, .001, 1e-6, 1e6),
        new PropertySpec("mobile", "Рухомий заряд", false)};
  }
  public static final List<ObjectSpec> OBJECTS = Collections.unmodifiableList(Arrays.asList(
      spec("positive", "Додатний заряд", "Заряди", "+", "Кулонівське джерело", charge(10e-9)),
      spec("negative", "Від’ємний заряд", "Заряди", "−", "Кулонівське джерело", charge(-10e-9)),
      spec("test-charge", "Пробний заряд", "Заряди", "q₀", "Реагує на поле, але не змінює його",
          charge(1e-9)),
      spec("probe", "Щуп поля", "Прилади", "E", "Вектор E та потенціал V без впливу на поле"),
      spec("potential-probe", "Щуп потенціалу", "Прилади", "V",
          "Потенціал відносно нескінченності для зарядів"),
      spec("dielectric", "Однорідний діелектрик", "Середовища", "εr", "Один εr для всього простору",
          n("epsilon", "Відносна проникність", "", 1, 100, 2, 1, 1)),
      spec("plates", "Плоский конденсатор", "Електроди", "+││−",
          "Нескінченні пластини: без крайових ефектів",
          n("voltage", "Напруга між пластинами", "В", -10000, 10000, 100, 10, 1),
          n("separation", "Відстань", "см", .005, 2, .5, .005, 100),
          n("height", "Видима висота", "см", .005, 3, 1, .005, 100)),
      spec("ruler", "Лінійка", "Прилади", "↔", "Порівняння відстаней",
          n("length", "Довжина", "см", .005, 3, 1, .005, 100))));
  public static ObjectSpec specification(String type) {
    for (ObjectSpec s : OBJECTS)
      if (s.typeId.equals(type))
        return s;
    throw new IllegalArgumentException("Невідомий об’єкт електростатики");
  }
  public static SceneObject object(String id, String type, double x, double y) {
    return new SceneObject(id, type, x, y, 0, false, specification(type).defaults());
  }
  public static boolean charge(SceneObject o) {
    return o.typeId.equals("positive") || o.typeId.equals("negative")
        || o.typeId.equals("test-charge");
  }
  public String id() {
    return "electrostatics";
  }
  public String title() {
    return "Електричне поле";
  }
  public String description() {
    return "Заряди, суперпозиція поля, сила Кулона та потенціал";
  }
  public String help() {
    return "E і V — суперпозиція 3D точкових зарядів у 2D-зрізі. Усередині r=2 см застосовано "
        + "скінченну модель рівномірно зарядженої кульки; self-field не враховується. Пробний "
        + "заряд і щупи не впливають на поле. Діелектрик задає одне εr у всьому просторі. "
        + "Пластини нескінченні: E=U/d між ними, зовні нуль, без крайових ефектів; за сталої U "
        + "діелектрик не змінює E пластин. Рухомі заряди: нерелятивістський Кулон, без "
        + "випромінювання та магнітного поля. Рух вмикається окремо у властивостях і кнопкою "
        + "«Пуск». Лінії поля не є траєкторіями. Провідники довільної форми не моделюються.";
  }
  public List<ObjectSpec> catalog() {
    return OBJECTS;
  }
  private Preset p(
      String id, String title, String goal, String s1, String s2, String expected, Scene scene) {
    return new Preset(id, title, goal, Arrays.asList(s1, s2), expected, scene);
  }
  public List<Preset> presets() {
    Scene same = Scene.empty()
                     .add(object("q1", "positive", .8, .8))
                     .add(object("q2", "positive", 1.8, .8))
                     .add(object("probe", "probe", 1.3, .8));
    Scene dipole = same.replace(object("q2", "negative", 1.8, .8));
    Scene coulomb =
        Scene.empty().add(object("q1", "positive", .8, .8)).add(object("q2", "positive", 1.8, .8));
    Scene plates = Scene.empty()
                       .add(object("plates", "plates", 1.4, .8))
                       .add(object("probe", "probe", 1.4, .8));
    return Arrays.asList(p("same", "Два однакові заряди", "Знайти нуль поля",
                             "Виміряйте E у центрі.", "Перемістіть щуп праворуч.",
                             "У центрі однакових зарядів E=0, потенціали додаються.", same),
        p("dipole", "Диполь", "Порівняти поле та потенціал", "Виміряйте E та V у центрі.",
            "Перемістіть щуп перпендикулярно осі.", "У центрі диполя V=0, але E не дорівнює нулю.",
            dipole),
        p("coulomb", "Закон Кулона", "Перевірити залежність сили від відстані",
            "Виміряйте силу на q2.", "Подвойте відстань між зарядами.",
            "Поза r=2 см: F∝1/r², тому сила зменшується в 4 рази.", coulomb),
        p("plates", "Плоский конденсатор", "Дослідити E=U/d", "Змініть U зі 100 до 200 В.",
            "Перемістіть щуп за межі пластин.",
            "Між пластинами E подвоюється; зовні E=0 (ідеальна модель).", plates));
  }
  public LabSession createSession() {
    return new Session();
  }
  public static final class Session extends BaseLabSession {
    private final double[] field = new double[3];
    protected void validate(Scene scene) {
      if (scene.objects.size() > 40 || !scene.connections.isEmpty())
        throw new IllegalArgumentException("До 40 об’єктів, без з’єднань");
      int dielectrics = 0;
      for (SceneObject o : scene.objects) {
        ObjectSpec spec = specification(o.typeId);
        if (o.properties.size() != spec.properties.size())
          throw new IllegalArgumentException("Невідомі властивості");
        for (PropertySpec p : spec.properties) p.validate(o.properties.get(p.id));
        if (o.typeId.equals("dielectric"))
          dielectrics++;
      }
      if (dielectrics > 1)
        throw new IllegalArgumentException("Використайте одне однорідне εr");
    }
    public boolean timeDependent() {
      return true;
    }
    public void step(double dt) {
      super.step(dt);
      if (dt == 0)
        return;
      if (dt > 1.0 / 60)
        throw new IllegalArgumentException("Крок має бути не більше 1/60 с");
      Scene current = scene();
      double remaining = dt;
      int count = current.objects.size();
      double[] ax = new double[count], ay = new double[count];
      while (remaining > 1e-12) {
        double stiffness = 0;
        for (int i = 0; i < count; i++) {
          SceneObject o = current.objects.get(i);
          ax[i] = ay[i] = 0;
          if (!charge(o) || !(Boolean) o.properties.get("mobile") || o.locked)
            continue;
          ElectrostaticSolver.field(current, o.x, o.y, o.id, field);
          ax[i] = o.number("charge") * field[0] / o.number("mass");
          ay[i] = o.number("charge") * field[1] / o.number("mass");
          double localStiffness = 0;
          for (int j = 0; j < count; j++) {
            SceneObject other = current.objects.get(j);
            if (i == j || !charge(other) || other.typeId.equals("test-charge"))
              continue;
            double r =
                Math.max(ElectrostaticSolver.CUTOFF, Math.hypot(o.x - other.x, o.y - other.y));
            localStiffness += ElectrostaticSolver.K
                * Math.abs(o.number("charge") * other.number("charge"))
                / (o.number("mass") * r * r * r);
          }
          stiffness = Math.max(stiffness, localStiffness);
        }
        double h = Math.min(
            remaining, Math.min(.001, Math.max(.00005, .15 / Math.sqrt(Math.max(1, stiffness)))));
        List<SceneObject> moved = new ArrayList<>();
        Map<String, Double> state = new LinkedHashMap<>(current.state);
        for (int i = 0; i < count; i++) {
          SceneObject o = current.objects.get(i);
          if (charge(o) && (Boolean) o.properties.get("mobile") && !o.locked) {
            double vx = state.containsKey(o.id + ".vx") ? state.get(o.id + ".vx") : 0,
                   vy = state.containsKey(o.id + ".vy") ? state.get(o.id + ".vy") : 0;
            moved.add(o.transform(
                o.x + vx * h + .5 * ax[i] * h * h, o.y + vy * h + .5 * ay[i] * h * h, o.angle));
          } else
            moved.add(o);
        }
        Scene after = new Scene(moved, current.connections, state);
        for (int i = 0; i < count; i++) {
          SceneObject o = after.objects.get(i);
          if (charge(o) && (Boolean) o.properties.get("mobile") && !o.locked) {
            ElectrostaticSolver.field(after, o.x, o.y, o.id, field);
            double vx = state.containsKey(o.id + ".vx") ? state.get(o.id + ".vx") : 0,
                   vy = state.containsKey(o.id + ".vy") ? state.get(o.id + ".vy") : 0;
            state.put(o.id + ".vx",
                vx + .5 * (ax[i] + o.number("charge") * field[0] / o.number("mass")) * h);
            state.put(o.id + ".vy",
                vy + .5 * (ay[i] + o.number("charge") * field[1] / o.number("mass")) * h);
          }
        }
        state.put("time", (state.containsKey("time") ? state.get("time") : 0) + h);
        current = new Scene(moved, current.connections, state);
        remaining -= h;
      }
      publish(current);
    }
    public List<Measurement> measurements(String id) {
      SceneObject o = scene().object(id);
      ElectrostaticSolver.field(scene(), o.x, o.y, o.typeId.equals("plates") ? null : o.id, field);
      List<Measurement> m = new ArrayList<>();
      m.add(new Measurement("Ex", field[0], "Н/Кл"));
      m.add(new Measurement("Ey", field[1], "Н/Кл"));
      m.add(new Measurement("|E|", Math.hypot(field[0], field[1]), "Н/Кл"));
      m.add(new Measurement("V", field[2], "В"));
      if (charge(o)) {
        m.add(new Measurement("Fx", o.number("charge") * field[0], "Н"));
        m.add(new Measurement("Fy", o.number("charge") * field[1], "Н"));
        m.add(new Measurement("Потенціальна енергія qV", o.number("charge") * field[2], "Дж"));
      }
      return m;
    }
  }
}
