package tv.lan.relay;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;

public class Updates extends Activity {
 static final String SITE=BuildConfig.UPDATE_BASE;
 static final AtomicBoolean busy=new AtomicBoolean();
 static final Handler ui=new Handler(Looper.getMainLooper());
 static volatile Updates active;
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("updates",0);}
 static boolean auto(Context c){return prefs(c).getBoolean("auto",false);}
 static boolean canInstall(Context c){return Build.VERSION.SDK_INT<26 || c.getPackageManager().canRequestPackageInstalls();}
 static void report(Context c,String s){
  prefs(c).edit().putString("status",s).apply();
  ui.post(()->{if(active!=null)active.status.setText(s);});
 }
 static long code(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
 static byte[] read(String file,int limit)throws Exception{
  URL url=new URL(SITE+file);
  for(int attempt=0;attempt<6;attempt++){
  HttpURLConnection con=(HttpURLConnection)url.openConnection();
  con.setConnectTimeout(9000);con.setReadTimeout(14000);con.setUseCaches(false);
  con.setInstanceFollowRedirects(false);con.setRequestProperty("Cache-Control","no-cache");
  try{
   int status=con.getResponseCode();
   if(status==301||status==302||status==303||status==307||status==308){
    URL next=new URL(url,con.getHeaderField("Location"));
    if(!"https".equals(next.getProtocol())||next.getUserInfo()!=null||
       !(next.getHost().equals(url.getHost())||("github.com".equals(url.getHost())&&
       ("release-assets.githubusercontent.com".equals(next.getHost())||"objects.githubusercontent.com".equals(next.getHost())))))throw new IOException();
    url=next;
    continue;
   }
   if(status!=200)throw new IOException();
   try(InputStream in=con.getInputStream();ByteArrayOutputStream buf=new ByteArrayOutputStream()){
    byte[] b=new byte[16384];int n;
    while((n=in.read(b))>0){if(buf.size()+n>limit)throw new IOException();buf.write(b,0,n);}
    return buf.toByteArray();
   }
  }finally{con.disconnect();}
  }
  throw new IOException("Too many redirects");
 }
 static void daily(Context c){
  if(SITE.isEmpty()||!auto(c)||!canInstall(c))return;
  long delta=System.currentTimeMillis()-prefs(c).getLong("last",0);
  if(delta<0||delta>=86400000L)check(c,true);
 }
 static void check(Context context,boolean background){
  Context c=context.getApplicationContext();
  if(SITE.isEmpty()){report(c,"No update server configured for this build.");return;}
  if(!busy.compareAndSet(false,true))return;
  report(c,"Checking for a newer signed version…");
  new Thread(()->{
   File tmp=new File(c.getCacheDir(),"relay-update.apk");
   try{
    PackageManager pm=c.getPackageManager();
    String pkg=c.getPackageName();
    int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
    PackageInfo installed=pm.getPackageInfo(pkg,flags);
    JSONObject data=new JSONObject(new String(read("release.json",4096),"UTF-8"));
    int version=data.getInt("versionCode");
    if(version<=code(installed)){
     report(c,"Relay TV "+installed.versionName+" is up to date.");
     prefs(c).edit().putLong("last",System.currentTimeMillis()).apply();return;
    }
    if(!canInstall(c)){
     report(c,"Update available. Select Install permission, allow Relay TV, then update.");return;
    }
    if(background&&prefs(c).getInt("manual",0)==version){report(c,"Android needs your confirmation. Select Check & update.");return;}
    byte[] apk=read("RelayTV.apk",16*1024*1024);
    StringBuilder digest=new StringBuilder();
    for(byte b:MessageDigest.getInstance("SHA-256").digest(apk))digest.append(String.format(java.util.Locale.US,"%02x",b&255));
    if(!digest.toString().equalsIgnoreCase(data.getString("sha256")))throw new SecurityException();
    try(FileOutputStream file=new FileOutputStream(tmp)){file.write(apk);}
    PackageInfo update=pm.getPackageArchiveInfo(tmp.getAbsolutePath(),flags);
    if(update==null||!pkg.equals(update.packageName)||code(update)!=version||!sameSigner(installed,update))throw new SecurityException();
    if(background?!auto(c):active==null){report(c,"Update ready. Select Check & update.");return;}
    install(c,apk,version,background);
    prefs(c).edit().putLong("last",System.currentTimeMillis()).apply();
   }catch(SecurityException e){report(c,"Update verification or permission check failed. Nothing installed.");}
   catch(Exception e){report(c,"Could not update. Check internet access and try again.");}
   finally{tmp.delete();busy.set(false);}
  },"relay-update").start();
 }
 static boolean sameSigner(PackageInfo a,PackageInfo b){
  android.content.pm.Signature[] left,right;
  if(Build.VERSION.SDK_INT>=28){
   if(a.signingInfo==null||b.signingInfo==null)return false;
   left=a.signingInfo.getApkContentsSigners();right=b.signingInfo.getApkContentsSigners();
  }else{left=a.signatures;right=b.signatures;}
  return left!=null&&left.length>0&&Arrays.equals(left,right);
 }
 static void install(Context c,byte[] apk,int version,boolean background)throws Exception{
  PackageInstaller installer=c.getPackageManager().getPackageInstaller();
  PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
  params.setAppPackageName(c.getPackageName());params.setSize(apk.length);
  if(Build.VERSION.SDK_INT>=31)params.setRequireUserAction(background?PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED:PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
  int id=installer.createSession(params);
  try(PackageInstaller.Session session=installer.openSession(id)){
   try(OutputStream stream=session.openWrite("base.apk",0,apk.length)){
    stream.write(apk);session.fsync(stream);
   }
   Intent status=new Intent(c,Result.class).putExtra("background",background).putExtra("version",version);
   int f=PendingIntent.FLAG_UPDATE_CURRENT;
   if(Build.VERSION.SDK_INT>=31)f|=PendingIntent.FLAG_MUTABLE;
   PendingIntent receiver=PendingIntent.getBroadcast(c,id,status,f);
   report(c,"Verified update. Waiting for Android…");
   session.commit(receiver.getIntentSender());
  }catch(Exception e){installer.abandonSession(id);throw e;}
 }
 public static class Result extends BroadcastReceiver{
  public void onReceive(Context c,Intent intent){
   int result=intent.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
   if(result==PackageInstaller.STATUS_PENDING_USER_ACTION){
    Intent confirm=intent.getParcelableExtra(Intent.EXTRA_INTENT);
    if(!intent.getBooleanExtra("background",true)&&active!=null&&confirm!=null){
     try{active.startActivity(confirm);return;}catch(RuntimeException ignored){}
    }
    int id=intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID,-1);
    prefs(c).edit().putInt("manual",intent.getIntExtra("version",0)).apply();
    if(id>=0)try{c.getPackageManager().getPackageInstaller().abandonSession(id);}catch(Exception ignored){}
    report(c,"Android needs confirmation. Select Check & update.");
   }else if(result==PackageInstaller.STATUS_SUCCESS)report(c,"Update complete. Check Accessibility if the remote is offline.");
   else report(c,"Installation was cancelled or blocked. Select Check & update to retry.");
  }
 }
 TextView status,permissions;
 LinearLayout box;
 Button toggle;
 TextView text(String value,int size){
  TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(0xffe6f4ff);
  v.setPadding(0,8,0,8);box.addView(v);return v;
 }
 LinearLayout row(){LinearLayout r=new LinearLayout(this);box.addView(r);return r;}
 Button btn(LinearLayout row,String name,View.OnClickListener action){
  Button b=new Button(this);Tools.style(b);b.setText(name);b.setOnClickListener(action);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,Tools.dp(b,44));lp.setMargins(0,8,16,8);row.addView(b,lp);return b;
 }
 void settings(String action){
  try{
   Intent i=new Intent(action);
   if(!action.equals(Settings.ACTION_ACCESSIBILITY_SETTINGS))i.setData(Uri.parse("package:"+getPackageName()));
   startActivity(i);
  }catch(Exception ignored){startActivity(new Intent(Settings.ACTION_SETTINGS));}
 }
 void refresh(){
  toggle.setText("Auto updates  ·  "+(auto(this)?"On":"Off"));
  status.setText(prefs(this).getString("status","Check for an update or turn on automatic updates."));
  permissions.setText("Install permission  "+(canInstall(this)?"ON":"OFF")+"     /     Accessibility  "+(Remote.live!=null?"CONNECTED":"OFF"));
 }
 protected void onResume(){super.onResume();active=this;refresh();}
 protected void onPause(){if(active==this)active=null;super.onPause();}
 protected void onCreate(Bundle b){
  super.onCreate(b);
  ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xff0a1623);
  box=new LinearLayout(this);box.setOrientation(1);int gap=Tools.dp(box,32);
  box.setPadding(gap,gap,gap,gap);scroll.addView(box);setContentView(scroll);
  text("Relay TV   /   Updates",25);
  status=text("",16);status.setTextColor(0xff67f0cd);
  LinearLayout top=row();
  Button checkNow=btn(top,"Check & update",v->check(this,false));
  toggle=btn(top,"",v->{
   boolean value=!auto(this);
   prefs(this).edit().putBoolean("auto",value).apply();refresh();
   if(value&&!canInstall(this))settings(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
   else if(value)daily(this);
  });
  if(Build.VERSION.SDK_INT<31||SITE.isEmpty())toggle.setVisibility(View.GONE);
  if(!SITE.isEmpty()&&Build.VERSION.SDK_INT>=26)btn(top,"Install permission",v->settings(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES));
  text("Auto updates check daily while Relay runs. Signed updates can restart the remote. Android may require confirmation.",15);
  permissions=text("",16);
  text("If Accessibility switches off, check App info for Allow restricted settings. Some TVs omit this option.",15);
  LinearLayout bottom=row();
  btn(bottom,"App info",v->settings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS));
  btn(bottom,"Accessibility",v->settings(Settings.ACTION_ACCESSIBILITY_SETTINGS));
  btn(bottom,"Done",v->finish());
  if(SITE.isEmpty()){checkNow.setEnabled(false);report(this,"No update server configured for this build.");}
  else checkNow.requestFocus();
 }
}
