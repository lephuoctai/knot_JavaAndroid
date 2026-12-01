package com.taile.knot;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class UiFixture implements AutoCloseable {
 final ServerSocket server;volatile boolean closed;volatile int status=200;volatile int members=1;
 final List<String> calls=Collections.synchronizedList(new ArrayList<>());
 volatile JSONArray knots=new JSONArray();
 volatile int photoWidth=20,photoHeight=30,shareReadStatus=200,shareWriteStatus=200;
 volatile long shareDelayMs=0;volatile boolean loseShareResponse=false;
 final java.util.Map<String,Boolean> shares=new java.util.concurrent.ConcurrentHashMap<>();
 final String jid="00000000-0000-4000-8000-000000000001";
 final Thread thread;volatile Socket active;
 UiFixture() throws Exception {
  server=new ServerSocket();server.setReuseAddress(true);server.bind(new InetSocketAddress("127.0.0.1",52829),10);
  thread=new Thread(()->{while(!closed)try{
   Socket client=server.accept();active=client;if(closed){client.close();break;}
   client.setSoTimeout(5000);try{respond(client);}finally{active=null;}
  }catch(IOException e){if(closed)break;}catch(Exception e){if(!closed)throw new RuntimeException(e);}},"knot-ui-fixture");
  thread.setDaemon(true);thread.start();
 }
 void respond(Socket socket)throws Exception {try(Socket s=socket){DataInputStream in=new DataInputStream(s.getInputStream());String first=in.readLine();if(first==null)return;String path=first.split(" ")[1];int length=0;String line;while((line=in.readLine())!=null&&!line.isEmpty())if(line.toLowerCase().startsWith("content-length:"))length=Integer.parseInt(line.substring(15).trim());byte[] body=new byte[length];in.readFully(body);calls.add(first);if(path.endsWith("/knots")&&first.startsWith("POST")){JSONObject k=new JSONObject(new String(body,StandardCharsets.UTF_8));k.put("imageUrl","http://127.0.0.1:52829/photo.jpg");knots.put(k);}if(path.endsWith("/share")){
 boolean post=first.startsWith("POST");int code=post?shareWriteStatus:shareReadStatus;
 if(shareDelayMs>0)Thread.sleep(shareDelayMs);
 if(post&&code==200){shares.put(path,new JSONObject(new String(body,StandardCharsets.UTF_8)).getBoolean("enabled"));if(loseShareResponse){loseShareResponse=false;return;}}
 boolean enabled=shares.getOrDefault(path,false);String token=(path.contains("/knots/")?"K":"J").repeat(43);
 JSONObject result=code==200?new JSONObject().put("enabled",enabled).put("token",token):new JSONObject().put("error","Share fixture rejected");
 byte[] bytes=result.toString().getBytes(StandardCharsets.UTF_8);OutputStream out=s.getOutputStream();out.write(("HTTP/1.1 "+code+" OK\r\nContent-Type: application/json\r\nContent-Length: "+bytes.length+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));out.write(bytes);return;
 }if(path.endsWith(".jpg")){android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(photoWidth,photoHeight,android.graphics.Bitmap.Config.ARGB_8888);ByteArrayOutputStream buffer=new ByteArrayOutputStream();b.compress(android.graphics.Bitmap.CompressFormat.JPEG,80,buffer);b.recycle();byte[] data=buffer.toByteArray();OutputStream out=s.getOutputStream();out.write(("HTTP/1.1 200 OK\r\nContent-Type: image/jpeg\r\nContent-Length: "+data.length+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));out.write(data);return;}JSONObject result=new JSONObject();int code=status;
 if(path.endsWith("/sessions")){result.put("email",new JSONObject(new String(body,StandardCharsets.UTF_8)).optString("email")).put("token","fixture-device");}
 else if(path.endsWith("/leave-preview")){result.put("ticket","00000000-0000-4000-8000-000000000009").put("memberCount",members);}
 else if(path.endsWith("/leave")){result.put("left",true).put("cleanupPending",members==1);}
 else if(path.endsWith("/logout")){result.put("ok",true);}
 else {result.put("id",jid).put("code","test22112026").put("version",1).put("memberCount",members).put("members",new JSONArray().put("test@example.invalid")).put("knots",knots);}
 if(code!=200)result=new JSONObject().put("error","Fixture rejected");byte[] bytes=result.toString().getBytes(StandardCharsets.UTF_8);OutputStream out=s.getOutputStream();out.write(("HTTP/1.1 "+code+" OK\r\nContent-Type: application/json\r\nContent-Length: "+bytes.length+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));out.write(bytes);out.flush();}}
 long count(String suffix){synchronized(calls){return calls.stream().filter(c->c.split(" ")[1].endsWith(suffix)).count();}}
 @Override public void close()throws Exception{closed=true;server.close();Socket client=active;if(client!=null)client.close();thread.interrupt();thread.join(3000);if(thread.isAlive())throw new IllegalStateException("Fixture thread did not stop");}
}
