package ua.naochno.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.lang.reflect.Field;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ReactionAnimationTest {
    @Test public void glucoseAnimationDrawsEachPhase() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        final Throwable[] error={null};
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            try {
                MoleculeField view=new MoleculeField(context); view.layout(0,0,1920,1080);
                ChemistryDatabase db=ChemistryDatabase.get();
                view.addAt(db.substance("C6H12O6"),300,500);
                for(int i=0;i<6;i++)view.addAt(db.substance("O2"),450+i*160,500);
                view.runReaction();
                Field progress=MoleculeField.class.getDeclaredField("anim");progress.setAccessible(true);
                Field scale=MoleculeField.class.getDeclaredField("sceneScale");scale.setAccessible(true);
                assertTrue(scale.getFloat(view)>0 && scale.getFloat(view)<=1);
                long previous=0;for(float t:new float[]{.2f,.5f,.75f,1f}){
                    progress.setFloat(view,t);Bitmap bitmap=Bitmap.createBitmap(1920,1080,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);canvas.drawColor(0xfff2f3f5);view.draw(canvas);
                    long hash=1;for(int y=100;y<1080;y+=31)for(int x=0;x<1920;x+=31)hash=31*hash+bitmap.getPixel(x,y);assertNotEquals(previous,hash);previous=hash;bitmap.recycle();
                }
            } catch(Throwable t){error[0]=t;}
        });
        if(error[0]!=null)throw new AssertionError(error[0]);
    }
}
