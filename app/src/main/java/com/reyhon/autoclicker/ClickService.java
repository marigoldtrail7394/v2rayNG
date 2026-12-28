package com.reyhon.autoclicker;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class ClickService extends AccessibilityService {
    public static ClickService instance;
    public static final String ACTION_STOP = "com.reyhon.autoclicker.STOP";
    private static final int ACCENT = Color.parseColor("#2ECC8F");

    private WindowManager wm;
    private final List<View> markers = new ArrayList<View>();
    private final List<WindowManager.LayoutParams> markerParams = new ArrayList<WindowManager.LayoutParams>();
    private TextView bubble;
    private WindowManager.LayoutParams bubbleParams;
    private boolean overlayShown = false;
    private boolean running = false;
    private boolean countingDown = false;
    private int clickIndex = 0;
    private int clicksDone = 0;
    private int macroStep = 0;
    private int macroLoops = 0;
    private long stopAtMs = 0;
    private long lastNotifMs = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private BroadcastReceiver stopReceiver;

    @Override
    public void onServiceConnected() {
        instance = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        stopReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { stopClicking(); }
        };
        IntentFilter f = new IntentFilter(ACTION_STOP);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(stopReceiver, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(stopReceiver, f);
        Toast.makeText(this, "کلیکر فعال شد", Toast.LENGTH_SHORT).show();
        if (Prefs.get(this).getBoolean("autoShow", false)) {
            handler.postDelayed(new Runnable() {
                @Override public void run() { showOverlay(); }
            }, 400);
        }
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    @Override
    public void onDestroy() {
        stopClicking();
        hideOverlay();
        if (stopReceiver != null) try { unregisterReceiver(stopReceiver); } catch (Exception ignored) {}
        if (instance == this) instance = null;
        super.onDestroy();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    public boolean isOverlayShown() { return overlayShown; }
    public boolean isRunning() { return running || countingDown; }
    public int clicksDone() { return clicksDone; }

    // Window type: prefer app overlay when the user granted it (HyperOS/MIUI
    // often silently hides accessibility overlays), else accessibility overlay.
    private int overlayType() {
        if (Build.VERSION.SDK_INT >= 26 && Settings.canDrawOverlays(this))
            return WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        return WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY;
    }

    private WindowManager.LayoutParams overlayParams(int w, int h) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                w, h, overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        return p;
    }

    private boolean addViewSafe(View v, WindowManager.LayoutParams p, String what) {
        try {
            wm.addView(v, p);
            return true;
        } catch (Exception e) {
            // Fallback: try the other window type once.
            try {
                p.type = (p.type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
                        ? WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                        : WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
                wm.addView(v, p);
                return true;
            } catch (Exception e2) {
                String msg = what + " نیومد: " + e2.getClass().getSimpleName()
                        + " — اجازه «نمایش روی برنامه‌های دیگه» رو بده";
                Prefs.setLastError(this, msg);
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                return false;
            }
        }
    }

    // ---------- Overlay ----------
    public boolean showOverlay() {
        if (wm == null) wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        Prefs.get(this).edit().putBoolean("autoShow", true).apply();
        if (overlayShown) { rebuildMarkers(); return overlayShown; }
        rebuildMarkers();
        bubble = new TextView(this);
        bubble.setText("▶");
        bubble.setTextColor(Color.BLACK);
        bubble.setTextSize(19);
        bubble.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(ACCENT);
        bg.setStroke(dp(2), Color.WHITE);
        bubble.setBackground(bg);
        bubbleParams = overlayParams(dp(58), dp(58));
        DisplayMetrics dm = getResources().getDisplayMetrics();
        bubbleParams.x = Prefs.get(this).getInt("bubbleX", dm.widthPixels - dp(76));
        bubbleParams.y = Prefs.get(this).getInt("bubbleY", dm.heightPixels / 3);
        bubble.setOnTouchListener(new DragListener(bubbleParams, true));
        if (!addViewSafe(bubble, bubbleParams, "دکمه شناور")) {
            bubble = null;
            overlayShown = false;
            return false;
        }
        overlayShown = true;
        Prefs.setLastError(this, "");
        Toast.makeText(this, "نشانگر اومد؛ بکشش بذار روی نقطه", Toast.LENGTH_SHORT).show();
        return true;
    }

    public void hideOverlay() {
        stopClicking();
        Prefs.get(this).edit().putBoolean("autoShow", false).apply();
        for (View v : markers) try { wm.removeView(v); } catch (Exception ignored) {}
        markers.clear(); markerParams.clear();
        if (bubble != null) try { wm.removeView(bubble); } catch (Exception ignored) {}
        bubble = null;
        overlayShown = false;
    }

    private void rebuildMarkers() {
        for (View v : markers) try { wm.removeView(v); } catch (Exception ignored) {}
        markers.clear(); markerParams.clear();
        int n = Math.max(1, Math.min(5, Prefs.points(this)));
        if (Prefs.mode(this) == 2) n = Math.max(2, n); // swipe needs 2 points
        DisplayMetrics dm = getResources().getDisplayMetrics();
        for (int i = 0; i < n; i++) {
            final int idx = i;
            View marker = new View(this) {
                @Override protected void onDraw(Canvas canvas) {
                    super.onDraw(canvas);
                    float cx = getWidth() / 2f, cy = getHeight() / 2f;
                    Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
                    fill.setColor(Color.argb(70, 46, 204, 143));
                    canvas.drawCircle(cx, cy, dp(26), fill);
                    Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
                    ring.setStyle(Paint.Style.STROKE);
                    ring.setStrokeWidth(dp(3));
                    ring.setColor(ACCENT);
                    canvas.drawCircle(cx, cy, dp(26), ring);
                    Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                    dot.setColor(Color.WHITE);
                    canvas.drawCircle(cx, cy, dp(3), dot);
                    Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
                    txt.setColor(Color.WHITE);
                    txt.setTextSize(dp(14));
                    txt.setFakeBoldText(true);
                    txt.setTextAlign(Paint.Align.CENTER);
                    txt.setShadowLayer(dp(2), 0, 0, Color.BLACK);
                    canvas.drawText(String.valueOf(idx + 1), cx, cy - dp(6), txt);
                }
            };
            WindowManager.LayoutParams p = overlayParams(dp(72), dp(72));
            p.x = Prefs.get(this).getInt("pos" + i + "x", dm.widthPixels / 2 - dp(36) + i * dp(48));
            p.y = Prefs.get(this).getInt("pos" + i + "y", dm.heightPixels / 2 - dp(36) + i * dp(48));
            marker.setOnTouchListener(new DragListener(p, false, idx));
            if (addViewSafe(marker, p, "نشانگر " + (i + 1))) {
                markers.add(marker);
                markerParams.add(p);
            }
        }
        overlayShown = bubble != null || !markers.isEmpty();
    }

    private class DragListener implements View.OnTouchListener {
        private final WindowManager.LayoutParams params;
        private final boolean isBubble;
        private final int idx;
        private float downX, downY;
        private int startX, startY;
        private long downTime;

        DragListener(WindowManager.LayoutParams params, boolean isBubble) {
            this(params, isBubble, -1);
        }
        DragListener(WindowManager.LayoutParams params, boolean isBubble, int idx) {
            this.params = params; this.isBubble = isBubble; this.idx = idx;
        }

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getRawX(); downY = e.getRawY();
                    startX = params.x; startY = params.y;
                    downTime = System.currentTimeMillis();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    params.x = startX + Math.round(e.getRawX() - downX);
                    params.y = startY + Math.round(e.getRawY() - downY);
                    try { wm.updateViewLayout(v, params); } catch (Exception ignored) {}
                    return true;
                case MotionEvent.ACTION_UP:
                    float moved = Math.abs(e.getRawX() - downX) + Math.abs(e.getRawY() - downY);
                    if (isBubble) {
                        Prefs.get(ClickService.this).edit()
                                .putInt("bubbleX", params.x).putInt("bubbleY", params.y).apply();
                        if (moved < dp(10) && System.currentTimeMillis() - downTime < 400) {
                            if (isRunning()) stopClicking(); else startClicking();
                        }
                    } else if (idx >= 0) {
                        Prefs.get(ClickService.this).edit()
                                .putInt("pos" + idx + "x", params.x)
                                .putInt("pos" + idx + "y", params.y).apply();
                    }
                    return true;
            }
            return false;
        }
    }

    // ---------- Engine ----------
    public void startClicking() {
        if (isRunning()) return;
        if (markerParams.isEmpty()) {
            Toast.makeText(this, "اول نشانگر رو بیار", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Prefs.mode(this) == 3 && Prefs.macro(this).trim().isEmpty()) {
            Toast.makeText(this, "ماکرو خالیه؛ اول قدم اضافه کن", Toast.LENGTH_LONG).show();
            return;
        }
        clicksDone = 0;
        clickIndex = 0;
        macroStep = 0;
        macroLoops = 0;
        int delay = Prefs.delaySec(this);
        if (delay > 0) {
            countingDown = true;
            countdown(delay);
        } else {
            beginRun();
        }
    }

    private void countdown(final int sec) {
        if (!countingDown) return;
        if (sec <= 0) { countingDown = false; beginRun(); return; }
        if (bubble != null) bubble.setText(String.valueOf(sec));
        handler.postDelayed(new Runnable() {
            @Override public void run() { countdown(sec - 1); }
        }, 1000);
    }

    private void beginRun() {
        running = true;
        int autoStop = Prefs.autoStopMin(this);
        stopAtMs = autoStop > 0 ? System.currentTimeMillis() + autoStop * 60000L : 0;
        updateBubble();
        setMarkersTouchable(false);
        showNotification();
        scheduleNext(0);
    }

    public void stopClicking() {
        countingDown = false;
        if (!running) { updateBubble(); return; }
        running = false;
        handler.removeCallbacksAndMessages(null);
        updateBubble();
        setMarkersTouchable(true);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(1);
        if (clicksDone > 0)
            Toast.makeText(this, "تمام شد: " + clicksDone + " کلیک", Toast.LENGTH_SHORT).show();
    }

    private void updateBubble() {
        if (bubble == null) return;
        if (running) bubble.setText("■\n" + clicksDone);
        else bubble.setText("▶");
        bubble.setTextSize(running ? 13 : 19);
    }

    private void setMarkersTouchable(boolean touchable) {
        for (int i = 0; i < markers.size(); i++) {
            WindowManager.LayoutParams p = markerParams.get(i);
            if (touchable) p.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            else p.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            markers.get(i).setAlpha(touchable ? 1f : 0.4f);
            try { wm.updateViewLayout(markers.get(i), p); } catch (Exception ignored) {}
        }
    }

    private void scheduleNext(long delayMs) {
        handler.postDelayed(new Runnable() {
            @Override public void run() { step(); }
        }, Math.max(0, delayMs));
    }

    private float[] center(int idx) {
        WindowManager.LayoutParams p = markerParams.get(
                Math.max(0, Math.min(markerParams.size() - 1, idx)));
        float x = p.x + dp(36), y = p.y + dp(36);
        int off = Prefs.offset(this);
        if (off > 0) {
            x += (random.nextInt(off * 2 + 1) - off) * getResources().getDisplayMetrics().density;
            y += (random.nextInt(off * 2 + 1) - off) * getResources().getDisplayMetrics().density;
        }
        return new float[]{x, y};
    }

    private void dispatch(Path path, int durationMs, final long start) {
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(
                        path, 0, Math.max(1, durationMs)))
                .build();
        boolean ok = dispatchGesture(gesture, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription g) { afterAction(start); }
            @Override public void onCancelled(GestureDescription g) { afterAction(start); }
        }, handler);
        if (!ok) afterAction(start);
    }

    private void step() {
        if (!running || markerParams.isEmpty()) return;
        if (stopAtMs > 0 && System.currentTimeMillis() >= stopAtMs) { stopClicking(); return; }
        int limit = Prefs.countLimit(this);
        if (limit > 0 && clicksDone >= limit) { stopClicking(); return; }
        long start = System.currentTimeMillis();
        int mode = Prefs.mode(this);

        if (mode == 3) { macroStepRun(start); return; }

        if (mode == 2) { // swipe point1 -> point2
            float[] a = center(0);
            float[] b = center(Math.min(1, markerParams.size() - 1));
            Path path = new Path();
            path.moveTo(a[0], a[1]);
            path.lineTo(b[0], b[1]);
            dispatch(path, Prefs.swipeDur(this), start);
            return;
        }

        float[] c = center(clickIndex % markerParams.size());
        clickIndex++;
        Path path = new Path();
        path.moveTo(c[0], c[1]);
        int dur = (mode == 1) ? Math.max(400, Prefs.hold(this)) : Math.max(1, Prefs.hold(this));
        dispatch(path, dur, start);
    }

    // Macro steps encoding: T<n> tap, L<n> long, S<a>-<b> swipe, W<ms> wait; ';' separated
    private void macroStepRun(long start) {
        String[] steps = Prefs.macro(this).split(";");
        if (steps.length == 0) { stopClicking(); return; }
        if (macroStep >= steps.length) {
            macroStep = 0;
            macroLoops++;
            int repeat = Prefs.macroRepeat(this);
            if (repeat > 0 && macroLoops >= repeat) { stopClicking(); return; }
        }
        String s = steps[macroStep++].trim();
        if (s.isEmpty()) { scheduleNext(0); return; }
        char kind = s.charAt(0);
        try {
            if (kind == 'W') {
                int ms = Integer.parseInt(s.substring(1));
                handler.postDelayed(new Runnable() {
                    @Override public void run() { if (running) step(); }
                }, Math.max(0, ms));
                return;
            } else if (kind == 'S') {
                String[] ab = s.substring(1).split("-");
                float[] a = center(Integer.parseInt(ab[0]) - 1);
                float[] b = center(Integer.parseInt(ab[1]) - 1);
                Path path = new Path();
                path.moveTo(a[0], a[1]);
                path.lineTo(b[0], b[1]);
                dispatch(path, Prefs.swipeDur(this), start);
                return;
            } else { // T or L
                int n = Integer.parseInt(s.substring(1));
                float[] c = center(n - 1);
                Path path = new Path();
                path.moveTo(c[0], c[1]);
                dispatch(path, kind == 'L' ? Math.max(400, Prefs.hold(this))
                        : Math.max(1, Prefs.hold(this)), start);
                return;
            }
        } catch (Exception e) {
            scheduleNext(50);
        }
    }

    private void afterAction(long start) {
        if (!running) return;
        clicksDone++;
        updateBubble();
        long now = System.currentTimeMillis();
        if (now - lastNotifMs > 1000) { lastNotifMs = now; showNotification(); }
        int limit = Prefs.countLimit(this);
        if (limit > 0 && clicksDone >= limit) { stopClicking(); return; }
        if (Prefs.mode(this) == 3) { scheduleNext(30); return; }
        int cps = Math.max(1, Math.min(50, Prefs.cps(this)));
        long interval = Math.round(1000.0 / cps);
        int jitter = Prefs.jitter(this);
        if (jitter > 0) interval += random.nextInt(jitter * 2 + 1) - jitter;
        long elapsed = System.currentTimeMillis() - start;
        scheduleNext(Math.max(0, interval - elapsed));
    }

    private void showNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(
                    "clicker", "کلیکر", NotificationManager.IMPORTANCE_LOW));
        }
        Intent stop = new Intent(ACTION_STOP).setPackage(getPackageName());
        PendingIntent pi = PendingIntent.getBroadcast(this, 0, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, "clicker")
                : new Notification.Builder(this);
        Notification n = b.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("کلیکر در حال کاره")
                .setContentText(clicksDone + " کلیک انجام شد — برای توقف بزن")
                .setOngoing(true)
                .setContentIntent(pi)
                .addAction(android.R.drawable.ic_media_pause, "توقف", pi)
                .build();
        nm.notify(1, n);
    }
}
