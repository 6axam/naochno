package ua.naochno.app.physics.core.ui;

/** Recognizes a second tap on the same item within the platform's time and distance limits. */
public final class DoubleTapSequence {
  private String previous;
  private long time;
  private float x,y;
  public boolean tap(String id,long now,float px,float py,long timeout,float slop) {
    boolean matched=id!=null && id.equals(previous) && now>=time && now-time<=timeout && Math.hypot(px-x,py-y)<=slop;
    if(matched || id==null) clear();
    else {previous=id;time=now;x=px;y=py;}
    return matched;
  }
  public void clear(){previous=null;}
}
