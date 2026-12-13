package ua.naochno.app;

import android.app.Activity;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Build;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;
import ua.naochno.app.physics.unified.UnifiedLab;
import java.util.Random;

/** Native Android screens. Lessons are bundled; network is used for updates only. */
public final class MainActivity extends Activity {
    private static final int INK=Color.rgb(39,43,57), MUTED=Color.rgb(119,125,143), BG=Color.rgb(249,249,247);
    private static final int WHITE=Color.WHITE, BORDER=Color.rgb(232,234,236);
    private static final int BLUE=Color.rgb(232,240,252), BLUE_DARK=Color.rgb(55,100,165);
    private static final int ROSE=Color.rgb(253,235,231), ROSE_DARK=Color.rgb(157,86,76);
    private static final int GREEN=Color.rgb(235,247,231), GREEN_DARK=Color.rgb(69,125,69);
    private static final int SAND=Color.rgb(253,242,214), SAND_DARK=Color.rgb(139,105,45);
    private static final int[] GRADES={7,8,9,10,11};
    private enum Screen { HOME, GRADES, TOPICS, SANDBOX, CHEMISTRY_SANDBOX, PHYSICS_CATALOG, PHYSICS_LAB, LESSON }
    private Screen screen=Screen.HOME;
    private Curriculum.Subject subject=Curriculum.Subject.CHEMISTRY;
    private int grade=7;
    private RectF transitionOrigin;
    private AppUpdater updater;
    private ChemistrySandbox chemistrySandbox;
    private PhysicsWorkspace physicsWorkspace;
    private String physicsLabId="unified";
    private boolean physicsFromTopic;
    private int physicsTopicIndex;
    private boolean compact(){return getResources().getConfiguration().screenHeightDp < 500;}
    private int dp(float value){return (int)(value*getResources().getDisplayMetrics().density+.5f);}

