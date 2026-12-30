package com.feige.musetv;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class Server {
    public static final int PORT=18099;
    private static boolean started=false;
    private static Context ctx;
    public static String pairCode(Context c){
        SharedPreferences sp=c.getSharedPreferences("musetv",Context.MODE_PRIVATE);
        String code=sp.getString("code",null);
        if(code==null){ code=String.format("%06d",new Random().nextInt(1000000)); sp.edit().putString("code",code).apply(); }
        return code;
    }
    public static synchronized void start(Context c){
        ctx=c.getApplicationContext();
        if(started) return; started=true;
        new Thread(new Runnable(){public void run(){ try{ ServerSocket ss=new ServerSocket(PORT); while(true){ final Socket s=ss.accept(); new Thread(new Runnable(){public void run(){handle(s);}}).start(); } }catch(Exception e){ started=false; } }}).start();
    }
    private static void handle(Socket s){
        try{
            s.setSoTimeout(10000);
            BufferedReader in=new BufferedReader(new InputStreamReader(s.getInputStream(),StandardCharsets.UTF_8));
            String line=in.readLine(); if(line==null){s.close();return;}
            String[] parts=line.split(" "); String path=parts.length>1?parts[1]:"/";
            String headerCode=null; String h; int contentLength=0;
            while((h=in.readLine())!=null && !h.isEmpty()){
                if(h.toLowerCase().startsWith("x-pair-code:")) headerCode=h.substring(12).trim();
                if(h.toLowerCase().startsWith("content-length:")) contentLength=Integer.parseInt(h.substring(15).trim());
            }
            StringBuilder bodySb=new StringBuilder();
            for(int i=0;i<contentLength;i++){ int ch=in.read(); if(ch<0)break; bodySb.append((char)ch); }
            String reqBody=bodySb.toString();
            Map<String,String> q=new HashMap<>();
            String route=path; int qi=path.indexOf('?');
            if(qi>=0){ route=path.substring(0,qi);
                for(String kv:path.substring(qi+1).split("&")){ String[] a=kv.split("=",2);
                    q.put(URLDecoder.decode(a[0],"UTF-8"), a.length>1?URLDecoder.decode(a[1],"UTF-8"):""); } }
            String code=headerCode!=null?headerCode:q.get("code");
            OutputStream out=s.getOutputStream();
            if(!pairCode(ctx).equals(code)){ reply(out,403,"text/plain","bad code"); s.close(); return; }
            ControlService svc=ControlService.instance;
            switch(route){
                case "/ping": reply(out,200,"text/plain","pong Muse TV"); break;
                case "/status": reply(out,200,"application/json",
                    "{\"app\":\"Muse TV\",\"accessibility\":"+(svc!=null)+",\"model\":\""+android.os.Build.MODEL+"\",\"android\":\""+android.os.Build.VERSION.RELEASE+"\"}"); break;
                case "/apps": {
                    PackageManager pm=ctx.getPackageManager(); StringBuilder sb=new StringBuilder();
                    for(ApplicationInfo ai:pm.getInstalledApplications(0)){
                        if(pm.getLaunchIntentForPackage(ai.packageName)!=null)
                            sb.append(ai.packageName).append("\t").append(pm.getApplicationLabel(ai)).append("\n");
                    }
                    reply(out,200,"text/plain; charset=utf-8",sb.toString()); break; }
                case "/launch": {
                    String pkg=q.get("pkg");
                    Intent i=ctx.getPackageManager().getLaunchIntentForPackage(pkg==null?"":pkg);
                    if(i==null){ reply(out,404,"text/plain","not found"); break; }
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(i); reply(out,200,"text/plain","launched "+pkg); break; }
                case "/key": {
                    if(svc==null){ reply(out,503,"text/plain","accessibility off"); break; }
                    String name=q.getOrDefault("name","back"); boolean ok;
                    switch(name){
                        case "home": ok=svc.performGlobalAction(AccessibilityServiceHome()); break;
                        case "recents": ok=svc.performGlobalAction(3); break;
                        case "notifications": ok=svc.performGlobalAction(4); break;
                        default: ok=svc.performGlobalAction(1); // BACK
                    }
                    reply(out,200,"text/plain","key "+name+" "+ok); break; }
                case "/dpad": {
                    if(svc==null){ reply(out,503,"text/plain","accessibility off"); break; }
                    reply(out,200,"text/plain",svc.dpad(q.getOrDefault("dir","center"))); break; }
                case "/tap": {
                    if(svc==null){ reply(out,503,"text/plain","accessibility off"); break; }
                    boolean ok=svc.tap(f(q,"x"),f(q,"y")); reply(out,200,"text/plain","tap "+ok); break; }
                case "/swipe": {
                    if(svc==null){ reply(out,503,"text/plain","accessibility off"); break; }
                    boolean ok=svc.swipe(f(q,"x1"),f(q,"y1"),f(q,"x2"),f(q,"y2"),(int)f(q,"ms",250));
                    reply(out,200,"text/plain","swipe "+ok); break; }
                case "/screen": {
                    if(svc==null){ reply(out,503,"text/plain","accessibility off"); break; }
                    reply(out,200,"text/plain; charset=utf-8",svc.dumpText()); break; }
                case "/screenshot": {
                    if(svc==null){ reply(out,503,"text/plain","accessibility off"); break; }
                    byte[] jpg=svc.screenshot();
                    if(jpg==null){ reply(out,500,"text/plain","screenshot failed"); break; }
                    replyBytes(out,200,"image/jpeg",jpg); break; }
                case "/volume": {
                    AudioManager am=(AudioManager)ctx.getSystemService(Context.AUDIO_SERVICE);
                    int dir="down".equals(q.get("dir"))?AudioManager.ADJUST_LOWER:AudioManager.ADJUST_RAISE;
                    if("mute".equals(q.get("dir"))) dir=AudioManager.ADJUST_TOGGLE_MUTE;
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC,dir,AudioManager.FLAG_SHOW_UI);
                    reply(out,200,"text/plain","volume "+q.get("dir")); break; }
                case "/put": { // write a source/config file, e.g. /put?path=/sdcard/Download/movie-loop.m3u  body=file content
                    String path2=q.getOrDefault("path","/sdcard/Download/musetv.txt");
                    java.io.File f2=new java.io.File(path2);
                    if(f2.getParentFile()!=null) f2.getParentFile().mkdirs();
                    java.io.FileWriter fw=new java.io.FileWriter(f2); fw.write(reqBody); fw.close();
                    reply(out,200,"text/plain","written "+path2+" "+reqBody.length()); break; }
                case "/install-url": { // download apk then open system installer (TV user confirms)
                    String url=q.get("url"); if(url==null){ reply(out,400,"text/plain","no url"); break; }
                    java.io.File apk=new java.io.File(ctx.getExternalCacheDir(),"install.apk");
                    try(InputStream is=new URL(url).openStream(); FileOutputStream fos=new FileOutputStream(apk)){
                        byte[] buf=new byte[65536]; int n; while((n=is.read(buf))>0) fos.write(buf,0,n);
                    }
                    Intent ii=new Intent(Intent.ACTION_VIEW);
                    ii.setDataAndType(androidxFileUri(apk),"application/vnd.android.package-archive");
                    ii.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    ctx.startActivity(ii);
                    reply(out,200,"text/plain","installer opened "+apk.length()+" bytes, confirm on TV"); break; }
                case "/settings": {
                    String name=q.getOrDefault("name","accessibility"); Intent si;
                    switch(name){
                        case "install": si=new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:"+ctx.getPackageName())); break;
                        case "files": si=new Intent("android.settings.MANAGE_APP_ALL_FILES_ACCESS_PERMISSION", android.net.Uri.parse("package:"+ctx.getPackageName())); break;
                        case "apps": si=new Intent(android.provider.Settings.ACTION_APPLICATION_SETTINGS); break;
                        default: si=new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS);
                    }
                    si.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); ctx.startActivity(si);
                    reply(out,200,"text/plain","settings "+name); break; }
                case "/perms": {
                    boolean acc=svc!=null;
                    boolean install=android.os.Build.VERSION.SDK_INT<26||ctx.getPackageManager().canRequestPackageInstalls();
                    boolean files=false;
                    try{ files=android.os.Build.VERSION.SDK_INT<30||android.os.Environment.isExternalStorageManager(); }catch(Exception e){}
                    reply(out,200,"application/json","{\"accessibility\":"+acc+",\"installApps\":"+install+",\"allFiles\":"+files+"}");
                    break; }
                default: reply(out,404,"text/plain","unknown "+route);
            }
            s.close();
        }catch(Exception e){ try{s.close();}catch(Exception ignored){} }
    }
    private static int AccessibilityServiceHome(){ return 2; } // GLOBAL_ACTION_HOME
    private static android.net.Uri androidxFileUri(java.io.File f){
        // FileProvider without androidx: use content via MediaStore is complex; file:// works on many TVs with StrictMode off in installer intent targetSdk 34 may block.
        try{ android.os.StrictMode.setVmPolicy(new android.os.StrictMode.VmPolicy.Builder().build()); }catch(Exception e){}
        return android.net.Uri.fromFile(f);
    }
    private static float f(Map<String,String> q,String k){ return f(q,k,0); }
    private static float f(Map<String,String> q,String k,float def){
        try{ return Float.parseFloat(q.get(k)); }catch(Exception e){ return def; } }
    private static void reply(OutputStream out,int code,String type,String body)throws IOException{
        replyBytes(out,code,type,body.getBytes(StandardCharsets.UTF_8)); }
    private static void replyBytes(OutputStream out,int code,String type,byte[] body)throws IOException{
        String head="HTTP/1.1 "+code+" OK\r\nContent-Type: "+type+"\r\nContent-Length: "+body.length+"\r\nConnection: close\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.UTF_8)); out.write(body); out.flush(); }
}
