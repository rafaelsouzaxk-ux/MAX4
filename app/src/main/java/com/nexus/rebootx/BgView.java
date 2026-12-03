package com.nexus.rebootx;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/**
 * NEXUS VOXEL: motor gráfico procedural em Canvas (sem texturas). Céu, sol retrô, skyline em blocos, grade em perspectiva,
 * partículas e vinheta. Cada parâmetro do perfil muda o desenho; paralaxe vem do acelerômetro quando existe.
 * Mede FPS/tempo de quadro do próprio desenho e reduz efeitos se ficar lento.
 */
final class BgView extends View implements SensorEventListener {
    static final ArrayList<String> EVENTS = new ArrayList<>();
    private final Prefs p;
    private final Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dens;
    private SensorManager sm;
    private boolean sensing;
    private float tx, tTarget, t;
    private long last, winStart;
    private int frames, slow;
    private float ema, fps;
    private boolean adapted;
    private final float[] fx = new float[96], fy = new float[96], fz = new float[96];
    private float[][] far, near;
    private int sw, sh;
    private Shader sky, sun, vig;
    private ColorMatrixColorFilter cf;
    private int cfKey = -1;

    BgView(Context c, Prefs prefs) {
        super(c);
        p = prefs;
        dens = c.getResources().getDisplayMetrics().density;
        Random r = new Random(11);
        for (int i = 0; i < fx.length; i++) { fx[i] = r.nextFloat(); fy[i] = r.nextFloat(); fz[i] = r.nextFloat(); }
    }

    float fps() { return fps; }
    float frameMs() { return ema; }
    boolean adapted() { return adapted; }

    void refresh() {
        adapted = false; slow = 0; cfKey = -1;
        stopSensor();
        if (isAttachedToWindow()) startSensor();
        invalidate();
    }

