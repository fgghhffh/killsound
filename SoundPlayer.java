package com.killsound.app;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.os.Build;

import java.io.File;

/** 使用通知流播放，游戏内也能听到；短音效支持快速连续触发 */
public class SoundPlayer {

    private static SoundPlayer inst;
    private MediaPlayer killing, testing;

    public static synchronized SoundPlayer get(Context c) {
        if (inst == null) inst = new SoundPlayer();
        return inst;
    }

    public synchronized void playKill(String path, float gain) {
        play(path, gain, false);
    }

    public synchronized void playTest(Object src, float gain) {
        if (!(src instanceof File)) { playBuiltin(0.6f); return; }
        play(((File) src).getAbsolutePath(), gain, true);
    }

    private void play(String path, float gain, boolean test) {
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(test ? AudioAttributes.USAGE_MEDIA : AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            mp.setDataSource(path);
            mp.setVolume(Math.max(0f, Math.min(1f, gain)), Math.max(0f, Math.min(1f, gain)));
            mp.setOnPreparedListener(p -> {
                if (Build.VERSION.SDK_INT >= 26) {
                    try { p.setPlaybackParams(new PlaybackParams().setSpeed(1f)); } catch (Exception ignored) { }
                }
                p.start();
            });
            mp.setOnCompletionListener(p -> {
                p.release();
                if (killing == p) killing = null;
                if (testing == p) testing = null;
            });
            mp.prepareAsync();
            if (test) { if (testing != null) { try { testing.release(); } catch (Exception ignored) {} } testing = mp; }
            else { if (killing != null) { try { killing.release(); } catch (Exception ignored) {} } killing = mp; }
        } catch (Exception ignored) { }
    }

    /** 未导入音效时，用系统快门声做内置反馈 */
    public void playBuiltin(float gain) {
        try {
            MediaPlayer mp = MediaPlayer.create(null, android.provider.Settings.System.DEFAULT_NOTIFICATION_URI);
            if (mp != null) { mp.setVolume(gain, gain); mp.start(); }
        } catch (Exception ignored) { }
    }

    public synchronized void stop() {
        for (MediaPlayer mp : new MediaPlayer[]{killing, testing}) {
            if (mp != null) { try { mp.stop(); mp.release(); } catch (Exception ignored) { } }
        }
        killing = null; testing = null;
    }

    /** 最大音量、不走音量键静音 */
    public static int stream() { return AudioManager.STREAM_NOTIFICATION; }
}
