package ua.naochno.app.physics.lessons;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.optics.OpticsLab;
import ua.naochno.app.physics.unified.ScenePartition;
public final class LightLesson {
  public static final String[] TITLES={"Світло і промінь","Тінь","Відбиття","Заломлення","Збиральна лінза","Розсіювальна лінза","Побудуй відбиття","Зображення в лінзі","Око та оптична сила","Підсумок"};
  public static final String[] TEXT={
    "Світлові явища · 9 клас\nПромінь показує напрям поширення світла. В однорідному прозорому середовищі світло поширюється прямолінійно. Натисни на лазер, щоб увімкнути або вимкнути його.",
    "Тінь\nНепрозора перешкода затримує світло. За нею утворюється ділянка, куди промені джерела не потрапляють. Перемісти перешкоду й порівняй картину.",
    "Відбиття\nКут падіння дорівнює куту відбиття. Обидва кути вимірюють від перпендикуляра до поверхні — нормалі. Поверни дзеркало й спостерігай за променем.",
    "Заломлення\nНа межі середовищ промінь змінює напрям. При переході з повітря у скло він відхиляється до нормалі. Закон: n₁ sin α = n₂ sin β.",
    "Збиральна лінза\nПаралельні промені після лінзи збираються у фокусі F. Фокусна відстань — відстань від центра лінзи до фокуса. Зміни її у властивостях.",
    "Розсіювальна лінза\nПромені після лінзи розходяться. Їхні уявні продовження перетинаються у фокусі перед лінзою. Порівняй зі збиральною лінзою.",
    "Завдання: відбиття\nОбери «Промінь» і проведи два відрізки: від лазера до центра дзеркала, далі — відбитий промінь довжиною 4 см. Натисни «Перевірити», щоб порівняти з відповіддю. Початок: (−6; 0) см, дзеркало: (0; 0) см.",
    "Зображення в лінзі\nЩоб побудувати зображення, використай промінь паралельно головній осі (після лінзи він іде через фокус) і промінь через центр лінзи. Для предмета далі за 2F зображення буде дійсним, перевернутим і зменшеним.",
    "Око та оптична сила\nКришталик допомагає сфокусувати світло на сітківці. Тут екран умовно позначає сітківку. Оптична сила D = 1/f: якщо f у метрах, D вимірюється в діоптріях. Для збиральної лінзи D додатна, для розсіювальної — від’ємна.",
    "Що ми з’ясували\nВ однорідному середовищі світло поширюється прямолінійно. Дзеркало відбиває промені, межа середовищ заломлює, а лінзи збирають або розсіюють їх. Спробуй власний дослід і збережи його."};
  public static List<double[]> answer() { return Arrays.asList(new double[]{-.06,0,0,0},new double[]{0,0,0,.04}); }
  public static boolean catalogType(String type) { return type.startsWith("optics:"); }
  private static Scene add(Scene s,String id,String type,double x,double y,double angle) { return s.add(ScenePartition.qualify("optics",OpticsLab.object(id,type,x,y).transform(x,y,angle))); }
  public static Scene scene(int slide) {
    Scene s=Scene.empty();
    if(slide==7) { s=add(s,"object","arrow",-.08,0,0);s=add(s,"lens","converging",0,0,0);return add(s,"screen","screen",.048,0,0); }
    if(slide==8) {s=add(s,"source","beam",-.08,0,0);s=add(s,"lens","converging",0,0,0);return add(s,"retina","screen",.03,0,0);}
    if(slide==1) { s=add(s,"source","point",-.08,0,0);s=add(s,"obstacle","obstacle",0,0,0);return add(s,"screen","screen",.08,0,0); }
    if(slide==4 || slide==5 || slide==9) {s=add(s,"source","beam",-.08,0,0);s=add(s,"lens",slide==5?"diverging":"converging",0,0,0);return add(s,"screen","screen",.08,0,0);}
    s=add(s,"source","laser",slide==6?-.06:-.08,slide==3?.03:0,slide==3?-Math.atan2(.03,.08):0);
    if(slide==2 || slide==6) s=add(s,"mirror","mirror",0,0,-Math.PI/4);
    else if(slide==3) s=add(s,"glass","interface",0,0,0);
    else s=add(s,"screen","screen",.08,0,0);
    if(slide==6) { s=s.replace(s.object("source").property("enabled",false).lock(true)); s=s.replace(s.object("mirror").lock(true)); }
    return s;
  }
}