    private static int a(int rgb, int alpha) { return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF); }

    private float[][] layer(long seed, float minW, float maxW, float minH, float maxH, int w) {
        Random r = new Random(seed);
        ArrayList<float[]> l = new ArrayList<>();
        float x = -60 * dens;
        while (x < w + 60 * dens) {
            float bw = (minW + r.nextFloat() * (maxW - minW)) * dens, bh = (minH + r.nextFloat() * (maxH - minH));
            l.add(new float[]{x, bw, bh});
            x += bw + r.nextFloat() * 4 * dens;
        }
        return l.toArray(new float[0][]);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        sw = w; sh = h;
        if (w <= 0 || h <= 0) return;
        float hor = h * 0.62f;
        sky = new LinearGradient(0, 0, 0, hor, new int[]{0xFF00B8FF, 0xFF00D9D0, 0xFF8BFF36}, new float[]{0, 0.6f, 1f}, Shader.TileMode.CLAMP);
        float R = w * 0.24f;
        sun = new RadialGradient(w / 2f, hor - R * 0.35f, R, new int[]{0xFFFFFFA3, 0xFF00E5FF}, null, Shader.TileMode.CLAMP);
        vig = new RadialGradient(w / 2f, h / 2f, Math.max(w, h) * 0.75f, new int[]{0x00000000, 0xFF00334A}, new float[]{0.45f, 1f}, Shader.TileMode.CLAMP);
        far = layer(3, 14, 34, hor * 0.10f, hor * 0.24f, w);
        near = layer(5, 22, 52, hor * 0.14f, hor * 0.34f, w);
    }

    @Override protected void onDraw(Canvas c) {
        if (!p.gamer()) { c.drawColor(0xFF071D30); return; }
        if (sw <= 0 || sh <= 0 || sky == null) return;
        long now = System.nanoTime();
        float dt = 0;
        if (last != 0) {
            dt = (now - last) / 1e9f;
            float ms = dt * 1000f;
            if (ms < 250f) {
                ema = ema == 0 ? ms : ema * 0.95f + ms * 0.05f;
                if (ema > 34f && ++slow > 150 && !adapted && p.profile() != 4) {
                    adapted = true;
                    EVENTS.add(0, new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + " quadro lento (" + (int) ema + " ms): partículas, brilho e janelas reduzidos");
                    while (EVENTS.size() > 6) EVENTS.remove(EVENTS.size() - 1);
                }
                if (ema <= 30f) slow = 0;
            }
        }
        last = now;
        frames++;
        if (winStart == 0) winStart = now;
        if (now - winStart >= 1_000_000_000L) { fps = frames * 1e9f / (now - winStart); frames = 0; winStart = now; }

        int glow = p.param(Prefs.GLOW), sat = p.param(Prefs.SAT), shadow = p.param(Prefs.SHADOW), part = p.param(Prefs.PART), spd = p.param(Prefs.SPEED), par = p.param(Prefs.PARALLAX);
        boolean still = p.reduceMotion();
        if (still) { par = 0; spd = Math.min(spd, 15); }
        boolean fx2 = glow >= 20 && !adapted;
        float speed = (0.2f + spd / 50f) * (still ? 0.3f : 1f);
        t += dt * speed;
        tx += (tTarget - tx) * 0.12f;

        int key = sat;
        if (key != cfKey) { ColorMatrix m = new ColorMatrix(); m.setSaturation(0.35f + sat / 100f * 1.15f); cf = new ColorMatrixColorFilter(m); cfKey = key; }
        pt.setColorFilter(cf);

        float hor = sh * 0.62f, k = par / 100f;
        pt.setShader(sky); pt.setStyle(Paint.Style.FILL);
        c.drawRect(0, 0, sw, hor, pt);
        pt.setShader(null);

        float R = sw * 0.24f, cy = hor - R * 0.35f;
        c.save(); c.translate(-tx * k * sw * 0.02f, 0);
        pt.setShader(sun); c.drawCircle(sw / 2f, cy, R, pt); pt.setShader(null);
        pt.setColor(0xFF06486A);
        for (int i = 0; i < 5; i++) { float y = cy + R * (0.05f + i * 0.17f); c.drawRect(sw / 2f - R, y, sw / 2f + R, y + R * (0.02f + 0.03f * i), pt); }
        c.restore();

        drawLayer(c, far, hor, 0xFF0876A5, -tx * k * sw * 0.025f, false, 0);
        drawLayer(c, near, hor, 0xFF06405B, -tx * k * sw * 0.05f, true, fx2 ? glow : 0);

        pt.setColor(0xFF04263B);
        c.drawRect(0, hor, sw, sh, pt);

        float vpx = sw / 2f - tx * k * sw * 0.08f;
        pt.setStyle(Paint.Style.STROKE);
        for (int pass = fx2 ? 0 : 1; pass < 2; pass++) {
            pt.setStrokeWidth(pass == 0 ? dens * 4f : dens * 1.1f);
            int al = pass == 0 ? (int) (glow * 0.9f) : 170;
            pt.setColor(a(0xB026FF, al));
            for (int i = -9; i <= 9; i++) c.drawLine(vpx, hor, vpx + i * sw * 0.28f, sh, pt);
            float off = t % 1f;
            for (int j = 0; j < 12; j++) {
                float z = (j + off) / 12f, y = hor + (sh - hor) * z * z;
                pt.setColor(a(0x00E5FF, (int) ((pass == 0 ? glow * 0.8f : 200f) * (0.25f + z))));
                c.drawLine(0, y, sw, y, pt);
            }
        }
        pt.setColor(a(0x00E5FF, 230)); pt.setStrokeWidth(dens * 1.5f);
        c.drawLine(0, hor, sw, hor, pt);

        pt.setStyle(Paint.Style.FILL);
        int n = (int) (fx.length * part / 100f * (adapted ? 0.5f : 1f));
        for (int i = 0; i < n; i++) {
            float z = fz[i];
            float y = ((fy[i] - t * (0.02f + 0.06f * z)) % 1f + 1f) % 1f;
            float x = fx[i] * sw - tx * k * z * sw * 0.08f;
            float sz = (1.5f + 3.5f * z) * dens;
            pt.setColor(a((i & 1) == 0 ? 0x00E5FF : 0xFF7CFF00, 60 + (int) (170 * z)));
            c.drawRect(x, y * sh, x + sz, y * sh + sz, pt);
        }

        if (shadow > 0) {
            pt.setShader(vig); pt.setColor(0xFF000000); pt.setAlpha((int) (shadow * 2.1f));
            c.drawRect(0, 0, sw, sh, pt); pt.setShader(null);
        }
        pt.setColorFilter(null);
        if (isShown()) postInvalidateOnAnimation();
    }

    private void drawLayer(Canvas c, float[][] l, float hor, int col, float dx, boolean neonEdge, int glow) {
        if (l == null) return;
        c.save(); c.translate(dx, 0);
        pt.setStyle(Paint.Style.FILL); pt.setColor(col);
        for (float[] b : l) c.drawRect(b[0], hor - b[2], b[0] + b[1], hor, pt);
        if (neonEdge) {
            pt.setStyle(Paint.Style.STROKE); pt.setStrokeWidth(dens); pt.setColor(a(0xFF7CFF00, 150));
            for (float[] b : l) c.drawLine(b[0], hor - b[2], b[0] + b[1], hor - b[2], pt);
            pt.setStyle(Paint.Style.FILL);
            if (glow > 0) {
                float ws = 2f * dens;
                for (int i = 0; i < l.length; i++) {
                    float[] b = l[i];
                    int cols = (int) (b[1] / (7 * dens)), rows = (int) (b[2] / (10 * dens));
                    for (int cx = 0; cx < cols; cx++) for (int ry = 0; ry < rows; ry++) {
                        int h = i * 31 + cx * 17 + ry * 13;
                        if (h % 5 != 0 || ((h + (int) (t * 1.5f)) % 7) == 0) continue;
                        pt.setColor(a((h & 1) == 0 ? 0x00E5FF : 0xFF7CFF00, 160));
                        float x = b[0] + (cx + 0.5f) * 7 * dens, y = hor - b[2] + (ry + 0.7f) * 10 * dens;
                        c.drawRect(x, y, x + ws, y + ws, pt);
                    }
                }
            }
        }
        c.restore();
    }

    // ----- paralaxe por acelerômetro (só se o aparelho tiver o sensor) -----
    private void startSensor() {
        if (sensing || !p.gamer() || p.reduceMotion() || p.param(Prefs.PARALLAX) <= 0) return;
        try {
            sm = (SensorManager) getContext().getSystemService(Context.SENSOR_SERVICE);
            Sensor s = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (s != null) sensing = sm.registerListener(this, s, SensorManager.SENSOR_DELAY_GAME);
        } catch (Exception e) { sensing = false; }
    }
    private void stopSensor() { if (sensing && sm != null) sm.unregisterListener(this); sensing = false; tTarget = 0; }
    @Override public void onSensorChanged(SensorEvent e) { tTarget = Math.max(-1f, Math.min(1f, -e.values[0] / 9.81f)); }
    @Override public void onAccuracyChanged(Sensor s, int a) {}
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); startSensor(); }
    @Override protected void onDetachedFromWindow() { stopSensor(); super.onDetachedFromWindow(); }
    @Override protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        last = 0; winStart = 0; frames = 0;
        if (v == VISIBLE) { startSensor(); invalidate(); } else stopSensor();
    }
}
