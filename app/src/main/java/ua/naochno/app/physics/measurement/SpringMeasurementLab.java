package ua.naochno.app.physics.measurement;

import java.util.*;
import ua.naochno.app.physics.core.*;

/**
 * Static ideal linear spring example. No dynamics, yielding, gravity, or force equilibrium solver.
 */
public final class SpringMeasurementLab implements PhysicsLab {
  public static final ObjectSpec SPRING = new ObjectSpec("spring", "Пружина", "Вимірювання", "F",
      "Вимірювання сили пружності", "сила жорсткість гук динамометр spring",
      Arrays.asList(new PropertySpec("k", "Жорсткість", "Н/м", 1, 1000, 100, 10, 1, true),
          new PropertySpec("extension", "Видовження", "см", 0, .5, .1, .01, 100, true)),
      EnumSet.allOf(ObjectSpec.Capability.class));
  public String id() {
    return "spring-measurement";
  }
  public String title() {
    return "Пружина та сила";
  }
  public String description() {
    return "Статичний дослід: видовження, жорсткість і закон Гука";
  }
  public String help() {
    return "Ідеальна лінійна пружина: F = k·Δℓ. Видовження зберігається в метрах, "
        + "інспектор показує сантиметри. Це задане видовження, а не рух під дією сили. "
        + "Деформація після межі пружності, маса та коливання не моделюються. "
        + "Оберіть пружину, щоб переглянути властивості. Перетягуйте об’єкт, порожнє поле або "
        + "масштабуйте двома пальцями.";
  }
  public List<ObjectSpec> catalog() {
    return Collections.singletonList(SPRING);
  }
  private Scene scene(double k, double extension) {
    Map<String, Object> properties = SPRING.defaults();
    properties.put("k", k);
    properties.put("extension", extension);
    return Scene.empty().add(new SceneObject("spring-1", "spring", .4, .65, 0, false, properties));
  }
  public List<Preset> presets() {
    return Arrays.asList(
        new Preset("extension", "Подвоїти видовження", "Перевірити залежність F від Δℓ",
            Arrays.asList("Виміряйте силу за видовження 10 см.", "Змініть видовження на 20 см.",
                "Порівняйте покази сили."),
            "За сталої жорсткості подвоєння видовження подвоює силу: 10 Н → 20 Н.", scene(100, .1)),
        new Preset("stiffness", "Жорсткість пружини", "Порівняти пружини за однакового видовження",
            Arrays.asList("Виміряйте силу за жорсткості 50 Н/м.", "Змініть жорсткість на 100 Н/м.",
                "Порівняйте силу, залишивши видовження 10 см."),
            "Сила пропорційна жорсткості: 5 Н → 10 Н.", scene(50, .1)),
        new Preset("zero", "Без видовження", "Знайти нуль сили пружності",
            Arrays.asList("Перевірте силу за нульового видовження.", "Змініть видовження на 5 см.",
                "Поверніть видовження до нуля."),
            "За Δℓ = 0 сила дорівнює нулю; за 5 см та 100 Н/м — 5 Н.", scene(100, 0)));
  }
  public LabSession createSession() {
    return new BaseLabSession() {
      protected void validate(Scene scene) {
        if (!scene.connections.isEmpty() || !scene.state.isEmpty())
          throw new IllegalArgumentException("Цей дослід не має зв’язків або часових станів");
        for (SceneObject object : scene.objects) {
          if (!object.typeId.equals(SPRING.typeId)
              || object.properties.size() != SPRING.properties.size())
            throw new IllegalArgumentException("Невідомий тип або властивості");
          for (PropertySpec spec : SPRING.properties) spec.validate(object.properties.get(spec.id));
        }
      }
      public List<Measurement> measurements(String id) {
        SceneObject object = scene().object(id);
        return Collections.singletonList(
            new Measurement("Сила F", object.number("k") * object.number("extension"), "Н"));
      }
    };
  }
}
