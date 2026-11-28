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
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Workspace for atoms, identified substances, virtual assembly and curated equations. */
final class MoleculeField extends View {
    private static final int INK=Color.rgb(39,43,57), RED=Color.rgb(216,56,57), GREY=Color.rgb(112,118,125);
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Particle> particles=new ArrayList<>(),reactants=new ArrayList<>();
    private final List<AtomTrack> tracks=new ArrayList<>();
    private final List<AtomGroup> inputs=new ArrayList<>(),outputs=new ArrayList<>();
    private final float density;
    private Particle moving;
    private float grabX,grabY,downX,downY,anim=1;
    private boolean clearPressed;
    private int stage=-1;
    private ChemistryDatabase.Reaction reaction;
    private Map<String,String> phaseMarks=Collections.emptyMap();
    private boolean assembling; private float assemblyProgress; private Particle assemblyFirst,assemblySecond;
    private static final class Particle {
        final String atom; final ChemistryDatabase.Substance substance; final List<String> atoms; final String phase; float x,y;
        Particle(String atom,ChemistryDatabase.Substance substance,List<String> atoms,float x,float y){this(atom,substance,atoms,x,y,"");}
        Particle(String atom,ChemistryDatabase.Substance substance,List<String> atoms,float x,float y,String phase){this.atom=atom;this.substance=substance;this.atoms=atoms;this.x=x;this.y=y;this.phase=phase;}
        String formula(){return substance==null?atom:pretty(substance.formula)+phase;}
        String name(){return substance==null?atom:substance.nameUk;}
    }
    private static final class AtomTrack {final String element;final float sx,sy,tx,ty;AtomTrack(String e,float x,float y,float a,float b){element=e;sx=x;sy=y;tx=a;ty=b;}}
    private static final class AtomGroup {final ChemistryDatabase.Substance substance;final float x,y;final List<Integer> indices=new ArrayList<>();AtomGroup(ChemistryDatabase.Substance s,float x,float y){substance=s;this.x=x;this.y=y;}}
    MoleculeField(Context context){super(context);density=getResources().getDisplayMetrics().density;setFocusable(true);setContentDescription("Робоче поле хімічної пісочниці");}
    private float dp(float n){return density*n;}
    private boolean balls(){return getContext().getSharedPreferences("appearance",0).getBoolean("molecule_balls",true);}
    private static String pretty(String value){StringBuilder out=new StringBuilder();boolean coefficient=true;for(char c:value.toCharArray()){if(c>='0'&&c<='9'&&!coefficient)out.append((char)('₀'+c-'0'));else out.append(c);if(c=='·')coefficient=true;else if(Character.isLetter(c)||c==')')coefficient=false;}return out.toString();}
    private float positionX(int i){float width=Math.max(getWidth(),dp(300));int cols=Math.max(1,(int)((width-dp(140))/dp(90)));return Math.min(width-dp(55),dp(70)+(i%cols)*dp(90));}
    private float positionY(int i){float width=Math.max(getWidth(),dp(300)),height=Math.max(getHeight(),dp(200));int cols=Math.max(1,(int)((width-dp(140))/dp(90)));return Math.min(height-dp(55),dp(100)+(i/cols)*dp(95));}
    void add(String symbol,String name){addAt(symbol,name,positionX(particles.size()),positionY(particles.size()));}
    void add(ChemistryDatabase.Substance substance){addAt(substance,positionX(particles.size()),positionY(particles.size()));}
    void addAt(String symbol,String name,float x,float y){if(stage>=0||assembling)return;particles.add(new Particle(symbol,null,Collections.singletonList(symbol),clampX(x),clampY(y)));invalidate();}
    void addAt(ChemistryDatabase.Substance substance,float x,float y){if(stage>=0||assembling||substance==null)return;particles.add(new Particle(null,substance,substance.atomSymbols(),clampX(x),clampY(y)));invalidate();}
    private float clampX(float x){return Math.max(dp(45),Math.min(Math.max(dp(45),getWidth()-dp(45)),x));}
    private float clampY(float y){return Math.max(dp(45),Math.min(Math.max(dp(45),getHeight()-dp(45)),y));}
    Map<String,Integer> assemblyComposition(){Map<String,Integer> counts=new HashMap<>();if(stage>=0||assembling)return counts;for(Particle part:particles)for(String symbol:part.atoms){Integer n=counts.get(symbol);counts.put(symbol,n==null?1:n+1);}return counts;}
    boolean assemble(ChemistryDatabase.Substance substance){
        if(stage>=0||assembling||substance==null||!substance.atoms.equals(assemblyComposition()))return false;
        float x=0,y=0;int count=0;for(Particle part:particles){x+=part.x;y+=part.y;count++;}
        if(count==0)return false;particles.clear();particles.add(new Particle(null,substance,substance.atomSymbols(),clampX(x/count),clampY(y/count)));invalidate();return true;
    }
    void clearAll(){if(stage>=0||assembling){Toast.makeText(getContext(),"Завершіть показ реакції",Toast.LENGTH_SHORT).show();return;}particles.clear();invalidate();}
    void runReaction(){if(stage>=0||assembling)return;List<Particle> all=new ArrayList<>();for(Particle part:particles)if(chemicalIdentity(part)!=null)all.add(part);if(!startMatching(all))Toast.makeText(getContext(),"Немає рівняння для цього набору та кількості речовин",Toast.LENGTH_LONG).show();}
    private ChemistryDatabase.Substance chemicalIdentity(Particle part){return part.substance!=null?part.substance:ChemistryDatabase.get().substance(part.atom);}
    private Map<String,Integer> quantities(List<Particle> values){Map<String,Integer> result=new HashMap<>();for(Particle part:values){ChemistryDatabase.Substance substance=chemicalIdentity(part);if(substance!=null){String id=substance.id;Integer count=result.get(id);result.put(id,count==null?1:count+1);}}return result;}
    private boolean startMatching(List<Particle> candidates){
        if(candidates.isEmpty())return false;List<ChemistryDatabase.Reaction> matches=ChemistryDatabase.get().matchReactants(quantities(candidates));if(matches.isEmpty())return false;
        reaction=matches.get(0);phaseMarks=ReactionMetadata.marks(reaction);reactants.clear();
        for(Particle part:candidates){ChemistryDatabase.Substance substance=chemicalIdentity(part);if(part.substance==null){Particle normalized=new Particle(null,substance,substance.atomSymbols(),part.x,part.y);int index=particles.indexOf(part);particles.set(index,normalized);reactants.add(normalized);}else reactants.add(part);}
        prepareTracks();stage=0;animateStep();return true;
    }
    private void checkNear(Particle moved){
        List<Particle> neighbors=new ArrayList<>();for(Particle part:particles)if(chemicalIdentity(part)!=null&&Math.hypot(part.x-moved.x,part.y-moved.y)<dp(135))neighbors.add(part);
        if(chemicalIdentity(moved)!=null&&neighbors.size()>1&&startMatching(neighbors))return;
        // A pair containing a free atom can be joined only as a labeled virtual assembly.
        for(Particle other:particles){if(other==moved||Math.hypot(other.x-moved.x,other.y-moved.y)>=dp(110)||(moved.atom==null&&other.atom==null))continue;
            Map<String,Integer> composition=new HashMap<>();for(String element:moved.atoms){Integer n=composition.get(element);composition.put(element,n==null?1:n+1);}for(String element:other.atoms){Integer n=composition.get(element);composition.put(element,n==null?1:n+1);}
            List<ChemistryDatabase.Substance> candidates=ChemistryDatabase.get().matchComposition(composition);
            if(candidates.size()==1){animateAssembly(moved,other,candidates.get(0));return;}
            if(candidates.size()>1){Toast.makeText(getContext(),"Є ізомери: оберіть речовину через «Утворити»",Toast.LENGTH_LONG).show();return;}
        }
        if(chemicalIdentity(moved)!=null&&neighbors.size()>1)Toast.makeText(getContext(),"Для цієї кількості речовин рівняння не знайдено",Toast.LENGTH_SHORT).show();
    }
    private void animateAssembly(Particle first,Particle second,ChemistryDatabase.Substance result){
        assembling=true;assemblyFirst=first;assemblySecond=second;assemblyProgress=0;ValueAnimator animation=ValueAnimator.ofFloat(0,1);animation.setDuration(650);
        animation.addUpdateListener(v->{assemblyProgress=(float)v.getAnimatedValue();invalidate();});
        animation.addListener(new android.animation.AnimatorListenerAdapter(){@Override public void onAnimationEnd(android.animation.Animator ignored){float x=(first.x+second.x)/2,y=(first.y+second.y)/2;particles.remove(first);particles.remove(second);particles.add(new Particle(null,result,result.atomSymbols(),clampX(x),clampY(y)));assembling=false;invalidate();}});animation.start();
    }
    @Override public boolean onTouchEvent(MotionEvent e){float x=e.getX(),y=e.getY();switch(e.getActionMasked()){
        case MotionEvent.ACTION_DOWN:downX=x;downY=y;if(stage>=0||assembling)return true;if(!particles.isEmpty()&&x>getWidth()-dp(94)&&y<dp(45)){clearPressed=true;return true;}for(int i=particles.size()-1;i>=0;i--){Particle q=particles.get(i);if(Math.hypot(x-q.x,y-q.y)<dp(55)){moving=q;grabX=x-q.x;grabY=y-q.y;particles.remove(i);particles.add(q);break;}}return true;
        case MotionEvent.ACTION_MOVE:if(moving!=null&&stage<0){moving.x=clampX(x-grabX);moving.y=clampY(y-grabY);invalidate();}return true;
        case MotionEvent.ACTION_UP:if(assembling)return true;if(clearPressed){clearPressed=false;if(x>getWidth()-dp(94)&&y<dp(45))clearAll();return true;}if(stage>=0){if(Math.hypot(x-downX,y-downY)<dp(18))advance();return true;}if(moving!=null){Particle item=moving;moving=null;if(Math.hypot(x-downX,y-downY)>dp(8))checkNear(item);}return true;
        case MotionEvent.ACTION_CANCEL:moving=null;clearPressed=false;return true;default:return true;
    }}
    @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);if(stage>=0){drawReaction(canvas);return;}if(assembling){for(Particle part:particles)if(part!=assemblyFirst&&part!=assemblySecond)drawParticle(canvas,part);float x=(assemblyFirst.x+assemblySecond.x)/2,y=(assemblyFirst.y+assemblySecond.y)/2;drawParticle(canvas,new Particle(assemblyFirst.atom,assemblyFirst.substance,assemblyFirst.atoms,mix(assemblyFirst.x,x,assemblyProgress),mix(assemblyFirst.y,y,assemblyProgress)));drawParticle(canvas,new Particle(assemblySecond.atom,assemblySecond.substance,assemblySecond.atoms,mix(assemblySecond.x,x,assemblyProgress),mix(assemblySecond.y,y,assemblyProgress)));text(canvas,"Віртуальна збірка · це не хімічна реакція",getWidth()/2f,dp(24),12,INK);return;}for(Particle part:particles)drawParticle(canvas,part);if(!particles.isEmpty())text(canvas,"Очистити",getWidth()-dp(52),dp(24),12,INK);}
    private void text(Canvas c,String value,float x,float y,float size,int color){paint.setShader(null);paint.setStyle(Paint.Style.FILL);paint.setTextAlign(Paint.Align.CENTER);paint.setTypeface(android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD));paint.setColor(color);paint.setTextSize(dp(size));float width=paint.measureText(value);if(width>getWidth()-dp(32))paint.setTextSize(dp(size)*(getWidth()-dp(32))/width);c.drawText(value,x,y-(paint.ascent()+paint.descent())/2,paint);}
    private void atom(Canvas c,String symbol,float x,float y,float radius){int color=symbol.equals("O")?RED:symbol.equals("H")?Color.rgb(239,241,244):symbol.equals("N")?Color.rgb(76,120,204):symbol.equals("Cl")?Color.rgb(82,170,112):GREY;
        if(balls()){paint.setStyle(Paint.Style.FILL);paint.setShader(new RadialGradient(x-radius*.3f,y-radius*.35f,radius*1.5f,new int[]{Color.WHITE,color,Color.rgb(Math.round(Color.red(color)*.55f),Math.round(Color.green(color)*.55f),Math.round(Color.blue(color)*.55f))},null,Shader.TileMode.CLAMP));c.drawCircle(x,y,radius,paint);paint.setShader(null);paint.setColor(Color.argb(100,40,40,50));paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1));c.drawCircle(x,y,radius,paint);text(c,symbol,x,y,Math.max(8,radius/density*.8f),symbol.equals("H")?INK:Color.WHITE);}
        else text(c,symbol,x,y,Math.max(11,radius/density),symbol.equals("O")?RED:INK);
    }
    private void bond(Canvas c,float x1,float y1,float x2,float y2,float alpha){paint.setShader(null);paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeWidth(dp(balls()?4:2));paint.setColor(Color.argb((int)(255*Math.max(0,Math.min(1,alpha))),126,132,140));c.drawLine(x1,y1,x2,y2,paint);}
    private void multipleBond(Canvas c,float x1,float y1,float x2,float y2,int order,float opacity){float dx=x2-x1,dy=y2-y1,len=(float)Math.hypot(dx,dy);if(len<1)return;for(int i=0;i<order;i++){float shift=(i-(order-1)/2f)*dp(5),ox=-dy/len*shift,oy=dx/len*shift;bond(c,x1+ox,y1+oy,x2+ox,y2+oy,opacity);}}
    private float[] atomOffset(List<String> atoms,int index,float spacing){int count=atoms.size();if(count==1)return new float[]{0,0};int columns=Math.min(count,Math.max(2,(int)Math.ceil(Math.sqrt(count*1.5))));int row=index/columns,col=index%columns,rows=(count+columns-1)/columns;int inRow=Math.min(columns,count-row*columns);return new float[]{(col-(inRow-1)/2f)*spacing,(row-(rows-1)/2f)*spacing};}
    private float[] moleculeOffset(ChemistryDatabase.Substance substance,List<String> atoms,int index,float spacing){
        String id=substance.id;
        if(id.equals("H2O")&&atoms.size()==3){String symbol=atoms.get(index);if(symbol.equals("O"))return new float[]{0,-dp(10)};int hydrogen=0;for(int i=0;i<index;i++)if(atoms.get(i).equals("H"))hydrogen++;return new float[]{hydrogen==0?-dp(22):dp(22),dp(13)};}
        return atomOffset(atoms,index,spacing);
    }
    private void drawParticle(Canvas c,Particle part){int count=part.atoms.size();if(part.atom!=null){atom(c,part.atom,part.x,part.y,dp(18));return;}
        float size=count>20?6.5f:count>8?9f:count>3?11f:15f,spacing=dp(size*2.25f);
        // Formula units are shown as atom groups, not as invented molecular bonds.
        if(count==3&&"H2O".equals(part.substance.id)){
            float d=dp(24);bond(c,part.x,part.y-dp(6),part.x-d,part.y+dp(12),1);bond(c,part.x,part.y-dp(6),part.x+d,part.y+dp(12),1);atom(c,"O",part.x,part.y-dp(6),dp(17));atom(c,"H",part.x-d,part.y+dp(12),dp(13));atom(c,"H",part.x+d,part.y+dp(12),dp(13));
        }else if(count==2&&(part.substance.id.equals("H2")||part.substance.id.equals("O2")||part.substance.id.equals("N2")||part.substance.id.equals("Cl2")||part.substance.id.equals("HCl")||part.substance.id.equals("CO"))){int order=part.substance.id.equals("O2")?2:(part.substance.id.equals("N2")||part.substance.id.equals("CO"))?3:1;multipleBond(c,part.x-spacing/2,part.y,part.x+spacing/2,part.y,order,1);atom(c,part.atoms.get(0),part.x-spacing/2,part.y,dp(size));atom(c,part.atoms.get(1),part.x+spacing/2,part.y,dp(size));}
        else if(part.substance.id.equals("CO2")||part.substance.id.equals("O3")){
            boolean ozone=part.substance.id.equals("O3");float dx=dp(30),bend=ozone?dp(11):0;multipleBond(c,part.x-dx,part.y+bend,part.x,part.y,ozone?1:2,1);multipleBond(c,part.x,part.y,part.x+dx,part.y+bend,ozone?1:2,1);atom(c,"O",part.x-dx,part.y+bend,dp(14));atom(c,ozone?"O":"C",part.x,part.y,dp(14));atom(c,"O",part.x+dx,part.y+bend,dp(14));
        }
        else for(int i=0;i<count;i++){float[] off=atomOffset(part.atoms,i,spacing);atom(c,part.atoms.get(i),part.x+off[0],part.y+off[1],dp(size));}
        float rows=(float)Math.ceil(count/(double)Math.max(2,(int)Math.ceil(Math.sqrt(count*1.5))));float labelY=part.y+Math.max(dp(34),rows*spacing*.5f+dp(12));
        text(c,part.formula(),part.x,labelY,13,INK);text(c,part.name(),part.x,labelY+dp(15),10,INK);
    }
    private void advance(){if(anim<1)return;if(stage<2){stage++;animateStep();return;}particles.removeAll(reactants);int index=0;for(ChemistryDatabase.Term term:reaction.products)for(int i=0;i<term.coefficient;i++){AtomGroup group=outputs.get(index++);particles.add(new Particle(null,term.substance,term.substance.atomSymbols(),group.x,group.y,phaseMarks.containsKey(term.substanceId)?phaseMarks.get(term.substanceId):""));}stage=-1;invalidate();}
    private void animateStep(){anim=0;ValueAnimator a=ValueAnimator.ofFloat(0,1);a.setDuration(900);a.addUpdateListener(v->{anim=(float)v.getAnimatedValue();invalidate();});a.start();}
    private float mix(float a,float b,float t){return a+(b-a)*t;}
    private float[] groupCenter(int index,int total,boolean product){int columns=Math.max(1,Math.min(total,(int)(getWidth()/dp(120))));int rows=(total+columns-1)/columns;int row=index/columns,col=index%columns,inRow=Math.min(columns,total-row*columns);float x=getWidth()*(col+1f)/(inRow+1f);float spacing=Math.min(dp(110),getHeight()*.46f/Math.max(1,rows-1));return new float[]{x,getHeight()*.57f+(row-(rows-1)/2f)*spacing};}
    private void prepareTracks(){
        tracks.clear();inputs.clear();outputs.clear();Map<String,java.util.ArrayDeque<Integer>> available=new HashMap<>();
        for(int i=0;i<reactants.size();i++){Particle part=reactants.get(i);float[] center=groupCenter(i,reactants.size(),false);AtomGroup group=new AtomGroup(part.substance,center[0],center[1]);inputs.add(group);
            for(int j=0;j<part.atoms.size();j++){String element=part.atoms.get(j);float[] off=moleculeOffset(part.substance,part.atoms,j,dp(22));int id=tracks.size();tracks.add(new AtomTrack(element,group.x+off[0],group.y+off[1],0,0));group.indices.add(id);java.util.ArrayDeque<Integer> q=available.get(element);if(q==null){q=new java.util.ArrayDeque<>();available.put(element,q);}q.add(id);}}
        int total=0;for(ChemistryDatabase.Term term:reaction.products)total+=term.coefficient;int position=0;
        for(ChemistryDatabase.Term term:reaction.products)for(int i=0;i<term.coefficient;i++){float[] center=groupCenter(position++,total,true);if("↓".equals(phaseMarks.get(term.substanceId)))center[1]=Math.min(getHeight()-dp(65),center[1]+dp(70));AtomGroup group=new AtomGroup(term.substance,center[0],center[1]);outputs.add(group);List<String> atoms=term.substance.atomSymbols();for(int j=0;j<atoms.size();j++){java.util.ArrayDeque<Integer> q=available.get(atoms.get(j));if(q==null||q.isEmpty())throw new IllegalStateException("Unbalanced reaction "+reaction.id);int id=q.removeFirst();AtomTrack previous=tracks.get(id);float[] off=moleculeOffset(term.substance,atoms,j,dp(22));tracks.set(id,new AtomTrack(previous.element,previous.sx,previous.sy,group.x+off[0],group.y+off[1]));group.indices.add(id);}}
        for(java.util.ArrayDeque<Integer> q:available.values())if(!q.isEmpty())throw new IllegalStateException("Unbalanced reaction "+reaction.id);
    }
    private String equation(int state){StringBuilder result=new StringBuilder();for(ChemistryDatabase.Term term:reaction.reactants){if(result.length()>0)result.append(" + ");if(term.coefficient>1)result.append(term.coefficient);result.append(pretty(term.substance.formula));}if(state==0)return result.toString();result.append(" →");if(state==1)return result.toString();for(int i=0;i<reaction.products.size();i++){ChemistryDatabase.Term t=reaction.products.get(i);if(i>0)result.append(" +");result.append(' ');if(t.coefficient>1)result.append(t.coefficient);result.append(pretty(t.substance.formula));if(phaseMarks.containsKey(t.substanceId))result.append(phaseMarks.get(t.substanceId));}return result.toString();}
    private float equationWidth(String value){paint.setTypeface(android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD));paint.setTextSize(dp(20));return Math.min(getWidth()-dp(28),paint.measureText(value)+dp(32));}
    private void groupBonds(Canvas c,AtomGroup group,float progress,float alpha){
        String id=group.substance.id;int n=group.indices.size();
        if(n==2&&(id.equals("H2")||id.equals("O2")||id.equals("N2")||id.equals("Cl2")||id.equals("HCl"))){int order=id.equals("O2")?2:id.equals("N2")?3:1;drawTrackBond(c,group.indices.get(0),group.indices.get(1),progress,alpha,order);}
        if(id.equals("H2O")&&n==3){int oxygen=-1;List<Integer> hydrogen=new ArrayList<>();for(int i:group.indices)if(tracks.get(i).element.equals("O"))oxygen=i;else if(tracks.get(i).element.equals("H"))hydrogen.add(i);if(oxygen>=0)for(int h:hydrogen)drawTrackBond(c,oxygen,h,progress,alpha,1);}
    }
    private void drawTrackBond(Canvas c,int first,int second,float progress,float alpha,int order){AtomTrack a=tracks.get(first),b=tracks.get(second);float x1=mix(a.sx,a.tx,progress),y1=mix(a.sy,a.ty,progress),x2=mix(b.sx,b.tx,progress),y2=mix(b.sy,b.ty,progress);float dx=x2-x1,dy=y2-y1,length=(float)Math.hypot(dx,dy);if(length<1)return;for(int i=0;i<order;i++){float shift=(i-(order-1)/2f)*dp(5),ox=-dy/length*shift,oy=dx/length*shift;bond(c,x1+ox,y1+oy,x2+ox,y2+oy,alpha);}}
    private void drawReaction(Canvas c){float center=getWidth()*.5f;String eq=equation(stage);float end=equationWidth(eq),start=stage==0?end:equationWidth(equation(stage-1)),width=mix(start,end,anim);paint.setShader(null);paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);c.drawRoundRect(center-width/2,dp(12),center+width/2,dp(54),dp(12),dp(12),paint);text(c,stage==0||anim>.45f?eq:equation(stage-1),center,dp(33),20,INK);
        text(c,stage==0?(reaction.type.equals("legacy")?reaction.noteUk:reaction.noteUk+" · умови не задані"):stage==1?"Умовна модель: склад і кількість атомів":"Умовне перегрупування атомів · натисніть на поле",center,dp(73),12,INK);
        for(Particle part:particles)if(!reactants.contains(part))drawParticle(c,part);
        if(stage==0){for(int i=0;i<reactants.size();i++){Particle original=reactants.get(i);AtomGroup to=inputs.get(i);drawParticle(c,new Particle(null,original.substance,original.atoms,mix(original.x,to.x,anim),mix(original.y,to.y,anim)));}return;}
        float progress=stage==1?0:anim;if(stage==1&&anim<1){c.saveLayerAlpha(0,0,getWidth(),getHeight(),(int)(255*(1-anim)));for(int i=0;i<reactants.size();i++){Particle p=reactants.get(i);AtomGroup g=inputs.get(i);drawParticle(c,new Particle(null,p.substance,p.atoms,g.x,g.y));}c.restore();}
        c.saveLayerAlpha(0,0,getWidth(),getHeight(),stage==1?(int)(255*anim):255);if(stage==1||progress<1)for(AtomGroup g:inputs)groupBonds(c,g,progress,stage==1?1:1-progress);if(stage==2)for(AtomGroup g:outputs)groupBonds(c,g,progress,progress);for(AtomTrack a:tracks)atom(c,a.element,mix(a.sx,a.tx,progress),mix(a.sy,a.ty,progress),dp(10));List<AtomGroup> labels=stage==1||progress<.5f?inputs:outputs;for(AtomGroup group:labels)text(c,pretty(group.substance.formula)+(labels==outputs&&phaseMarks.containsKey(group.substance.id)?phaseMarks.get(group.substance.id):""),group.x,group.y+dp(55),12,INK);c.restore();
    }
}
