package ua.naochno.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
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
    private final Shader warmGlow=new RadialGradient(0,0,1,new int[]{0xfffffff0,0xfff1b430,Color.TRANSPARENT},null,Shader.TileMode.CLAMP);
    private final Shader coolGlow=new RadialGradient(0,0,1,new int[]{0xfff0ffff,0xff50b0eb,Color.TRANSPARENT},null,Shader.TileMode.CLAMP);
    private final List<Particle> particles=new ArrayList<>(),reactants=new ArrayList<>();
    private final List<AtomTrack> tracks=new ArrayList<>();
    private final List<AtomGroup> inputs=new ArrayList<>(),outputs=new ArrayList<>();
    private final float density;
    private Particle moving;
    private float grabX,grabY,downX,downY,anim=1;
    private final SandboxViewport viewport=new SandboxViewport(.15f,3f);
    private float sceneScale=1;
    private final ScaleGestureDetector zoomDetector;
    private boolean panning,ignoreSingle,trashPressed,destroying;
    private float lastX,lastY,shatterProgress;
    private long lastTrashTap;
    private final List<Spark> sparks=new ArrayList<>();
    private static final class Spark {final String element;final float x,y,vx,vy;Spark(String e,float x,float y,float vx,float vy){element=e;this.x=x;this.y=y;this.vx=vx;this.vy=vy;}}
    private int stage=-1;
    private ChemistryDatabase.Reaction reaction;
    private Map<String,String> phaseMarks=Collections.emptyMap();
    private String reactionConditions="";
    private boolean assembling; private float assemblyProgress; private Particle assemblyFirst,assemblySecond;
    private static final class Particle {
        final String atom; final ChemistryDatabase.Substance substance; final List<String> atoms; final String phase; float x,y;
        Particle(String atom,ChemistryDatabase.Substance substance,List<String> atoms,float x,float y){this(atom,substance,atoms,x,y,"");}
        Particle(String atom,ChemistryDatabase.Substance substance,List<String> atoms,float x,float y,String phase){this.atom=atom;this.substance=substance;this.atoms=atoms;this.x=x;this.y=y;this.phase=phase;}
        String formula(){return substance==null?atom:pretty(substance.formula)+phase;}
        String name(){return substance==null?atom:substance.nameUk;}
    }
    private static final class AtomTrack {final String element;final float sx,sy,tx,ty;float arcX,arcY,phaseShift,cx,cy,dx,dy,angle,px,py,ratio=1;AtomTrack(String e,float x,float y,float a,float b){element=e;sx=x;sy=y;tx=a;ty=b;}}
    private static final class AtomGroup {final ChemistryDatabase.Substance substance;final float x,y;final List<Integer> indices=new ArrayList<>();ReactionGeometry geometry;AtomGroup(ChemistryDatabase.Substance s,float x,float y){substance=s;this.x=x;this.y=y;}}
    MoleculeField(Context context){super(context);density=getResources().getDisplayMetrics().density;setFocusable(true);setContentDescription("Робоче поле хімічної пісочниці");
        zoomDetector=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScaleBegin(ScaleGestureDetector d){if(stage>=0||assembling||destroying)return false;moving=null;panning=false;ignoreSingle=true;return true;}
            @Override public boolean onScale(ScaleGestureDetector d){viewport.zoomAround(d.getScaleFactor(),d.getFocusX(),d.getFocusY());invalidate();return true;}
        });
    }
    private float dp(float n){return density*n;}
    private boolean balls(){return getContext().getSharedPreferences("appearance",0).getBoolean("molecule_balls",true);}
    private static String pretty(String value){StringBuilder out=new StringBuilder();boolean coefficient=true;for(char c:value.toCharArray()){if(c>='0'&&c<='9'&&!coefficient)out.append((char)('₀'+c-'0'));else out.append(c);if(c=='·')coefficient=true;else if(Character.isLetter(c)||c==')')coefficient=false;}return out.toString();}
    private float positionX(int i){float width=Math.max(getWidth(),dp(300));int cols=Math.max(1,(int)((width-dp(220))/dp(210)));return Math.min(width-dp(55),dp(110)+(i%cols)*dp(210));}
    private float positionY(int i){float width=Math.max(getWidth(),dp(300)),height=Math.max(getHeight(),dp(200));int cols=Math.max(1,(int)((width-dp(220))/dp(210)));return Math.min(height-dp(55),dp(125)+(i/cols)*dp(205));}
    void add(String symbol,String name){addAt(symbol,name,positionX(particles.size()),positionY(particles.size()));}
    void add(ChemistryDatabase.Substance substance){addAt(substance,positionX(particles.size()),positionY(particles.size()));}
    void addAt(String symbol,String name,float x,float y){if(stage>=0||assembling||destroying)return;particles.add(new Particle(symbol,null,Collections.singletonList(symbol),viewport.screenToWorldX(x),viewport.screenToWorldY(y)));invalidate();}
    void addAt(ChemistryDatabase.Substance substance,float x,float y){if(stage>=0||assembling||destroying||substance==null)return;particles.add(new Particle(null,substance,substance.atomSymbols(),viewport.screenToWorldX(x),viewport.screenToWorldY(y)));invalidate();}
    private float clampX(float x){return x;}
    private float clampY(float y){return y;}
    Map<String,Integer> assemblyComposition(){Map<String,Integer> counts=new HashMap<>();if(stage>=0||assembling||destroying)return counts;for(Particle part:particles)for(String symbol:part.atoms){Integer n=counts.get(symbol);counts.put(symbol,n==null?1:n+1);}return counts;}
    boolean assemble(ChemistryDatabase.Substance substance){
        if(stage>=0||assembling||destroying||substance==null||!substance.atoms.equals(assemblyComposition()))return false;
        float x=0,y=0;int count=0;for(Particle part:particles){x+=part.x;y+=part.y;count++;}
        if(count==0)return false;particles.clear();particles.add(new Particle(null,substance,substance.atomSymbols(),clampX(x/count),clampY(y/count)));invalidate();return true;
    }
    void clearAll(){if(stage>=0||assembling||destroying){Toast.makeText(getContext(),"Завершіть показ реакції",Toast.LENGTH_SHORT).show();return;}particles.clear();invalidate();}
    void runReaction(){if(stage>=0||assembling||destroying)return;List<Particle> all=new ArrayList<>();for(Particle part:particles)if(chemicalIdentity(part)!=null)all.add(part);if(!startMatching(all))Toast.makeText(getContext(),"Немає рівняння для цього набору та кількості речовин",Toast.LENGTH_LONG).show();}
    private ChemistryDatabase.Substance chemicalIdentity(Particle part){return part.substance!=null?part.substance:ChemistryDatabase.get().substance(part.atom);}
    private Map<String,Integer> quantities(List<Particle> values){Map<String,Integer> result=new HashMap<>();for(Particle part:values){ChemistryDatabase.Substance substance=chemicalIdentity(part);if(substance!=null){String id=substance.id;Integer count=result.get(id);result.put(id,count==null?1:count+1);}}return result;}
    private boolean startMatching(List<Particle> candidates){
        if(candidates.isEmpty())return false;List<ChemistryDatabase.Reaction> matches=ChemistryDatabase.get().matchReactants(quantities(candidates));if(matches.isEmpty())return false;
        flattenViewport();reaction=matches.get(0);phaseMarks=ReactionMetadata.marks(reaction);reactionConditions=ReactionMetadata.conditions(reaction);reactants.clear();
        for(Particle part:candidates){ChemistryDatabase.Substance substance=chemicalIdentity(part);if(part.substance==null){Particle normalized=new Particle(null,substance,substance.atomSymbols(),part.x,part.y);int index=particles.indexOf(part);particles.set(index,normalized);reactants.add(normalized);}else reactants.add(part);}
        prepareTracks();stage=2;animateStep();return true;
    }
    private void checkNear(Particle moved){
        List<Particle> neighbors=new ArrayList<>();for(Particle part:particles)if(chemicalIdentity(part)!=null&&Math.hypot(part.x-moved.x,part.y-moved.y)*viewport.getScale()<dp(135))neighbors.add(part);
        if(chemicalIdentity(moved)!=null&&neighbors.size()>1){List<ChemistryDatabase.Reaction> found=ChemistryDatabase.get().matchReactants(quantities(neighbors));if(!found.isEmpty()){Toast.makeText(getContext(),"Умови реакції слід перевірити. Натисніть «Реакція» для моделі.",Toast.LENGTH_LONG).show();return;}}
        // A pair containing a free atom can be joined only as a labeled virtual assembly.
        for(Particle other:particles){if(other==moved||Math.hypot(other.x-moved.x,other.y-moved.y)*viewport.getScale()>=dp(110)||(moved.atom==null&&other.atom==null))continue;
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
    private void flattenViewport(){for(Particle p:particles){p.x=viewport.worldToScreenX(p.x);p.y=viewport.worldToScreenY(p.y);}viewport.reset();}
    private boolean overTrash(float x,float y){return x>=getWidth()-dp(78)&&y>=getHeight()-dp(78);}
    private void disintegrate(){
        if(particles.isEmpty()||stage>=0||assembling||destroying)return;sparks.clear();java.util.Random random=new java.util.Random();
        for(Particle part:particles)for(int i=0;i<part.atoms.size();i++){
            float[] offset=part.substance==null?new float[]{0,0}:moleculeOffset(part.substance,part.atoms,i,dp(22));float angle=random.nextFloat()*(float)Math.PI*2,speed=dp(70+random.nextFloat()*150);
            sparks.add(new Spark(part.atoms.get(i),viewport.worldToScreenX(part.x+offset[0]),viewport.worldToScreenY(part.y+offset[1]),(float)Math.cos(angle)*speed,(float)Math.sin(angle)*speed));
        }
        destroying=true;shatterProgress=0;ValueAnimator animation=ValueAnimator.ofFloat(0,1);animation.setDuration(900);animation.addUpdateListener(v->{shatterProgress=(float)v.getAnimatedValue();invalidate();});animation.addListener(new android.animation.AnimatorListenerAdapter(){@Override public void onAnimationEnd(android.animation.Animator ignored){particles.clear();sparks.clear();destroying=false;invalidate();}});animation.start();
    }
    private void drawTrash(Canvas c){float x=getWidth()-dp(36),y=getHeight()-dp(36);paint.setShader(null);paint.setPathEffect(null);paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);c.drawCircle(x,y,dp(26),paint);paint.setColor(INK);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2.2f));paint.setStrokeCap(Paint.Cap.ROUND);c.drawRoundRect(x-dp(10),y-dp(8),x+dp(10),y+dp(12),dp(2),dp(2),paint);c.drawLine(x-dp(12),y-dp(10),x+dp(12),y-dp(10),paint);c.drawLine(x-dp(4),y-dp(14),x+dp(4),y-dp(14),paint);c.drawLine(x-dp(3),y-dp(4),x-dp(3),y+dp(7),paint);c.drawLine(x+dp(3),y-dp(4),x+dp(3),y+dp(7),paint);}
    private void drawSparks(Canvas c){for(Spark spark:sparks){int alpha=(int)(255*(1-shatterProgress));int color=spark.element.equals("O")?RED:spark.element.equals("H")?Color.WHITE:spark.element.equals("N")?Color.rgb(76,120,204):spark.element.equals("Cl")?Color.rgb(82,170,112):GREY;paint.setShader(null);paint.setStyle(Paint.Style.FILL);paint.setColor(Color.argb(alpha,Color.red(color),Color.green(color),Color.blue(color)));c.drawCircle(spark.x+spark.vx*shatterProgress,spark.y+spark.vy*shatterProgress,dp(5)*(1-.7f*shatterProgress),paint);}}
    @Override public boolean onTouchEvent(MotionEvent e){
        zoomDetector.onTouchEvent(e);float x=e.getX(),y=e.getY();
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                downX=x;downY=y;lastX=x;lastY=y;ignoreSingle=false;
                if(stage>=0||assembling||destroying)return true;
                if(overTrash(x,y)){trashPressed=true;return true;}lastTrashTap=0;
                float wx=viewport.screenToWorldX(x),wy=viewport.screenToWorldY(y);
                for(int i=particles.size()-1;i>=0;i--){Particle q=particles.get(i);if(Math.hypot(wx-q.x,wy-q.y)<dp(70)){moving=q;grabX=wx-q.x;grabY=wy-q.y;particles.remove(i);particles.add(q);break;}}
                panning=moving==null;return true;
            case MotionEvent.ACTION_POINTER_DOWN:ignoreSingle=true;moving=null;panning=false;return true;
            case MotionEvent.ACTION_MOVE:
                if(stage>=0||assembling||destroying||ignoreSingle||e.getPointerCount()!=1||trashPressed)return true;
                if(moving!=null){moving.x=viewport.screenToWorldX(x)-grabX;moving.y=viewport.screenToWorldY(y)-grabY;invalidate();}
                else if(panning){viewport.panBy(x-lastX,y-lastY);invalidate();}
                lastX=x;lastY=y;return true;
            case MotionEvent.ACTION_UP:
                if(destroying||assembling)return true;
                if(stage>=0){if(Math.hypot(x-downX,y-downY)<dp(18))advance();return true;}
                if(ignoreSingle){ignoreSingle=false;moving=null;panning=false;trashPressed=false;return true;}
                if(trashPressed){trashPressed=false;if(overTrash(x,y)&&Math.hypot(x-downX,y-downY)<dp(18)){long now=android.os.SystemClock.uptimeMillis();if(lastTrashTap>0&&now-lastTrashTap<700){lastTrashTap=0;disintegrate();}else lastTrashTap=now;}return true;}
                if(moving!=null){Particle item=moving;moving=null;if(Math.hypot(x-downX,y-downY)>dp(8)){if(overTrash(x,y)){particles.remove(item);invalidate();}else checkNear(item);}}
                panning=false;return true;
            case MotionEvent.ACTION_CANCEL:moving=null;panning=false;ignoreSingle=false;trashPressed=false;return true;
            default:return true;
        }
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);if(destroying){drawSparks(canvas);drawTrash(canvas);return;}if(stage>=0){drawReaction(canvas);return;}
        float ox=viewport.worldToScreenX(0),oy=viewport.worldToScreenY(0);
        paint.setShader(null);paint.setStyle(Paint.Style.STROKE);paint.setColor(Color.rgb(184,163,160));paint.setStrokeWidth(dp(1.5f));
        canvas.drawLine(0,oy,getWidth(),oy,paint);canvas.drawLine(ox,0,ox,getHeight(),paint);
        paint.setStyle(Paint.Style.FILL);paint.setTextAlign(Paint.Align.LEFT);paint.setTextSize(dp(12));canvas.drawText("0, 0",ox+dp(5),oy+dp(16),paint);
        canvas.save();canvas.translate(viewport.getPanX(),viewport.getPanY());canvas.scale(viewport.getScale(),viewport.getScale());
        if(assembling){for(Particle part:particles)if(part!=assemblyFirst&&part!=assemblySecond)drawParticle(canvas,part);float x=(assemblyFirst.x+assemblySecond.x)/2,y=(assemblyFirst.y+assemblySecond.y)/2;drawParticle(canvas,new Particle(assemblyFirst.atom,assemblyFirst.substance,assemblyFirst.atoms,mix(assemblyFirst.x,x,assemblyProgress),mix(assemblyFirst.y,y,assemblyProgress)));drawParticle(canvas,new Particle(assemblySecond.atom,assemblySecond.substance,assemblySecond.atoms,mix(assemblySecond.x,x,assemblyProgress),mix(assemblySecond.y,y,assemblyProgress)));}
        else for(Particle part:particles)drawParticle(canvas,part);
        canvas.restore();if(assembling)text(canvas,"Віртуальна збірка · це не хімічна реакція",getWidth()/2f,dp(24),12,INK);drawTrash(canvas);
    }
    private void text(Canvas c,String value,float x,float y,float size,int color){paint.setShader(null);paint.setStyle(Paint.Style.FILL);paint.setTextAlign(Paint.Align.CENTER);paint.setTypeface(android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD));paint.setColor(color);paint.setTextSize(dp(size));float width=paint.measureText(value);if(width>getWidth()-dp(32))paint.setTextSize(dp(size)*(getWidth()-dp(32))/width);c.drawText(value,x,y-(paint.ascent()+paint.descent())/2,paint);}
    private void atom(Canvas c,String symbol,float x,float y,float radius){int color=symbol.equals("O")?RED:symbol.equals("H")?Color.rgb(239,241,244):symbol.equals("N")?Color.rgb(76,120,204):symbol.equals("Cl")?Color.rgb(82,170,112):symbol.equals("S")?Color.rgb(225,184,44):symbol.equals("C")?Color.rgb(61,67,75):symbol.equals("Na")?Color.rgb(142,105,203):symbol.equals("Fe")?Color.rgb(204,120,70):symbol.equals("Cu")?Color.rgb(191,113,67):symbol.equals("Ca")?Color.rgb(116,173,98):symbol.equals("Mg")?Color.rgb(93,163,103):symbol.equals("Zn")?Color.rgb(110,141,177):GREY;
        if(balls()){paint.setStyle(Paint.Style.FILL);paint.setShader(new RadialGradient(x-radius*.3f,y-radius*.35f,radius*1.5f,new int[]{Color.WHITE,color,Color.rgb(Math.round(Color.red(color)*.55f),Math.round(Color.green(color)*.55f),Math.round(Color.blue(color)*.55f))},null,Shader.TileMode.CLAMP));c.drawCircle(x,y,radius,paint);paint.setShader(null);paint.setColor(Color.argb(100,40,40,50));paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1));c.drawCircle(x,y,radius,paint);text(c,symbol,x,y,Math.max(8,radius/density*.8f),(symbol.equals("H")||symbol.equals("S"))?INK:Color.WHITE);}
        else text(c,symbol,x,y,Math.max(11,radius/density),symbol.equals("O")?RED:INK);
    }
    private void bond(Canvas c,float x1,float y1,float x2,float y2,float alpha){paint.setShader(null);paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeWidth(dp(balls()?4:2));paint.setColor(Color.argb((int)(255*Math.max(0,Math.min(1,alpha))),126,132,140));c.drawLine(x1,y1,x2,y2,paint);}
    private void multipleBond(Canvas c,float x1,float y1,float x2,float y2,int order,float opacity){float dx=x2-x1,dy=y2-y1,len=(float)Math.hypot(dx,dy);if(len<1)return;if(order==4){bond(c,x1,y1,x2,y2,opacity);paint.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(4),dp(3)},0));float ox=-dy/len*dp(5),oy=dx/len*dp(5);bond(c,x1+ox,y1+oy,x2+ox,y2+oy,opacity);paint.setPathEffect(null);return;}for(int i=0;i<order;i++){float shift=(i-(order-1)/2f)*dp(5),ox=-dy/len*shift,oy=dx/len*shift;bond(c,x1+ox,y1+oy,x2+ox,y2+oy,opacity);}}
    private void chemicalBond(Canvas c,float x1,float y1,float x2,float y2,int order,String stereo,float opacity){
        if(stereo==null||stereo.isEmpty()||order!=1){multipleBond(c,x1,y1,x2,y2,order,opacity);return;}
        float dx=x2-x1,dy=y2-y1,len=(float)Math.hypot(dx,dy);if(len<1)return;float nx=-dy/len,ny=dx/len;
        paint.setShader(null);paint.setPathEffect(null);paint.setColor(Color.argb((int)(255*Math.max(0,Math.min(1,opacity))),126,132,140));paint.setStrokeWidth(dp(1.5f));paint.setStrokeCap(Paint.Cap.ROUND);
        if(stereo.equals("wedge-up")){paint.setStyle(Paint.Style.FILL);android.graphics.Path wedge=new android.graphics.Path();wedge.moveTo(x1,y1);wedge.lineTo(x2+nx*dp(5),y2+ny*dp(5));wedge.lineTo(x2-nx*dp(5),y2-ny*dp(5));wedge.close();c.drawPath(wedge,paint);}
        else if(stereo.equals("wedge-down")){paint.setStyle(Paint.Style.STROKE);for(int i=1;i<=6;i++){float t=i/7f,half=dp(5)*t,cx=x1+dx*t,cy=y1+dy*t;c.drawLine(cx-nx*half,cy-ny*half,cx+nx*half,cy+ny*half,paint);}}
        else {paint.setStyle(Paint.Style.STROKE);android.graphics.Path path=new android.graphics.Path();path.moveTo(x1,y1);for(int i=1;i<=8;i++){float t=i/8f,shift=i==8?0:(i%2==0?dp(2):-dp(2));path.lineTo(x1+dx*t+nx*shift,y1+dy*t+ny*shift);}c.drawPath(path,paint);}
    }
    private float[] atomOffset(List<String> atoms,int index,float spacing){int count=atoms.size();if(count==1)return new float[]{0,0};int columns=Math.min(count,Math.max(2,(int)Math.ceil(Math.sqrt(count*1.5))));int row=index/columns,col=index%columns,rows=(count+columns-1)/columns;int inRow=Math.min(columns,count-row*columns);return new float[]{(col-(inRow-1)/2f)*spacing,(row-(rows-1)/2f)*spacing};}
    private float structureSize(int count){return dp(count>16?200:count>8?160:count>3?140:90);}
    private float[] moleculeOffset(ChemistryDatabase.Substance substance,List<String> atoms,int index,float spacing){
        MolecularStructures.Structure structure=MolecularStructures.get(substance.id);
        if(structure!=null){MolecularStructures.Atom item=structure.atoms.get(structure.formulaToAtom[index]);float size=structureSize(atoms.size());return new float[]{item.x*size,item.y*size};}
        return atomOffset(atoms,index,spacing);
    }
    private void drawParticle(Canvas c,Particle part){
        int count=part.atoms.size();if(part.atom!=null){atom(c,part.atom,part.x,part.y,dp(18));return;}
        MolecularStructures.Structure structure=MolecularStructures.get(part.substance.id);
        IonicSchemes.Scheme ions=IonicSchemes.get(part.substance.id);
        if(structure==null&&ions!=null){drawIonicScheme(c,part,ions);return;}
        CrystalStructures.Cell crystal=CrystalStructures.get(part.substance.id);
        if(structure==null&&crystal!=null){drawCrystal(c,part,crystal);return;}
        float radius=dp(count>20?6.5f:count>8?9f:count>3?11f:15f);
        if(structure!=null){
            float size=structureSize(count);
            for(MolecularStructures.Bond edge:structure.bonds){MolecularStructures.Atom a=structure.atoms.get(edge.a),b=structure.atoms.get(edge.b);radius=Math.min(radius,(float)Math.hypot(a.x-b.x,a.y-b.y)*size*.32f);}
            for(MolecularStructures.Bond edge:structure.bonds){MolecularStructures.Atom a=structure.atoms.get(edge.a),b=structure.atoms.get(edge.b);chemicalBond(c,part.x+a.x*size,part.y+a.y*size,part.x+b.x*size,part.y+b.y*size,edge.order,edge.stereo,1);}
            for(MolecularStructures.Atom item:structure.atoms){float x=part.x+item.x*size,y=part.y+item.y*size;atom(c,item.element,x,y,radius);if(item.charge!=0)text(c,(Math.abs(item.charge)>1?Integer.toString(Math.abs(item.charge)):"")+(item.charge>0?"⁺":"⁻"),x+radius,y-radius,10,INK);}
            float labelY=part.y+size*.5f+radius+dp(10);text(c,part.formula(),part.x,labelY,13,INK);text(c,part.name(),part.x,labelY+dp(15),10,INK);if(!structure.form.isEmpty())text(c,"Одна з форм · 2D",part.x,labelY+dp(28),9,INK);
        }else{
            float spacing=radius*2.25f;
            for(int i=0;i<count;i++){float[] off=atomOffset(part.atoms,i,spacing);atom(c,part.atoms.get(i),part.x+off[0],part.y+off[1],radius);}
            float rows=(float)Math.ceil(count/(double)Math.max(2,(int)Math.ceil(Math.sqrt(count*1.5))));float labelY=part.y+Math.max(dp(34),rows*spacing*.5f+dp(12));
            text(c,part.formula(),part.x,labelY,13,INK);text(c,part.name(),part.x,labelY+dp(15),10,INK);
            if(count>1)text(c,"Склад · будову не задано",part.x,labelY+dp(28),9,INK);
        }
    }
    private void drawIonicScheme(Canvas c,Particle part,IonicSchemes.Scheme scheme){
        int count=scheme.components.size(),columns=Math.min(4,(int)Math.ceil(Math.sqrt(count*1.5))),rows=(count+columns-1)/columns;float step=dp(48),componentSize=dp(37),radius=dp(6);
        for(int i=0;i<count;i++){
            IonicSchemes.Component component=scheme.components.get(i);int row=i/columns,col=i%columns,items=Math.min(columns,count-row*columns);float x=part.x+(col-(items-1)/2f)*step,y=part.y+(row-(rows-1)/2f)*step;
            for(IonicSchemes.Bond edge:component.bonds){IonicSchemes.Atom a=component.atoms.get(edge.a),b=component.atoms.get(edge.b);chemicalBond(c,x+a.x*componentSize,y+a.y*componentSize,x+b.x*componentSize,y+b.y*componentSize,edge.order,"",1);}
            for(IonicSchemes.Atom a:component.atoms)atom(c,a.element,x+a.x*componentSize,y+a.y*componentSize,radius);
            if(component.charge!=0)text(c,(Math.abs(component.charge)>1?Integer.toString(Math.abs(component.charge)):"")+(component.charge>0?"⁺":"⁻"),x+dp(21),y-dp(20),9,INK);
        }
        float label=part.y+rows*step/2+dp(8);text(c,part.formula(),part.x,label,13,INK);text(c,part.name(),part.x,label+dp(15),10,INK);text(c,scheme.label,part.x,label+dp(28),9,INK);
    }
    private void drawCrystal(Canvas c,Particle part,CrystalStructures.Cell cell){
        List<CrystalStructures.Site> sites=new ArrayList<>(cell.sites);boolean fragment=sites.size()>20;
        if(fragment){float ax=0,ay=0,az=0;for(CrystalStructures.Site site:sites){ax+=site.x;ay+=site.y;az+=site.z;}final float mx=ax/sites.size(),my=ay/sites.size(),mz=az/sites.size();java.util.Collections.sort(sites,(a,b)->Float.compare((a.x-mx)*(a.x-mx)+(a.y-my)*(a.y-my)+(a.z-mz)*(a.z-mz),(b.x-mx)*(b.x-mx)+(b.y-my)*(b.y-my)+(b.z-mz)*(b.z-mz)));sites=new ArrayList<>(sites.subList(0,16));}
        int n=sites.size();float[] xs=new float[n],ys=new float[n],zs=new float[n];float minX=Float.POSITIVE_INFINITY,maxX=Float.NEGATIVE_INFINITY,minY=Float.POSITIVE_INFINITY,maxY=Float.NEGATIVE_INFINITY;
        for(int i=0;i<n;i++){CrystalStructures.Site a=sites.get(i);xs[i]=a.x*.866f-a.y*.5f;ys[i]=a.x*.25f+a.y*.433f-a.z*.866f;zs[i]=a.x*.433f+a.y*.75f+a.z*.5f;minX=Math.min(minX,xs[i]);maxX=Math.max(maxX,xs[i]);minY=Math.min(minY,ys[i]);maxY=Math.max(maxY,ys[i]);}
        float extent=Math.max(maxX-minX,maxY-minY);if(extent<.001f)extent=1;float scale=dp(140)/extent,cx=(minX+maxX)/2,cy=(minY+maxY)/2;
        float[] nearest=new float[n];java.util.Arrays.fill(nearest,Float.POSITIVE_INFINITY);for(int i=0;i<n;i++)for(int j=i+1;j<n;j++){CrystalStructures.Site a=sites.get(i),b=sites.get(j);float d=(float)Math.sqrt((a.x-b.x)*(a.x-b.x)+(a.y-b.y)*(a.y-b.y)+(a.z-b.z)*(a.z-b.z));if(d>.1f){nearest[i]=Math.min(nearest[i],d);nearest[j]=Math.min(nearest[j],d);}}
        paint.setShader(null);paint.setStyle(Paint.Style.STROKE);paint.setColor(Color.argb(160,126,132,140));paint.setStrokeWidth(dp(2));paint.setStrokeCap(Paint.Cap.BUTT);paint.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(5),dp(5)},0));for(int i=0;i<n;i++)for(int j=i+1;j<n;j++){CrystalStructures.Site a=sites.get(i),b=sites.get(j);float d=(float)Math.sqrt((a.x-b.x)*(a.x-b.x)+(a.y-b.y)*(a.y-b.y)+(a.z-b.z)*(a.z-b.z));if(d>.1f&&d<=Math.max(nearest[i],nearest[j])*1.12f)c.drawLine(part.x+(xs[i]-cx)*scale,part.y+(ys[i]-cy)*scale,part.x+(xs[j]-cx)*scale,part.y+(ys[j]-cy)*scale,paint);}paint.setPathEffect(null);
        java.util.List<Integer> order=new ArrayList<>();for(int i=0;i<n;i++)order.add(i);java.util.Collections.sort(order,(a,b)->Float.compare(zs[a],zs[b]));
        for(int i:order)atom(c,sites.get(i).element,part.x+(xs[i]-cx)*scale,part.y+(ys[i]-cy)*scale,dp(n>25?5:8));
        text(c,part.formula(),part.x,part.y+dp(83),13,INK);text(c,part.name(),part.x,part.y+dp(98),10,INK);text(c,cell.note.isEmpty()?(fragment?"Фрагмент ґратки · пунктир: сусіди":"Приклад комірки · пунктир: сусіди"):(cell.note+(fragment?" · фрагмент":"")),part.x,part.y+dp(111),9,INK);
    }
    private void advance(){if(anim<1)return;particles.removeAll(reactants);float cx=getWidth()*.5f,cy=getHeight()*.58f;for(Particle part:particles){part.x=cx+(part.x-cx)/sceneScale;part.y=cy+(part.y-cy)/sceneScale;}int index=0;for(ChemistryDatabase.Term term:reaction.products)for(int i=0;i<term.coefficient;i++){AtomGroup group=outputs.get(index++);particles.add(new Particle(null,term.substance,term.substance.atomSymbols(),group.x,group.y,phaseMarks.containsKey(term.substanceId)?phaseMarks.get(term.substanceId):""));}viewport.zoomAround(sceneScale,cx,cy);stage=-1;invalidate();}
    private void animateStep(){anim=0;ValueAnimator a=ValueAnimator.ofFloat(0,1);a.setDuration(3600);a.setInterpolator(new android.view.animation.LinearInterpolator());a.addUpdateListener(v->{anim=(float)v.getAnimatedValue();invalidate();});a.start();}
    private float mix(float a,float b,float t){return a+(b-a)*t;}
    private int layoutColumns(int total){float usableW=Math.max(dp(120),getWidth()-dp(36)),usableH=Math.max(dp(100),getHeight()-dp(130));return Math.max(1,Math.min(total,Math.round((float)Math.sqrt(total*usableW/usableH*230f/210f))));}
    private float layoutScale(int total){int cols=layoutColumns(total),rows=(total+cols-1)/cols;return Math.min(1,Math.min((getWidth()-dp(36))/(cols*dp(210)),(getHeight()-dp(130))/(rows*dp(230))));}
    private float[] groupCenter(int index,int total,boolean product){int columns=layoutColumns(total),rows=(total+columns-1)/columns;int row=index/columns,col=index%columns,inRow=Math.min(columns,total-row*columns);float horizontal=product?210:165,vertical=product?230:185;return new float[]{getWidth()*.5f+(col-(inRow-1)/2f)*dp(horizontal),getHeight()*.58f+(row-(rows-1)/2f)*dp(vertical)};}
    private static final class TrackBond {int a,b,order;String stereo;TrackBond(int a,int b,int order,String stereo){this.a=a;this.b=b;this.order=order;this.stereo=stereo;}}
    private final List<TrackBond> oldBonds=new ArrayList<>(),newBonds=new ArrayList<>();
    private void collectBonds(AtomGroup group,List<TrackBond> target){
        for(ReactionGeometry.Edge b:group.geometry.bonds)target.add(new TrackBond(group.indices.get(b.a),group.indices.get(b.b),b.order,b.stereo));
    }
    private static boolean sameBond(TrackBond a,TrackBond b){return a.a==b.a&&a.b==b.b||a.a==b.b&&a.b==b.a;}
    private int scoreMapping(){int score=0;for(TrackBond a:oldBonds)for(TrackBond b:newBonds)if(sameBond(a,b))score+=10+(a.order==b.order?1:0);return score;}
    private void prepareTracks(){
        tracks.clear();inputs.clear();outputs.clear();oldBonds.clear();newBonds.clear();Map<String,java.util.ArrayDeque<Integer>> available=new HashMap<>();
        for(int i=0;i<reactants.size();i++){Particle part=reactants.get(i);float[] center=groupCenter(i,reactants.size(),false);AtomGroup group=new AtomGroup(part.substance,center[0],center[1]);inputs.add(group);group.geometry=new ReactionGeometry(part.substance,density);
            for(int j=0;j<part.atoms.size();j++){String element=part.atoms.get(j);float[] off={group.geometry.x[j],group.geometry.y[j]};int id=tracks.size();tracks.add(new AtomTrack(element,group.x+off[0],group.y+off[1],0,0));group.indices.add(id);java.util.ArrayDeque<Integer> queue=available.get(element);if(queue==null){queue=new java.util.ArrayDeque<>();available.put(element,queue);}queue.add(id);}collectBonds(group,oldBonds);}
        int total=0;for(ChemistryDatabase.Term term:reaction.products)total+=term.coefficient;sceneScale=Math.max(.15f,Math.min(layoutScale(total),layoutScale(reactants.size())));int position=0;
        for(ChemistryDatabase.Term term:reaction.products)for(int i=0;i<term.coefficient;i++){float[] center=groupCenter(position++,total,true);String phase=phaseMarks.get(term.substanceId);AtomGroup group=new AtomGroup(term.substance,center[0],center[1]);outputs.add(group);group.geometry=new ReactionGeometry(term.substance,density);for(String element:term.substance.atomSymbols()){java.util.ArrayDeque<Integer> q=available.get(element);if(q==null||q.isEmpty())throw new IllegalStateException("Unbalanced reaction "+reaction.id);group.indices.add(q.removeFirst());}collectBonds(group,newBonds);}
        for(java.util.ArrayDeque<Integer> q:available.values())if(!q.isEmpty())throw new IllegalStateException("Unbalanced reaction "+reaction.id);
        // Improve the element-preserving assignment by retaining known bonds. Bounded passes keep setup responsive.
        for(int pass=0;pass<3;pass++){boolean improved=false;int base=scoreMapping();for(int a=0;a<tracks.size();a++)for(int b=a+1;b<tracks.size();b++){if(!tracks.get(a).element.equals(tracks.get(b).element))continue;swapProducts(a,b);int score=scoreMapping();if(score>base){base=score;improved=true;}else swapProducts(a,b);}if(!improved)break;}
        for(AtomGroup group:outputs){List<String> atoms=group.substance.atomSymbols();for(int j=0;j<atoms.size();j++){int id=group.indices.get(j);AtomTrack prev=tracks.get(id);float[] off={group.geometry.x[j],group.geometry.y[j]};AtomTrack next=new AtomTrack(prev.element,prev.sx,prev.sy,group.x+off[0],group.y+off[1]);String mark=phaseMarks.get(group.substance.id);next.phaseShift="↑".equals(mark)?dp(30):"↓".equals(mark)?-dp(30):0;tracks.set(id,next);}}
        prepareCurves();
    }
    private void swapProducts(int a,int b){for(AtomGroup group:outputs)for(int i=0;i<group.indices.size();i++){int n=group.indices.get(i);if(n==a)group.indices.set(i,b);else if(n==b)group.indices.set(i,a);}for(TrackBond edge:newBonds){if(edge.a==a)edge.a=b;else if(edge.a==b)edge.a=a;if(edge.b==a)edge.b=b;else if(edge.b==b)edge.b=a;}}
    private void prepareCurves(){
        int n=tracks.size();int[] component=new int[n];for(int i=0;i<n;i++)component[i]=i;
        for(TrackBond a:oldBonds)for(TrackBond b:newBonds)if(sameBond(a,b)){int x=root(component,a.a),y=root(component,a.b);component[x]=y;}
        float[] sx=new float[n],sy=new float[n],tx=new float[n],ty=new float[n],count=new float[n],ax=new float[n],ay=new float[n];
        for(int i=0;i<n;i++){int k=root(component,i);AtomTrack a=tracks.get(i);sx[k]+=a.sx;sy[k]+=a.sy;tx[k]+=a.tx;ty[k]+=a.ty;count[k]++;}
        for(int k=0;k<n;k++)if(count[k]>0){sx[k]/=count[k];sy[k]/=count[k];tx[k]/=count[k];ty[k]/=count[k];float dx=tx[k]-sx[k],dy=ty[k]-sy[k],length=(float)Math.hypot(dx,dy);if(length>1){ax[k]=-dy/length*dp(18);ay[k]=dx/length*dp(18);}}
        // Repel fragment paths at several moments, while every atom in a retained fragment shares its bend.
        for(int pass=0;pass<5;pass++)for(int i=0;i<n;i++)if(count[i]>0)for(int j=i+1;j<n;j++)if(count[j]>0)for(int step=1;step<=3;step++){
            float t=step/4f,w=4*t*(1-t),dx=mix(sx[i],tx[i],t)+ax[i]*w-mix(sx[j],tx[j],t)-ax[j]*w,dy=mix(sy[i],ty[i],t)+ay[i]*w-mix(sy[j],ty[j],t)-ay[j]*w;float d=(float)Math.hypot(dx,dy),min=dp(24);if(d<min){if(d<.01f){dx=((i+j)%2==0?1:-1);dy=0;d=1;}float push=(min-d)*.14f;ax[i]+=dx/d*push;ay[i]+=dy/d*push;ax[j]-=dx/d*push;ay[j]-=dy/d*push;}}
        float[] dot=new float[n],cross=new float[n],sourceRadius=new float[n],targetRadius=new float[n];
        for(int i=0;i<n;i++){int k=root(component,i);AtomTrack a=tracks.get(i);float x=a.sx-sx[k],y=a.sy-sy[k],u=a.tx-tx[k],v=a.ty-ty[k];dot[k]+=x*u+y*v;cross[k]+=x*v-y*u;sourceRadius[k]+=x*x+y*y;targetRadius[k]+=u*u+v*v;}
        for(int i=0;i<n;i++){int k=root(component,i);AtomTrack a=tracks.get(i);a.arcX=ax[k];a.arcY=ay[k];a.cx=sx[k];a.cy=sy[k];a.dx=tx[k];a.dy=ty[k];if(sourceRadius[k]>.01f){a.angle=(float)Math.atan2(cross[k],dot[k]);a.ratio=(float)Math.sqrt(targetRadius[k]/sourceRadius[k]);}}
    }
    private int root(int[] parent,int n){while(parent[n]!=n){parent[n]=parent[parent[n]];n=parent[n];}return n;}
    private String equation(int state){StringBuilder result=new StringBuilder();for(ChemistryDatabase.Term term:reaction.reactants){if(result.length()>0)result.append(" + ");if(term.coefficient>1)result.append(term.coefficient);result.append(pretty(term.substance.formula));}if(state==0)return result.toString();result.append(" →");if(state==1)return result.toString();for(int i=0;i<reaction.products.size();i++){ChemistryDatabase.Term t=reaction.products.get(i);if(i>0)result.append(" +");result.append(' ');if(t.coefficient>1)result.append(t.coefficient);result.append(pretty(t.substance.formula));if(phaseMarks.containsKey(t.substanceId))result.append(phaseMarks.get(t.substanceId));}return result.toString();}
    private float equationWidth(String value){paint.setTypeface(android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD));paint.setTextSize(dp(20));return Math.min(getWidth()-dp(28),paint.measureText(value)+dp(32));}
    private float smooth(float t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
    private float trackCoordinate(AtomTrack a,float t,boolean horizontal){
        float p=smooth((t-.20f)/.65f),angle=a.angle*p,cos=(float)Math.cos(angle),sin=(float)Math.sin(angle),x=a.sx-a.cx,y=a.sy-a.cy,scale=mix(1,a.ratio,p);
        float rotatedX=(x*cos-y*sin)*scale,rotatedY=(x*sin+y*cos)*scale,finalCos=(float)Math.cos(a.angle),finalSin=(float)Math.sin(a.angle);
        float endX=(x*finalCos-y*finalSin)*a.ratio,endY=(x*finalSin+y*finalCos)*a.ratio;
        float vibration=t>.6f?(float)(Math.sin((t-.6f)*42)*Math.exp(-(t-.6f)*9)*Math.sin(Math.PI*(t-.6f)/.4f)):0;
        if(horizontal)return mix(a.cx,a.dx,p)+rotatedX+(a.tx-a.dx-endX)*p+a.arcX*((float)Math.sin(Math.PI*p)+.12f*vibration);
        return mix(a.cy,a.dy,p)+rotatedY+(a.ty-a.dy-endY)*p+a.arcY*((float)Math.sin(Math.PI*p)+.12f*vibration)+a.phaseShift*smooth((t-.48f)/.2f)*(1-smooth((t-.70f)/.30f));
    }
    private float trackX(AtomTrack a,float t){return a.px;}
    private float trackY(AtomTrack a,float t){return a.py;}
    private float proximity(TrackBond b,float t){AtomTrack a=tracks.get(b.a),d=tracks.get(b.b);float length=(float)Math.hypot(a.tx-d.tx,a.ty-d.ty),distance=(float)Math.hypot(trackX(a,t)-trackX(d,t),trackY(a,t)-trackY(d,t));return smooth((Math.max(dp(20),length)*2.2f-distance)/Math.max(dp(15),length));}
    private void drawEdge(Canvas c,TrackBond b,float t,float alpha){AtomTrack a=tracks.get(b.a),d=tracks.get(b.b);chemicalBond(c,trackX(a,t),trackY(a,t),trackX(d,t),trackY(d,t),b.order,b.stereo,alpha);}
    private void drawIonCharges(Canvas c,List<AtomGroup> groups,float t,float opacity){
        if(opacity<=0)return;for(AtomGroup group:groups)for(ReactionGeometry.Ion ion:group.geometry.ions){float x=0,y=0;for(int idx:ion.atoms){AtomTrack a=tracks.get(group.indices.get(idx));x+=trackX(a,t);y+=trackY(a,t);}x/=ion.atoms.length;y/=ion.atoms.length;int color=Color.argb((int)(255*opacity),39,43,57);text(c,(Math.abs(ion.charge)>1?Integer.toString(Math.abs(ion.charge)):"")+(ion.charge>0?"⁺":"⁻"),x+dp(12),y-dp(14),10,color);}
    }
    private void drawEnergy(Canvas c,float t){
        if(reaction.energy.isEmpty())return;float x=getWidth()*.5f,y=getHeight()*.55f,p=smooth((t-.30f)/.60f);boolean release=reaction.energy.equals("release"),light=reaction.energy.equals("light");int color=release?Color.rgb(241,180,48):Color.rgb(80,176,235);text(c,release?"Енергія виділяється":light?"Світлова енергія":"Енергія поглинається",x,dp(99),12,color);if(t<.30f||t>.94f)return;
        float fade=(float)Math.sin(Math.PI*(t-.30f)/.64f);paint.setStyle(Paint.Style.FILL);
        for(int i=0;i<16;i++){double angle=i*2.39996;float travel=release?p:1-p,dist=dp(14+(65+(i%5)*15)*travel),px=x+(float)Math.cos(angle)*dist,py=y+(float)Math.sin(angle)*dist,r=dp(5+(i%3));paint.setShader(release?warmGlow:coolGlow);paint.setAlpha((int)(180*fade));c.save();c.translate(px,py);c.scale(r,r);c.drawCircle(0,0,1,paint);c.restore();}
        paint.setShader(null);paint.setAlpha(255);if(release){paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1.5f));for(int i=0;i<3;i++){float wave=(p+i*.32f)%1;paint.setColor(Color.argb((int)(90*fade*(1-wave)),241,180,48));c.drawCircle(x,y,dp(15+125*wave),paint);}}
        if(light){float radius=dp(85*fade);paint.setStyle(Paint.Style.FILL);paint.setShader(new RadialGradient(x,y,Math.max(1,radius),new int[]{Color.argb((int)(90*fade),200,235,255),Color.TRANSPARENT},null,Shader.TileMode.CLAMP));c.drawCircle(x,y,radius,paint);paint.setShader(null);}
    }
    private void drawReaction(Canvas c){float center=getWidth()*.5f;String eq=equation(2);float width=equationWidth(eq);paint.setShader(null);paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);c.drawRoundRect(center-width/2,dp(12),center+width/2,dp(54),dp(12),dp(12),paint);text(c,eq,center,dp(33),20,INK);
        text(c,"Умовна модель перегрупування атомів · не механізм реакції",center,dp(69),12,INK);if(!reactionConditions.isEmpty())text(c,reactionConditions,center,dp(84),11,INK);else text(c,"Умови реакції потрібно перевірити",center,dp(84),11,INK);drawEnergy(c,anim);
        for(Particle part:particles)if(!reactants.contains(part))drawParticle(c,part);
        float cx=getWidth()*.5f,cy=getHeight()*.58f,currentScale=mix(1,sceneScale,smooth(anim/.20f));c.save();c.translate(cx,cy);c.scale(currentScale,currentScale);c.translate(-cx,-cy);
        if(anim<.20f){float p=smooth(anim/.20f);for(int i=0;i<reactants.size();i++){Particle original=reactants.get(i);AtomGroup to=inputs.get(i);drawParticle(c,new Particle(null,original.substance,original.atoms,mix(cx+(original.x-cx)/currentScale,to.x,p),mix(cy+(original.y-cy)/currentScale,to.y,p)));}c.restore();return;}
        for(AtomTrack a:tracks){a.px=trackCoordinate(a,anim,true);a.py=trackCoordinate(a,anim,false);}
        float modelFade=smooth((anim-.20f)/.06f)*(1-smooth((anim-.90f)/.10f));
        c.saveLayerAlpha(null,(int)(255*modelFade));
        for(TrackBond b:oldBonds){TrackBond match=null;for(TrackBond n:newBonds)if(sameBond(b,n)){match=n;break;}if(match==null){float fade=1-smooth((anim-.24f)/.30f);drawEdge(c,b,anim,fade);if(fade>0&&anim>.24f){AtomTrack a=tracks.get(b.a),d=tracks.get(b.b);paint.setShader(null);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));paint.setColor(Color.argb((int)(150*fade),240,160,70));c.drawLine(trackX(a,anim),trackY(a,anim),trackX(d,anim),trackY(d,anim),paint);}}else if(match.order==b.order)drawEdge(c,b,anim,1);else{float p=smooth((anim-.35f)/.4f);drawEdge(c,b,anim,1-p);drawEdge(c,match,anim,p);}}
        for(TrackBond b:newBonds){boolean found=false;for(TrackBond old:oldBonds)if(sameBond(b,old)){found=true;break;}if(!found){float p=smooth((anim-.52f)/.24f)*proximity(b,anim);drawEdge(c,b,anim,p);if(p>0&&p<1){AtomTrack a=tracks.get(b.a),d=tracks.get(b.b);paint.setStyle(Paint.Style.STROKE);paint.setShader(null);paint.setStrokeWidth(dp(2));paint.setColor(Color.argb((int)(150*(1-p)),246,200,90));c.drawCircle((trackX(a,anim)+trackX(d,anim))/2,(trackY(a,anim)+trackY(d,anim))/2,dp(5+12*p),paint);}}}
        drawIonCharges(c,inputs,anim,1-smooth((anim-.42f)/.20f));drawIonCharges(c,outputs,anim,smooth((anim-.42f)/.20f));for(AtomTrack a:tracks)atom(c,a.element,trackX(a,anim),trackY(a,anim),dp(8));c.restore();
        if(anim<.26f){c.saveLayerAlpha(null,(int)(255*(1-smooth((anim-.20f)/.06f))));for(AtomGroup group:inputs)drawParticle(c,new Particle(null,group.substance,group.substance.atomSymbols(),group.x,group.y));c.restore();}
        if(anim>=.90f){c.saveLayerAlpha(null,(int)(255*smooth((anim-.90f)/.10f)));for(AtomGroup group:outputs)drawParticle(c,new Particle(null,group.substance,group.substance.atomSymbols(),group.x,group.y,phaseMarks.containsKey(group.substance.id)?phaseMarks.get(group.substance.id):""));c.restore();}c.restore();if(anim>=1)text(c,"Натисніть на поле, щоб продовжити",center,getHeight()-dp(30),12,INK);
    }
}
