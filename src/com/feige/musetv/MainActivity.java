package com.feige.musetv;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.net.*;
import java.util.*;

public class MainActivity extends Activity {
    // Apple palette
    static final int BG = Color.rgb(251,251,253);       // #FBFBFD
    static final int INK = Color.rgb(29,29,31);         // #1D1D1F
    static final int GRAY = Color.rgb(110,110,115);     // #6E6E73
    static final int CARD = Color.rgb(245,245,247);     // #F5F5F7
    static final int PILL = Color.rgb(232,232,237);     // #E8E8ED
    static final int BLUE = Color.rgb(0,113,227);       // #0071E3
    static final int GREEN = Color.rgb(52,199,89);      // #34C759

    TextView pairVal, addrVal, ctrlVal, installVal, filesVal;

    private int dp(int v){ return Math.round(v * getResources().getDisplayMetrics().density); }

    private GradientDrawable rounded(int color, int radiusDp){
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }
    private TextView text(String s, int sp, int color, boolean bold){
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }
    private LinearLayout.LayoutParams lp(int w, int h, int top){
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(top); p.gravity = Gravity.CENTER_HORIZONTAL;
        return p;
    }

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        Server.start(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(80), dp(18), dp(80), dp(18));

        // Jolly, centered — white-on-white, blends into the page
        ImageView img = new ImageView(this);
        int iconId = getResources().getIdentifier("ic_launcher", "drawable", getPackageName());
        if (iconId != 0) img.setImageResource(iconId);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(img, lp(dp(104), dp(104), 0));

        root.addView(text("Muse TV", 40, INK, true), lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 8));
        root.addView(text("动嘴就行，我来操作这台电视。", 20, GRAY, false), lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 6));

        // Status card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(CARD, 28));
        card.setPadding(dp(40), dp(16), dp(40), dp(16));
        LinearLayout.LayoutParams cardLp = lp(dp(720), LinearLayout.LayoutParams.WRAP_CONTENT, 22);
        root.addView(card, cardLp);

        pairVal = addRow(card, "配对码", true);
        addrVal = addRow(card, "地址", false);
        ctrlVal = addRow(card, "控制服务", false);
        installVal = addRow(card, "装应用", false);
        filesVal = addRow(card, "全部文件", false);

        // Backup manual buttons, Apple pill style
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        root.addView(row, lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 20));
        addPill(row, "无障碍", new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        addPill(row, "装应用", new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:"+getPackageName())));
        addPill(row, "全部文件", new Intent("android.settings.MANAGE_APP_ALL_FILES_ACCESS_PERMISSION", android.net.Uri.parse("package:"+getPackageName())));

        root.addView(text("不用点。跟 Muse 说一声“授权”，全部权限一次开齐。上面是备用手动开法。",
                15, GRAY, false), lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 14));

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        sv.addView(root);
        setContentView(sv);
    }

    private TextView addRow(LinearLayout card, String label, boolean big){
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(4), 0, dp(4));
        TextView l = text(label, 18, GRAY, false);
        l.setGravity(Gravity.START);
        r.addView(l, new LinearLayout.LayoutParams(dp(150), LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView v = text("—", big ? 30 : 19, INK, big);
        v.setGravity(Gravity.END);
        r.addView(v, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(r);
        return v;
    }

    private void addPill(LinearLayout row, String label, final Intent intent){
        Button btn = new Button(this);
        btn.setText(label);
        btn.setTextSize(17);
        btn.setTextColor(INK);
        btn.setAllCaps(false);
        btn.setStateListAnimator(null);
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused}, rounded(BLUE, 999));
        bg.addState(new int[]{android.R.attr.state_pressed}, rounded(BLUE, 999));
        bg.addState(new int[]{}, rounded(PILL, 999));
        btn.setBackground(bg);
        btn.setOnFocusChangeListener(new View.OnFocusChangeListener(){
            public void onFocusChange(View v, boolean f){ ((Button)v).setTextColor(f ? Color.WHITE : INK); }
        });
        btn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            try{ startActivity(intent); }
            catch(Exception e){ Toast.makeText(MainActivity.this, "这台电视没有这个设置页，可跳过", Toast.LENGTH_LONG).show(); }
        }});
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(44));
        p.leftMargin = dp(8); p.rightMargin = dp(8);
        btn.setPadding(dp(30), 0, dp(30), 0);
        row.addView(btn, p);
    }

    private String state(boolean on){ return on ? "●  已开启" : "○  未开启"; }

    @Override protected void onResume(){
        super.onResume();
        Server.start(this);
        boolean on = ControlService.instance != null;
        pairVal.setText(Server.pairCode(this));
        addrVal.setText(localIp() + ":" + Server.PORT);
        ctrlVal.setText(state(on));        ctrlVal.setTextColor(on ? GREEN : GRAY);
        boolean inst = getPackageManager().canRequestPackageInstalls();
        installVal.setText(state(inst));   installVal.setTextColor(inst ? GREEN : GRAY);
        boolean files = false;
        try{ files = android.os.Environment.isExternalStorageManager(); }catch(Exception e){}
        filesVal.setText(state(files));    filesVal.setTextColor(files ? GREEN : GRAY);
    }
    private String localIp(){
        try{
            for(NetworkInterface ni:Collections.list(NetworkInterface.getNetworkInterfaces()))
                for(InetAddress a:Collections.list(ni.getInetAddresses()))
                    if(a instanceof Inet4Address && !a.isLoopbackAddress()) return a.getHostAddress();
        }catch(Exception e){}
        return "?";
    }
}
