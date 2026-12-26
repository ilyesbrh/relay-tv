package tv.lan.relay;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;

// Prefer the deepest visible control at the cursor. Bound traversal for large lists.
final class Hit {
 int remaining=280;
 final int x,y,action;
 Hit(int x,int y,boolean hold){this.x=x;this.y=y;action=hold?32:16;}
 boolean activate(AccessibilityNodeInfo node,int depth){
  if(node==null||depth>32||remaining--<=0)return false;
  Rect bounds=new Rect();node.getBoundsInScreen(bounds);
  boolean inside=bounds.contains(x,y);
  if(!inside&&depth>0&&!bounds.isEmpty())return false;
  for(int i=node.getChildCount()-1;i>=0&&remaining>0;i--){
   AccessibilityNodeInfo child=node.getChild(i);
   if(child==null)continue;
   try{if(activate(child,depth+1))return true;}finally{child.recycle();}
  }
  if(!inside||!node.isVisibleToUser()||!node.isEnabled())return false;
  boolean clickable=action==16?node.isClickable():node.isLongClickable();
  return (clickable||(node.getActions()&action)!=0)&&node.performAction(action);
 }
}
