package com.sigames.fmh2013;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;
import java.io.*;

public final class Offline extends Activity implements LocalData.Source {
    private TextView status;
    private boolean ready;
    private boolean visible;

    public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        status = new TextView(this);
        status.setBackgroundColor(0xff102636);
        status.setTextColor(0xfff0f8ff);
        status.setGravity(Gravity.CENTER);
        status.setTextSize(19);
        status.setText("FMH 2013  ·  正在检查离线资源");
        setContentView(status);
        new Thread(() -> {
            try {
                System.loadLibrary("pisdlib");
                LocalData.prepare(getFilesDir(), this);
                runOnUiThread(() -> { ready = true; launch(); });
            } catch (IOException | RuntimeException | LinkageError error) {
                runOnUiThread(() -> status.setText("FMH 2013 启动失败\n" + error.toString()));
            }
        }, "FMH-Install").start();
    }

    public InputStream open(String name) throws IOException { return getAssets().open(name); }
    public void progress(int count) {
        runOnUiThread(() -> status.setText("FMH 2013  ·  首次安装离线资源  " + count * 100 / 6574 + "%"));
    }
    protected void onResume() { super.onResume(); visible = true; launch(); }
    protected void onPause() { visible = false; super.onPause(); }
    private void launch() {
        if (!ready || !visible || isFinishing() || isDestroyed()) return;
        ready = false;
        startActivity(new Intent().setClassName(this, "com.sigames.fmh2013.fmh2013"));
        finish();
    }
}
