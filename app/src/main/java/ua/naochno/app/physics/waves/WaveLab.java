package ua.naochno.app.physics.waves;

import java.util.*;
import ua.naochno.app.physics.core.*;

public final class WaveLab implements PhysicsLab {
  public static final String ID = "waves";
  private static PropertySpec p(
      String id, String label, String unit, double lo, double hi, double def, double step) {
    return new PropertySpec(id, label, unit, lo, hi, def, step, 1, true);
  }
  private static ObjectSpec source(String type, String name, String category, String desc) {
    return new ObjectSpec(type, name, category, "∿", desc, "хвиля wave звук вібратор",
        Arrays.asList(p("amplitude", "Амплітуда", "м", .001, .2, .04, .01),
            p("frequency", "Частота", "Гц", .1, 20, 2, .1),
            p("speed", "Швидкість", "м/с", .1, 20, 2, .1),
            p("phase", "Фаза", "рад", 0, Math.PI * 2, 0, .1)),
        EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
            ObjectSpec.Capability.LOCK));
  }
  public static final ObjectSpec WATER =
      source("water-source", "Вібратор у воді", "Джерела", "Кругові фронти; лінійна суперпозиція");
  public static final ObjectSpec AIR =
      source("speaker", "Динамік у повітрі", "Джерела", "Поздовжні стиснення й розрідження");
  public static final ObjectSpec PULSE = new ObjectSpec("pulse", "Імпульс", "Джерела", "∿",
      "Гаусів пакет; без єдиної частоти", "хвиля пакет",
      Arrays.asList(p("amplitude", "Амплітуда", "м", .001, .2, .04, .01),
          p("speed", "Швидкість", "м/с", .1, 20, 2, .1),
          p("width", "Просторова ширина σ", "м", .02, .5, .12, .01)),
      EnumSet.of(
          ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE, ObjectSpec.Capability.LOCK));
  public static final ObjectSpec STRING = new ObjectSpec("string", "Струна", "Середовище", "∿",
      "Закріплені кінці, власні моди", "стояча вузол струна",
      Arrays.asList(p("amplitude", "Амплітуда", "м", .001, .2, .08, .01),
          p("speed", "Швидкість", "м/с", .1, 20, 2, .1), p("length", "Довжина", "м", .005, 3, 2, .005),
          p("harmonic", "Номер гармоніки", "", 1, 8, 2, 1),
          p("phase", "Фаза", "рад", 0, Math.PI * 2, 0, .1)),
      EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.LOCK));
  public static final ObjectSpec DETECTOR = new ObjectSpec("detector", "Датчик коливань", "Прилади",
      "t", "Сигнал суми джерел у точці", "осцилограф sensor", Collections.emptyList(),
      EnumSet.of(
          ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE, ObjectSpec.Capability.LOCK));
  private static final List<ObjectSpec> CATALOG =
      Collections.unmodifiableList(Arrays.asList(WATER, AIR, PULSE, STRING, DETECTOR));
  public List<ObjectSpec> catalog() {
    return CATALOG;
  }
  public String id() {
    return ID;
  }
  public String title() {
    return "Коливання, хвилі та звук";
  }
  public String description() {
    return "Бігучі й стоячі хвилі, суперпозиція та сигнал датчика";
  }
  public String help() {
    return "λ = v/f. Для струни y = A·sin(nπx/L)·cos(nπvt/L + φ); кінці нерухомі. У повітрі точки "
        + "рухаються вздовж поширення: поперечний графік показує сигнал, а не траєкторію "
        + "повітря. Кругові фронти у воді — аналітичне наближення без геометричного ослаблення; "
        + "два джерела додаються лінійно. Стале гармонічне збудження існує до t=0. Імпульс — "
        + "гаусів пакет. Перешкоди, дифракція, доплер і резонанс не ввімкнені: для них потрібні "
        + "окремі моделі.";
  }
  public static ObjectSpec spec(String type) {
    for (ObjectSpec s : CATALOG)
      if (s.typeId.equals(type))
        return s;
    throw new IllegalArgumentException("Невідомий хвильовий об’єкт");
  }
  private SceneObject object(String id, ObjectSpec spec, double x, double y, double phase) {
    Map<String, Object> props = spec.defaults();
    if (props.containsKey("phase"))
      props.put("phase", phase);
    return new SceneObject(id, spec.typeId, x, y, 0, false, props);
  }
  private Scene scene(SceneObject... objects) {
    return new Scene(
        Arrays.asList(objects), Collections.emptyList(), Collections.singletonMap("time", 0.0));
  }
  public List<Preset> presets() {
    return Arrays.asList(
        new Preset("wavelength", "Довжина хвилі", "Перевірити λ=v/f",
            Arrays.asList("Відкрийте властивості вібратора.",
                "Подвойте частоту, залишивши швидкість.", "Порівняйте відстань між фронтами."),
            "За v=2 м/с: f=2 Гц дає λ=1 м; f=4 Гц — 0,5 м.",
            scene(object("source", WATER, .6, .7, 0), object("sensor", DETECTOR, 1.7, .7, 0))),
        new Preset("interference", "Інтерференція", "Порівняти суму двох когерентних сигналів",
            Arrays.asList("Поставте датчик на серединному перпендикулярі між джерелами.",
                "Запустіть дослід та порівняйте амплітуду.",
                "Змініть фазу другого джерела на 3,142 рад."),
            "На рівних відстанях синфазні джерела дають 2A, протифазні — нуль.",
            scene(object("source1", WATER, .6, .5, 0), object("source2", WATER, .6, 1.1, 0),
                object("sensor", DETECTOR, 1.7, .8, 0))),
        new Preset("standing", "Стояча хвиля", "Знайти нерухомі вузли струни",
            Arrays.asList("Запустіть другу гармоніку струни.",
                "Порівняйте вузол посередині з пучностями.",
                "Змініть номер гармоніки та порівняйте частоту."),
            "Вузли x=jL/n нерухомі; f=n·v/(2L).",
            scene(object("string", STRING, .3, .85, 0), object("sensor", DETECTOR, 1.3, .85, 0))));
  }
  public LabSession createSession() {
    return new Session();
  }
  public static double time(Scene s) {
    Double value = s.state.get("time");
    return value == null ? 0 : value;
  }
  public static double signal(Scene s, double x, double y, double time) {
    double sum = 0;
    for (SceneObject o : s.objects) {
      if (o.typeId.equals("detector"))
        continue;
      if (o.typeId.equals("string")) {
        sum += WaveModel.standing(o.number("amplitude"), o.number("speed"), o.number("length"),
            (int) o.number("harmonic"), x - o.x, time, o.number("phase"));
        continue;
      }
      double distance =
          o.typeId.equals("speaker") ? Math.abs(x - o.x) : Math.hypot(x - o.x, y - o.y);
      if (o.typeId.equals("pulse"))
        sum += WaveModel.pulse(
            o.number("amplitude"), o.number("speed"), distance, time, o.number("width"));
      else
        sum += WaveModel.travelling(o.number("amplitude"), o.number("frequency"), o.number("speed"),
            distance, time, o.number("phase"));
    }
    return sum;
  }
  public static final class Session extends BaseLabSession {
    protected void validate(Scene s) {
      String medium = null;
      int strings = 0;
      for (SceneObject o : s.objects) {
        if (o.typeId.equals("detector"))
          continue;
        String current = o.typeId.equals("speaker") ? "air"
            : o.typeId.equals("string")             ? "string"
                                                    : "water";
        if (medium != null && !medium.equals(current))
          throw new IllegalArgumentException(
              "Один режим середовища на сцену: вода, струна або повітря. Очистіть поле для зміни.");
        medium = current;
        if (o.typeId.equals("string"))
          strings++;
      }
      if (strings > 1)
        throw new IllegalArgumentException("У режимі струни підтримується одна струна");
      if (s.objects.size() > 16)
        throw new IllegalArgumentException("Не більш як 16 хвильових об’єктів");
      if (!s.connections.isEmpty())
        throw new IllegalArgumentException("Хвилі не мають зв’язків");
      for (String key : s.state.keySet())
        if (!key.equals("time"))
          throw new IllegalArgumentException("Невідомий стан");
      if (time(s) < 0 || time(s) > 1e6)
        throw new IllegalArgumentException("Час поза діапазоном");
      for (SceneObject o : s.objects) {
        ObjectSpec spec = spec(o.typeId);
        if (o.properties.size() != spec.properties.size())
          throw new IllegalArgumentException("Властивості");
        for (PropertySpec p : spec.properties) p.validate(o.properties.get(p.id));
        if (o.typeId.equals("string") && o.number("harmonic") != Math.rint(o.number("harmonic")))
          throw new IllegalArgumentException("Номер гармоніки — цілий");
      }
    }
    public boolean timeDependent() {
      return true;
    }
    public void step(double dt) {
      super.step(dt);
      if (dt > .1)
        throw new IllegalArgumentException("Завеликий крок");
      publish(new Scene(scene().objects, scene().connections,
          Collections.singletonMap("time", Math.min(1e6, time(scene()) + dt))));
    }
    public List<Measurement> measurements(String id) {
      SceneObject o = scene().object(id);
      List<Measurement> m = new ArrayList<>();
      m.add(new Measurement("Час", time(scene()), "с"));
      if (o.typeId.equals("detector")) {
        m.add(new Measurement("Зміщення/сигнал", signal(scene(), o.x, o.y, time(scene())), "м"));
        return m;
      }
      if (o.typeId.equals("pulse")) {
        m.add(new Measurement("Просторова ширина σ", o.number("width"), "м"));
        m.add(new Measurement("Відстань максимуму", o.number("speed") * time(scene()), "м"));
        return m;
      }
      double frequency = o.typeId.equals("string")
          ? o.number("harmonic") * o.number("speed") / (2 * o.number("length"))
          : o.number("frequency");
      m.add(new Measurement("Частота", frequency, "Гц"));
      m.add(new Measurement("Період", 1 / frequency, "с"));
      m.add(new Measurement(
          "Довжина хвилі", WaveModel.wavelength(o.number("speed"), frequency), "м"));
      return m;
    }
  }
}
