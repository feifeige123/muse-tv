package com.feige.musetv;
import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class ControlService extends AccessibilityService {
    public static volatile ControlService instance;
    @Override public void onServiceConnected(){ instance=this; Server.start(getApplicationContext()); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e){}
    @Override public void onInterrupt(){}
    @Override public boolean onUnbind(android.content.Intent i){ instance=null; return super.onUnbind(i); }

    public boolean tap(float x,float y){
        Path p=new Path(); p.moveTo(x,y);
        GestureDescription g=new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(p,0,80)).build();
        return dispatchGesture(g,null,null);
    }
    public boolean swipe(float x1,float y1,float x2,float y2,int ms){
        Path p=new Path(); p.moveTo(x1,y1); p.lineTo(x2,y2);
        GestureDescription g=new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(p,0,Math.max(50,ms))).build();
        return dispatchGesture(g,null,null);
    }
    public String dpad(String dir){
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null) return "no-root";
        AccessibilityNodeInfo focused=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if(focused==null) focused=root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY);
        if("center".equals(dir)){
            if(focused!=null){
                if(focused.isClickable() && focused.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return "clicked";
                Rect r=new Rect(); focused.getBoundsInScreen(r);
                if(r.width()>0){ tap(r.centerX(),r.centerY()); return "tapped-focused"; }
            }
            return "no-focus";
        }
        int d = "up".equals(dir)?android.view.View.FOCUS_UP:
                "down".equals(dir)?android.view.View.FOCUS_DOWN:
                "left".equals(dir)?android.view.View.FOCUS_LEFT:android.view.View.FOCUS_RIGHT;
        if(focused!=null){
            AccessibilityNodeInfo next=focused.focusSearch(d);
            if(next!=null && next.performAction(AccessibilityNodeInfo.ACTION_FOCUS)) return "moved";
        }
        // fallback swipe opposite direction (scroll content)
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        float cx=dm.widthPixels/2f, cy=dm.heightPixels/2f, s=300;
        if("down".equals(dir)) swipe(cx,cy+s,cx,cy-s,200);
        else if("up".equals(dir)) swipe(cx,cy-s,cx,cy+s,200);
        else if("right".equals(dir)) swipe(cx+s,cy,cx-s,cy,200);
        else swipe(cx-s,cy,cx+s,cy,200);
        return "swiped";
    }
    public String dumpText(){
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null) return "";
        StringBuilder sb=new StringBuilder();
        dump(root,sb,0);
        return sb.toString();
    }
    private void dump(AccessibilityNodeInfo n,StringBuilder sb,int depth){
        if(n==null||sb.length()>20000) return;
        CharSequence t=n.getText(); CharSequence cd=n.getContentDescription();
        Rect r=new Rect(); n.getBoundsInScreen(r);
        if((t!=null&&t.length()>0)||(cd!=null&&cd.length()>0)){
            sb.append(r.left).append(",").append(r.top).append(",").append(r.right).append(",").append(r.bottom);
            if(n.isFocused()) sb.append(" *FOCUSED*");
            if(n.isClickable()) sb.append(" [click]");
            sb.append(" ").append(t!=null?t:"").append(cd!=null&&cd.length()>0?" | "+cd:"").append("\n");
        }
        for(int i=0;i<n.getChildCount();i++){ AccessibilityNodeInfo c=n.getChild(i); dump(c,sb,depth+1); if(c!=null)c.recycle(); }
    }
    public byte[] screenshot(){
        if(Build.VERSION.SDK_INT<30) return null;
        final byte[][] out=new byte[1][];
        final CountDownLatch latch=new CountDownLatch(1);
        takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback(){
            public void onSuccess(ScreenshotResult res){
                try{
                    Bitmap bmp=Bitmap.wrapHardwareBuffer(res.getHardwareBuffer(),res.getColorSpace());
                    if(bmp!=null){
                        Bitmap soft=bmp.copy(Bitmap.Config.ARGB_8888,false);
                        ByteArrayOutputStream bos=new ByteArrayOutputStream();
                        soft.compress(Bitmap.CompressFormat.JPEG,70,bos);
                        out[0]=bos.toByteArray();
                    }
                }catch(Exception e){}
                latch.countDown();
            }
            public void onFailure(int code){ latch.countDown(); }
        });
        try{ latch.await(5,TimeUnit.SECONDS); }catch(Exception e){}
        return out[0];
    }
}
