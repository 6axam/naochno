package ua.naochno.app.physics.nuclear;
import java.util.*;
import ua.naochno.app.physics.core.*;
public final class NuclearLab implements PhysicsLab {
  public static final String ID = "nuclear";
  public static final double CO_HALF = 1.662e8, C_HALF = 1.807e11;
  private static PropertySpec p(
      String id, String label, String unit, double lo, double hi, double def, double step) {
    return new PropertySpec(id, label, unit, lo, hi, def, step, 1, true);
  }
  private static ObjectSpec sample(String type, String name, double scale) {
    return new ObjectSpec(type, name, "Ядра", "N", "Статистичний ансамбль, табличний T½",
        "ізотоп радіоактивність decay",
        Arrays.asList(p("count", "Початкове число ядер", "", 1, 10000, 1000, 100),
            p("scale", "Фізичних секунд за секунду показу", "с/с", 1, 1e12, scale, scale / 10),
            p("seed", "Seed", "", 1, 2147483646, 12345, 1)),
        EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
            ObjectSpec.Capability.LOCK));
  }
  public static final ObjectSpec CO = sample("co60", "Кобальт-60", CO_HALF / 10),
                                 CARBON = sample("c14", "Карбон-14", C_HALF / 10);
  public static final ObjectSpec COUNTER =
      new ObjectSpec("counter", "Лічильник / графік активності", "Прилади", "N",
          "Покази найближчого ансамблю", "події статистика", Collections.emptyList(),
          EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.LOCK));
  public static final ObjectSpec NUCLEUS = new ObjectSpec("nucleus", "Схема ядра та випромінювання",
      "Випромінювання", "αβγ", "Лише баланс Z та A; без прогнозу стійкості",
      "протон нейтрон альфа бета гамма",
      Arrays.asList(p("z", "Протони Z", "", 2, 92, 84, 1), p("n", "Нейтрони N", "", 2, 150, 126, 1),
          p("mode", "0: α, 1: β⁻, 2: γ", "", 0, 2, 0, 1)),
      EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.LOCK));
  public static final ObjectSpec SHIELD = new ObjectSpec("shield", "Якісна ілюстрація екрана",
      "Екрани", "▥", "Не змінює кількість розпадів, не дозиметрія", "папір алюміній свинець",
      Arrays.asList(p("material", "0: папір, 1: алюміній, 2: свинець", "", 0, 2, 0, 1)),
      EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.LOCK));
  public static final ObjectSpec REACTION = new ObjectSpec("reaction", "Поділ та синтез",
      "Схеми", "Z/A", "Навчальний баланс заряду та нуклонів", "ядро поділ синтез",
      Collections.singletonList(p("mode", "0: поділ, 1: синтез", "", 0, 1, 0, 1)),
      EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.LOCK));
  private static final List<ObjectSpec> CATALOG =
      Collections.unmodifiableList(Arrays.asList(CO, CARBON, COUNTER, NUCLEUS, SHIELD, REACTION));
  public String id() {
    return ID;
  }
  public String title() {
    return "Ядерна фізика: статистика розпаду";
  }
  public String description() {
    return "Випадкові події, період напіврозпаду й баланс Z/A";
  }
  public List<ObjectSpec> catalog() {
    return CATALOG;
  }
  public String help() {
    return "Кожне ядро за Δt має ймовірність p=1−exp(−λΔt), λ=ln2/T½. Генератор seed забезпечує "
        + "повторення саме цієї випадкової вибірки, а не передбачення часу реального ядра. "
        + "Середнє N=N₀exp(−λt); фактичний ансамбль коливається. Для прискореного показу "
        + "змінюйте фізичних секунд за секунду. T½ з IAEA SSG-26, Appendix II (2012): Co-60 "
        + "1,662×10⁸ с, C-14 1,807×10¹¹ с; табличні округлення. Екран — тільки якісна довідка: "
        + "не змінює розпади, не обчислює ослаблення/дозу. Схема ядра показує збереження Z та "
        + "A; вона не прогнозує стійкість. Поділ і синтез показані лише як приклади балансу Z/A; "
        + "енергія, ймовірності, ланцюги реакцій та критичність не моделюються.";
  }
  public static ObjectSpec type(String type) {
    for (ObjectSpec spec : CATALOG)
      if (spec.typeId.equals(type))
        return spec;
    throw new IllegalArgumentException("Невідомий ядерний об’єкт");
  }
  public static boolean sample(SceneObject o) {
    return o.typeId.equals("co60") || o.typeId.equals("c14");
  }
  public static double halfLife(SceneObject o) {
    return o.typeId.equals("co60") ? CO_HALF : C_HALF;
  }
  private static SceneObject o(String id, ObjectSpec spec, double x, double y) {
    return new SceneObject(id, spec.typeId, x, y, 0, false, spec.defaults());
  }
  public List<Preset> presets() {
    return Arrays.asList(
        new Preset("halflife", "Період напіврозпаду", "Порівняти ансамбль із середнім",
            Arrays.asList("Запустіть ансамбль 1000 ядер Co-60.",
                "Через 10 с показу порівняйте N з N₀/2.",
                "Скиньте дослід, змініть seed і повторіть."),
            "Через один T½ середнє дорівнює 500; випадкова вибірка не зобов’язана дати рівно 500.",
            Scene.empty().add(o("sample", CO, .7, .75)).add(o("counter", COUNTER, 2, .75))),
        new Preset("isotopes", "Ізотопи", "Порівняти різні періоди за одного масштабу часу",
            Arrays.asList("Запустіть Co-60 та C-14.",
                "Задайте C-14 такий самий масштаб часу, як Co-60.",
                "Порівняйте частку ядер, що залишились."),
            "За того самого фізичного часу Co-60 розпадається значно швидше, ніж C-14.",
            Scene.empty()
                .add(o("cobalt", CO, .6, .6))
                .add(o("carbon", CARBON, 1.8, .6))
                .add(o("counter", COUNTER, 1.2, 1.25))),
        new Preset("radiation", "Види випромінювання", "Перевірити збереження заряду та нуклонів",
            Arrays.asList("Оберіть α у схемі ядра.",
                "Порівняйте Z та A початкового й дочірнього ядер.",
                "Перемкніть β⁻ і γ та порівняйте зміни."),
            "α: ΔZ=−2, ΔA=−4; β⁻: ΔZ=+1, ΔA=0; γ: Z та A сталі.",
            Scene.empty().add(o("nucleus", NUCLEUS, .9, .75)).add(o("shield", SHIELD, 2, .75))),
        new Preset("reaction", "Поділ і синтез", "Порівняти баланс ядер",
            Arrays.asList("Оберіть схему і порівняйте суми Z та A до і після.",
                "Перемкніть приклад на синтез та повторіть порівняння."),
            "Сумарні Z та A зберігаються в обох прикладах.",
            Scene.empty().add(o("reaction", REACTION, 1.2, .8))));
  }
  public LabSession createSession() {
    return new Session();
  }
  private static String key(SceneObject o, String suffix) {
    return o.id + "/" + suffix;
  }
  public static double age(Scene s, SceneObject o) {
    Double value = s.state.get(key(o, "age"));
    return value == null ? 0 : value;
  }
  public static int alive(Scene s, SceneObject o) {
    Double value = s.state.get(key(o, "alive"));
    return value == null ? (int) o.number("count") : value.intValue();
  }
  public static double mean(Scene s, SceneObject o) {
    return DecayModel.expected(o.number("count"), halfLife(o), age(s, o));
  }
  public static SceneObject sampleFor(Scene s, String id) {
    SceneObject target = null;
    if (id != null)
      try {
        target = s.object(id);
      } catch (IllegalArgumentException ignored) {
      }
    if (target != null && sample(target))
      return target;
    SceneObject found = null;
    double best = Double.MAX_VALUE;
    for (SceneObject o : s.objects)
      if (sample(o)) {
        double distance = target == null ? 0 : Math.hypot(o.x - target.x, o.y - target.y);
        if (distance < best) {
          best = distance;
          found = o;
        }
      }
    return found;
  }
  public static final class Session extends BaseLabSession {
    private int config(SceneObject o) {
      return Objects.hash(o.typeId, o.number("count"), o.number("scale"), o.number("seed"));
    }
    private boolean currentConfig(Scene s, SceneObject o) {
      Double value = s.state.get(key(o, "config"));
      return value != null && value.intValue() == config(o);
    }
    protected void validate(Scene s) {
      if (!s.connections.isEmpty() || s.objects.size() > 12)
        throw new IllegalArgumentException("Не більш як 12 об’єктів; без зв’язків");
      int samples = 0;
      for (SceneObject o : s.objects) {
        if (o.id.contains("/"))
          throw new IllegalArgumentException("Неприпустимий ID");
        ObjectSpec spec = type(o.typeId);
        if (o.properties.size() != spec.properties.size())
          throw new IllegalArgumentException("Властивості");
        for (PropertySpec p : spec.properties) {
          p.validate(o.properties.get(p.id));
          if ((p.id.equals("count") || p.id.equals("seed") || p.id.equals("z") || p.id.equals("n")
                  || p.id.equals("mode") || p.id.equals("material"))
              && o.number(p.id) != Math.rint(o.number(p.id)))
            throw new IllegalArgumentException("Потрібне ціле число");
        }
        if (sample(o))
          samples++;
      }
      if (samples > 4)
        throw new IllegalArgumentException("Не більш як 4 ансамблі");
      for (Map.Entry<String, Double> e : s.state.entrySet()) {
        if (!(e.getKey().endsWith("/age") || e.getKey().endsWith("/alive")
                || e.getKey().endsWith("/rng") || e.getKey().endsWith("/events")
                || e.getKey().endsWith("/config")))
          throw new IllegalArgumentException("Невідомий стан");
        if (!e.getKey().endsWith("/config") && e.getValue() < 0)
          throw new IllegalArgumentException("Від’ємний стан");
      }
      for (SceneObject o : s.objects)
        if (sample(o)) {
          Double n = s.state.get(key(o, "alive"));
          if (n != null && currentConfig(s, o) && (n > o.number("count") || n != Math.rint(n)))
            throw new IllegalArgumentException("Число ядер");
          Double rng = s.state.get(key(o, "rng"));
          if (rng != null && (rng < 1 || rng > 2147483646 || rng != Math.rint(rng)))
            throw new IllegalArgumentException("Стан генератора");
        }
    }
    protected void onSceneChanged(Scene previous, Scene current) {
      Map<String, Double> state = new LinkedHashMap<>();
      for (SceneObject o : current.objects)
        if (sample(o)) {
          boolean same = current.state.containsKey(key(o, "config"))
              && current.state.get(key(o, "config")).intValue() == config(o);
          for (String suffix : Arrays.asList("age", "alive", "rng", "events", "config")) {
            String k = key(o, suffix);
            if (same && current.state.containsKey(k))
              state.put(k, current.state.get(k));
          }
          if (!same) {
            state.put(key(o, "age"), 0.0);
            state.put(key(o, "alive"), o.number("count"));
            state.put(key(o, "rng"), o.number("seed"));
            state.put(key(o, "events"), 0.0);
            state.put(key(o, "config"), (double) config(o));
          }
        }
      publish(new Scene(current.objects, current.connections, state));
    }
    public boolean timeDependent() {
      for (int i = 0; i < scene().objects.size(); i++)
        if (sample(scene().objects.get(i)))
          return true;
      return false;
    }
    public void step(double dt) {
      super.step(dt);
      if (dt > .1)
        throw new IllegalArgumentException("Завеликий крок");
      if (!timeDependent())
        return;
      Map<String, Double> state = new LinkedHashMap<>(scene().state);
      for (SceneObject o : scene().objects)
        if (sample(o)) {
          int before = alive(scene(), o);
          Double rngState = scene().state.get(key(o, "rng"));
          DecayModel.Rng rng =
              new DecayModel.Rng(rngState == null ? (int) o.number("seed") : rngState.intValue());
          double elapsed = dt * o.number("scale");
          int after = DecayModel.survivors(before, halfLife(o), elapsed, rng);
          state.put(key(o, "age"), age(scene(), o) + elapsed);
          state.put(key(o, "alive"), (double) after);
          state.put(key(o, "rng"), (double) rng.state());
          state.put(key(o, "events"), (double) (before - after));
          state.put(key(o, "config"), (double) config(o));
        }
      publish(new Scene(scene().objects, scene().connections, state));
    }
    public List<Measurement> measurements(String id) {
      SceneObject o = scene().object(id);
      List<Measurement> result = new ArrayList<>();
      if (o.typeId.equals("nucleus")) {
        int z = (int) o.number("z"), n = (int) o.number("n"), mode = (int) o.number("mode");
        int[] daughter = DecayModel.daughter(z, n, mode);
        result.add(new Measurement("Початкове A", z + n, ""));
        result.add(new Measurement("Дочірнє Z", daughter[0], ""));
        result.add(new Measurement("Дочірнє A", daughter[1], ""));
        return result;
      }
      if (o.typeId.equals("shield"))
        return result;
      if (o.typeId.equals("reaction")) {
        ReactionScheme scheme = ReactionScheme.example((int) o.number("mode"));
        result.add(new Measurement("Z до", ReactionScheme.sum(scheme.before, true), ""));
        result.add(new Measurement("Z після", ReactionScheme.sum(scheme.after, true), ""));
        result.add(new Measurement("A до", ReactionScheme.sum(scheme.before, false), ""));
        result.add(new Measurement("A після", ReactionScheme.sum(scheme.after, false), ""));
        return result;
      }
      SceneObject sample = sampleFor(scene(), id);
      if (sample == null)
        return result;
      result.add(new Measurement("T½", halfLife(sample), "с"));
      result.add(new Measurement("Фізичний час", age(scene(), sample), "с"));
      result.add(new Measurement("Фактичне N", alive(scene(), sample), "ядер"));
      result.add(new Measurement("Середнє N", mean(scene(), sample), "ядер"));
      result.add(new Measurement(
          "Активність λN", DecayModel.LN2 / halfLife(sample) * alive(scene(), sample), "Бк"));
      Double events = scene().state.get(key(sample, "events"));
      result.add(new Measurement("Подій за останній крок", events == null ? 0 : events, ""));
      result.add(new Measurement("Z", sample.typeId.equals("co60") ? 27 : 6, ""));
      result.add(new Measurement("N", sample.typeId.equals("co60") ? 33 : 8, ""));
      return result;
    }
  }
}
