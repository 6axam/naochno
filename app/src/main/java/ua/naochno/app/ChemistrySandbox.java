package ua.naochno.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.EditText;
import android.text.TextWatcher;
import android.text.Editable;

/** Chemistry workspace and searchable library. */
final class ChemistrySandbox extends FrameLayout {
    private static final int BG=Color.rgb(249,249,247), INK=Color.rgb(39,43,57), MUTED=Color.rgb(119,125,143), ROSE=Color.rgb(250,235,231), ACCENT=Color.rgb(162,102,94);
    private final FrameLayout drawer;
    private final LinearLayout tabs, items;
    private final View toggle;
    private final MoleculeField field;
    private EditText search;
    private boolean open;
    private int selectedTab;
    private final String[] categories={"Елементи","Молекули","Сполуки"};
    private final String[][][] entries={
        {{"H","Гідроген"},{"O","Оксиген"},{"C","Карбон"},{"N","Нітроген"},{"S","Сульфур"},{"Na","Натрій"},{"Mg","Магній"},{"Al","Алюміній"},{"Fe","Ферум"},{"Cu","Купрум"},{"Cl","Хлор"},{"Ca","Кальцій"},{"Zn","Цинк"},{"Ag","Аргентум"}},
        {{"H₂","Водень"},{"O₂","Кисень"},{"N₂","Азот"},{"Cl₂","Хлор"},{"O₃","Озон"}},
        {{"H₂O","Вода"},{"CO₂","Карбон(IV) оксид"},{"CO","Карбон(II) оксид"},{"NaCl","Натрій хлорид"},{"AgNO₃","Аргентум нітрат"},{"HCl","Гідроген хлорид"},{"H₂SO₄","Сульфатна кислота"},{"NaOH","Натрій гідроксид"},{"CaCO₃","Кальцій карбонат"},{"CuSO₄","Купрум(II) сульфат"},{"Fe₂O₃","Ферум(III) оксид"},{"CuO","Купрум(II) оксид"},{"MgO","Магній оксид"},{"Ca(OH)₂","Кальцій гідроксид"},{"Na₂CO₃","Натрій карбонат"},{"MgSO₄","Магній сульфат"},{"ZnSO₄","Цинк сульфат"}}
    };
    ChemistrySandbox(Context context,Runnable exit){super(context);setBackgroundColor(BG);
        LinearLayout base=new LinearLayout(context);base.setOrientation(LinearLayout.VERTICAL);base.setPadding(dp(20),dp(14),dp(20),dp(14));addView(base,new LayoutParams(-1,-1));
        LinearLayout header=new LinearLayout(context);header.setGravity(Gravity.CENTER_VERTICAL);base.addView(header,new LinearLayout.LayoutParams(-1,dp(48)));
        toggle=new SearchButton(context);toggle.setBackground(shape(ROSE,14));toggle.setContentDescription("Відкрити список речовин");toggle.setOnClickListener(v->toggle());header.addView(toggle,new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView back=button("‹",30,Color.WHITE);back.setContentDescription("Назад до вибору предмета");back.setOnClickListener(v->exit.run());LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(dp(48),dp(48));bp.leftMargin=dp(8);header.addView(back,bp);
        TextView title=text("Хімічна пісочниця",20,INK,true);LinearLayout.LayoutParams titleP=new LinearLayout.LayoutParams(0,-2,1);titleP.leftMargin=dp(14);header.addView(title,titleP);
        field=new MoleculeField(context);LinearLayout.LayoutParams fieldP=new LinearLayout.LayoutParams(-1,0,1);fieldP.topMargin=dp(14);field.setBackground(shape(ROSE,20));base.addView(field,fieldP);
        drawer=new FrameLayout(context);drawer.setVisibility(View.INVISIBLE);drawer.setBackground(shape(Color.rgb(246,242,240),20));drawer.setElevation(dp(8));
        int width=Math.min(dp(380),(int)(getResources().getDisplayMetrics().widthPixels*.55f));LayoutParams dpn=new LayoutParams(width,-1,Gravity.LEFT|Gravity.TOP);dpn.topMargin=dp(76);dpn.leftMargin=dp(20);dpn.bottomMargin=dp(14);addView(drawer,dpn);
        LinearLayout panel=new LinearLayout(context);panel.setPadding(dp(12),dp(12),dp(12),dp(12));panel.setOrientation(LinearLayout.VERTICAL);drawer.addView(panel,new LayoutParams(-1,-1));
        search=new EditText(context);search.setSingleLine(true);search.setTextSize(15);search.setHint("Пошук за назвою або формулою");search.setPadding(dp(12),0,dp(12),0);search.setBackground(shape(Color.WHITE,12));panel.addView(search,new LinearLayout.LayoutParams(-1,dp(42)));
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){showTab(selectedTab);}public void afterTextChanged(Editable s){}});
        tabs=new LinearLayout(context);tabs.setGravity(Gravity.CENTER_VERTICAL);panel.addView(tabs,new LinearLayout.LayoutParams(-1,dp(42)));
        ScrollView scroll=new ScrollView(context);scroll.setFillViewport(false);scroll.setClipToPadding(false);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,0,1);sp.topMargin=dp(8);panel.addView(scroll,sp);
        items=new LinearLayout(context);items.setOrientation(LinearLayout.VERTICAL);scroll.addView(items,new ScrollView.LayoutParams(-1,-2));showTab(0);
    }
    private static final class SearchButton extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        SearchButton(Context context){super(context);setClickable(true);setFocusable(true);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float scale=Math.min(getWidth(),getHeight())/48f;float cx=getWidth()/2f-2*scale,cy=getHeight()/2f-2*scale;paint.setColor(INK);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2.4f*scale);paint.setStrokeCap(Paint.Cap.ROUND);c.drawCircle(cx,cy,7*scale,paint);c.drawLine(cx+5*scale,cy+5*scale,cx+11*scale,cy+11*scale,paint);}
    }
    private int dp(float n){return (int)(getResources().getDisplayMetrics().density*n+.5f);}
    private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String value,float size,int color,boolean bold){TextView t=new TextView(getContext());t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));return t;}
    private TextView button(String value,float size,int color){TextView t=text(value,size,INK,true);t.setGravity(Gravity.CENTER);t.setBackground(shape(color,14));t.setClickable(true);t.setFocusable(true);return t;}
    private void toggle(){
        open=!open;drawer.animate().cancel();toggle.setContentDescription(open?"Закрити список речовин":"Відкрити список речовин");
        if(open){drawer.setVisibility(View.VISIBLE);drawer.setTranslationX(drawer.getWidth()>0?-drawer.getWidth():-dp(300));drawer.animate().translationX(0).setDuration(220).start();}
        else{drawer.animate().translationX(-drawer.getWidth()).setDuration(180).setListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator a){if(!open)drawer.setVisibility(View.INVISIBLE);drawer.animate().setListener(null);}}).start();}
    }
    boolean closePanel(){if(open){toggle();return true;}return false;}
    private void showTab(int tab){
        selectedTab=tab;tabs.removeAllViews();items.removeAllViews();
        for(int i=0;i<categories.length;i++){final int index=i;TextView chip=button(categories[i],12,i==selectedTab?Color.WHITE:Color.TRANSPARENT);chip.setTextColor(i==selectedTab?ACCENT:MUTED);chip.setContentDescription(categories[i]+(i==selectedTab?", обрано":""));chip.setOnClickListener(v->showTab(index));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(40),1);if(i>0)p.leftMargin=dp(3);tabs.addView(chip,p);}
        String query=search.getText().toString().trim().toLowerCase(java.util.Locale.ROOT).replace('₂','2').replace('₃','3').replace('₄','4');
        for(String[][] group:(query.isEmpty()?new String[][][]{entries[tab]}:entries))for(String[] item:group){
            String hay=(item[0]+" "+item[1]).toLowerCase(java.util.Locale.ROOT).replace('₂','2').replace('₃','3').replace('₄','4');if(!hay.contains(query))continue;
            LinearLayout itemRow=new LinearLayout(getContext());itemRow.setGravity(Gravity.CENTER_VERTICAL);itemRow.setPadding(dp(12),dp(8),dp(12),dp(8));itemRow.setBackground(shape(Color.WHITE,13));itemRow.setClickable(true);itemRow.setFocusable(true);itemRow.setContentDescription(item[1]+", "+item[0]);
            TextView formula=text(item[0],18,ACCENT,true);formula.setGravity(Gravity.CENTER);itemRow.addView(formula,new LinearLayout.LayoutParams(dp(70),dp(42)));
            TextView name=text(item[1],14,INK,true);LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,-2,1);np.leftMargin=dp(8);itemRow.addView(name,np);
            itemRow.setOnClickListener(v->{field.add(item[0],item[1]);android.view.inputmethod.InputMethodManager im=(android.view.inputmethod.InputMethodManager)getContext().getSystemService(Context.INPUT_METHOD_SERVICE);if(im!=null)im.hideSoftInputFromWindow(search.getWindowToken(),0);search.clearFocus();toggle();});
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(58));p.bottomMargin=dp(7);items.addView(itemRow,p);
        }
    }
}
