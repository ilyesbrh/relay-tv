package tv.lan.relay;
import java.net.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
import java.security.SecureRandom;
import static java.nio.charset.StandardCharsets.*;

final class Server {
 interface Sink {String handle(Server source,String command) throws Exception;}
 final ServerSocket socket;
 final String url,pin,token,host;
 final byte[] page;
 byte[] setup;
 final Sink sink;
 final ThreadPoolExecutor pool=new ThreadPoolExecutor(4,4,0,TimeUnit.SECONDS,new ArrayBlockingQueue<Runnable>(12));
 int failures;
 long blocked;
 Server(InetAddress addr,byte[] page,Sink sink)throws IOException{this(addr,page,null,sink);}
 Server(InetAddress addr,byte[] page,String saved,Sink sink)throws IOException{
  this.page=page;this.sink=sink;
  SecureRandom rng=new SecureRandom();
  pin=String.valueOf(10000000+rng.nextInt(90000000));
  token=saved!=null?saved:new UUID(rng.nextLong(),rng.nextLong()).toString();
  ServerSocket tmp;
  try{tmp=new ServerSocket(8080,16,addr);}catch(BindException e){tmp=new ServerSocket(0,16,addr);}
  socket=tmp;host=addr.getHostAddress()+":"+socket.getLocalPort();url="http://"+host+"/";
 }
 void start(){
  new Thread(()->{
   while(!socket.isClosed())try{
    Socket c=socket.accept();
    try{pool.execute(()->serve(c));}catch(RejectedExecutionException e){c.close();}
   }catch(IOException e){break;}
  }).start();
 }
 void stop() {try{socket.close();}catch(IOException ignored){}pool.shutdownNow();}
 synchronized String login(String guess){
  long now=System.nanoTime();
  if(blocked!=0 && now<blocked)return "Wait 30 seconds";
  if(pin.equals(guess)){failures=0;return token;}
  if(++failures>=6){blocked=now+30000000000L;failures=0;}
  return "Check the link on your TV";
 }
 void serve(Socket client){
  try(Socket c=client){
   c.setSoTimeout(2500);c.setTcpNoDelay(true);
   InputStream in=new BufferedInputStream(c.getInputStream());
   StringBuilder head=new StringBuilder();
   long deadline=System.nanoTime()+3000000000L;
   while(head.length()<8192){
    int a=in.read();if(a<0 || System.nanoTime()>deadline)return;
    head.append((char)a);int n=head.length();
    if(a==10 && n>=4 && head.substring(n-4).equals("\r\n\r\n"))break;
   }
   String[] lines=head.toString().split("\r\n");
   Map<String,String> headers=new HashMap<>();
   for(int i=1;i<lines.length;i++){
    int j=lines[i].indexOf(':');if(j<1)return;
    if(headers.put(lines[i].substring(0,j).toLowerCase(Locale.US),lines[i].substring(j+1).trim())!=null)return;
   }
   if(!host.equals(headers.get("host")) || headers.containsKey("transfer-encoding"))return;
   boolean get=lines[0].equals("GET / HTTP/1.1");
   boolean script=setup!=null&&lines[0].equals("GET /RelayTV-Setup.ps1 HTTP/1.1");
   byte[] data=script?setup:page;
   if(!get&&!script){
    String reply="Denied";
    if(lines[0].equals("POST /api HTTP/1.1") && ("http://"+host).equals(headers.get("origin")) && headers.containsKey("x-relay")){
     int size=Integer.parseInt(headers.get("content-length"));if(size<1||size>4096)return;
     byte[] bytes=new byte[size];
     for(int off=0;off<size;){
      int n=in.read(bytes,off,size-off);if(n<1||System.nanoTime()>deadline)return;off+=n;
     }
     String cmd=new String(bytes,UTF_8);
     if(cmd.startsWith("pair:"))reply=login(cmd.substring(5));
     else if(token.equals(headers.get("x-relay")))reply=cmd.equals("ping")?"ok":sink.handle(this,cmd);
    }
    data=reply.getBytes(UTF_8);
   }
   OutputStream out=c.getOutputStream();
   String mime=script?"application/octet-stream\r\nContent-Disposition: attachment; filename=RelayTV-Setup.ps1":"text/"+(get?"html":"plain")+"; charset=utf-8";
   out.write(("HTTP/1.1 200 OK\r\nX-Content-Type-Options: nosniff\r\nContent-Type: "+mime+"\r\nCache-Control: no-store\r\nX-Frame-Options: DENY\r\nReferrer-Policy: no-referrer\r\nContent-Security-Policy: default-src 'none'; img-src data:; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'\r\nConnection: close\r\nContent-Length: "+data.length+"\r\n\r\n").getBytes(US_ASCII));
   out.write(data);out.flush();
  }catch(Exception ignored){}
 }
}
