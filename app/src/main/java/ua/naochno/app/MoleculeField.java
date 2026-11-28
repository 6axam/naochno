package ua.naochno.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** Touch workspace with schematic molecular models and curated reactions. */
final class MoleculeField extends View {
    private static final int INK=Color.rgb(39,43,57), RED=Color.rgb(216,56,57), GREY=Color.rgb(112,118,125);
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Particle> particles=new ArrayList<>();
    private Particle moving, h1,h2,o2;
    private float grabX,grabY, downX,downY, density;
    private int stage=-1, reactionKind;
    private Particle salt,silver;
    private float anim=1f;
    private ReactionCatalog.Rule rule;
    private final List<Particle> reactants=new ArrayList<>();
    private static final class Particle {final String formula,name;float x,y;Particle(String f,String n,float x,float y){formula=f;name=n;this.x=x;this.y=y;}}
    MoleculeField(Context context){super(context);density=getResources().getDisplayMetrics().density;setFocusable(true);setContentDescription("Робоче поле хімічної пісочниці");}
    void add(String formula,String name){if(stage>=0)return;float w=Math.max(getWidth(),dp(300)),h=Math.max(getHeight(),dp(200));int i=particles.size();float x=Math.min(w-dp(75),w*.42f+(i%4)*dp(54));float y=Math.min(h-dp(75),h*.42f+(i/4%3)*dp(55));particles.add(new Particle(formula,name,x,y));invalidate();}
    private float dp(float n){return density*n;}
    private boolean balls(){return getContext().getSharedPreferences("appearance",0).getBoolean("molecule_balls",true);}
    @Override protected void onDraw(Canvas c){super.onDraw(c);if(stage>=0){drawReaction(c);return;}for(Particle particle:particles)drawParticle(c,particle);}
    private void text(Canvas c,String value,float x,float y,float size,int color){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD));p.setColor(color);p.setTextSize(dp(size));c.drawText(value,x,y-(p.ascent()+p.descent())/2,p);}
    private void atom(Canvas c,String symbol,float x,float y,float r){
        int color=symbol.equals("O")?RED:symbol.equals("H")?Color.rgb(239,241,244):symbol.equals("N")?Color.rgb(76,120,204):symbol.equals("Cl")?Color.rgb(82,170,112):GREY;
        if(balls()){
            p.setStyle(Paint.Style.FILL);p.setShader(new RadialGradient(x-r*.3f,y-r*.35f,r*1.5f,new int[]{Color.WHITE,color,Color.rgb(Math.round(Color.red(color)*.55f),Math.round(Color.green(color)*.55f),Math.round(Color.blue(color)*.55f))},null,Shader.TileMode.CLAMP));c.drawCircle(x,y,r,p);p.setShader(null);p.setColor(Color.argb(100,40,40,50));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));c.drawCircle(x,y,r,p);text(c,symbol,x,y,Math.max(11,r/density*.75f),symbol.equals("H")?INK:Color.WHITE);
        }else{text(c,symbol,x,y,Math.max(16,r/density),symbol.equals("O")?RED:INK);}
    }
    private void bond(Canvas c,float x1,float y1,float x2,float y2,float opacity){p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(dp(balls()?7:2.5f));p.setColor(Color.argb((int)(255*Math.max(0,Math.min(1,opacity))),126,132,140));c.drawLine(x1,y1,x2,y2,p);}
    private void drawParticle(Canvas c,Particle a){float r=dp(17),d=dp(26);String f=a.formula;
        if(f.equals("H₂O")){bond(c,a.x,a.y,a.x-d,a.y+d*.65f,1);bond(c,a.x,a.y,a.x+d,a.y+d*.65f,1);atom(c,"O",a.x,a.y,r*1.12f);atom(c,"H",a.x-d,a.y+d*.65f,r*.86f);atom(c,"H",a.x+d,a.y+d*.65f,r*.86f);}
        else if(f.equals("H₂")||f.equals("O₂")||f.equals("N₂")||f.equals("Cl₂")||f.equals("CO")){String left=f.equals("CO")?"C":f.substring(0,f.length()-1),right=f.equals("CO")?"O":left;if(f.equals("O₂")||f.equals("N₂")){bond(c,a.x-d*.65f,a.y-dp(4),a.x+d*.65f,a.y-dp(4),1);bond(c,a.x-d*.65f,a.y+dp(4),a.x+d*.65f,a.y+dp(4),1);if(f.equals("N₂"))bond(c,a.x-d*.65f,a.y,a.x+d*.65f,a.y,1);}else bond(c,a.x-d*.65f,a.y,a.x+d*.65f,a.y,1);atom(c,left,a.x-d*.65f,a.y,r);atom(c,right,a.x+d*.65f,a.y,r);}
        else if(f.equals("OH")){bond(c,a.x-d*.65f,a.y,a.x+d*.65f,a.y,1);atom(c,"O",a.x-d*.65f,a.y,r);atom(c,"H",a.x+d*.65f,a.y,r);}
        else if(f.equals("HCl")){bond(c,a.x-d*.65f,a.y,a.x+d*.65f,a.y,1);atom(c,"H",a.x-d*.65f,a.y,r);atom(c,"Cl",a.x+d*.65f,a.y,r);}
        else if(f.equals("CO₂")||f.equals("O₃")){String mid=f.equals("CO₂")?"C":"O";bond(c,a.x-d*1.4f,a.y,a.x+d*1.4f,a.y,1);atom(c,"O",a.x-d*1.4f,a.y,r);atom(c,mid,a.x,a.y,r);atom(c,"O",a.x+d*1.4f,a.y,r);}
        else if(f.matches("[A-Z][a-z]?"))atom(c,f,a.x,a.y,r*1.1f);
        else {p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(Color.rgb(246,242,240));c.drawRoundRect(a.x-dp(46),a.y-dp(25),a.x+dp(46),a.y+dp(25),dp(12),dp(12),p);text(c,f,a.x,a.y,19,INK);}
    }
    @Override public boolean onTouchEvent(MotionEvent e){float x=e.getX(),y=e.getY();switch(e.getActionMasked()){
        case MotionEvent.ACTION_DOWN:
            if(stage>=0){downX=x;downY=y;return true;}
            for(int i=particles.size()-1;i>=0;i--){Particle q=particles.get(i);if(Math.hypot(x-q.x,y-q.y)<dp(56)){moving=q;grabX=x-q.x;grabY=y-q.y;particles.remove(i);particles.add(q);return true;}}return true;
        case MotionEvent.ACTION_MOVE:if(moving!=null&&stage<0){moving.x=Math.max(dp(45),Math.min(getWidth()-dp(45),x-grabX));moving.y=Math.max(dp(45),Math.min(getHeight()-dp(45),y-grabY));invalidate();}return true;
        case MotionEvent.ACTION_UP:if(stage>=0){if(Math.hypot(x-downX,y-downY)<dp(18))advance();return true;}if(moving!=null){Particle dropped=moving;moving=null;checkNear(dropped);}return true;
        case MotionEvent.ACTION_CANCEL:moving=null;return true;default:return true;
    }}
    private void checkNear(Particle a){
        boolean nearby=false;
        for(Particle q:particles){if(q==a||Math.hypot(a.x-q.x,a.y-q.y)>=dp(110))continue;
            nearby=true;
            boolean water=(a.formula.equals("H₂")&&q.formula.equals("O₂"))||(a.formula.equals("O₂")&&q.formula.equals("H₂"));
            boolean precipitate=(a.formula.equals("NaCl")&&q.formula.equals("AgNO₃"))||(a.formula.equals("AgNO₃")&&q.formula.equals("NaCl"));
            if(water){h1=a.formula.equals("H₂")?a:q;o2=a.formula.equals("O₂")?a:q;startReaction();return;}
            if(precipitate){salt=a.formula.equals("NaCl")?a:q;silver=a.formula.equals("AgNO₃")?a:q;reactionKind=1;stage=0;animateStep();return;}
            ReactionCatalog.Rule found=ReactionCatalog.find(a.formula,q.formula);
            if(found!=null){startRule(found,a,q);return;}
        }
        if(nearby)android.widget.Toast.makeText(getContext(),"Для цієї пари реакцію ще не змодельовано",android.widget.Toast.LENGTH_SHORT).show();
    }
    private void startRule(ReactionCatalog.Rule found,Particle first,Particle second){
        rule=found;reactionKind=2;reactants.clear();reactants.add(first);reactants.add(second);
        addMissing(found.a,found.countA,first);addMissing(found.b,found.countB,second);
        stage=0;animateStep();
    }
    private void addMissing(String formula,int count,Particle near){
        int have=0;for(Particle part:reactants)if(part.formula.equals(formula))have++;
        for(Particle part:new ArrayList<>(particles)){if(have>=count)break;if(part.formula.equals(formula)&&!reactants.contains(part)){reactants.add(part);have++;}}
        while(have<count){Particle added=new Particle(formula,near.name,Math.max(dp(45),Math.min(getWidth()-dp(45),near.x+dp(25*have))),Math.max(dp(45),Math.min(getHeight()-dp(45),near.y+dp(40*have))));particles.add(added);reactants.add(added);have++;}
    }
    private void startReaction(){reactionKind=0;h2=null;for(Particle q:particles)if(q!=h1&&q.formula.equals("H₂")){h2=q;break;}if(h2==null){h2=new Particle("H₂","Водень",h1.x,h1.y+dp(70));particles.add(h2);}stage=0;animateStep();}
    private void advance(){if(anim<1)return;if(stage<2){stage++;animateStep();}else{if(reactionKind==0){particles.remove(h1);particles.remove(h2);particles.remove(o2);particles.add(new Particle("H₂O","Вода",getWidth()*.4f,getHeight()*.58f));particles.add(new Particle("H₂O","Вода",getWidth()*.65f,getHeight()*.58f));}else if(reactionKind==1){particles.remove(salt);particles.remove(silver);particles.add(new Particle("AgCl↓","Осад аргентум хлориду",getWidth()*.5f,getHeight()*.78f));particles.add(new Particle("Na⁺","Натрій-йон",getWidth()*.33f,getHeight()*.45f));particles.add(new Particle("NO₃⁻","Нітрат-йон",getWidth()*.68f,getHeight()*.45f));}else{particles.removeAll(reactants);int total=0;for(int n:rule.counts)total+=n;int n=0;for(int i=0;i<rule.products.length;i++)for(int j=0;j<rule.counts[i];j++){float x=getWidth()*(n+1f)/(total+1f);float y=rule.products[i].endsWith("↓")?getHeight()*.78f:getHeight()*.58f;particles.add(new Particle(rule.products[i],rule.names[i],x,y));n++;}}stage=-1;invalidate();}}
    private void animateStep(){anim=0;ValueAnimator a=ValueAnimator.ofFloat(0,1);a.setDuration(1000);a.addUpdateListener(v->{anim=(float)v.getAnimatedValue();invalidate();});a.start();}
    private float mix(float a,float b,float f){return a+(b-a)*f;}
    private String format(String formula,int count){return (count==1?"":Integer.toString(count))+formula;}
    private String equation(int n){
        if(reactionKind==2){String left=format(rule.a,rule.countA)+" + "+format(rule.b,rule.countB);if(n==0)return left;if(n==1)return left+"  →";StringBuilder out=new StringBuilder(left+"  →  ");for(int i=0;i<rule.products.length;i++){if(i>0)out.append(" + ");out.append(format(rule.products[i],rule.counts[i]));}return out.toString();}
        return reactionKind==0?(n==0?"2H₂ + O₂":n==1?"2H₂ + O₂  →":"2H₂ + O₂  →  2H₂O"):(n==0?"NaCl + AgNO₃":n==1?"NaCl + AgNO₃  →":"NaCl + AgNO₃  →  AgCl↓ + NaNO₃");
    }
    private float equationWidth(String value){p.setTypeface(android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD));p.setTextSize(dp(20));return Math.min(getWidth()-dp(28),p.measureText(value)+dp(32));}
    private void ion(Canvas c,String value,float x,float y){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);c.drawRoundRect(x-dp(38),y-dp(21),x+dp(38),y+dp(21),dp(12),dp(12),p);text(c,value,x,y,17,INK);}
    private void drawPrecipitate(Canvas c,float center,float cy,float sep){
        for(Particle q:particles)if(q!=salt&&q!=silver)drawParticle(c,q);
        float t=stage==0?anim:1,u=stage==0?0:stage==1?anim:1,fall=stage<2?0:anim;
        float naX=mix(salt.x,center-sep,t),naY=mix(salt.y,cy-dp(70),t);
        float clX=mix(mix(salt.x,center-sep*.65f,t),center-dp(27),u),clY=mix(salt.y,cy,t);
        float agX=mix(mix(silver.x,center+sep*.65f,t),center+dp(27),u),agY=mix(silver.y,cy,t);
        float noX=mix(silver.x,center+sep,t),noY=mix(silver.y,cy-dp(70),t);
        clY+=fall*dp(100);agY+=fall*dp(100);
        ion(c,"Na⁺",naX,naY);ion(c,"NO₃⁻",noX,noY);
        if(stage==2&&anim>.6f){ion(c,"AgCl↓",center,cy+fall*dp(100));}else{ion(c,"Cl⁻",clX,clY);ion(c,"Ag⁺",agX,agY);}
    }
    private boolean drawAtomicAssembly(Canvas c,float center,float cy){
        if(stage!=2||rule.products.length!=1||rule.counts[0]!=1)return false;
        String a=rule.a,b=rule.b;
        if(a.matches("[A-Z][a-z]?")&&b.matches("[A-Z][a-z]?")){
            float left=mix(center-dp(40),center-dp(17),anim),right=mix(center+dp(40),center+dp(17),anim),y=cy+dp(20);
            bond(c,left,y,right,y,anim);atom(c,a,left,y,dp(17));atom(c,b,right,y,dp(17));return true;
        }
        if(a.equals("H₂")&&b.equals("O")){
            float hydrogenX=reactants.get(0).formula.equals("H₂")?center-dp(40):center+dp(40), oxygenX=2*center-hydrogenX;
            float oX=mix(oxygenX,center,anim),oY=mix(cy+dp(20),cy-dp(10),anim);
            float h1X=mix(hydrogenX-dp(17),center-dp(26),anim),h1Y=mix(cy+dp(20),cy+dp(15),anim);
            float h2X=mix(hydrogenX+dp(17),center+dp(26),anim),h2Y=mix(cy+dp(20),cy+dp(15),anim);
            if(a.equals("H₂"))bond(c,h1X,h1Y,h2X,h2Y,1-anim);
            bond(c,oX,oY,h1X,h1Y,anim);bond(c,oX,oY,h2X,h2Y,anim);
            atom(c,"O",oX,oY,dp(19));atom(c,"H",h1X,h1Y,dp(15));atom(c,"H",h2X,h2Y,dp(15));return true;
        }
        return false;
    }
    private void drawRule(Canvas c,float center,float cy){
        for(Particle part:particles)if(!reactants.contains(part))drawParticle(c,part);
        if(drawAtomicAssembly(c,center,cy))return;
        float t=stage==0?anim:1f;int count=reactants.size();
        if(stage<2||anim<.5f){for(int i=0;i<count;i++){
            Particle part=reactants.get(i);float targetX=center+(i-(count-1)/2f)*dp(80);float targetY=cy+(stage==1?anim*dp(20):0);
            Particle visual=new Particle(part.formula,part.name,mix(part.x,targetX,t),mix(part.y,targetY,t));
            c.save();if(stage==2)c.saveLayerAlpha(0,0,getWidth(),getHeight(),(int)(255*(1-anim*2)));drawParticle(c,visual);if(stage==2)c.restore();c.restore();
        }}
        if(stage==2&&anim>=.5f){int total=0;for(int n:rule.counts)total+=n;int n=0;for(int i=0;i<rule.products.length;i++)for(int j=0;j<rule.counts[i];j++){
            float x=getWidth()*(n+1f)/(total+1f), y=rule.products[i].endsWith("↓")?mix(cy,getHeight()*.78f,(anim-.5f)*2):cy;
            c.saveLayerAlpha(0,0,getWidth(),getHeight(),(int)(255*(anim-.5f)*2));drawParticle(c,new Particle(rule.products[i],rule.names[i],x,y));c.restore();n++;
        }}
    }
    private void drawReaction(Canvas c){float w=getWidth(),h=getHeight(),center=w*.5f,cy=h*.56f,d=dp(24),sep=Math.min(w*.18f,dp(150));
        String equation=equation(stage);float end=equationWidth(equation),start=stage==0?end:equationWidth(equation(stage-1)),banner=mix(start,end,anim);
        p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);c.drawRoundRect(center-banner/2,dp(12),center+banner/2,dp(54),dp(12),dp(12),p);
        if(stage==0||anim>.45f)text(c,equation,center,dp(33),20,INK);else text(c,equation(stage-1),center,dp(33),20,INK);
        String msg=reactionKind==2?rule.condition+" · натисніть на поле":reactionKind==0?(stage==0?"Спрощена модель: запалювання · натисніть на поле":stage==1?"Зв’язки H–H та O=O умовно розриваються":"Атоми утворюють зв’язки O–H · натисніть на поле"):(stage==0?"Водні розчини: йони розходяться · натисніть на поле":stage==1?"Ag⁺ і Cl⁻ зближуються · натисніть на поле":"AgCl випадає в осад · натисніть на поле");
        text(c,msg,center,dp(73),12,INK);
        if(reactionKind==1){drawPrecipitate(c,center,cy,sep);return;}
        if(reactionKind==2){drawRule(c,center,cy);return;}
        for(Particle q:particles)if(q!=h1&&q!=h2&&q!=o2)drawParticle(c,q);
        float t=stage==0?0:stage==1?anim:1, u=stage<2?0:anim;
        float[] ax={center-sep-d,center-sep+d,center-d,center+d,center+sep-d,center+sep+d};
        float[] ay={cy,cy,cy,cy,cy,cy};
        float[] sx={center-sep-d,center-sep+d,center-d,center+d,center+sep-d,center+sep+d};
        float[] sy={cy+dp(35),cy-dp(35),cy,cy,cy-dp(35),cy+dp(35)};
        float[] fx={center-sep-d,center-sep+d,center-sep,center+sep,center+sep-d,center+sep+d};
        float[] fy={cy+dp(25),cy+dp(25),cy-dp(10),cy-dp(10),cy+dp(25),cy+dp(25)};
        float[] x=new float[6],y=new float[6];float[] ox={h1.x-d,h1.x+d,o2.x-d,o2.x+d,h2.x-d,h2.x+d};float[] oy={h1.y,h1.y,o2.y,o2.y,h2.y,h2.y};
        for(int i=0;i<6;i++){x[i]=stage==0?mix(ox[i],ax[i],anim):mix(mix(ax[i],sx[i],t),fx[i],u);y[i]=stage==0?mix(oy[i],ay[i],anim):mix(mix(ay[i],sy[i],t),fy[i],u);}
        if(t<1){bond(c,x[0],y[0],x[1],y[1],1-t);bond(c,x[2],y[2]-dp(4),x[3],y[3]-dp(4),1-t);bond(c,x[2],y[2]+dp(4),x[3],y[3]+dp(4),1-t);bond(c,x[4],y[4],x[5],y[5],1-t);}
        if(u>0){bond(c,x[2],y[2],x[0],y[0],u);bond(c,x[2],y[2],x[1],y[1],u);bond(c,x[3],y[3],x[4],y[4],u);bond(c,x[3],y[3],x[5],y[5],u);}
        for(int i=0;i<6;i++)atom(c,i==2||i==3?"O":"H",x[i],y[i],dp(i==2||i==3?19:15));
    }
}
