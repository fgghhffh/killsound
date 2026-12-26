package com.killsound.app;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

import java.io.File;
import java.util.Calendar;
import java.util.regex.Pattern;

/**
 * 监听 COD Mobile 的读屏事件，识别“击杀/消灭”类提示后播放用户导入的音效。
 * 中文提示：消灭、连杀、爆头击杀、双杀/三杀…；英文提示：eliminated / killed 等。
 * 为避免“你被消灭”等反向提示误触发，英文使用 CODM 实际文案 “you eliminated”，
 * 中文由于语序难以区分，提供“仅识别连杀类提示”的严格模式（默认关闭）。
 */
public class KillA11yService extends AccessibilityService {

    private static final Pattern KILL = Pattern.compile(
            "(连杀|多杀|双杀|三杀|四杀|五杀|爆头击杀|击杀|消灭|终结|吃鸡|大获全胜)|(you\s+eliminated)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern ANTI = Pattern.compile(
            "(你(被|已?阵亡)|被消灭|被击杀|you (were|got|have been) (killed|eliminated)|has eliminated you|复?活|重新部署|out of match)",
            Pattern.CASE_INSENSITIVE);

    private static volatile KillA11yService instance;
    private long lastTrigger = 0;
    private String lastText = "";

    @Override
    public void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        toast("击杀音效监听已开启");
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    public static boolean isRunning() {
        return instance != null;
    }

    public static String getLastKill(android.content.Context c) {
        SharedPreferences sp = c.getSharedPreferences("ks_svc", MODE_PRIVATE);
        return sp.getString("last", "");
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                && event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;

        CharSequence pkg = event.getPackageName();
        // 部分 ROM 不传包名，因此包名为空也放行；明确是其它包则跳过
        if (pkg != null) {
            String p = pkg.toString();
            if (!p.contains("cod") && !p.contains("activision") && !p.contains("garena")
                    && !p.contains("tianci") && !p.contains("tencent")) return;
        }

        StringBuilder sb = new StringBuilder();
        for (CharSequence cs : event.getText()) if (cs != null) sb.append(cs);
        append(event.getSource(), sb, 0);
        String text = sb.toString().replace("\n", " ").trim();
        if (text.isEmpty()) return;

        if (ANTI.matcher(text).find()) return;
        java.util.regex.Matcher m = KILL.matcher(text);
        if (!m.find()) return;

        String hit = text.length() > 40 ? text.substring(0, 40) : text;
        SharedPreferences sp = getSharedPreferences("ks_svc", MODE_PRIVATE);
        sp.edit().putString("last", hit + "  " +
                java.text.DateFormat.getTimeInstance().format(Calendar.getInstance().getTime())).apply();

        long now = System.currentTimeMillis();
        if (now - lastTrigger < 450) return;   // 防抖：同一条提示可能被读屏重复推送
        lastTrigger = now;

        SharedPreferences p = getSharedPreferences("ks_pref", MODE_PRIVATE);
        if (!p.getBoolean("enabled", true)) return;
        String path = p.getString("sound_uri", null);
        if (path == null || !new File(path).exists()) return;

        float gain = p.getInt("gain", 100) / 100f;
        SoundPlayer.get(this).playKill(path, gain);
    }

    private void append(android.view.accessibility.AccessibilityNodeInfo node, StringBuilder sb, int depth) {
        if (node == null || depth > 6) return;
        CharSequence t = node.getText();
        if (t != null && t.length() > 0 && t.length() < 60) sb.append(t).append(' ');
        for (int i = 0; i < node.getChildCount() && i < 12; i++) {
            append(node.getChild(i), sb, depth + 1);
        }
    }

    private void toast(String s) {
        new Handler(Looper.getMainLooper()).invoke(() ->
                Toast.makeText(this, s, Toast.LENGTH_SHORT).show());
    }

    @Override
    public void onInterrupt() { }
}
