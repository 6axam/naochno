package ua.naochno.app.physics.relativity;
import java.util.*;
import ua.naochno.app.physics.core.*;
public final class RelativityLab implements PhysicsLab {
  public static final String ID = "relativity";
  private static PropertySpec p(String id, String label, String unit, double lo, double hi,
      double def, double step, double factor) {
    return new PropertySpec(id, label, unit, lo, hi, def, step, factor, true);
  }
  public static final ObjectSpec TRAIN = new ObjectSpec("train", "Поїзд / система відліку",
      "Системи відліку", "v/c", "Одна інерціальна система, рух вздовж x", "лоренц гамма train",
      Arrays.asList(p("beta", "Відношення v/c", "", 0, .99, .6, .01, 1),
          p("length", "Власна довжина L₀", "м", .1, 8, 2, .1, 1),
          p("height", "Висота світлового годинника", "м", .1, 2, .5, .1, 1),
          p("scale", "Наносекунд за секунду показу", "нс/с", .01e-9, 10e-9, 1e-9, .1e-9, 1e9),
          new PropertySpec("train-frame", "Система відліку поїзда", false)),
      EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.LOCK));
  public static final ObjectSpec PLATFORM = new ObjectSpec("platform", "Платформа",
      "Системи відліку", "S", "Інерціальний спостерігач на платформі", "спостерігач",
      Collections.emptyList(), EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.LOCK));
  public static final ObjectSpec CLOCK = new ObjectSpec("light-clock", "Світловий годинник",
      "Прилади", "c", "Два дзеркала та світловий імпульс поїзда", "світло clock",
      Collections.emptyList(), EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.LOCK));
  public static final ObjectSpec RULER = new ObjectSpec("relativity-ruler", "Лінійка спостерігача",
      "Прилади", "L", "Порівняння L₀ та L", "довжина", Collections.emptyList(),
      EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.LOCK));
  public static final ObjectSpec FLASH = new ObjectSpec("flash", "Спалах / подія", "Події", "✦",
      "Подія з координатою x та часом t платформи", "детектор подія event",
      Arrays.asList(p("event-time", "Час події на платформі", "нс", -1e-6, 1e-6, 0, 1e-9, 1e9)),
      EnumSet.of(
          ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE, ObjectSpec.Capability.LOCK));
  private static final List<ObjectSpec> CATALOG =
      Collections.unmodifiableList(Arrays.asList(TRAIN, PLATFORM, CLOCK, RULER, FLASH));
  public String id() {
    return ID;
  }
  public String title() {
    return "Спеціальна теорія відносності";
  }
  public String description() {
    return "Світловий годинник, скорочення довжини та події Лоренца";
  }
  public List<ObjectSpec> catalog() {
    return CATALOG;
  }
  public String help() {
    return "γ=1/√(1−β²), Δt=γΔτ, L=L₀/γ. x′=γ(x−vt), t′=γ(t−vx/c²). Рух тільки вздовж x, "
           + "інерціальні системи, β від 0 до 0,99. Час моделі — час платформи, показ уповільнено "
           + "до наносекунд за секунду. Власний час годинника поїзда τ=t/γ. Перемикач системи "
           + "змінює координати, а не закони фізики. Світловий імпульс рухається зі швидкістю c в "
           + "обох системах. Спалахи — повні події (x,t), а не одночасний знімок простору: їх t′ "
           + "може бути різним. Один поїзд задає систему всій установці. Прискорення, гравітація "
           + "та парадокс близнюків не моделюються.";
  }
  public static ObjectSpec type(String id) {
    for (ObjectSpec s : CATALOG)
      if (s.typeId.equals(id))
        return s;
    throw new IllegalArgumentException("Невідомий об’єкт СТВ");
  }
  private static SceneObject o(String id, ObjectSpec spec, double x, double y) {
    return new SceneObject(id, spec.typeId, x, y, 0, false, spec.defaults());
  }
  private Scene setup() {
    return Scene.empty()
        .add(o("train", TRAIN, 1.1, .55))
        .add(o("platform", PLATFORM, 1.1, 1.35))
        .add(o("clock", CLOCK, .45, .35))
        .add(o("ruler", RULER, 1.9, 1.1));
  }
  public List<Preset> presets() {
    return Arrays.asList(
        new Preset("clock", "Світловий годинник", "Порівняти координатний і власний час",
            Arrays.asList("Задайте β=0,6 та запустіть годинник.", "Порівняйте t і τ у показах.",
                "Змініть систему відліку та порівняйте шлях світла."),
            "За β=0,6: γ=1,25, тому t=1,25τ; світло має швидкість c.", setup()),
        new Preset("length", "Скорочення довжини", "Порівняти L та L₀",
            Arrays.asList("Виміряйте L₀=2 м.", "Задайте β=0,6 та порівняйте L.",
                "Змініть систему відліку на поїзд."),
            "Платформа вимірює L=1,6 м; у власній системі поїзда L₀=2 м.", setup()),
        new Preset("simultaneity", "Одночасність подій", "Перетворити дві одночасні події",
            Arrays.asList("Два спалахи мають t=0 на платформі.",
                "Увімкніть систему відліку поїзда та виберіть кожен спалах.",
                "Порівняйте t′ і незмінність інтервалу."),
            "За ненульової β просторово розділені одночасні події платформи не одночасні у поїзді.",
            setup().add(o("left", FLASH, .3, 1.05)).add(o("right", FLASH, 2.3, 1.05))));
  }
  public LabSession createSession() {
    return new Session();
  }
  public static SceneObject train(Scene s) {
    for (SceneObject o : s.objects)
      if (o.typeId.equals("train"))
        return o;
    return null;
  }
  public static double time(Scene s) {
    Double t = s.state.get("time");
    return t == null ? 0 : t;
  }
  public static final class Session extends BaseLabSession {
    protected void validate(Scene s) {
      if (!s.connections.isEmpty() || s.objects.size() > 16)
        throw new IllegalArgumentException("Не більш як 16 елементів; без зв’язків");
      int trains = 0;
      for (SceneObject o : s.objects) {
        ObjectSpec spec = type(o.typeId);
        if (o.properties.size() != spec.properties.size())
          throw new IllegalArgumentException("Властивості");
        for (PropertySpec p : spec.properties) p.validate(o.properties.get(p.id));
        if (o.typeId.equals("train"))
          trains++;
      }
      if (trains > 1)
        throw new IllegalArgumentException("Лише один поїзд задає систему відліку");
      for (String key : s.state.keySet())
        if (!key.equals("time"))
          throw new IllegalArgumentException("Невідомий стан");
      if (time(s) < 0 || time(s) > 1)
        throw new IllegalArgumentException("Час поза діапазоном");
    }
    public boolean timeDependent() {
      return true;
    }
    public void step(double dt) {
      super.step(dt);
      if (dt > .1)
        throw new IllegalArgumentException("Завеликий крок");
      SceneObject train = train(scene());
      if (train == null)
        return;
      publish(new Scene(scene().objects, scene().connections,
          Collections.singletonMap(
              "time", Math.min(1, time(scene()) + dt * train.number("scale")))));
    }
    public List<Measurement> measurements(String id) {
      SceneObject o = scene().object(id), train = train(scene());
      List<Measurement> m = new ArrayList<>();
      if (train == null)
        return m;
      double beta = train.number("beta"), gamma = RelativityModel.gamma(beta), time = time(scene());
      m.add(new Measurement("γ", gamma, ""));
      m.add(new Measurement("Час платформи t", time * 1e9, "нс"));
      m.add(new Measurement("Власний час поїзда τ", time / gamma * 1e9, "нс"));
      m.add(new Measurement("L₀", train.number("length"), "м"));
      m.add(new Measurement(
          "L на платформі", RelativityModel.contracted(train.number("length"), beta), "м"));
      m.add(new Measurement("Період світлового годинника τ₀",
          2 * train.number("height") / RelativityModel.C * 1e9, "нс"));
      m.add(new Measurement("Період t₀ на платформі",
          gamma * 2 * train.number("height") / RelativityModel.C * 1e9, "нс"));
      if (o.typeId.equals("flash")) {
        double x = o.x - train.x, t = o.number("event-time");
        m.add(new Measurement("x′ події", RelativityModel.transformedX(x, t, beta), "м"));
        m.add(new Measurement("t′ події", RelativityModel.transformedT(x, t, beta) * 1e9, "нс"));
        m.add(new Measurement("Інтервал c²t²−x²", RelativityModel.interval(x, t), "м²"));
      }
      return m;
    }
  }
}
