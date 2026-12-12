package ua.naochno.app;

import android.content.Context;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.text.SpannableString;
import android.text.style.URLSpan;
import android.text.method.LinkMovementMethod;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Offline, tap-through presentation for the first grade-seven chemistry topic. */
final class ChemistryLesson extends FrameLayout {
    private static final int INK=Color.rgb(28,38,63), MUTED=Color.rgb(99,108,127), ACCENT=Color.rgb(177,101,91), BG=Color.rgb(253,241,238);
    private final Runnable onExit;
    private int slide, step;
    private final LinearLayout root, content;
    private final TextView progress, previous, next;
    private final Slide[] slides={
        new Slide("Хімія. Перші кроки",new String[]{"Хімія — природнича наука.","Правила безпеки, лабораторне обладнання, вимірювання та експеримент."},0),
        new Slide("Що вивчає хімія?",new String[]{"Хімія — наука про речовини, їхні властивості та перетворення.","Речовина — це те, з чого складаються фізичні тіла.","Хімічні знання допомагають створювати матеріали й ліки та дбати про довкілля."},1),
        new Slide("Безпека в кабінеті хімії",new String[]{"Працюй за вказівками вчителя або вчительки та дотримуйся інструкцій.","Одягни захисні окуляри, прибери волосся та тримай робоче місце в порядку.","Не куштуй речовини й не вдихай їх безпосередньо. Про будь-яку пригоду одразу повідом учителя."},2),
        new Slide("Лабораторне обладнання",new String[]{"Пробірка — посудина для дослідів із невеликими кількостями речовин.","Мірний циліндр використовують для вимірювання об’єму рідини.","Терези використовують для вимірювання маси, а скляну паличку — для перемішування."},3),
        new Slide("Базові операції",new String[]{"Під час дослідження речовини відмірюють, переливають і перемішують.","Перед роботою прочитай інструкцію та перевір обладнання.","Нагрівання виконують лише за вказівками вчителя та з дотриманням правил безпеки."},4),
        new Slide("Спостереження",new String[]{"Спостереження допомагає помітити властивості речовин і зміни під час досліду.","Результати спостереження записують: наприклад, колір, запах або зміну стану.","Речовини не вдихають безпосередньо: спосіб дослідження визначає вчитель."},6),
        new Slide("Вимірювання",new String[]{"Масу речовин вимірюють терезами та записують, наприклад, у грамах (г).","Об’єм твердих, рідких і газуватих речовин можна вимірювати відповідними способами.","Результат записують разом з одиницею вимірювання: наприклад, 50 мл."},5),
        new Slide("Як виміряти об’єм рідини?",new String[]{"Для вимірювання об’єму рідини використовують мірний циліндр зі шкалою в мілілітрах.","Посудину ставлять рівно та розміщують око на рівні поверхні рідини.","Показник визначають за шкалою та записують разом з одиницею вимірювання."},5),
        new Slide("Як проводять дослідження?",new String[]{"Сформулюй запитання та висунь гіпотезу — припущення, яке можна перевірити.","Склади план, проведи спостереження або експеримент і запиши результати.","Порівняй результат із гіпотезою, сформулюй висновок і представ його іншим."},6),
        new Slide("Навчальні дослідження",new String[]{"За вказівками вчителя можна дослідити наливання рідини в пробірку та перемішування.","Можна виміряти масу й об’єм речовин, а також визначити густину тіла.","У програмі також запропоновано моделювання газометра й збирання газів."},3),
        new Slide("Спробуй поміркувати",new String[]{"Як дізнатися об’єм води в посудині?","Обери мірний циліндр, виміряй об’єм за вказівками вчителя та запиши результат у мілілітрах.","Порівняй свій запис із результатами інших. Чи збігаються вони?"},5),
        new Slide("Перші кроки зроблено!",new String[]{"Хімія досліджує речовини, їхні властивості та перетворення.","Безпека, спостереження, вимірювання й висновки — основа дослідження.","За модельною програмою «Хімія. 7–9 класи», О. В. Григорович, рекомендованою МОН України (2023)."},0)
    };
    private static final class Slide {final String title;final String[] points;final int picture;Slide(String t,String[] p,int i){title=t;points=p;picture=i;}}
    ChemistryLesson(Context context,Runnable exit){super(context);onExit=exit;setBackgroundColor(BG);
        root=new LinearLayout(context);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(26),dp(12),dp(26),dp(12));addView(root,new LayoutParams(-1,-1));
        LinearLayout header=new LinearLayout(context);header.setGravity(Gravity.CENTER_VERTICAL);root.addView(header,new LinearLayout.LayoutParams(-1,dp(43)));
        TextView close=button("‹",42,Color.rgb(248,207,199));close.setContentDescription("Повернутися до тем");close.setOnClickListener(v->onExit.run());header.addView(close,new LinearLayout.LayoutParams(dp(48),dp(42)));
        TextView label=text("ХІМІЯ  ·  7 КЛАС",11,MUTED,true);label.setLetterSpacing(.08f);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=dp(16);header.addView(label,lp);
        progress=text("",13,MUTED,true);header.addView(progress);
        content=new LinearLayout(context);content.setGravity(Gravity.CENTER_VERTICAL);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout footer=new LinearLayout(context);footer.setGravity(Gravity.CENTER_VERTICAL);root.addView(footer,new LinearLayout.LayoutParams(-1,dp(49)));
        previous=button("←  Назад",15,Color.WHITE);previous.setOnClickListener(v->back());footer.addView(previous,new LinearLayout.LayoutParams(dp(120),dp(44)));
        TextView hint=text("",12,MUTED,false);hint.setGravity(Gravity.CENTER);footer.addView(hint,new LinearLayout.LayoutParams(0,-2,1));
        next=button("Далі  →",15,Color.rgb(239,215,211));next.setOnClickListener(v->forward());footer.addView(next,new LinearLayout.LayoutParams(dp(125),dp(44)));
        show(false);
    }
    private int dp(float n){return (int)(getResources().getDisplayMetrics().density*n+.5f);}
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String s,float size,int color,boolean bold){TextView t=new TextView(getContext());t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));return t;}
    private TextView button(String s,float size,int color){TextView t=text(s,size,INK,true);t.setGravity(Gravity.CENTER);t.setBackground(bg(color,13));t.setClickable(true);t.setFocusable(true);return t;}
    private void forward(){if(step+1<slides[slide].points.length)step++;else if(slide+1<slides.length){slide++;step=0;}else{onExit.run();return;}show(true);}
    private void back(){if(step>0)step--;else if(slide>0){slide--;step=slides[slide].points.length-1;}else{onExit.run();return;}show(false);}
    boolean handleBack(){back();return true;}
    private void show(boolean animate){
        Slide data=slides[slide];progress.setText((slide+1)+" / "+slides.length);next.setText(slide==slides.length-1&&step==data.points.length-1?"Готово  ✓":"Далі  →");
        content.removeAllViews();boolean small=getResources().getConfiguration().screenHeightDp<420;
        LinearLayout left=new LinearLayout(getContext());left.setOrientation(LinearLayout.VERTICAL);left.setGravity(Gravity.TOP);left.setPadding(0,dp(8),dp(20),dp(8));
        ScrollView scroll=new ScrollView(getContext());scroll.setFillViewport(true);scroll.addView(left,new ScrollView.LayoutParams(-1,-2));
        boolean hasPicture=slide==3||slide==7;
        content.addView(scroll,hasPicture?new LinearLayout.LayoutParams(0,-1,2f):new LinearLayout.LayoutParams(-1,-1));
        if(hasPicture){
            boolean balance=slide==3&&step>=2;
            boolean cylinder=slide==7||(slide==3&&step==1);
            LinearLayout imageColumn=new LinearLayout(getContext());imageColumn.setOrientation(LinearLayout.VERTICAL);imageColumn.setGravity(Gravity.CENTER);
            ImageView illustration=(slide==7)?new CylinderImage(getContext(),step,animate):new ImageView(getContext());
            illustration.setImageResource(balance?R.drawable.lesson_balance:cylinder?R.drawable.lesson_cylinder:R.drawable.lesson_test_tube);illustration.setScaleType(ImageView.ScaleType.FIT_CENTER);illustration.setContentDescription(balance?"Лабораторні терези":cylinder?"Мірний циліндр":"Пробірка");
            imageColumn.addView(illustration,new LinearLayout.LayoutParams(-1,0,1));
            TextView caption=text(balance?"Лабораторні терези":cylinder?"Мірний циліндр":"Пробірка",13,MUTED,true);caption.setGravity(Gravity.CENTER);imageColumn.addView(caption,new LinearLayout.LayoutParams(-1,-2));
            String license=balance?"CC BY-SA 3.0":"CC BY-SA 4.0";
            String author=balance?"Bartłomiej Bulicz / Wikimedia Commons · ":"Chrkl / Wikimedia Commons · ";
            TextView credit=text(author+license,10,MUTED,false);credit.setGravity(Gravity.CENTER);SpannableString links=new SpannableString(credit.getText());int split=author.length();
            String source=balance?"https://commons.wikimedia.org/wiki/File:Laboratory_balance01.jpg":cylinder?"https://commons.wikimedia.org/wiki/File:LabEqx%E2%80%93graduated_cylinder.svg":"https://commons.wikimedia.org/wiki/File:LabEqx%E2%80%93test_tube.svg";
            links.setSpan(new URLSpan(source),0,split-3,0);
            links.setSpan(new URLSpan(balance?"https://creativecommons.org/licenses/by-sa/3.0/":"https://creativecommons.org/licenses/by-sa/4.0/"),split,links.length(),0);credit.setText(links);credit.setMovementMethod(LinkMovementMethod.getInstance());
            imageColumn.addView(credit,new LinearLayout.LayoutParams(-1,-2));LinearLayout.LayoutParams imageP=new LinearLayout.LayoutParams(0,-1,1f);imageP.topMargin=dp(12);imageP.bottomMargin=dp(12);content.addView(imageColumn,imageP);
        }
        TextView kicker=text(String.format(java.util.Locale.ROOT,"%02d  /  ХІМІЯ. ПЕРШІ КРОКИ",slide+1),small?10:11,ACCENT,true);kicker.setLetterSpacing(.06f);left.addView(kicker);
        TextView title=text(data.title,small?25:32,INK,true);LinearLayout.LayoutParams titleP=new LinearLayout.LayoutParams(-1,-2);titleP.topMargin=dp(small?7:12);titleP.bottomMargin=dp(small?8:14);left.addView(title,titleP);
        for(int i=0;i<=step;i++){
            LinearLayout row=new LinearLayout(getContext());row.setGravity(Gravity.TOP);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=dp(small?6:10);left.addView(row,rp);
            TextView bullet=text("•",small?18:21,ACCENT,true);row.addView(bullet,new LinearLayout.LayoutParams(dp(20),-2));
            TextView body=text(data.points[i],small?15:18,INK,false);body.setLineSpacing(dp(2),1f);row.addView(body,new LinearLayout.LayoutParams(0,-2,1));
            if(animate&&i==step){row.setAlpha(0);row.setTranslationY(dp(9));row.animate().alpha(1).translationY(0).setDuration(300).start();}
        }

    }
    /** The cylinder stays empty on the first step, then fills once on the second. */
    private static final class CylinderImage extends ImageView {
        private final Paint liquid=new Paint(Paint.ANTI_ALIAS_FLAG);
        private float fill;
        CylinderImage(Context context,int step,boolean animate){super(context);fill=step>=1?1f:0f;
            if(step==1&&animate){fill=0f;post(()->{if(!isAttachedToWindow())return;ValueAnimator a=ValueAnimator.ofFloat(0f,1f);a.setDuration(1100);a.addUpdateListener(v->{fill=(float)v.getAnimatedValue();invalidate();});a.start();});}
        }
        @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);if(fill<=0||getDrawable()==null)return;
            canvas.save();canvas.translate(getPaddingLeft(),getPaddingTop());canvas.concat(getImageMatrix());
            float width=getDrawable().getIntrinsicWidth()/500f,height=getDrawable().getIntrinsicHeight()/500f;
            canvas.scale(width,height);float bottom=385,top=bottom-155*fill;
            liquid.setStyle(Paint.Style.FILL);liquid.setColor(Color.argb(125,42,154,211));
            canvas.drawRoundRect(new RectF(207,top,293,bottom),3,3,liquid);
            liquid.setColor(Color.argb(185,40,128,187));canvas.drawOval(207,top-2,293,top+3,liquid);canvas.restore();
        }
    }

}
