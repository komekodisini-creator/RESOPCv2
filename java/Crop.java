import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import java.io.*;
import java.lang.reflect.Field;
import java.util.Map;

public class Crop implements Runnable {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String lastLog = "";

    public static void start() {
        Crop c = new Crop();
        c.handler.post(c);
    }

    @Override
    public void run() {
        try {
            Activity a = current();
            if (a != null) apply(a);
        } catch (Throwable t) {
            android.util.Log.e("Crop169", "gagal", t);
        }
        handler.postDelayed(this, 1000);
    }

    private static Object field(Object o, String name) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    private static Activity current() throws Exception {
        Object thread = Class.forName("android.app.ActivityThread")
                .getMethod("currentActivityThread").invoke(null);
        for (Object rec : ((Map<?, ?>) field(thread, "mActivities")).values()) {
            if (!(Boolean) field(rec, "paused")) return (Activity) field(rec, "activity");
        }
        return null;
    }

    private void apply(Activity a) throws IOException {
        File dir = a.getExternalFilesDir(null);
        float ratio = readRatio(new File(dir, "crop169.ini"));

        DisplayMetrics m = new DisplayMetrics();
        a.getWindowManager().getDefaultDisplay().getRealMetrics(m);
        if (m.widthPixels <= m.heightPixels) return; // tunggu landscape

        int width = Math.min(m.widthPixels, Math.round(m.heightPixels * ratio));
        Window w = a.getWindow();
        WindowManager.LayoutParams lp = w.getAttributes();
        if (lp.width == width) return;

        lp.width = width;
        lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
        lp.gravity = Gravity.CENTER;
        lp.dimAmount = 1.0f; // samping jadi hitam
        lp.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
        w.setAttributes(lp);

        String s = a.getClass().getName() + " layar " + m.widthPixels + "x" + m.heightPixels
                + " -> lebar " + width;
        if (!s.equals(lastLog)) {
            lastLog = s;
            try (FileWriter out = new FileWriter(new File(dir, "crop169.txt"))) {
                out.write(s + "\n");
            }
        }
    }

    // isi file: ratio=16:9
    private static float readRatio(File f) throws IOException {
        if (!f.exists()) {
            try (FileWriter out = new FileWriter(f)) {
                out.write("ratio=16:9\n");
            }
        }
        try (BufferedReader in = new BufferedReader(new FileReader(f))) {
            String[] p = in.readLine().replace("ratio=", "").trim().split(":");
            float r = Float.parseFloat(p[0]) / Float.parseFloat(p[1]);
            if (r >= 1.0f && r <= 3.0f) return r;
        } catch (RuntimeException e) {
            android.util.Log.w("Crop169", "ini salah, pakai 16:9");
        }
        return 16f / 9f;
    }
}