    @Override protected void attachBaseContext(Context base) {
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.densityDpi = Math.max(1, Math.round(config.densityDpi * .75f));
        super.attachBaseContext(base.createConfigurationContext(config));
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        int systemUi=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if(Build.VERSION.SDK_INT>=26)systemUi|=View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        getWindow().getDecorView().setSystemUiVisibility(systemUi);
        if(saved!=null){try{screen=Screen.valueOf(saved.getString("screen", "HOME"));subject=Curriculum.Subject.valueOf(saved.getString("subject", "CHEMISTRY"));grade=saved.getInt("grade",7);}catch(IllegalArgumentException ignored){screen=Screen.HOME;}}
        if(saved!=null){physicsLabId=saved.getString("physicsLab","spring-measurement");physicsFromTopic=saved.getBoolean("physicsFromTopic",false);physicsTopicIndex=saved.getInt("physicsTopicIndex",0);}
        updater=new AppUpdater(this);render();
        UpdateCheckService.schedule(this);
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED && !getPreferences(MODE_PRIVATE).getBoolean("notification_permission_asked",false)){
            getPreferences(MODE_PRIVATE).edit().putBoolean("notification_permission_asked",true).apply();
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},101);
        }
        if(saved!=null&&screen==Screen.PHYSICS_LAB&&physicsWorkspace!=null)physicsWorkspace.restoreState(saved.getBundle("physicsState"));
        new android.os.Handler().postDelayed(()->{if(!isFinishing())updater.check(false);},2000);
    }
    @Override protected void onResume(){super.onResume();if(updater!=null)updater.onResume();}
    @Override protected void onPause(){if(physicsWorkspace!=null)physicsWorkspace.pause();super.onPause();}
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putString("screen",screen.name());out.putString("subject",subject.name());out.putInt("grade",grade);out.putString("physicsLab",physicsLabId);out.putBoolean("physicsFromTopic",physicsFromTopic);out.putInt("physicsTopicIndex",physicsTopicIndex);if(screen==Screen.PHYSICS_LAB&&physicsWorkspace!=null)out.putBundle("physicsState",physicsWorkspace.saveState());}
    @Override public void onBackPressed(){transitionOrigin=null;if(screen==Screen.PHYSICS_LAB){if(physicsWorkspace!=null&&physicsWorkspace.closePanel())return;screen=physicsFromTopic?Screen.TOPICS:Screen.SANDBOX;render();}else if(screen==Screen.PHYSICS_CATALOG){screen=physicsFromTopic?Screen.TOPICS:Screen.SANDBOX;render();}else if(screen==Screen.CHEMISTRY_SANDBOX){if(chemistrySandbox!=null&&chemistrySandbox.closePanel())return;screen=Screen.SANDBOX;render();}else if(screen==Screen.LESSON){screen=Screen.TOPICS;render();}else if(screen==Screen.TOPICS){screen=Screen.GRADES;render();}else if(screen==Screen.GRADES||screen==Screen.SANDBOX){screen=Screen.HOME;render();}else super.onBackPressed();}
    private void render(){switch(screen){case GRADES:showGrades();break;case TOPICS:showTopics();break;case SANDBOX:showSandbox();break;case CHEMISTRY_SANDBOX:showChemistrySandbox();break;case PHYSICS_CATALOG:showPhysicsCatalog();break;case PHYSICS_LAB:showPhysicsLab();break;case LESSON:showLesson();break;default:showHome();}}
    private GradientDrawable shape(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    private TextView text(String value,float sp,int color,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextColor(color);t.setTextSize(sp);t.setFontFeatureSettings("kern");t.setTypeface(bold?Typeface.create("sans-serif",Typeface.BOLD):Typeface.create("sans-serif",Typeface.NORMAL));t.setIncludeFontPadding(false);return t;}
    private TextView label(String value,float sp,int color){TextView t=text(value,sp,color,true);t.setLetterSpacing(.06f);return t;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);return l;}
    private void gap(LinearLayout l,int h){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private void touch(View v,Runnable action){v.setClickable(true);v.setFocusable(true);v.setOnClickListener(w->{w.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);rememberOrigin(w);action.run();});}
    private void rememberOrigin(View view){
        View content=findViewById(android.R.id.content);
        int[] source=new int[2], window=new int[2];view.getLocationInWindow(source);content.getLocationInWindow(window);
        float left=source[0]-window[0],top=source[1]-window[1];
        transitionOrigin=new RectF(left,top,left+view.getWidth(),top+view.getHeight());
    }
    /** Pre-render the next page, then open it from the pressed card over the previous live view. */
    private void setPage(View next){
        ViewGroup content=findViewById(android.R.id.content);
        int width=content.getWidth(),height=content.getHeight();
        if(width<=0||height<=0||content.getChildCount()==0){transitionOrigin=null;setContentView(next);return;}
        RectF origin=transitionOrigin!=null?new RectF(transitionOrigin):new RectF(dp(20),dp(20),dp(68),dp(68));
        transitionOrigin=null;
        View previous=content.getChildAt(0);
        content.removeView(previous);
        FrameLayout layers=new FrameLayout(this);layers.setBackgroundColor(BG);
        layers.addView(previous,new FrameLayout.LayoutParams(-1,-1));
        RevealPage reveal=new RevealPage(origin);reveal.addView(next,new FrameLayout.LayoutParams(-1,-1));
        layers.addView(reveal,new FrameLayout.LayoutParams(-1,-1));setContentView(layers);
        reveal.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            @Override public boolean onPreDraw(){
                reveal.getViewTreeObserver().removeOnPreDrawListener(this);
                ValueAnimator animation=ValueAnimator.ofFloat(0f,1f);animation.setDuration(430);
                animation.setInterpolator(new PathInterpolator(.2f,0f,0f,1f));
                animation.addUpdateListener(anim->{reveal.progress=(float)anim.getAnimatedValue();reveal.invalidate();});
                animation.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator animator){layers.removeView(previous);}});
                animation.start();return true;
            }
        });
    }
    private final class RevealPage extends FrameLayout {
        private final RectF origin;private final RectF bounds=new RectF();private final Path clip=new Path();
        private float progress=0;
        RevealPage(RectF origin){super(MainActivity.this);this.origin=origin;setWillNotDraw(false);}
        @Override protected void dispatchDraw(Canvas canvas){
            float p=progress;bounds.set(origin.left*(1-p),origin.top*(1-p),origin.right+(getWidth()-origin.right)*p,origin.bottom+(getHeight()-origin.bottom)*p);
            clip.reset();clip.addRoundRect(bounds,dp(20)*(1-p),dp(20)*(1-p),Path.Direction.CW);
            int save=canvas.save();canvas.clipPath(clip);super.dispatchDraw(canvas);canvas.restoreToCount(save);
        }
    }
    private int glass(int color){return Color.argb(175,Color.red(color),Color.green(color),Color.blue(color));}
    private String appVersion(){
        try {android.content.pm.PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);return "v"+info.versionName+" · build "+info.versionCode;}
        catch(android.content.pm.PackageManager.NameNotFoundException ignored){return "";}
    }
    private int tint(Curriculum.Subject s){return s==Curriculum.Subject.PHYSICS?BLUE:s==Curriculum.Subject.CHEMISTRY?ROSE:GREEN;}
    private int subjectBackground(){return subject==Curriculum.Subject.PHYSICS?Color.rgb(200,220,249):subject==Curriculum.Subject.CHEMISTRY?Color.rgb(248,207,199):Color.rgb(205,231,198);}
    private int accent(Curriculum.Subject s){return s==Curriculum.Subject.PHYSICS?BLUE_DARK:s==Curriculum.Subject.CHEMISTRY?ROSE_DARK:GREEN_DARK;}
    private int icon(Curriculum.Subject s){return s==Curriculum.Subject.PHYSICS?0:s==Curriculum.Subject.CHEMISTRY?1:2;}
    private ScrollView base(LinearLayout[] content){
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);scroll.setClipToPadding(false);
        LinearLayout c=column();int inset=dp(getResources().getConfiguration().screenWidthDp>=1000?64:28);c.setPadding(inset,dp(compact()?12:25),inset,dp(compact()?12:28));
        scroll.addView(c,new ScrollView.LayoutParams(-1,-2));content[0]=c;return scroll;
    }
    private View topBar(boolean back,String trail,Runnable onBack){
        LinearLayout r=row();r.setGravity(Gravity.CENTER_VERTICAL);r.setMinimumHeight(dp(48));
        TextView b=text("‹",51,INK,false);b.setGravity(Gravity.CENTER);b.setBackground(shape(WHITE,13,BORDER));b.setContentDescription("Назад");touch(b,onBack);r.addView(b,new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView title=text(trail,compact()?23:28,INK,true);title.setGravity(Gravity.CENTER);r.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        r.addView(new SpaceView(this),new LinearLayout.LayoutParams(dp(48),dp(48)));return r;
    }
    private void showHome(){
        LinearLayout[] ref=new LinearLayout[1];ScrollView root=base(ref);root.setBackgroundColor(Color.TRANSPARENT);LinearLayout c=ref[0];
        LogoView logo=new LogoView();logo.setContentDescription("Наочно");c.addView(logo,new LinearLayout.LayoutParams(-1,dp(compact()?100:150)));
        c.addView(new SpaceView(this),new LinearLayout.LayoutParams(1,0,1));
        LinearLayout cards=row();cards.setBaselineAligned(false);
        java.util.ArrayList<View> frostedCards=new java.util.ArrayList<>();
        Curriculum.Subject[] subjects=Curriculum.Subject.values();
        for(int i=0;i<subjects.length;i++){Curriculum.Subject s=subjects[i];LinearLayout card=subjectCard(s,false);frostedCards.add(card);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(compact()?125:190),1);if(i>0)p.leftMargin=dp(14);cards.addView(card,p);}
        c.addView(cards);gap(c,compact()?10:16);
        LinearLayout sandbox=row();sandbox.setGravity(Gravity.CENTER_VERTICAL);sandbox.setPadding(dp(22),dp(compact()?8:14),dp(20),dp(compact()?8:14));sandbox.setBackground(shape(glass(SAND),20,Color.argb(180,255,255,255)));sandbox.setContentDescription("Пісочниця");
        IconView ico=new IconView(3,SAND_DARK);sandbox.addView(ico,new LinearLayout.LayoutParams(dp(compact()?42:54),dp(compact()?42:54)));
        TextView label=text("Пісочниця",21,INK,true);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=dp(17);sandbox.addView(label,lp);
        touch(sandbox,()->{screen=Screen.SANDBOX;render();});c.addView(sandbox,new LinearLayout.LayoutParams(-1,dp(compact()?70:96)));
        LinearLayout bottom=row();bottom.setGravity(Gravity.CENTER_VERTICAL);
        TextView updates=text("↻  Оновлення",12,Color.BLACK,true);updates.setGravity(Gravity.CENTER_VERTICAL);updates.setContentDescription("Перевірити оновлення");updates.setOnClickListener(v->updater.check(true));updates.setClickable(true);bottom.addView(updates,new LinearLayout.LayoutParams(0,dp(36),1));
        TextView version=text(appVersion(),11,Color.BLACK,false);version.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);bottom.addView(version,new LinearLayout.LayoutParams(-2,dp(36)));c.addView(bottom,new LinearLayout.LayoutParams(-1,dp(36)));
        frostedCards.add(sandbox);
        FrameLayout home=new FrameLayout(this);home.addView(new ScienceBackground(frostedCards),new FrameLayout.LayoutParams(-1,-1));home.addView(root,new FrameLayout.LayoutParams(-1,-1));
        TextView settings=text("⚙",26,INK,false);settings.setGravity(Gravity.CENTER);settings.setContentDescription("Налаштування");settings.setBackground(shape(WHITE,14,BORDER));settings.setOnClickListener(v->showSettings());FrameLayout.LayoutParams settingsP=new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.RIGHT);settingsP.topMargin=dp(16);settingsP.rightMargin=dp(20);home.addView(settings,settingsP);setPage(home);
    }
    private void showSettings(){
        android.content.SharedPreferences prefs=getSharedPreferences("appearance",0);
        String[] modes={"Кульки та зв’язки", "Літери та зв’язки"};int selected=prefs.getBoolean("molecule_balls",true)?0:1;
        new android.app.AlertDialog.Builder(this).setTitle("Вигляд молекул").setSingleChoiceItems(modes,selected,(dialog,which)->{prefs.edit().putBoolean("molecule_balls",which==0).apply();dialog.dismiss();}).setNegativeButton("Закрити",null).show();
    }
    private LinearLayout subjectCard(Curriculum.Subject s,boolean sandbox){
        LinearLayout card=column();card.setPadding(dp(compact()?14:21),dp(compact()?10:17),dp(compact()?14:21),dp(compact()?10:17));card.setBackground(sandbox?new SubjectPattern(s,compact()?84:124):shape(glass(tint(s)),20,Color.argb(180,255,255,255)));card.setContentDescription(s.title);
        if(sandbox)card.setGravity(Gravity.CENTER);
        int iconSize=sandbox?(compact()?84:124):(compact()?42:62);
        IconView iconView=new IconView(icon(s),accent(s));LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(iconSize),dp(iconSize));if(sandbox)iconParams.gravity=Gravity.CENTER_HORIZONTAL;card.addView(iconView,iconParams);
        if(!sandbox)card.addView(new SpaceView(this),new LinearLayout.LayoutParams(1,0,1));else gap(card,8);
        TextView subjectTitle=text(s.title,compact()?19:23,INK,true);if(sandbox)subjectTitle.setGravity(Gravity.CENTER);card.addView(subjectTitle);
        touch(card,()->{subject=s;if(sandbox){if(s==Curriculum.Subject.CHEMISTRY){screen=Screen.CHEMISTRY_SANDBOX;render();}else if(s==Curriculum.Subject.PHYSICS){physicsFromTopic=false;physicsLabId="unified";screen=Screen.PHYSICS_LAB;render();}else Toast.makeText(this,"Пісочниця «"+s.title+"» з’явиться згодом",Toast.LENGTH_SHORT).show();}else{screen=Screen.GRADES;render();}});return card;
    }
    /** Static, clipped illustrations leave the central icon and title unobstructed. */
    private final class SubjectPattern extends android.graphics.drawable.Drawable {
        private final Curriculum.Subject subject;
        private final float iconWidth;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip=new Path(), symbol=new Path();
        SubjectPattern(Curriculum.Subject subject,int iconWidth){this.subject=subject;this.iconWidth=dp(iconWidth);}
        @Override public void draw(Canvas canvas){
            Rect bounds=getBounds();
            RectF rect=new RectF(bounds);
            paint.setColor(tint(subject));paint.setStyle(Paint.Style.FILL);canvas.drawRoundRect(rect,dp(20),dp(20),paint);
            int saved=canvas.save();clip.reset();clip.addRoundRect(rect,dp(20),dp(20),Path.Direction.CW);canvas.clipPath(clip);
            float side=Math.max(0,(bounds.width()-iconWidth)/2f-dp(10));
            float size=Math.min(dp(36),side-dp(4));
            if(size>=dp(8)) {
                float[] ys={.10f,.25f,.41f,.58f,.75f,.91f};
                for(int i=0;i<ys.length;i++) {
                    float mark=size*(i%3==0?.65f:i%3==1?.85f:1f);
                    float room=Math.max(0,(side-mark)/2f-dp(2));
                    float shift=(i%2==0?-1:1)*room*.75f;
                    drawMark(canvas,bounds.left+side/2+shift,bounds.top+bounds.height()*ys[i],mark);
                    float other=size*(i%3==1?.65f:i%3==2?.85f:1f);
                    float otherRoom=Math.max(0,(side-other)/2f-dp(2));
                    drawMark(canvas,bounds.right-side/2+(i%2==0?1:-1)*otherRoom*.75f,
                        bounds.top+bounds.height()*Math.min(.96f,ys[i]+.055f),other);
                }
            }
            canvas.restoreToCount(saved);
        }
        private void drawMark(Canvas c,float x,float y,float size){
            int saved=c.save();c.translate(x,y);c.scale(size/24f,size/24f);
            paint.setColor(accent(subject));paint.setAlpha(100);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.5f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
            if(subject==Curriculum.Subject.PHYSICS){
                symbol.reset();symbol.moveTo(-11,0);symbol.cubicTo(-8,-10,-4,-10,0,0);symbol.cubicTo(4,10,8,10,11,0);c.drawPath(symbol,paint);
                c.drawLine(-10,8,10,8,paint);c.drawCircle(0,-7,2,paint);
            }else if(subject==Curriculum.Subject.CHEMISTRY){
                c.drawLine(-7,-5,0,1,paint);c.drawLine(0,1,7,-5,paint);c.drawLine(0,1,5,8,paint);
                c.drawCircle(-7,-5,3,paint);c.drawCircle(0,1,3,paint);c.drawCircle(7,-5,3,paint);c.drawCircle(5,8,2,paint);
            }else{
                symbol.reset();symbol.moveTo(-9,9);symbol.cubicTo(-10,-1,-4,-10,9,-10);symbol.cubicTo(10,3,3,9,-9,9);c.drawPath(symbol,paint);
                c.drawLine(-9,9,6,-7,paint);c.drawLine(-3,2,-4,-3,paint);c.drawLine(1,-2,6,-2,paint);
            }
            c.restoreToCount(saved);
        }
        @Override public void setAlpha(int alpha){} // Decoration opacity is fixed.
        @Override public void setColorFilter(android.graphics.ColorFilter filter){}
        @Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
    }
    private void showGrades(){
        LinearLayout[] ref=new LinearLayout[1];ScrollView root=base(ref);root.setBackgroundColor(subjectBackground());LinearLayout c=ref[0];c.addView(topBar(true,subject.title,()->{screen=Screen.HOME;render();}));
        c.addView(new SpaceView(this),new LinearLayout.LayoutParams(1,0,1));
        HorizontalScrollView scroller=new HorizontalScrollView(this);scroller.setHorizontalScrollBarEnabled(false);scroller.setFillViewport(false);scroller.setClipToPadding(false);scroller.setContentDescription("Список класів, гортайте вліво та вправо");
        LinearLayout grades=row();grades.setPadding(0,0,dp(2),dp(6));
        for(int g:GRADES){LinearLayout tile=column();tile.setGravity(Gravity.CENTER);tile.setBackground(shape(tint(subject),21,0));tile.setContentDescription(g+" клас");TextView number=text(String.valueOf(g),54,accent(subject),true);number.setGravity(Gravity.CENTER);tile.addView(number);gap(tile,4);TextView suffix=label("КЛАС",12,accent(subject));suffix.setGravity(Gravity.CENTER);tile.addView(suffix);touch(tile,()->{grade=g;screen=Screen.TOPICS;render();});LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(160),dp(170));p.rightMargin=dp(14);grades.addView(tile,p);}
        scroller.addView(grades);c.addView(scroller);gap(c,16);
        LinearLayout bottom=row();bottom.setGravity(Gravity.CENTER_VERTICAL);bottom.addView(new SpaceView(this),new LinearLayout.LayoutParams(0,1,1));
        TextView left=navArrow("‹","Попередні класи");TextView right=navArrow("›","Наступні класи");touch(left,()->scroller.smoothScrollBy(-dp(350),0));touch(right,()->scroller.smoothScrollBy(dp(350),0));bottom.addView(left);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(dp(48),dp(48));rp.leftMargin=dp(8);bottom.addView(right,rp);c.addView(bottom);setPage(root);
    }
    private TextView navArrow(String glyph,String desc){TextView b=text(glyph,28,INK,false);b.setGravity(Gravity.CENTER);b.setBackground(shape(WHITE,13,BORDER));b.setContentDescription(desc);b.setLayoutParams(new LinearLayout.LayoutParams(dp(48),dp(48)));return b;}
    private void showTopics(){
        LinearLayout[] ref=new LinearLayout[1];ScrollView root=base(ref);root.setBackgroundColor(subjectBackground());LinearLayout c=ref[0];c.addView(topBar(true,subject.title+"  ·  "+grade+" клас",()->{screen=Screen.GRADES;render();}));gap(c,compact()?18:32);
        List<String> topics=Curriculum.topics(subject,grade);
        if(topics.isEmpty()){
            c.addView(text("Список тем для цього класу ще готується.",15,MUTED,false));gap(c,28);
            TextView empty=text("Ми додамо теми після звірки з відповідною програмою МОН.",17,MUTED,false);empty.setPadding(dp(25),dp(25),dp(25),dp(25));empty.setBackground(shape(WHITE,18,BORDER));c.addView(empty);setPage(root);return;
        }
        
        for(int i=0;i<topics.size();i++){
            final int index=i;int displayNumber=Curriculum.topicNumber(subject,grade,i);String itemType=Curriculum.usesSections(subject,grade)?"Розділ":"Тема";String name=topics.get(i);LinearLayout line=row();line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(dp(16),dp(12),dp(18),dp(12));line.setBackground(shape(WHITE,17,BORDER));line.setContentDescription(itemType+" "+displayNumber+". "+name);
            TextView number=text(String.format(java.util.Locale.ROOT,"%02d",displayNumber),17,accent(subject),true);number.setGravity(Gravity.CENTER);number.setBackground(shape(tint(subject),12,0));line.addView(number,new LinearLayout.LayoutParams(dp(52),dp(52)));
            LinearLayout detail=column();LinearLayout.LayoutParams detailP=new LinearLayout.LayoutParams(0,-2,1);detailP.leftMargin=dp(17);line.addView(detail,detailP);detail.addView(label(itemType.toUpperCase(java.util.Locale.forLanguageTag("uk"))+" "+displayNumber,10,MUTED));gap(detail,5);detail.addView(text(name,17,INK,true));
            TextView next=text("›",26,accent(subject),false);next.setGravity(Gravity.CENTER);line.addView(next,new LinearLayout.LayoutParams(dp(42),dp(52)));
            touch(line,()->{if(subject==Curriculum.Subject.CHEMISTRY&&grade==7&&index==0){screen=Screen.LESSON;render();}else if(subject==Curriculum.Subject.PHYSICS&&!PhysicsCurriculum.labIds(grade,index).isEmpty()){physicsTopicIndex=index;physicsFromTopic=true;physicsLabId="unified";screen=Screen.PHYSICS_LAB;render();}else Toast.makeText(this,itemType+" "+Curriculum.topicNumber(subject,grade,index)+" буде доступна згодом",Toast.LENGTH_SHORT).show();});c.addView(line,new LinearLayout.LayoutParams(-1,-2));gap(c,10);
        }
        setPage(root);
    }
    private void showLesson(){setPage(new ChemistryLesson(this,()->{screen=Screen.TOPICS;render();}));}
    private void showChemistrySandbox(){chemistrySandbox=new ChemistrySandbox(this,()->{screen=Screen.SANDBOX;render();});setPage(chemistrySandbox);}
    private void showPhysicsLab(){
        if(physicsLabId.equals("unified")){physicsWorkspace=new PhysicsWorkspace(this,new UnifiedLab(),()->{screen=physicsFromTopic?Screen.TOPICS:Screen.SANDBOX;render();});if(physicsFromTopic&&grade==9&&physicsTopicIndex==3)physicsWorkspace.startLightLesson();setPage(physicsWorkspace);return;}
        for(PhysicsLab lab:PhysicsRegistry.labs())if(lab.id().equals(physicsLabId)){
            physicsWorkspace=new PhysicsWorkspace(this,lab,()->{screen=Screen.PHYSICS_CATALOG;render();});setPage(physicsWorkspace);return;
        }
        screen=Screen.PHYSICS_CATALOG;showPhysicsCatalog();
    }
    private void showPhysicsCatalog(){
        LinearLayout[] ref=new LinearLayout[1];ScrollView root=base(ref);root.setBackgroundColor(Color.rgb(200,220,249));LinearLayout c=ref[0];
        c.addView(topBar(true,"Фізичні лабораторії",()->{screen=physicsFromTopic?Screen.TOPICS:Screen.SANDBOX;render();}));gap(c,16);
        String subtitle=physicsFromTopic?Curriculum.topics(Curriculum.Subject.PHYSICS,grade).get(physicsTopicIndex):"Оберіть лабораторію, вільний дослід або готову сцену.";
        c.addView(text(subtitle,16,MUTED,false));gap(c,16);
        int columns=Math.max(1,Math.min(3,(getResources().getConfiguration().screenWidthDp-40)/300));
        LinearLayout cards=null;int count=0;
        for(PhysicsLab lab:PhysicsRegistry.labs()){
            if(physicsFromTopic&&!PhysicsCurriculum.labIds(grade,physicsTopicIndex).contains(lab.id()))continue;
            if(count%columns==0){cards=row();cards.setBaselineAligned(false);c.addView(cards,new LinearLayout.LayoutParams(-1,-2));gap(c,10);}
            LinearLayout card=column();card.setPadding(dp(16),dp(16),dp(16),dp(16));card.setBackground(shape(BLUE,20,0));
            card.addView(new PhysicsLabIcon(this,lab.id()),new LinearLayout.LayoutParams(dp(48),dp(48)));
            card.addView(text(lab.title(),19,INK,true));gap(card,6);card.addView(text(lab.description(),16,MUTED,false));gap(card,10);
            TextView open=text("Відкрити лабораторію  ›",16,BLUE_DARK,true);open.setMinHeight(dp(48));open.setGravity(Gravity.CENTER_VERTICAL);card.addView(open);
            touch(card,()->{physicsLabId=lab.id();screen=Screen.PHYSICS_LAB;render();});
            LinearLayout.LayoutParams tile=new LinearLayout.LayoutParams(0,-2,1);if(count%columns>0)tile.leftMargin=dp(10);cards.addView(card,tile);count++;
        }
        if(cards!=null&&count%columns!=0)for(int i=count%columns;i<columns;i++)cards.addView(new SpaceView(this),new LinearLayout.LayoutParams(0,1,1));
        setPage(root);
    }
    private void showSandbox(){
        LinearLayout[] ref=new LinearLayout[1];ScrollView root=base(ref);root.setBackgroundColor(Color.TRANSPARENT);LinearLayout c=ref[0];c.addView(topBar(true,"Пісочниця",()->{screen=Screen.HOME;render();}));
        TextView intro=text("У пісочниці ти можеш перевіряти те, що тебе цікавить, або просто перевіряти ідеї.",compact()?34:40,INK,true);intro.setGravity(Gravity.CENTER);LinearLayout.LayoutParams introParams=new LinearLayout.LayoutParams(-1,-2);introParams.topMargin=dp(compact()?8:12);introParams.bottomMargin=dp(compact()?8:12);c.addView(intro,introParams);
        c.addView(new SpaceView(this),new LinearLayout.LayoutParams(1,0,1));
        LinearLayout cards=row();cards.setBaselineAligned(false);java.util.ArrayList<View> backgrounds=new java.util.ArrayList<>();Curriculum.Subject[] subjects=Curriculum.Subject.values();int height=Math.max(compact()?145:190,getResources().getConfiguration().screenHeightDp-(compact()?155:190));for(int i=0;i<subjects.length;i++){LinearLayout tile=subjectCard(subjects[i],true);backgrounds.add(tile);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(height),1);if(i>0)p.leftMargin=dp(14);cards.addView(tile,p);}c.addView(cards);FrameLayout page=new FrameLayout(this);page.addView(new ScienceBackground(backgrounds),new FrameLayout.LayoutParams(-1,-1));page.addView(root,new FrameLayout.LayoutParams(-1,-1));setPage(page);
    }
    private static final class SpaceView extends View {SpaceView(Activity a){super(a);}}
    /** Low-cost, local background animation; a fresh arrangement for each visit. */
    private final class ScienceBackground extends View {
        private static final int COUNT=27;
        private final float[] xs=new float[COUNT],ys=new float[COUNT],vx=new float[COUNT],vy=new float[COUNT],angles=new float[COUNT];
        private final int[] kinds=new int[COUNT], colors=new int[COUNT];
        private final int[] palette={Color.rgb(49,108,203),Color.rgb(221,80,76),Color.rgb(50,155,91),Color.rgb(176,126,34),Color.rgb(137,79,195)};
        private final String[] formulas={"H₂O","CO₂","F = ma","O₂","v = s/t","NaCl","DNA","E = mc²","pH","C₆H₁₂O₆"};
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path=new Path();
        private final long started=SystemClock.uptimeMillis();
        private long lastFrame;
        private boolean initialized;
        private final boolean[] entered=new boolean[COUNT];
        private final Bitmap[] symbols=new Bitmap[COUNT];
        private final int[][] pixels=new int[COUNT][];
        private final float[] halfWidth=new float[COUNT],halfHeight=new float[COUNT];
        private final List<View> cards;
        private Bitmap blurred; private Canvas blurCanvas; private int[] blurPixels,blurTemp;
        private final Paint bitmapPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final Path cardClip=new Path();
        ScienceBackground(List<View> cards){super(MainActivity.this);this.cards=cards;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);Random random=new Random();
            for(int i=0;i<COUNT;i++){xs[i]=random.nextFloat();ys[i]=random.nextFloat();vx[i]=(random.nextFloat()-.5f)*23.75f;vy[i]=(random.nextFloat()-.5f)*23.75f;angles[i]=random.nextFloat()*50f-25f;kinds[i]=i%6;colors[i]=palette[random.nextInt(palette.length)];
                symbols[i]=Bitmap.createBitmap(160,80,Bitmap.Config.ARGB_8888);symbols[i].setDensity(Bitmap.DENSITY_NONE);Canvas symbolCanvas=new Canvas(symbols[i]);symbolCanvas.translate(80,40);drawSymbol(symbolCanvas,i);
                pixels[i]=new int[160*80];symbols[i].getPixels(pixels[i],0,160,0,0,160,80);
                int minX=160,maxX=0,minY=80,maxY=0;for(int y=0;y<80;y++)for(int x=0;x<160;x++)if(Color.alpha(pixels[i][y*160+x])>32){minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);}
                halfWidth[i]=Math.max(80-minX,maxX-80)+2;halfHeight[i]=Math.max(40-minY,maxY-40)+2;
            }
        }
        private void drawSymbol(Canvas canvas,int i){
                paint.setColor(colors[i]);paint.setAlpha(170);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.7f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
                if(kinds[i]==0||kinds[i]==5){paint.setColor(Color.BLACK);paint.setStyle(Paint.Style.FILL);paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));paint.setTextSize(16f+(i%3)*2f);canvas.drawText(formulas[i%formulas.length],-20,6,paint);}
                else if(kinds[i]==1){path.reset();path.moveTo(-7,-20);path.lineTo(7,-20);path.moveTo(-4,-20);path.lineTo(-4,-7);path.lineTo(-15,10);path.quadTo(-18,16,-11,16);path.lineTo(11,16);path.quadTo(18,16,15,10);path.lineTo(4,-7);path.lineTo(4,-20);canvas.drawPath(path,paint);canvas.drawLine(-10,7,10,7,paint);canvas.drawCircle(2,2,2,paint);}
                else if(kinds[i]==2){canvas.drawOval(-18,-10,18,10,paint);canvas.drawCircle(-7,-2,2,paint);canvas.drawCircle(6,3,2.5f,paint);for(int j=-1;j<=1;j++){canvas.drawLine(j*10,-10,j*12,-15,paint);canvas.drawLine(j*10,10,j*12,15,paint);}}
                else if(kinds[i]==3){paint.setColor(Color.rgb(118,126,136));canvas.drawLine(-17,8,0,-5,paint);canvas.drawLine(0,-5,18,7,paint);canvas.drawLine(0,-5,6,-20,paint);paint.setStyle(Paint.Style.FILL);paint.setColor(Color.rgb(225,57,57));canvas.drawCircle(-17,8,5,paint);paint.setColor(Color.rgb(42,47,54));canvas.drawCircle(0,-5,5.5f,paint);paint.setColor(Color.WHITE);canvas.drawCircle(18,7,4.5f,paint);canvas.drawCircle(6,-20,4,paint);paint.setStyle(Paint.Style.STROKE);paint.setColor(Color.rgb(120,127,137));canvas.drawCircle(18,7,4.5f,paint);canvas.drawCircle(6,-20,4,paint);}
                else {canvas.drawOval(-20,-7,20,7,paint);canvas.save();canvas.rotate(60);canvas.drawOval(-20,-7,20,7,paint);canvas.rotate(60);canvas.drawOval(-20,-7,20,7,paint);canvas.restore();paint.setStyle(Paint.Style.FILL);canvas.drawCircle(0,0,3,paint);}
        }
        private boolean overlaps(int i,int j,float seconds){
            float ai=(float)Math.toRadians(angles[i]+seconds*(i%2==0?2f:-2f)),aj=(float)Math.toRadians(angles[j]+seconds*(j%2==0?2f:-2f));
            float ci=(float)Math.cos(ai),si=(float)Math.sin(ai),cj=(float)Math.cos(aj),sj=(float)Math.sin(aj);
            float wi=Math.abs(ci)*halfWidth[i]+Math.abs(si)*halfHeight[i],hi=Math.abs(si)*halfWidth[i]+Math.abs(ci)*halfHeight[i];
            float wj=Math.abs(cj)*halfWidth[j]+Math.abs(sj)*halfHeight[j],hj=Math.abs(sj)*halfWidth[j]+Math.abs(cj)*halfHeight[j];
            float left=Math.max(xs[i]-wi,xs[j]-wj),right=Math.min(xs[i]+wi,xs[j]+wj),top=Math.max(ys[i]-hi,ys[j]-hj),bottom=Math.min(ys[i]+hi,ys[j]+hj);
            if(left>right||top>bottom)return false;
            for(float y=top;y<=bottom;y+=1.5f)for(float x=left;x<=right;x+=1.5f){
                float dx=x-xs[i],dy=y-ys[i];int ix=(int)(80+dx*ci+dy*si),iy=(int)(40-dx*si+dy*ci);
                if(ix<0||ix>=160||iy<0||iy>=80||Color.alpha(pixels[i][iy*160+ix])<32)continue;
                dx=x-xs[j];dy=y-ys[j];int jx=(int)(80+dx*cj+dy*sj),jy=(int)(40-dx*sj+dy*cj);
                if(jx>=0&&jx<160&&jy>=0&&jy<80&&Color.alpha(pixels[j][jy*160+jx])>=32)return true;
            }return false;
        }
        private void drawObjects(Canvas canvas,float scale,float seconds,boolean animate){
            for(int i=0;i<COUNT;i++){
                if(animate&&seconds<i*3f/COUNT)continue;
                canvas.save();canvas.translate(xs[i]*scale,ys[i]*scale);canvas.rotate(angles[i]+seconds*(i%2==0?2f:-2f)*1f);canvas.scale(scale,scale);
                canvas.drawBitmap(symbols[i],-80,-40,bitmapPaint);canvas.restore();
            }
        }
        private void drawFrost(Canvas canvas,float scale,float seconds,boolean animate){
            int bw=Math.max(1,getWidth()/8),bh=Math.max(1,getHeight()/8);
            if(blurred==null||blurred.getWidth()!=bw||blurred.getHeight()!=bh){blurred=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);blurCanvas=new Canvas(blurred);blurPixels=new int[bw*bh];blurTemp=new int[bw*bh];}
            blurCanvas.drawColor(BG);blurCanvas.save();blurCanvas.scale((float)bw/getWidth(),(float)bh/getHeight());drawObjects(blurCanvas,scale,seconds,animate);blurCanvas.restore();
            blurred.getPixels(blurPixels,0,bw,0,0,bw,bh);
            for(int pass=0;pass<2;pass++){
                for(int y=0;y<bh;y++)for(int x=0;x<bw;x++){
                    int red=0,green=0,blue=0,n=0;
                    for(int k=-2;k<=2;k++){int xx=pass==0?Math.max(0,Math.min(bw-1,x+k)):x, yy=pass==1?Math.max(0,Math.min(bh-1,y+k)):y;int color=blurPixels[yy*bw+xx];red+=Color.red(color);green+=Color.green(color);blue+=Color.blue(color);n++;}
                    blurTemp[y*bw+x]=Color.rgb(red/n,green/n,blue/n);
                }int[] swap=blurPixels;blurPixels=blurTemp;blurTemp=swap;
            }
            blurred.setPixels(blurPixels,0,bw,0,0,bw,bh);
            int[] origin=new int[2],position=new int[2];getLocationInWindow(origin);
            for(View card:cards){if(card.getWidth()==0||!card.isShown())continue;card.getLocationInWindow(position);float x=position[0]-origin[0],y=position[1]-origin[1];
                cardClip.reset();cardClip.addRoundRect(x,y,x+card.getWidth(),y+card.getHeight(),dp(20),dp(20),Path.Direction.CW);
                canvas.save();canvas.clipPath(cardClip);canvas.drawBitmap(blurred,null,new Rect(0,0,getWidth(),getHeight()),bitmapPaint);canvas.restore();
            }
        }
        @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);canvas.drawColor(BG);
            long now=SystemClock.uptimeMillis();float seconds=(now-started)/1000f,scale=getResources().getDisplayMetrics().density;
            float width=getWidth()/scale,height=getHeight()/scale;if(width<=0||height<=0)return;
            boolean animate=Build.VERSION.SDK_INT<26||ValueAnimator.areAnimatorsEnabled();
            if(!initialized){for(int i=0;i<COUNT;i++){
                float px=xs[i],py=ys[i];int edge=i%4;
                if(!animate){xs[i]=px*width;ys[i]=py*height;entered[i]=true;}
                else if(edge==0){xs[i]=-halfWidth[i]-5;ys[i]=py*height;vx[i]=Math.max(8,Math.abs(vx[i]));}
                else if(edge==1){xs[i]=width+halfWidth[i]+5;ys[i]=py*height;vx[i]=-Math.max(8,Math.abs(vx[i]));}
                else if(edge==2){xs[i]=px*width;ys[i]=-halfHeight[i]-5;vy[i]=Math.max(8,Math.abs(vy[i]));}
                else{xs[i]=px*width;ys[i]=height+halfHeight[i]+5;vy[i]=-Math.max(8,Math.abs(vy[i]));}
            }initialized=true;lastFrame=now;}
            float dt=Math.min((now-lastFrame)/1000f,.1f);lastFrame=now;
            if(animate){
                for(int i=0;i<COUNT;i++){
                    if(seconds<i*3f/COUNT)continue;
                    xs[i]+=vx[i]*dt;ys[i]+=vy[i]*dt;
                    if(!entered[i]&&xs[i]>=0&&xs[i]<=width&&ys[i]>=0&&ys[i]<=height)entered[i]=true;
                    if(entered[i]){
                        if(xs[i]<0&&vx[i]<0||xs[i]>width&&vx[i]>0)vx[i]=-vx[i];
                        if(ys[i]<0&&vy[i]<0||ys[i]>height&&vy[i]>0)vy[i]=-vy[i];
                    }
                }
                for(int i=0;i<COUNT;i++)for(int j=i+1;j<COUNT;j++){
                    if(seconds<j*3f/COUNT||!overlaps(i,j,seconds))continue;
                    float dx=xs[j]-xs[i],dy=ys[j]-ys[i],dist=(float)Math.sqrt(dx*dx+dy*dy);if(dist<.01f){dx=1;dy=0;dist=1;}
                    float nx=dx/dist,ny=dy/dist,relative=(vx[j]-vx[i])*nx+(vy[j]-vy[i])*ny;
                    if(relative<0){vx[i]+=relative*nx;vy[i]+=relative*ny;vx[j]-=relative*nx;vy[j]-=relative*ny;}
                    xs[i]-=nx;ys[i]-=ny;xs[j]+=nx;ys[j]+=ny;
                }
            }
            drawObjects(canvas,scale,seconds,animate);drawFrost(canvas,scale,seconds,animate);
            if(isShown()&&animate)postInvalidateDelayed(45);
        }
    }
    /** Draw the supplied logo without its large white margins. */
    private final class LogoView extends View {
        private final Bitmap image=BitmapFactory.decodeResource(getResources(),R.drawable.naochno_logo);
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        LogoView(){super(MainActivity.this);paint.setColorFilter(new PorterDuffColorFilter(BG,PorterDuff.Mode.MULTIPLY));}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            if(image==null)return;
            Rect source=new Rect(80,490,1180,748);
            float width=Math.min(getWidth()*.82f,dp(680));
            float height=width*source.height()/source.width();
            if(height>getHeight()){height=getHeight();width=height*source.width()/source.height();}
            float x=(getWidth()-width)/2f, y=(getHeight()-height)/2f;
            canvas.drawBitmap(image,source,new RectF(x,y,x+width,y+height),paint);
        }
    }
    /** Hand-drawn vector line icons rendered entirely by Android Canvas. */
    private final class IconView extends View {
        private final int kind, color;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        IconView(int kind,int color){super(MainActivity.this);this.kind=kind;this.color=color;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas real){super.onDraw(real);Canvas canvas=real;canvas.save();canvas.scale(getWidth()/64f,getHeight()/64f);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.3f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            if(kind==0){canvas.drawOval(7,22,57,42,p);canvas.save();canvas.rotate(60,32,32);canvas.drawOval(7,22,57,42,p);canvas.rotate(60,32,32);canvas.drawOval(7,22,57,42,p);canvas.restore();p.setStyle(Paint.Style.FILL);canvas.drawCircle(32,32,3,p);}
            else if(kind==1){Path path=new Path();path.moveTo(25,10);path.lineTo(39,10);path.moveTo(28,10);path.lineTo(28,27);path.lineTo(15,48);path.quadTo(12,54,20,54);path.lineTo(44,54);path.quadTo(52,54,49,48);path.lineTo(36,27);path.lineTo(36,10);canvas.drawPath(path,p);canvas.drawLine(21,42,43,42,p);canvas.drawCircle(32,35,2,p);}
            else if(kind==2){Path leaf=new Path();leaf.moveTo(14,50);leaf.cubicTo(8,23,24,10,50,11);leaf.cubicTo(51,37,39,53,14,50);canvas.drawPath(leaf,p);canvas.drawLine(14,51,43,20,p);canvas.drawLine(25,39,21,28,p);canvas.drawLine(34,30,44,31,p);}
            else{canvas.drawRoundRect(10,13,54,54,8,8,p);canvas.drawLine(10,25,54,25,p);canvas.drawLine(21,38,43,38,p);canvas.drawLine(32,30,32,47,p);}canvas.restore();}
    }
}
