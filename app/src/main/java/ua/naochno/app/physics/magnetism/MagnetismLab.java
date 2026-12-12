package ua.naochno.app.physics.magnetism;
import java.util.*;
import ua.naochno.app.physics.core.*;
public final class MagnetismLab implements PhysicsLab {
  private static PropertySpec n(
      String id, String title, String unit, double min, double max, double def, double step) {
    return new PropertySpec(id, title, unit, min, max, def, step, 1, true);
  }
  private static ObjectSpec spec(
      String id, String label, String category, String symbol, String info, PropertySpec... p) {
    return new ObjectSpec(id, label, category, symbol, info,
        id + " магніт поле струм компас індукція", Arrays.asList(p),
        EnumSet.allOf(ObjectSpec.Capability.class));
  }
  public static final List<ObjectSpec> OBJECTS = Collections.unmodifiableList(Arrays.asList(
      spec("magnet", "Стрижневий магніт", "Магніти", "N/S", "Дипольне наближення поза магнітом",
          n("moment", "Магнітний момент", "А·м²", .001, 100, 1, .1),
          new PropertySpec("reversed", "Поміняти N/S", false),
          new PropertySpec("moving", "Заданий рух", false),
          n("vx", "Швидкість x", "м/с", -2, 2, .2, .1),
          n("vy", "Швидкість y", "м/с", -2, 2, 0, .1)),
      spec("wire", "Прямий провід", "Провідники", "⊙", "Нескінченний провід перпендикулярно зрізу",
          n("current", "Струм: ⊙ назовні / ⊗ усередину", "А", -100, 100, 5, 1)),
      spec("loop", "Виток", "Провідники", "○", "Біо—Савар; 32 сегменти на виток",
          n("current", "Струм", "А", -100, 100, 1, 1),
          n("turns", "Кількість витків", "", 1, 5000, 1, 1),
          n("radius", "Радіус", "м", .005, 1, .2, .005)),
      spec("solenoid", "Котушка", "Провідники", "L", "Скінченний соленоїд; 8 шарів витків",
          n("current", "Струм", "А", -100, 100, 1, 1),
          n("turns", "Кількість витків", "", 1, 5000, 100, 10),
          n("radius", "Радіус", "м", .005, 1, .2, .005), n("length", "Довжина", "м", .005, 3, .6, .005)),
      spec("compass", "Компас", "Прилади", "N", "Стрілка вздовж локального B"),
      spec("sensor", "Датчик B", "Прилади", "B", "Вимірює вектор та модуль B"),
      spec("pickup", "Приймальна котушка", "Індукція", "Φ", "Потік і ЕРС від руху магніту",
          n("turns", "Кількість витків", "", 1, 5000, 100, 10),
          n("radius", "Радіус", "м", .005, 1, .15, .005),
          n("resistance", "Опір", "Ом", .01, 1e6, 10, 1)),
      spec("galvanometer", "Гальванометр", "Прилади", "G",
          "Підключіть приймальну котушку у властивостях",
          n("resistance", "Власний опір", "Ом", .01, 1e6, 1, 1))));
  public static ObjectSpec specification(String type) {
    for (ObjectSpec s : OBJECTS)
      if (s.typeId.equals(type))
        return s;
    throw new IllegalArgumentException("Невідомий магнітний об’єкт");
  }
  public static SceneObject object(String id, String type, double x, double y) {
    return new SceneObject(id, type, x, y, 0, false, specification(type).defaults());
  }
  public String id() {
    return "magnetism";
  }
  public String title() {
    return "Магніти та індукція";
  }
  public String description() {
    return "Магніти, струм, компас і закон Фарадея";
  }
  public String help() {
    return "Квазістатичне поле B: магніт як диполь (лише поза тілом магніту), нескінченний прямий "
        + "провід уздовж z, виток та скінченна котушка за Біо—Саваром. Дискретизація: 32 "
        + "сегменти, соленоїд — 8 шарів. Біля проводу cutoff 2,5 см, біля центра диполя 12 см; "
        + "всередині джерела модель неточна. Компас і датчик не впливають на поле. Приймальна "
        + "котушка інтегрує потік Φ через диск, ЕРС=−NΔΦ/Δt (знак Ленца). Рух магніту задається "
        + "швидкістю; механічні сили та зворотний вплив індукованого струму не моделюються. "
        + "Гальванометр показує I=ЕРС/(Rкотушки+Rприладу), якщо підключений. Немає "
        + "феромагнітного насичення, мотора, трансформатора або поширення електромагнітних "
        + "хвиль.";
  }
  public List<ObjectSpec> catalog() {
    return OBJECTS;
  }
  private Preset p(
      String id, String title, String goal, String s1, String s2, String expected, Scene scene) {
    return new Preset(id, title, goal, Arrays.asList(s1, s2), expected, scene);
  }
  public List<Preset> presets() {
    Scene compass = Scene.empty()
                        .add(object("magnet", "magnet", 1, .8))
                        .add(object("compass", "compass", 1.8, .8));
    Scene oersted = Scene.empty()
                        .add(object("wire", "wire", 1.1, .8))
                        .add(object("compass", "compass", 1.7, .8));
    Scene coil = Scene.empty()
                     .add(object("coil", "solenoid", 1.2, .8))
                     .add(object("sensor", "sensor", 1.2, .8));
    Scene induction = Scene.empty()
                          .add(object("magnet", "magnet", .5, .8).property("moving", true))
                          .add(object("pickup", "pickup", 1.5, .8))
                          .add(object("meter", "galvanometer", 2.3, .8));
    induction = new Scene(induction.objects,
        Collections.singletonList(
            new Scene.Connection("signal", "pickup", "signal", "meter", "signal")),
        Collections.emptyMap());
    return Arrays.asList(
        p("compass", "Компас біля магніту", "Дослідити напрям поля", "Перемістіть компас.",
            "Поміняйте полюси N/S.",
            "Компас орієнтується вздовж B; після зміни полюсів напрям протилежний.", compass),
        p("oersted", "Дослід Ерстеда", "Перевірити поле струму", "Змініть знак струму.",
            "Подвойте відстань до проводу.", "B змінює напрям зі струмом; |B|∝1/r.", oersted),
        p("electromagnet", "Електромагніт", "Порівняти B усередині котушки",
            "Подвойте струм або кількість витків.", "Порівняйте покази датчика.",
            "У лінійній моделі B пропорційне NI.", coil),
        p("induction", "Індукція Фарадея", "Дослідити зміну потоку",
            "Натисніть «Пуск» і спостерігайте ЕРС.", "Змініть напрям швидкості магніту.",
            "ЕРС протидіє зміні потоку; нерухомий потік дає нульову ЕРС.", induction));
  }
  public LabSession createSession() {
    return new Session();
  }
  public static final class Session extends BaseLabSession {
    Scene cached;
    MagneticField field;
    public MagneticField field() {
      if (cached != scene()) {
        if (!MagneticField.sameSources(cached, scene()))
          field = new MagneticField(scene());
        cached = scene();
      }
      return field;
    }
    protected void validate(Scene scene) {
      if (scene.objects.size() > 30)
        throw new IllegalArgumentException("Максимум 30 магнітних об’єктів");
      int coils = 0;
      for (SceneObject o : scene.objects) {
        ObjectSpec spec = specification(o.typeId);
        if (o.properties.size() != spec.properties.size())
          throw new IllegalArgumentException("Невідомі параметри");
        for (PropertySpec p : spec.properties) p.validate(o.properties.get(p.id));
        if (o.typeId.equals("loop") || o.typeId.equals("solenoid"))
          coils++;
      }
      if (coils > 4)
        throw new IllegalArgumentException("Максимум 4 котушки-джерела");
      Set<String> meters = new HashSet<>();
      for (Scene.Connection c : scene.connections) {
        if (!scene.object(c.fromId).typeId.equals("pickup")
            || !scene.object(c.toId).typeId.equals("galvanometer") || !c.fromPort.equals("signal")
            || !c.toPort.equals("signal") || !meters.add(c.toId))
          throw new IllegalArgumentException(
              "Підключайте одну приймальну котушку до гальванометра");
      }
    }
    public boolean timeDependent() {
      return true;
    }
    public void step(double dt) {
      super.step(dt);
      if (dt == 0)
        return;
      Scene before = scene();
      MagneticField previous = field();
      List<SceneObject> objects = new ArrayList<>();
      for (SceneObject o : before.objects)
        objects.add(o.typeId.equals("magnet") && (Boolean) o.properties.get("moving") && !o.locked
                ? o.transform(o.x + o.number("vx") * dt, o.y + o.number("vy") * dt, o.angle)
                : o);
      Map<String, Double> state = new LinkedHashMap<>(before.state);
      Scene moved = new Scene(objects, before.connections, state);
      MagneticField next =
          MagneticField.sameSources(before, moved) ? previous : new MagneticField(moved);
      for (SceneObject o : objects)
        if (o.typeId.equals("pickup")) {
          double oldFlux = previous.flux(before.object(o.id)), newFlux = next.flux(o);
          state.put(o.id + ".flux", newFlux);
          state.put(o.id + ".emf", MagneticField.faraday(o.number("turns"), oldFlux, newFlux, dt));
        }
      state.put("time", (state.containsKey("time") ? state.get("time") : 0) + dt);
      publish(new Scene(objects, before.connections, state));
      cached = scene();
      field = next;
    }
    public double emf(String id) {
      return scene().state.containsKey(id + ".emf") ? scene().state.get(id + ".emf") : 0;
    }
    public double meterCurrent(String id) {
      if (scene().state.containsKey(id + ".circuitCurrent")) return scene().state.get(id + ".circuitCurrent");
      for (Scene.Connection c : scene().connections)
        if (c.toId.equals(id))
          return emf(c.fromId)
              / (scene().object(c.fromId).number("resistance")
                  + scene().object(id).number("resistance"));
      return 0;
    }
    public List<Measurement> measurements(String id) {
      SceneObject o = scene().object(id);
      double[] b = new double[3];
      field().sample(o.x, o.y, o.id, b);
      List<Measurement> m = new ArrayList<>();
      m.add(new Measurement("Bx", b[0], "Тл"));
      m.add(new Measurement("By", b[1], "Тл"));
      m.add(new Measurement("|B|", Math.sqrt(b[0] * b[0] + b[1] * b[1] + b[2] * b[2]), "Тл"));
      if (o.typeId.equals("compass") && Math.hypot(b[0], b[1]) > 1e-15)
        m.add(new Measurement("Напрям B", Math.toDegrees(Math.atan2(b[1], b[0])), "°"));
      if (o.typeId.equals("pickup")) {
        m.add(new Measurement("Потік одного витка Φ", field().flux(o), "Вб"));
        m.add(new Measurement("ЕРС", emf(id), "В"));
      }
      if (o.typeId.equals("galvanometer"))
        m.add(new Measurement("Струм гальванометра", meterCurrent(id), "А"));
      return m;
    }
  }
}
