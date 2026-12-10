package ua.naochno.app.physics.core;
import java.util.*;
/** Conversion always passes through SI; affine temperature offsets are explicit. */
public final class Units {
  public static final class Unit {
    public final String symbol;
    public final double factor, offset;
    public Unit(String symbol, double factor, double offset) {
      this.symbol = symbol;
      this.factor = factor;
      this.offset = offset;
    }
    public double fromSI(double value) {
      return value * factor + offset;
    }
    public double toSI(String input) {
      double v = (Double.parseDouble(input.trim().replace(',', '.')) - offset) / factor;
      if (!Numbers.finite(v))
        throw new IllegalArgumentException("Потрібне скінченне число");
      return v;
    }
  }
  private Units() {}
  private static Unit u(String s, double factor) {
    return new Unit(s, factor, 0);
  }
  public static List<Unit> choices(PropertySpec spec) {
    List<Unit> result = new ArrayList<>();
    result.add(u(spec.unit, spec.displayFactor));
    Unit[][] families = {{u("м³", 1), u("л", 1000), u("мл", 1e6), u("см³", 1e6)},
        {u("м", 1), u("см", 100), u("мм", 1000), u("км", .001), u("нм", 1e9)},
        {u("кг", 1), u("г", 1000)}, {u("с", 1), u("мс", 1000), u("хв", 1.0 / 60)},
        {u("м/с", 1), u("км/год", 3.6)}, {u("В", 1), u("мВ", 1000), u("кВ", .001)},
        {u("А", 1), u("мА", 1000), u("мкА", 1e6)}, {u("Ом", 1), u("кОм", .001), u("МОм", 1e-6)},
        {u("Ф", 1), u("мкФ", 1e6), u("нФ", 1e9)}, {u("Кл", 1), u("мкКл", 1e6), u("нКл", 1e9)},
        {u("Тл", 1), u("мТл", 1000)}, {u("Дж", 1), u("кДж", .001), u("еВ", 1 / 1.602176634e-19)},
        {u("К", 1), new Unit("°C", 1, -273.15)}, {u("Па", 1), u("кПа", .001)},
        {u("Н", 1), u("мН", 1000)}, {u("Гц", 1), u("кГц", .001)}};
    for (Unit[] family : families)
      for (Unit candidate : family)
        if (candidate.symbol.equals(spec.unit)) {
          result.clear();
          result.addAll(Arrays.asList(family));
          return result;
        }
    return result;
  }
  public static String length(double metres) {
    double a = Math.abs(metres);
    if (a >= 1e9)
      return format(metres / 1e9) + " Гм";
    if (a >= 1000)
      return format(metres / 1000) + " км";
    if (a >= 1)
      return format(metres) + " м";
    if (a >= .01)
      return format(metres * 100) + " см";
    if (a >= .001)
      return format(metres * 1000) + " мм";
    if (a >= 1e-6)
      return format(metres * 1e6) + " мкм";
    return format(metres * 1e9) + " нм";
  }
  public static String format(double value) {
    if (!Numbers.finite(value))
      return "—";
    if (value != 0 && (Math.abs(value) < .001 || Math.abs(value) >= 1e6))
      return String.format(Locale.ROOT, "%.3g", value);
    return String.format(Locale.ROOT, "%.3f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
  }
}
