package ua.naochno.app;

import java.util.Collections;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Titles are taken from the identified Ministry model curricula, not textbooks. */
public final class Curriculum {
    public enum Subject {
        PHYSICS("Фізика", "Рух, сили та закони природи", "Кремінський та ін. · 2023", "https://mon.gov.ua/static-objects/mon/sites/1/zagalna%20serednya/Navchalni.prohramy/2023/Model.navch.prohr.5-9.klas/Pryrodnycha.osvitnya.haluz.2023/16.08.2023/Fizyka.7-9%20kl.Kreminskyy.ta.in.16.08.2023.pdf"),
        CHEMISTRY("Хімія", "Речовини та їх перетворення", "Григорович О. В. · 2023", "https://mon.gov.ua/static-objects/mon/sites/1/zagalna%20serednya/Navchalni.prohramy/2023/Model.navch.prohr.5-9.klas/Pryrodnycha.osvitnya.haluz.2023/Khimiya.7-9.klas.Hryhorovych.29.12.2023.pdf"),
        BIOLOGY("Біологія", "Життя в усій його різноманітності", "Соболь В. І. · 2023", "https://mon.gov.ua/static-objects/mon/sites/1/zagalna%20serednya/Navchalni.prohramy/2023/Model.navch.prohr.5-9.klas/Pryrodnycha.osvitnya.haluz.2023/Biolohiya.7-9.klas.Sobol.26.07.2023.pdf");
        public final String title, description, program, source;
        Subject(String title, String description, String program, String source) {this.title=title;this.description=description;this.program=program;this.source=source;}
    }
    private static final Map<Subject, Map<Integer, List<String>>> DATA = new LinkedHashMap<>();
    static {
        Map<Integer,List<String>> physics=new LinkedHashMap<>();
        physics.put(7,Arrays.asList("Методи пізнання природи. Фізика як природнича наука", "Механічний рух", "Взаємодія тіл. Сили в природі"));
        physics.put(8,Arrays.asList("Момент сили. Механічна робота та енергія", "Внутрішня енергія. Теплові явища", "Електричні явища. Електричний струм"));
        physics.put(9,Arrays.asList("Електричний струм у різних середовищах", "Магнітні та електромагнітні явища", "Механічні та електромагнітні хвилі", "Світлові явища", "Будова атома та атомного ядра"));
        // 10–11: separate standard-level curriculum, headed by Локтєв В. М., 2017.
        physics.put(10,Arrays.asList("Механіка", "Елементи спеціальної теорії відносності", "Молекулярна фізика та термодинаміка", "Електричне поле"));
        physics.put(11,Arrays.asList("Електродинаміка", "Електромагнітні коливання та хвилі", "Оптика", "Атомна та ядерна фізика"));
        DATA.put(Subject.PHYSICS,physics);
        Map<Integer,List<String>> chemistry=new LinkedHashMap<>();
        chemistry.put(7,Arrays.asList("Хімія. Перші кроки", "Від хімічних елементів до хімічних сполук", "Досліджуємо речовини та суміші", "Моделюємо фізичні та хімічні явища"));
        chemistry.put(8,Arrays.asList("Пізнаємо кількісні закони хімії", "Досліджуємо гази довкілля", "Досліджуємо будову атома", "Досліджуємо будову речовини"));
        chemistry.put(9,Arrays.asList("Досліджуємо розчинність речовин і розчини", "Досліджуємо хімічні реакції в розчинах", "Досліджуємо органічні речовини", "Узагальнюємо результати навчальної діяльності"));
        // 10–11: МОН standard-level curriculum, 2017, order 1407.
        chemistry.put(10,Arrays.asList("Теорія будови органічних сполук", "Вуглеводні", "Оксигеновмісні органічні сполуки", "Нітрогеновмісні органічні сполуки", "Синтетичні високомолекулярні речовини і полімерні матеріали на їх основі", "Багатоманітність та зв’язки між класами органічних речовин"));
        chemistry.put(11,Arrays.asList("Періодичний закон і періодична система хімічних елементів", "Хімічний зв’язок і будова речовини", "Хімічні реакції", "Неорганічні речовини і їхні властивості", "Хімія і прогрес людства"));
        DATA.put(Subject.CHEMISTRY,chemistry);
        Map<Integer,List<String>> biology=new LinkedHashMap<>();
        biology.put(7,Arrays.asList("Єдність живої та неживої природи", "Віруси. Археї та Бактерії", "Еукаріоти. Рослини. Гриби. Тварини", "Водорості", "Наземні рослини. Мохоподібні та Судинні рослини", "Насінні рослини. Хвойні. Квіткові", "Життєдіяльність рослин", "Грибоподібні організми. Справжні гриби", "Твариноподібні організми. Губки. Жалкі", "Плоскі черви. Молюски. Кільчасті черви", "Нематоди. Членистоногі", "Хордові. Хребетні. Риби. Амфібії", "Рептилії. Птахи. Ссавці", "Життєдіяльність тварин"));
        biology.put(8,Arrays.asList("Організм людини", "Регуляція фізіологічних функцій", "Опора та рух", "Обмін речовин та енергії. Харчування", "Травлення", "Дихання", "Транспорт речовин", "Функціонування шкіри. Терморегуляція. Виділення", "Імунна регуляція", "Ендокринна регуляція", "Нервова регуляція", "Сприйняття інформації", "Вища нервова діяльність. Поведінка", "Статеве розмноження та індивідуальний розвиток людини"));
        biology.put(9,Arrays.asList("Біологічні системи. Закономірності організації", "Єдність хімічного складу живої природи", "Інформаційні молекули живого – білки й нуклеїнові кислоти", "Генетична інформація – основа самоорганізації біологічних систем", "Клітина – елементарна біологічна система", "Організм як біологічна система", "Обмін речовин, енергії та інформації – основа функціонування біологічних систем", "Індивідуальний розвиток і розмноження – прояви самовідтворення живого", "Закономірності спадковості та мінливості організмів", "Середовище існування та адаптація живого", "Популяція – основна функціональна одиниця екосистем", "Екосистема – основна функціональна одиниця біосфери", "Біологічна еволюція – умова існування життя на Землі", "Походження та історичний розвиток живої природи на Землі"));
        // 10–11: МОН standard-level "Біологія і екологія", 2017, order 1407.
        biology.put(10,Arrays.asList("Біорізноманіття", "Обмін речовин і перетворення енергії", "Спадковість і мінливість", "Репродукція та розвиток"));
        biology.put(11,Arrays.asList("Адаптації", "Біологічні основи здорового способу життя", "Екологія", "Сталий розвиток та раціональне природокористування", "Застосування результатів біологічних досліджень у медицині, селекції та біотехнології"));
        DATA.put(Subject.BIOLOGY,biology);
    }
    private Curriculum() {}
    public static int topicNumber(Subject subject,int grade,int index) {return subject==Subject.BIOLOGY && grade==11 ? index+5 : index+1;}
    public static boolean usesSections(Subject subject,int grade) {return subject==Subject.PHYSICS && grade>=10;}

    public static List<String> topics(Subject subject,int grade) {
        Map<Integer,List<String>> grades=DATA.get(subject);
        return grades == null || !grades.containsKey(grade) ? Collections.emptyList() : Collections.unmodifiableList(grades.get(grade));
    }
}
