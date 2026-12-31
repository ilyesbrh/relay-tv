package tv.lan.relay;
import java.net.*;
import java.nio.file.*;
public class Test {
 public static void main(String[] args)throws Exception{
 java.util.List<String> pins=new java.util.ArrayList<>();
 Server s=new Server(InetAddress.getByName("127.0.0.1"),Files.readAllBytes(Paths.get("app/src/main/assets/index.html")),(source,cmd)->{if(cmd.equals("apps")||cmd.equals("rescan"))return "{\"apps\": [{\"id\": \"app0\", \"name\": \"Cinema\"}, {\"id\": \"app1\", \"name\": \"Music\"}, {\"id\": \"app2\", \"name\": \"Stream\"}, {\"id\": \"app3\", \"name\": \"Photos\"}, {\"id\": \"app4\", \"name\": \"News\"}, {\"id\": \"app5\", \"name\": \"Games\"}, {\"id\": \"app6\", \"name\": \"Player\"}, {\"id\": \"app7\", \"name\": \"Browser\"}, {\"id\": \"app8\", \"name\": \"Example <test>\"}], \"pins\": [], \"recent\": [\"app0\", \"app5\"]}".replaceFirst("\\[\\]",pins.isEmpty()?"[]":"[\""+String.join("\",\"",pins)+"\"]");
 if(cmd.startsWith("icons:"))return "{}";
 if(cmd.startsWith("pin:"))pins.add(cmd.substring(4));
 if(cmd.startsWith("unpin:"))pins.remove(cmd.substring(6));
 if(cmd.startsWith("first:")){pins.remove(cmd.substring(6));pins.add(0,cmd.substring(6));}
 if(cmd.equals("levels"))return "{\"level\":0,\"volume\":6,\"min\":0,\"max\":15,\"muted\":false,\"fixed\":false}";
 if(cmd.equals("tools"))return "{\"level\": 0, \"warm\": false, \"note\": \"\", \"devices\": [{\"id\": \"one\", \"name\": \"Speaker <test>\", \"status\": \"Audio connected\", \"action\": \"Disconnect\"}, {\"id\": \"two\", \"name\": \"Earbuds\", \"status\": \"Audio disconnected\", \"action\": \"Reconnect\"}, {\"id\": \"three\", \"name\": \"Mouse\", \"status\": \"Paired\", \"action\": \"\"}]}";System.out.println(cmd);return "ok";});
 s.setup=Files.readAllBytes(Paths.get("app/src/main/assets/RelayTV-Setup.ps1"));s.start();System.out.println(s.url+"#"+s.pin);System.in.read();s.stop();
 }
}
