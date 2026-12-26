package tv.lan.relay;
import android.app.*;
import android.content.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

public class Tools extends Activity {
 Remote r;
 LinearLayout content,rows;
 TextView level,notice;
 SeekBar slider;
 Button warmth,permission;
 String previous="";
 Handler h=new Handler(Looper.getMainLooper());
 static int dp(View v,int n){return Math.round(v.getResources().getDisplayMetrics().density*n);}
 static void style(Button b){
  b.setAllCaps(false);b.setTextSize(16);b.setMinimumHeight(0);b.setMinHeight(0);
  b.setPadding(dp(b,15),0,dp(b,15),0);
  b.setOnFocusChangeListener((v,on)->paint(b,on));
  paint(b,b.hasFocus());
 }
 static void paint(Button b,boolean on){
  GradientDrawable bg=new GradientDrawable();bg.setColor(on?0xff67f0cd:0xff22394f);
  bg.setCornerRadius(dp(b,10));b.setBackground(bg);b.setTextColor(on?0xff081729:0xfff0f7ff);
 }
 static String openBluetooth(Context c){
  for(String action:new String[]{android.provider.Settings.ACTION_BLUETOOTH_SETTINGS,android.provider.Settings.ACTION_SETTINGS})
   try{c.startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return "ok";}catch(Exception ignored){}
  return "Open TV settings";
 }
 TextView label(LinearLayout parent,String text,int size){
  TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(size>20?0xffffffff:0xffc7dce9);
  t.setPadding(0,dp(t,6),0,dp(t,6));parent.addView(t);return t;
 }
 LinearLayout row(LinearLayout parent){
  LinearLayout v=new LinearLayout(this);v.setGravity(Gravity.CENTER_VERTICAL);parent.addView(v,-1,-2);return v;
 }
 Button button(LinearLayout p,String text,View.OnClickListener action){
  Button b=new Button(this);b.setText(text);style(b);b.setOnClickListener(action);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(b,42));lp.setMargins(0,dp(b,4),dp(b,9),dp(b,4));p.addView(b,lp);return b;
 }
 protected void onCreate(Bundle saved){
  super.onCreate(saved);r=Remote.live;if(r==null){finish();return;}
  ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xff0a1623);
  content=new LinearLayout(this);content.setOrientation(1);int space=dp(scroll,32);
  content.setPadding(space,space/2,space,space);scroll.addView(content);setContentView(scroll);
  LinearLayout first=row(content);
  Button off=button(first,"Dimmer off",v->adjust(0,false));
  button(first,autoLabel(),v->{r.setAuto(!r.auto());((Button)v).setText(autoLabel());});
  button(first,"Done",v->finish());
  label(content,"Stop pauses the LAN remote until the next reboot. Turn off automatic startup to keep it manual.",14);
  level=label(content,"Night dimmer",22);
  LinearLayout controls=row(content);
  slider=new SeekBar(this);slider.setMax(85);slider.setKeyProgressIncrement(5);slider.setFocusable(true);
  slider.setContentDescription("Dimming percentage");
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(slider,46),1);lp.rightMargin=space/2;
  controls.addView(slider,lp);
  slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar s,int value,boolean user){if(user)adjust(value,r.night.warm);}
   public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
  });
  button(controls,"50%",v->adjust(50,r.night.warm));
  warmth=button(controls,"Warm",v->adjust(r.night.level==0?35:r.night.level,!r.night.warm));
  label(content,"Bluetooth",22);
  LinearLayout actions=row(content);
  permission=button(actions,"Allow Nearby devices",v->{
   if(Build.VERSION.SDK_INT>=31)requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"},41);
  });
  button(actions,"TV Bluetooth settings",v->openBluetooth(this));
  button(actions,"Refresh",v->{r.devices.note="";previous="";refresh();});
  notice=label(content,"",15);
  rows=new LinearLayout(this);rows.setOrientation(1);content.addView(rows,-1,-2);
  off.requestFocus();
 }
 String autoLabel(){return "Start with TV  ·  "+(r.auto()?"On":"Off");}
 void adjust(int value,boolean warm){
  String message=r.night.set(value,warm);
  if(!message.equals("ok"))Toast.makeText(this,message,Toast.LENGTH_SHORT).show();
  updateNight();
 }
 void updateNight(){
  level.setText("Night dimmer   "+r.night.level+"%");
  warmth.setText(r.night.warm?"Warm on":"Warm off");slider.setProgress(r.night.level);
 }
 void refresh(){
  if(r==null||r!=Remote.live||r.devices==null){finish();return;}
  updateNight();
  permission.setVisibility(r.devices.allowed()?View.GONE:View.VISIBLE);
  try{
   JSONObject data=new JSONObject(r.devices.snapshot());
   JSONArray devices=data.getJSONArray("devices");
   String note=data.optString("note");
   notice.setText(note.isEmpty()?"Audio controls depend on your TV. Manage other accessories in TV settings.":note);
   if(previous.equals(devices.toString()))return;
   previous=devices.toString();
   View focused=getCurrentFocus();Object tag=focused==null?null:focused.getTag();
   rows.removeAllViews();
   for(int i=0;i<devices.length();i++){
    JSONObject d=devices.getJSONObject(i);
    String action=d.getString("action"),key=d.getString("id");
    LinearLayout line=row(rows);
    TextView title=label(line,d.getString("name")+"   ·   "+d.getString("status"),16);
    title.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
    Button ctl=button(line,action.isEmpty()?"TV settings":action,v->{
     if(action.isEmpty())openBluetooth(this);
     else{String response=r.devices.action(key,action.equals("Reconnect"));notice.setText(response.equals("ok")?r.devices.note:response);}
    });
    ctl.setTag(key);if(key.equals(tag))ctl.requestFocus();
   }
  }catch(Exception e){notice.setText("Bluetooth unavailable");}
 }
 Runnable tick=new Runnable(){public void run(){refresh();if(!isFinishing())h.postDelayed(this,1600);}};
 protected void onResume(){super.onResume();if(!isFinishing())tick.run();}
 protected void onPause(){h.removeCallbacks(tick);super.onPause();}
}
