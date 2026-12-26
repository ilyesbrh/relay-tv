package tv.lan.relay;
import android.bluetooth.*;
import android.os.*;
import java.util.*;
import org.json.*;

final class Devices implements BluetoothProfile.ServiceListener {
 final Remote owner;
 BluetoothAdapter radio;
 BluetoothProfile audio;
 boolean opening,closed;
 final Map<String,BluetoothDevice> paired=new LinkedHashMap<>();
 final Map<String,String> ids=new HashMap<>();
 String note="";
 int sequence;
 Devices(Remote r){owner=r;}
 boolean allowed(){
  return Build.VERSION.SDK_INT<31||owner.checkSelfPermission("android.permission.BLUETOOTH_CONNECT")==0;
 }
 void close(){
  closed=true;
  if(audio!=null)try{radio.closeProfileProxy(BluetoothProfile.A2DP,audio);}catch(RuntimeException ignored){}
  audio=null;paired.clear();
 }
 public void onServiceConnected(int profile,BluetoothProfile proxy){
  opening=false;
  if(closed){try{radio.closeProfileProxy(profile,proxy);}catch(Exception ignored){}return;}
  audio=proxy;
 }
 public void onServiceDisconnected(int profile){opening=false;audio=null;}
 boolean isAudio(BluetoothDevice d){
  BluetoothClass cls=d.getBluetoothClass();
  ParcelUuid[] list=d.getUuids();
  if(list!=null)for(ParcelUuid u:list)if(u.toString().startsWith("0000110b-"))return true;
  return cls!=null && cls.getMajorDeviceClass()==BluetoothClass.Device.Major.AUDIO_VIDEO;
 }
 String snapshot(){
  JSONObject out=new JSONObject();JSONArray list=new JSONArray();
  try{
   out.put("level",owner.night.level).put("warm",owner.night.warm).put("devices",list);
   paired.clear();
   if(!allowed())return out.put("note","On the TV, open TV tools and allow Nearby devices.").toString();
   BluetoothManager manager=owner.getSystemService(BluetoothManager.class);
   radio=manager==null?null:manager.getAdapter();
   if(radio==null||!radio.isEnabled())return out.put("note","Bluetooth is off or unavailable.").toString();
   if(audio==null&&!opening)opening=radio.getProfileProxy(owner,this,BluetoothProfile.A2DP);
   for(BluetoothDevice d:radio.getBondedDevices()){
    String key=ids.get(d.getAddress());
    if(key==null){key=UUID.randomUUID().toString();ids.put(d.getAddress(),key);}
    paired.put(key,d);
    String label=d.getName();
    if(Build.VERSION.SDK_INT>=30 && d.getAlias()!=null)label=d.getAlias();
    int state=audio==null?0:audio.getConnectionState(d);
    boolean capable=isAudio(d)||state!=0;
    String status=!capable?"Paired · TV settings":audio==null?"Audio unavailable":
       state==2?"Audio connected":state==1?"Connecting…":state==3?"Disconnecting…":"Audio disconnected";
    list.put(new JSONObject().put("name",label==null?"Accessory":label).put("id",key)
     .put("status",status).put("action",!capable||audio==null||state==1||state==3?"":state==2?"Disconnect":"Reconnect"));
   }
   String msg=note;
   if(msg.isEmpty()&&list.length()==0)msg="No paired devices. Pair in TV settings.";
   if(msg.isEmpty()&&opening)msg="Opening Bluetooth audio…";
   return out.put("note",msg).toString();
  }catch(Exception e){return "{\"note\":\"Bluetooth unavailable. Check Nearby devices on TV.\",\"devices\":[]}";}
 }
 String action(String key,boolean connect){
  BluetoothDevice device=paired.get(key);
  BluetoothProfile proxy=audio;
  if(!allowed()||proxy==null||device==null||closed)return "Refresh Bluetooth devices";
  try{
   if(!isAudio(device)&&proxy.getConnectionState(device)==0)return "Use TV settings for input devices";
  }catch(RuntimeException e){return "Refresh Bluetooth devices";}
  int ticket=++sequence;
  note=connect?"Requesting audio connection…":"Requesting audio disconnect…";
  new Thread(()->{
   boolean accepted=false;
   try{
    // Optional A2DP methods on some TV builds. Respect platform access checks.
    accepted=Boolean.TRUE.equals(BluetoothA2dp.class.getMethod(connect?"connect":"disconnect",BluetoothDevice.class).invoke(proxy,device));
   }catch(Exception|LinkageError ignored){}
   boolean ok=accepted;
   owner.main.post(()->{
    if(ticket!=sequence||closed)return;
    note=ok?"Request sent. Checking audio status…":"TV declined this request. Try Bluetooth settings.";
    if(ok)owner.main.postDelayed(()->{
     if(ticket!=sequence||closed)return;
     try{note=proxy.getConnectionState(device)==(connect?2:0)?"":"No change. Check device power and other connections.";}
     catch(RuntimeException e){note="Check Bluetooth on TV.";}
    },6500);
   });
  },"relay-audio").start();
  return "ok";
 }
}
