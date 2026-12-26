package tv.lan.relay;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.util.*;
import org.json.*;

// Only exported launcher entries can be selected. Browser input never becomes an Intent.
final class AppList {
 final Remote owner;
 final Map<String,ResolveInfo> entries=new HashMap<>();
 final Map<String,String> titles=new HashMap<>();
 final ArrayList<String> pins=new ArrayList<>();
 final LinkedList<String> recent=new LinkedList<>();
 final android.util.LruCache<String,String> images=new android.util.LruCache<>(64);
 boolean loaded;
 AppList(Remote owner){this.owner=owner;}
 void scan(){
  PackageManager pm=owner.getPackageManager();
  Map<String,ResolveInfo> found=new LinkedHashMap<>();
  for(String cat:new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}){
   Intent filter=new Intent(Intent.ACTION_MAIN).addCategory(cat);
   for(ResolveInfo ri:pm.queryIntentActivities(filter,0)){
    ActivityInfo a=ri.activityInfo;
    if(a==null||!a.exported||!a.enabled||!a.applicationInfo.enabled||a.packageName.equals(owner.getPackageName()))continue;
    if(a.permission!=null && owner.checkSelfPermission(a.permission)!=PackageManager.PERMISSION_GRANTED)continue;
    if(!found.containsKey(a.packageName))found.put(a.packageName,ri);
   }
  }
  entries.clear();entries.putAll(found);titles.clear();
  for(String id:entries.keySet()){
   CharSequence label=null;
   try{label=entries.get(id).loadLabel(pm);}catch(RuntimeException ignored){}
   titles.put(id,label==null?id:label.toString());
  }
  if(!loaded){
   for(String id:owner.prefs().getString("pinnedApps","").split(","))if(entries.containsKey(id)&&!pins.contains(id))pins.add(id);
  }
  pins.retainAll(entries.keySet());recent.retainAll(entries.keySet());loaded=true;
 }
 void seen(String id){
  if(!entries.containsKey(id)||id.equals(recent.peekFirst()))return;
  recent.remove(id);recent.addFirst(id);
  if(recent.size()>6)recent.removeLast();
 }
 String catalog(boolean reload)throws Exception{
  if(!loaded||reload)scan();
  ArrayList<String> ids=new ArrayList<>(entries.keySet());
  Collections.sort(ids,(a,b)->titles.get(a).compareToIgnoreCase(titles.get(b)));
  JSONArray apps=new JSONArray();
  for(String id:ids)apps.put(new JSONObject().put("id",id).put("name",titles.get(id)));
  return new JSONObject().put("apps",apps).put("pins",new JSONArray(pins)).put("recent",new JSONArray(recent)).toString();
 }
 String command(String cmd)throws Exception{
  if(cmd.equals("apps")||cmd.equals("rescan"))return catalog(cmd.equals("rescan"));
  if(!loaded)scan();
  if(cmd.equals("previous"))return recent.size()<2?"Switch between two apps first":open(recent.get(1));
  String[] parts=cmd.split(":",2);
  if(parts.length!=2||!entries.containsKey(parts[1]))return "Refresh the app list";
  String id=parts[1];
  switch(parts[0]){
   case "launch":return open(id);
   case "pin":
    if(!pins.contains(id)){
     if(pins.size()>=12)return "Remove a shortcut before adding another";
     pins.add(id);
    }
    break;
   case "unpin":pins.remove(id);break;
   case "first":if(!pins.remove(id))return "Pin the app first";pins.add(0,id);break;
   default:return "Unknown action";
  }
  owner.prefs().edit().putString("pinnedApps",android.text.TextUtils.join(",",pins)).apply();
  return "ok";
 }
 String open(String id){
  PackageManager pm=owner.getPackageManager();
  try{
   Intent intent=pm.getLeanbackLaunchIntentForPackage(id);
   if(intent==null){
    ActivityInfo a=entries.get(id).activityInfo;
    intent=Intent.makeMainActivity(new ComponentName(a.packageName,a.name));
   }
   intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
   owner.startActivity(intent);
   seen(id);return "ok";
  }catch(RuntimeException e){return "TV could not open this app. Refresh Apps.";}
 }
 // Icon rendering runs on the HTTP worker using a snapshot of the allowed entries.
 String icons(Map<String,ResolveInfo> requested)throws Exception{
  JSONObject data=new JSONObject();
  for(String id:requested.keySet()){
   String result=images.get(id);
   if(result==null)try{
    Drawable icon=requested.get(id).loadIcon(owner.getPackageManager());
    if(icon==null)continue;
    Bitmap image=Bitmap.createBitmap(80,80,Bitmap.Config.ARGB_8888);
    icon.setBounds(0,0,80,80);icon.draw(new Canvas(image));
    ByteArrayOutputStream stream=new ByteArrayOutputStream();
    image.compress(Bitmap.CompressFormat.PNG,100,stream);
    result=Base64.encodeToString(stream.toByteArray(),Base64.NO_WRAP);
    images.put(id,result);
   }catch(RuntimeException ignored){continue;}
   data.put(id,result);
  }
  return data.toString();
 }
}
