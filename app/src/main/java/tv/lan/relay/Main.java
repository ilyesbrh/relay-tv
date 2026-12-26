package tv.lan.relay;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.google.zxing.*;
import com.google.zxing.common.BitMatrix;

public class Main extends Activity {
 LinearLayout box;
 Remote prev;
 Server shown;
 String error="";
 Handler h=new Handler();
 int mint=0xff67f0cd, ink=0xff0a1623;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 void line(String s,int size,int color){
  TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
  v.setPadding(0,dp(4),0,dp(4));box.addView(v);
 }
 String diagnostic="";
 String status(){
  String enabled="?";
  try{
   String list=android.provider.Settings.Secure.getString(getContentResolver(),android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
   ComponentName self=new ComponentName(this,Remote.class);
   enabled="off";
   if(list!=null)for(String id:list.split(":")){
    if(self.equals(ComponentName.unflattenFromString(id)))enabled="on";
   }
  }catch(RuntimeException ignored){}
  return "Android "+Build.VERSION.RELEASE+"   •   Setting "+enabled+"   •   "+Remote.stage;
 }
 Runnable watch=new Runnable(){public void run(){
  Remote r=Remote.live;
  if((r==null && !diagnostic.equals(status())) || r!=prev || (r!=null && shown!=r.server)) render();
  h.postDelayed(this,600);
 }};
 protected void onResume(){super.onResume();render();h.postDelayed(watch,600);}
 protected void onPause(){h.removeCallbacks(watch);super.onPause();}
 void render(){
  Remote r=prev=Remote.live;
  Server s=shown=r==null?null:r.server;
  LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);row.setBackgroundColor(ink);
  row.setPadding(dp(48),0,dp(48),0);
  box=new LinearLayout(this);box.setOrientation(1);
  row.addView(box,new LinearLayout.LayoutParams(0,-2,1));
  line("R E L A Y   /   TV  "+BuildConfig.VERSION_NAME+"     •     "+(s==null?"OFFLINE":"LIVE"),15,mint);
  line(r==null?"Enable TV control":s==null?"Ready to connect":"Connect your remote",31,-1);
  if(s!=null){
   line("Scan or open this address on the same network",17,0xffb1c6da);
   line(s.url+"#"+s.pin,23,-1);
   line("Private link · Unencrypted LAN · Home leaves it running.",15,0xffb1c6da);
   try{
    BitMatrix m=new MultiFormatWriter().encode(s.url+"#"+s.pin,BarcodeFormat.QR_CODE,420,420);
    Bitmap b=Bitmap.createBitmap(420,420,Bitmap.Config.ARGB_8888);
    for(int y=0;y<420;y++)for(int x=0;x<420;x++)b.setPixel(x,y,m.get(x,y)?Color.BLACK:Color.WHITE);
    ImageView qr=new ImageView(this);qr.setImageBitmap(b);row.addView(qr,dp(194),dp(194));
   }catch(Exception ignored){}
  }else{
   line(r==null?"In Accessibility, enable Relay TV and return here. Relay can read controls, tap and type. The LAN remote starts automatically on a private network.":"Use a phone or computer on the same trusted network. Start creates a private link. Traffic is unencrypted.",18,0xffb1c6da);
  }
  if(s==null)line(diagnostic=status(),15,mint);
  if(!error.isEmpty())line(error,16,0xffffaa88);
  Button b=new Button(this);b.setText(r==null?"Open Accessibility":s==null?(r.wanted?"Cancel retry":"Start"):"Stop");
  b.setTextColor(ink);b.setAllCaps(false);b.setTextSize(18);
  GradientDrawable bg=new GradientDrawable();bg.setColor(mint);bg.setCornerRadius(dp(14));b.setBackground(bg);

  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(52));lp.topMargin=dp(18);LinearLayout buttons=new LinearLayout(this);
  box.addView(buttons,lp);
  buttons.addView(b,-2,-1);
  Tools.style(b);
  if(r!=null){
   Button t=new Button(this);t.setText("TV tools");Tools.style(t);
   t.setOnClickListener(v->startActivity(new Intent(this,Tools.class)));
   LinearLayout.LayoutParams tl=new LinearLayout.LayoutParams(-2,-1);tl.leftMargin=dp(12);buttons.addView(t,tl);
   line(r.startup.isEmpty()?"Start with TV  "+(r.auto()?"ON":"OFF")+"     /     Dimmer  "+r.night.level+"%     /     Bluetooth":r.startup,14,0xffbbcfdd);
  }
  Button update=new Button(this);Tools.style(update);update.setText("Updates");
  update.setOnClickListener(v->startActivity(new Intent(this,Updates.class)));
  LinearLayout.LayoutParams ul=new LinearLayout.LayoutParams(-2,-1);ul.leftMargin=dp(12);buttons.addView(update,ul);
  b.setOnClickListener(v->{
   error="";
   if(r==null){
    Remote.stage="No connection yet";
    try{startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS));}
    catch(Exception e){startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));}
    return;
   }
   if(r.wanted)r.pauseRemote();else r.enableRemote();
   render();
  });
  setContentView(row);b.requestFocus();
 }
}
