package com.killsound.app;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_PICK = 1001;
    private static final String PREF = "ks_pref";
    private static final String K_URI = "sound_uri";
    private static final String K_NAME = "sound_name";
    private static final String K_GAIN = "gain";
    private static final String K_ENABLED = "enabled";

    private TextView tvStatus, tvSound;
    private SeekBar seekGain;
    private CheckBox cbEnabled;
    private SharedPreferences sp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        sp = getSharedPreferences(PREF, MODE_PRIVATE);

        tvStatus = findViewById(R.id.tvStatus);
        tvSound = findViewById(R.id.tvSound);
        seekGain = findViewById(R.id.seekGain);
        cbEnabled = findViewById(R.id.cbEnabled);

        seekGain.setProgress(sp.getInt(K_GAIN, 100));
        cbEnabled.setChecked(sp.getBoolean(K_ENABLED, true));
        tvSound.setText(sp.getString(K_NAME, "（未导入，将使用内置提示音）"));

        findViewById(R.id.btnPick).setOnClickListener(v -> pickSound());
        findViewById(R.id.btnTest).setOnClickListener(v -> {
            SoundPlayer.get(this).playTest(getSoundSource(), seekGain.getProgress() / 100f);
            toast("已播放，听听效果");
        });
        findViewById(R.id.btnA11y).setOnClickListener(v -> openA11y());
        findViewById(R.id.btnStop).setOnClickListener(v -> {
            SoundPlayer.get(this).stop();
            toast("已停止播放");
        });

        cbEnabled.setOnCheckedChangeListener((b, c) -> {
            sp.edit().putBoolean(K_ENABLED, c).apply();
            if (getSoundSource() == null && c) toast("还没导入音效，先点「导入音效」");
        });

        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2001);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private void refreshStatus() {
        boolean on = KillA11yService.isRunning();
        String last = KillA11yService.getLastKill(this);
        tvStatus.setText(on ? "● 监听中" + (TextUtils.isEmpty(last) ? "" : "\n最近识别：" + last)
                            : "○ 未开启（点下方按钮去开启）");
        tvStatus.setTextColor(on ? 0xFF2E9E5B : 0xFFB26A00);
    }

    private void pickSound() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("audio/*");
        try {
            startActivityForResult(i, REQ_PICK);
        } catch (Exception e) {
            toast("打不开文件选择器");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, @Nullable Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PICK || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            String name = queryName(uri);
            File local = importToLocal(uri, name);
            sp.edit().putString(K_URI, local.getAbsolutePath()).putString(K_NAME, name).apply();
            tvSound.setText(name);
            toast("已导入：" + name);
        } catch (Exception e) {
            toast("导入失败，换个音频文件试试");
        }
    }

    /** 拷贝到应用私有目录，避免授权失效或游戏全屏时读不到 */
    private File importToLocal(Uri uri, String name) throws Exception {
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot >= 0) ext = name.substring(dot);
        File out = new File(getFilesDir(), "killsound" + ext);
        try (InputStream in = getContentResolver().openInputStream(uri);
             FileOutputStream fos = new FileOutputStream(out)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
        }
        sp.edit().putInt(K_GAIN, seekGain.getProgress()).apply();
        return out;
    }

    private String queryName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        } catch (Exception ignored) { }
        return "sound";
    }

    private Object getSoundSource() {
        String path = sp.getString(K_URI, null);
        if (path != null && new File(path).exists()) return new File(path);
        return null;
    }

    private void openA11y() {
        try {
            Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            toast("在列表里找到「击杀音效反馈」，打开它的开关");
        } catch (Exception e) {
            toast("打不开设置页");
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
