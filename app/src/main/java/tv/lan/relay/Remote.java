package tv.lan.relay;
import android.accessibilityservice.*;
import android.view.accessibility.*;
import android.os.*;
import android.view.*;
import android.graphics.*;
import android.media.*;
import android.net.*;
import java.net.*;
import java.io.*;
import java.util.concurrent.*;
import static android.view.accessibility.AccessibilityNodeInfo.*;

public class Remote extends AccessibilityService {
 static Remote live;
 volatile Server server;
 Handler main=new Handler(Looper.getMainLooper());
 View pointer;
 int x,y;
 WindowManager wm;
 ConnectivityManager cm;
 ConnectivityManager.NetworkCallback callback;
 final Night night=new Night(this);
 Devices devices;
 AppList apps;
 boolean wanted;
 String startup="";
 android.content.SharedPreferences prefs(){return getSharedPreferences("relay",0);}
 boolean auto(){return prefs().getBoolean("auto",true);}
 int boot(){
  try{return android.provider.Settings.Global.getInt(getContentResolver(),android.provider.Settings.Global.BOOT_COUNT,0);}
  catch(RuntimeException ignored){return 0;}
 }
 void setAuto(boolean enabled){
  prefs().edit().putBoolean("auto",enabled).apply();
  if(enabled && server==null)enableRemote();
 }
 void enableRemote(){
  prefs().edit().remove("paused").apply();
  wanted=true;ensure.run();
 }
 void pauseRemote(){
  prefs().edit().putInt("paused",boot()).remove("pairedToken").apply();
  wanted=false;main.removeCallbacks(ensure);stopRemote();startup="";
 }
 final Runnable ensure=new Runnable(){public void run(){
  main.removeCallbacks(this);
  if(live!=Remote.this||!wanted||server!=null)return;
  try{startRemote();startup="";}
  catch(Exception e){stopRemote();startup="Waiting for Wi-Fi or Ethernet. Retrying…";main.postDelayed(this,5000);}
 }};
 final Runnable checkUpdates=new Runnable(){public void run(){
  if(live!=Remote.this)return;
  try{Updates.daily(Remote.this);}catch(RuntimeException ignored){}
  main.postDelayed(this,3600000L);
 }};
 void cleanup(){
  main.removeCallbacks(checkUpdates);
  wanted=false;main.removeCallbacks(ensure);stopRemote();
  night.set(0,false);
  if(devices!=null)devices.close();
  devices=null;
 }
 public void onAccessibilityEvent(AccessibilityEvent e){
  if(server!=null && apps!=null && apps.loaded && e.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && e.getPackageName()!=null)
   apps.seen(e.getPackageName().toString());
 }
 public void onInterrupt(){}
 static String stage="No connection yet";
 public void onCreate(){super.onCreate();stage="Service created";}
 protected void onServiceConnected(){
  super.onServiceConnected();
  live=this;
  stage="Connected";
  devices=new Devices(this);
  main.removeCallbacks(checkUpdates);main.postDelayed(checkUpdates,60000);
  if(auto() && prefs().getInt("paused",-1)!=boot()){wanted=true;main.post(ensure);}

 }
 public boolean onUnbind(android.content.Intent intent){
  if(live==this)live=null;
  stage="Disconnected";
  cleanup();
  return super.onUnbind(intent);
 }
 public void onDestroy(){cleanup();if(live==this)live=null;stage="Service stopped";super.onDestroy();}
 void startRemote() throws Exception{
  wm=getSystemService(WindowManager.class);
  cm=getSystemService(ConnectivityManager.class);
  if(wm==null||cm==null)throw new IOException("TV system service unavailable.");
  Network net=cm.getActiveNetwork();
  NetworkCapabilities cap=cm.getNetworkCapabilities(net);
  LinkProperties props=cm.getLinkProperties(net);
  if(cap==null||props==null||!(cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)))throw new IOException("Use Wi-Fi or Ethernet.");
  InetAddress addr=null;
  for(LinkAddress l:props.getLinkAddresses())if(l.getAddress() instanceof Inet4Address && l.getAddress().isSiteLocalAddress())addr=l.getAddress();
  if(addr==null)throw new IOException("Private IPv4 required.");
  ByteArrayOutputStream buf=new ByteArrayOutputStream();
  try(InputStream in=getAssets().open("index.html")){
   byte[] data=new byte[4096];int n;while((n=in.read(data))>0)buf.write(data,0,n);
  }
  Server s=new Server(addr,buf.toByteArray(),prefs().getString("pairedToken",null),(source,cmd)->{
   if(cmd.startsWith("icons:")){
    final java.util.Map<String,android.content.pm.ResolveInfo> selected=new java.util.HashMap<>();
    FutureTask<AppList> snapshot=new FutureTask<>(()->{
     if(source!=server||apps==null||getSystemService(android.app.KeyguardManager.class).isKeyguardLocked())return null;
     for(String id:cmd.substring(6).split(",")){
      if(apps.entries.containsKey(id))selected.put(id,apps.entries.get(id));
      if(selected.size()==6)break;
     }
     return apps;
    });
    main.post(snapshot);
    AppList list=snapshot.get(1800,TimeUnit.MILLISECONDS);
    return list==null?"{}":list.icons(selected);
   }
   FutureTask<String> job=new FutureTask<>(()->{
    if(source!=server)return "Stopped";
    try{return execute(cmd);}catch(Exception e){return "Unavailable on this screen";}
   });
   main.post(job);return job.get(1800,TimeUnit.MILLISECONDS);
  });
  buf.reset();
  try(InputStream setup=getAssets().open("RelayTV-Setup.ps1")){
   byte[] chunk=new byte[4096];int n;while((n=setup.read(chunk))>0)buf.write(chunk,0,n);
   s.setup=buf.toByteArray();
  }catch(Exception e){s.stop();throw e;}
  apps=new AppList(this);
  prefs().edit().putString("pairedToken",s.token).apply();
  server=s;
  callback=new ConnectivityManager.NetworkCallback(){
   void retry(){main.post(()->{if(server==s){stopRemote();main.postDelayed(ensure,1200);}});}
   public void onLost(Network n){if(net.equals(n))retry();}
   public void onAvailable(Network n){if(!net.equals(n))retry();}
   public void onLinkPropertiesChanged(Network n,LinkProperties p){
    if(!net.equals(n))return;
    for(LinkAddress a:p.getLinkAddresses())if(a.getAddress().equals(s.socket.getInetAddress()))return;
    retry();
   }
  };
  try{cm.registerDefaultNetworkCallback(callback);s.start();}catch(Exception e){stopRemote();throw e;}
  Point p=size();x=p.x/2;y=p.y/2;
 }
 void stopRemote(){
  Server s=server;server=null;apps=null;if(s!=null)s.stop();
  if(callback!=null)try{cm.unregisterNetworkCallback(callback);}catch(Exception ignored){}
  callback=null;hide.run();
 }
 Point size(){Point p=new Point();wm.getDefaultDisplay().getRealSize(p);return p;}
 Runnable hide=()->{if(pointer!=null){wm.removeViewImmediate(pointer);pointer=null;}};
 void show(){
  int d=Math.max(26,size().x/52);
  WindowManager.LayoutParams lp=new WindowManager.LayoutParams(d,d,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
  lp.gravity=Gravity.TOP|Gravity.LEFT;lp.x=x-d/2;lp.y=y-d/2;
  if(pointer==null){
   View v=new View(this){
    protected void onDraw(Canvas c){
     Paint p=new Paint(1);float r=getWidth()/2f;
     p.setColor(0xff06101b);c.drawCircle(r,r,r,p);
     p.setColor(0xff63efd0);c.drawCircle(r,r,r*.81f,p);
     p.setColor(0xff06101b);c.drawCircle(r,r,r*.38f,p);
    }};
   wm.addView(v,lp);pointer=v;
  }else wm.updateViewLayout(pointer,lp);
  main.removeCallbacks(hide);main.postDelayed(hide,3500);
 }
 String execute(String cmd){
  if(getSystemService(android.app.KeyguardManager.class).isKeyguardLocked())return "Unlock TV first";
  if(cmd.equals("apps")||cmd.equals("rescan")||cmd.equals("previous")||cmd.startsWith("launch:")||cmd.startsWith("pin:")||cmd.startsWith("unpin:")||cmd.startsWith("first:")){
   try{
    String response=apps.command(cmd);
    if((cmd.equals("apps")||cmd.equals("rescan"))&&apps.recent.isEmpty()){
     AccessibilityNodeInfo root=getRootInActiveWindow();
     if(root!=null){
      if(root.getPackageName()!=null)apps.seen(root.getPackageName().toString());
      root.recycle();
     }
     if(!apps.recent.isEmpty())return apps.catalog(false);
    }
    return response;
   }catch(Exception e){return "App list unavailable";}
  }
  if(cmd.equals("tools"))return devices.snapshot();
  if(cmd.startsWith("dim:")){
   int value=Integer.parseInt(cmd.substring(4));
   return night.set(value,value>0&&night.warm);
  }
  if(cmd.equals("warm:on")||cmd.equals("warm:off"))return night.set(night.level,cmd.endsWith(":on"));
  if(cmd.startsWith("connect:"))return devices.action(cmd.substring(8),true);
  if(cmd.startsWith("disconnect:"))return devices.action(cmd.substring(11),false);
  if(cmd.equals("btSettings"))return Tools.openBluetooth(this);
  Point p=size();
  if(cmd.startsWith("move:")){
   String[] a=cmd.substring(5).split(",");
   x=Math.min(p.x-1,Math.max(0,x+Math.round(Float.parseFloat(a[0])*p.x/650)));
   y=Math.min(p.y-1,Math.max(0,y+Math.round(Float.parseFloat(a[1])*p.x/650)));
   show();return "ok";
  }
  if(cmd.equals("tap")||cmd.equals("long")||cmd.equals("scrollUp")||cmd.equals("scrollDown")){
   hide.run();
   if(!cmd.startsWith("scroll")){
    AccessibilityNodeInfo root=getRootInActiveWindow();
    try{
     if(root!=null && new Hit(x,y,cmd.equals("long")).activate(root,0))return "ok";
    }catch(RuntimeException ignored){}finally{if(root!=null)root.recycle();}
   }
   Path path=new Path();path.moveTo(x,y);int duration=cmd.equals("long")?700:100;
   if(cmd.startsWith("scroll")){path.lineTo(x,Math.max(1,Math.min(p.y-2,y+(cmd.equals("scrollUp")?1:-1)*p.y/3)));duration=220;}
   return result(dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,duration)).build(),null,null));
  }
  hide.run();
  if(cmd.equals("home"))return result(performGlobalAction(GLOBAL_ACTION_HOME));
  if(cmd.equals("back"))return result(performGlobalAction(GLOBAL_ACTION_BACK));
  AudioManager am=getSystemService(AudioManager.class);
  if(cmd.equals("levels")||cmd.startsWith("volume:")){
   int stream=AudioManager.STREAM_MUSIC;
   int min=android.os.Build.VERSION.SDK_INT>=28?am.getStreamMinVolume(stream):0;
   int max=am.getStreamMaxVolume(stream);
   boolean fixed=am.isVolumeFixed()||max<=min;
   if(cmd.equals("levels")){
    return "{\"level\":"+night.level+",\"volume\":"+am.getStreamVolume(stream)
     +",\"min\":"+min+",\"max\":"+max+",\"muted\":"+am.isStreamMute(stream)
     +",\"fixed\":"+fixed+"}";
   }
   if(fixed)return "This audio output has fixed volume";
   int v=Integer.parseInt(cmd.substring(7));
   if(v<min||v>max)return "Volume outside TV range";
   am.setStreamVolume(stream,v,0);
   return "ok";
  }
  if(cmd.equals("louder")||cmd.equals("quieter")||cmd.equals("mute")){
   am.adjustStreamVolume(3,cmd.equals("mute")?AudioManager.ADJUST_TOGGLE_MUTE:cmd.equals("louder")?1:-1,1);return "ok";
  }
  int key=cmd.equals("play")?85:cmd.equals("next")?87:cmd.equals("previous")?88:0;
  if(key!=0){for(int i=0;i<2;i++)am.dispatchMediaKeyEvent(new KeyEvent(i,key));return "ok";}
  int dir=cmd.equals("up")?View.FOCUS_UP:cmd.equals("down")?View.FOCUS_DOWN:cmd.equals("left")?View.FOCUS_LEFT:cmd.equals("right")?View.FOCUS_RIGHT:0;
  if(dir!=0||cmd.equals("ok")){
   int action=dir==View.FOCUS_UP?GLOBAL_ACTION_DPAD_UP:dir==View.FOCUS_DOWN?GLOBAL_ACTION_DPAD_DOWN:dir==View.FOCUS_LEFT?GLOBAL_ACTION_DPAD_LEFT:dir==View.FOCUS_RIGHT?GLOBAL_ACTION_DPAD_RIGHT:GLOBAL_ACTION_DPAD_CENTER;
   if(Build.VERSION.SDK_INT>=33 && performGlobalAction(action))return "ok";
  }
  AccessibilityNodeInfo root=getRootInActiveWindow();
  if(root==null)return "No accessible controls";
  AccessibilityNodeInfo node=root.findFocus(FOCUS_INPUT);
  if(dir!=0){
   AccessibilityNodeInfo to=(node==null?root:node).focusSearch(dir);
   if(to!=null && to.performAction(ACTION_FOCUS))return "ok";
   for(;node!=null;node=node.getParent())if(node.isScrollable() && node.performAction(cmd.equals("up")||cmd.equals("left")?ACTION_SCROLL_BACKWARD:ACTION_SCROLL_FORWARD))return "ok";
   return "Try the touchpad";
  }
  if(cmd.equals("ok")){
   for(;node!=null;node=node.getParent())if(node.performAction(ACTION_CLICK))return "ok";
   return "Try the touchpad";
  }
  if(node==null||!node.isEditable()||node.isPassword())return "Select a non-password text field";
  if(cmd.equals("enter"))return Build.VERSION.SDK_INT>=30?result(node.performAction(AccessibilityAction.ACTION_IME_ENTER.getId())):"Use the on-screen keyboard";
  String old=node.getText()==null||(Build.VERSION.SDK_INT>=26&&node.isShowingHintText())?"":node.getText().toString();
  int i=node.getTextSelectionStart(),j=node.getTextSelectionEnd();
  if(i<0||j<i||j>old.length())i=j=old.length();
  String add="";
  if(cmd.equals("clear")){i=0;j=old.length();}
  else if(cmd.equals("delete")){if(i==j&&i>0)i=old.offsetByCodePoints(i,-1);}
  else if(cmd.startsWith("type:"))add=cmd.substring(5);
  else return "Unknown command";
  Bundle b=new Bundle();b.putCharSequence(ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,old.substring(0,i)+add+old.substring(j));
  if(!node.performAction(ACTION_SET_TEXT,b))return "Field does not support typing";
  b.putInt(ACTION_ARGUMENT_SELECTION_START_INT,i+add.length());b.putInt(ACTION_ARGUMENT_SELECTION_END_INT,i+add.length());node.performAction(ACTION_SET_SELECTION,b);
  return "ok";
 }
 String result(boolean ok){return ok?"ok":"Unavailable on this screen";}
}
