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
    private Particle moving;
    private float grabX,grabY, downX,downY, density;
    private int stage=-1;
    private float anim=1f;
    private ReactionCatalog.Rule rule;
    private int addedForBalance;
    private final List<Particle> reactants=new ArrayList<>();
    private final List<AtomTrack> tracks=new ArrayList<>();
    private final List<AtomGroup> inputGroups=new ArrayList<>(), outputGroups=new ArrayList<>();
    private static final class AtomTrack {final String element;final float sx,sy,tx,ty;AtomTrack(String e,float sx,float sy,float tx,float ty){element=e;this.sx=sx;this.sy=sy;this.tx=tx;this.ty=ty;}}
    private static final class AtomGroup {final String formula;final float x,y;final List<Integer> indices=new ArrayList<>();AtomGroup(String f,float x,float y){formula=f;this.x=x;this.y=y;}}
    private static final class Particle {final String formula,name;float x,y;Particle(String f,String n,float x,float y){formula=f;name=n;this.x=x;this.y=y;}}
    MoleculeField(Context context){super(context);density=getResources().getDisplayMetrics().density;setFocusable(true);setContentDescription("Робоче поле хімічної пісочниці");}
    void add(String formula,String name){if(stage>=0)return;float w=Math.max(getWidth(),dp(300)),h=Math.max(getHeight(),dp(200));int i=particles.size();float x=Math.min(w-dp(75),w*.42f+(i%4)*dp(54));float y=Math.min(h-dp(75),h*.42f+(i/4%3)*dp(55));particles.add(new Particle(formula,name,x,y));invalidate();}
    private float dp(float n){return density*n;}
    private boolean balls(){return getContext().getSharedPreferences("appearance",0).getBoolean("molecule_balls",true);}
    @Override protected void onDraw(Canvas c){super.onDraw(c);if(stage>=0){drawReaction(c);return;}for(Particle particle:particles)drawParticle(c,particle);}
    private void text(Canvas c,String value,float x,float y,float size,int color){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD));p.setColor(color);p.setTextSize(dp(size));float width=p.measureText(value);if(width>getWidth()-dp(32))p.setTextSize(dp(size)*(getWidth()-dp(32))/width);c.drawText(value,x,y-(p.ascent()+p.descent())/2,p);}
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
        else if(f.equals("CO₂")||f.equals("O₃")){String mid=f.equals("CO₂")?"C":"O";float bend=f.equals("O₃")?d*.5f:0;bond(c,a.x-d*1.4f,a.y+bend,a.x,a.y,1);bond(c,a.x,a.y,a.x+d*1.4f,a.y+bend,1);if(f.equals("CO₂")){bond(c,a.x-d*1.4f,a.y-dp(4),a.x+d*1.4f,a.y-dp(4),1);bond(c,a.x-d*1.4f,a.y+dp(4),a.x+d*1.4f,a.y+dp(4),1);}atom(c,"O",a.x-d*1.4f,a.y+bend,r);atom(c,mid,a.x,a.y,r);atom(c,"O",a.x+d*1.4f,a.y+bend,r);}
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
            ReactionCatalog.Rule found=ReactionCatalog.find(a.formula,q.formula);
            if(found!=null){startRule(found,a,q);return;}
        }
        if(nearby)android.widget.Toast.makeText(getContext(),"Для цієї пари реакцію ще не змодельовано",android.widget.Toast.LENGTH_SHORT).show();
    }
    private void startRule(ReactionCatalog.Rule found,Particle first,Particle second){
        rule=found;addedForBalance=0;reactants.clear();reactants.add(first);reactants.add(second);
        addMissing(found.a,found.countA,first);addMissing(found.b,found.countB,second);
        prepareTracks();stage=0;animateStep();
    }
    private void addMissing(String formula,int count,Particle near){
        int have=0;for(Particle part:reactants)if(ReactionCatalog.formulaKey(part.formula).equals(formula))have++;
        for(Particle part:new ArrayList<>(particles)){if(have>=count)break;if(ReactionCatalog.formulaKey(part.formula).equals(formula)&&!reactants.contains(part)&&Math.hypot(part.x-near.x,part.y-near.y)<dp(200)){reactants.add(part);have++;}}
        while(have<count){String name=formula;for(Particle existing:reactants)if(ReactionCatalog.formulaKey(existing.formula).equals(formula)){name=existing.name;break;}Particle added=new Particle(formula,name,Math.max(dp(45),Math.min(getWidth()-dp(45),near.x+dp(25*have))),Math.max(dp(45),Math.min(getHeight()-dp(45),near.y+dp(40*have))));particles.add(added);reactants.add(added);addedForBalance++;have++;}
    }
    private void advance(){
        if(anim<1)return;
        if(stage<2){stage++;animateStep();return;}
        particles.removeAll(reactants);int n=0;
        for(int i=0;i<rule.products.length;i++)for(int j=0;j<rule.counts[i];j++){AtomGroup group=outputGroups.get(n++);particles.add(new Particle(rule.products[i],rule.names[i],group.x,group.y));}
        stage=-1;invalidate();
    }
    private void animateStep(){anim=0;ValueAnimator a=ValueAnimator.ofFloat(0,1);a.setDuration(1000);a.addUpdateListener(v->{anim=(float)v.getAnimatedValue();invalidate();});a.start();}
    private float mix(float a,float b,float f){return a+(b-a)*f;}
    private String format(String formula,int count){return (count==1?"":Integer.toString(count))+formula;}
    private String equation(int n){
        String left=format(rule.a,rule.countA)+" + "+format(rule.b,rule.countB);if(n==0)return left;if(n==1)return left+"  →";
        StringBuilder out=new StringBuilder(left+"  →  ");for(int i=0;i<rule.products.length;i++){if(i>0)out.append(" + ");out.append(format(rule.products[i],rule.counts[i]));}return out.toString();
    }
    private float equationWidth(String value){p.setTypeface(android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD));p.setTextSize(dp(20));return Math.min(getWidth()-dp(28),p.measureText(value)+dp(32));}
    private float[] groupCenter(int index,int total,boolean product,String formula){
        int columns=Math.max(1,Math.min(total,(int)(getWidth()/dp(155))));int rows=(total+columns-1)/columns;
        int row=index/columns,col=index%columns,itemsInRow=Math.min(columns,total-row*columns);
        float x=getWidth()*(col+1f)/(itemsInRow+1f);float spacing=Math.min(dp(105),getHeight()*.3f/Math.max(1,rows-1));
        float y=getHeight()*.56f+(row-(rows-1)/2f)*spacing;if(product&&formula.endsWith("↓"))y=Math.min(getHeight()-dp(58),y+dp(70));return new float[]{x,y};
    }
    private float[] offset(String formula,List<String> atoms,int index){
        formula=ReactionCatalog.formulaKey(formula);int count=atoms.size();
        if(count==1)return new float[]{0,0};
        if(formula.equals("H₂O")&&count==3){if(index==2)return new float[]{0,-dp(10)};return new float[]{index==0?-dp(22):dp(22),dp(13)};}
        if((formula.equals("CO₂")||formula.equals("SO₂"))&&count==3){if(index==0)return new float[]{0,formula.equals("SO₂")?-dp(8):0};return new float[]{index==1?-dp(28):dp(28),formula.equals("SO₂")?dp(12):0};}
        if(formula.equals("O₃")&&count==3)return new float[]{(index-1)*dp(25),index==1?-dp(12):dp(7)};
        if(count==2)return new float[]{index==0?-dp(18):dp(18),0};
        int columns=Math.min(4,count),row=index/columns,col=index%columns,rows=(count+columns-1)/columns;
        int inRow=Math.min(columns,count-row*columns);return new float[]{(col-(inRow-1)/2f)*dp(28),(row-(rows-1)/2f)*dp(28)};
    }
    private void prepareTracks(){
        tracks.clear();inputGroups.clear();outputGroups.clear();
        java.util.Map<String,java.util.ArrayDeque<Integer>> available=new java.util.HashMap<>();
        for(int i=0;i<reactants.size();i++){
            Particle part=reactants.get(i);float[] center=groupCenter(i,reactants.size(),false,part.formula);AtomGroup group=new AtomGroup(part.formula,center[0],center[1]);inputGroups.add(group);
            List<String> atoms=ChemicalFormula.atoms(part.formula);for(int j=0;j<atoms.size();j++){float[] d=offset(part.formula,atoms,j);int idx=tracks.size();tracks.add(new AtomTrack(atoms.get(j),center[0]+d[0],center[1]+d[1],0,0));group.indices.add(idx);java.util.ArrayDeque<Integer> queue=available.get(atoms.get(j));if(queue==null){queue=new java.util.ArrayDeque<>();available.put(atoms.get(j),queue);}queue.add(idx);}
        }
        int total=0;for(int count:rule.counts)total+=count;int n=0;
        List<List<String>> outputAtoms=new ArrayList<>();
        for(int i=0;i<rule.products.length;i++)for(int j=0;j<rule.counts[i];j++){
            String f=rule.products[i];float[] center=groupCenter(n++,total,true,f);AtomGroup group=new AtomGroup(f,center[0],center[1]);outputGroups.add(group);
            List<String> atoms=ChemicalFormula.atoms(f);outputAtoms.add(atoms);for(int k=0;k<atoms.size();k++)group.indices.add(-1);
        }
        // Preserve unchanged polyatomic groups before matching the remaining atoms.
        String[][] motifs={{"S","O","O","O","O"},{"N","O","O","O"},{"C","O","O","O"},{"O","H"}};
        for(String[] motif:motifs)for(int g=0;g<outputGroups.size();g++){
            AtomGroup output=outputGroups.get(g);List<String> atoms=outputAtoms.get(g);
            for(int target=0;target+motif.length<=atoms.size();target++){
                boolean matches=true;for(int z=0;z<motif.length;z++)if(output.indices.get(target+z)!=-1||!atoms.get(target+z).equals(motif[z])){matches=false;break;}if(!matches)continue;
                boolean placed=false;
                for(AtomGroup input:inputGroups){
                    for(int source=0;source+motif.length<=input.indices.size();source++){
                        boolean valid=true;for(int z=0;z<motif.length;z++){int id=input.indices.get(source+z);AtomTrack track=tracks.get(id);java.util.ArrayDeque<Integer> queue=available.get(track.element);if(!track.element.equals(motif[z])||queue==null||!queue.contains(id)){valid=false;break;}}if(!valid)continue;
                        for(int z=0;z<motif.length;z++){
                            int id=input.indices.get(source+z);AtomTrack old=tracks.get(id);available.get(old.element).remove(Integer.valueOf(id));float[] d=offset(output.formula,atoms,target+z);tracks.set(id,new AtomTrack(old.element,old.sx,old.sy,output.x+d[0],output.y+d[1]));output.indices.set(target+z,id);
                        }
                        placed=true;break;
                    }if(placed)break;
                }
                if(placed)target+=motif.length-1;
            }
        }
        for(int g=0;g<outputGroups.size();g++){
            AtomGroup group=outputGroups.get(g);List<String> atoms=outputAtoms.get(g);
            for(int k=0;k<atoms.size();k++)if(group.indices.get(k)==-1){java.util.ArrayDeque<Integer> queue=available.get(atoms.get(k));if(queue==null||queue.isEmpty())throw new IllegalStateException("Unbalanced equation");int idx=queue.removeFirst();AtomTrack old=tracks.get(idx);float[] d=offset(group.formula,atoms,k);tracks.set(idx,new AtomTrack(old.element,old.sx,old.sy,group.x+d[0],group.y+d[1]));group.indices.set(k,idx);}
        }
        for(java.util.ArrayDeque<Integer> queue:available.values())if(!queue.isEmpty())throw new IllegalStateException("Unbalanced equation");
    }
    private void groupBonds(Canvas c,AtomGroup group,float t,float opacity){
        String f=group.formula.replace("↑","").replace("↓","");int n=group.indices.size();
        if(n==2&&(f.equals("H₂")||f.equals("O₂")||f.equals("N₂")||f.equals("Cl₂")||f.equals("CO")||f.equals("HCl")||f.equals("OH"))){int order=(f.equals("O₂")?2:f.equals("N₂")||f.equals("CO")?3:1);connectOrder(c,group.indices.get(0),group.indices.get(1),t,opacity,order);}
        else if(n==3&&f.equals("H₂O")){connect(c,group.indices.get(0),group.indices.get(2),t,opacity);connect(c,group.indices.get(1),group.indices.get(2),t,opacity);}
        else if(n==3&&(f.equals("CO₂")||f.equals("SO₂"))){connectOrder(c,group.indices.get(0),group.indices.get(1),t,opacity,2);connectOrder(c,group.indices.get(0),group.indices.get(2),t,opacity,2);}
        else if(n==3&&f.equals("O₃")){connect(c,group.indices.get(0),group.indices.get(1),t,opacity);connect(c,group.indices.get(1),group.indices.get(2),t,opacity);}
    }
    private void connectOrder(Canvas c,int a,int b,float progress,float opacity,int order){
        AtomTrack x=tracks.get(a),y=tracks.get(b);float x1=mix(x.sx,x.tx,progress),y1=mix(x.sy,x.ty,progress),x2=mix(y.sx,y.tx,progress),y2=mix(y.sy,y.ty,progress);
        float dx=x2-x1,dy=y2-y1,length=(float)Math.hypot(dx,dy);if(length<1)return;
        for(int i=0;i<order;i++){float shift=(i-(order-1)/2f)*dp(7),ox=-dy/length*shift,oy=dx/length*shift;bond(c,x1+ox,y1+oy,x2+ox,y2+oy,opacity);}
    }
    private void connect(Canvas c,int a,int b,float progress,float opacity){AtomTrack x=tracks.get(a),y=tracks.get(b);bond(c,mix(x.sx,x.tx,progress),mix(x.sy,x.ty,progress),mix(y.sx,y.tx,progress),mix(y.sy,y.ty,progress),opacity);}
    private void drawRule(Canvas c,float center,float cy){
        for(Particle part:particles)if(!reactants.contains(part))drawParticle(c,part);
        if(stage==0){for(int i=0;i<reactants.size();i++){Particle part=reactants.get(i);AtomGroup target=inputGroups.get(i);drawParticle(c,new Particle(part.formula,part.name,mix(part.x,target.x,anim),mix(part.y,target.y,anim)));}return;}
        float progress=stage==1?0:anim;
        if(stage==1&&anim<1){int alpha=(int)(255*(1-anim));c.saveLayerAlpha(0,0,getWidth(),getHeight(),alpha);for(int i=0;i<reactants.size();i++){Particle part=reactants.get(i);AtomGroup group=inputGroups.get(i);drawParticle(c,new Particle(part.formula,part.name,group.x,group.y));}c.restore();}
        c.saveLayerAlpha(0,0,getWidth(),getHeight(),stage==1?(int)(255*anim):255);
        if(stage==1||progress<1)for(AtomGroup group:inputGroups)groupBonds(c,group,progress,stage==1?1:1-progress);
        if(stage==2)for(AtomGroup group:outputGroups)groupBonds(c,group,progress,progress);
        for(AtomTrack item:tracks)atom(c,item.element,mix(item.sx,item.tx,progress),mix(item.sy,item.ty,progress),dp(13));
        List<AtomGroup> labels=stage==1||progress<.5f?inputGroups:outputGroups;
        for(AtomGroup group:labels)text(c,group.formula,group.x,group.y+dp(55),13,INK);
        c.restore();
    }
    private void drawReaction(Canvas c){
        float center=getWidth()*.5f,cy=getHeight()*.56f;
        String current=equation(stage);float end=equationWidth(current),start=stage==0?end:equationWidth(equation(stage-1)),banner=mix(start,end,anim);
        p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);c.drawRoundRect(center-banner/2,dp(12),center+banner/2,dp(54),dp(12),dp(12),p);
        if(stage==0||anim>.45f)text(c,current,center,dp(33),20,INK);else text(c,equation(stage-1),center,dp(33),20,INK);
        String msg=stage==0?rule.condition:stage==1?"Умовна схема: склад і кількість атомів":"Умовне перегрупування атомів · натисніть на поле";
        text(c,msg,center,dp(73),12,INK);
        if(stage==0&&addedForBalance>0)text(c,"Для рівняння додано частинок: "+addedForBalance,center,dp(91),11,INK);
        drawRule(c,center,cy);
    }
}
