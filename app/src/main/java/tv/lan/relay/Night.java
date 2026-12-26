package tv.lan.relay;
import android.graphics.*;
import android.view.*;

final class Night {
 final Remote owner;
 View shade;
 int level;
 boolean warm;
 Night(Remote owner){this.owner=owner;}
 String set(int value,boolean amber){
  if(value<0||value>85)return "Choose 0 to 85%";
  try{
   WindowManager manager=owner.getSystemService(WindowManager.class);
   if(value==0){
    if(shade!=null)manager.removeViewImmediate(shade);
    shade=null;
   }else{
    if(shade==null){
     WindowManager.LayoutParams lp=new WindowManager.LayoutParams(-1,-1,
       WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
       WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|
       WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN|WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
       PixelFormat.TRANSLUCENT);
     lp.setTitle("Relay night dimmer");
     if(android.os.Build.VERSION.SDK_INT>=30)lp.setFitInsetsTypes(0);
     View v=new View(owner);
     v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
     manager.addView(v,lp);shade=v;
    }
    shade.setBackgroundColor(Color.argb(Math.round(value*2.55f),amber?40:0,amber?13:0,0));
   }
   level=value;warm=amber;return "ok";
  }catch(RuntimeException e){return "Dimmer unavailable on this display";}
 }
}
