package com.ai.autoshoot;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.nio.ByteBuffer;

public class FloatingOverlayService extends Service {
    private WindowManager windowManager;
    private LinearLayout panelView;
    private TextView crosshairView;
    private WindowManager.LayoutParams panelParams, targetParams;

    private MediaProjection mediaProjection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;
    private int screenWidth, screenHeight, screenDensity;

    private boolean isMonitoring = false;
    private int lockedPixelColor = Color.TRANSPARENT;
    private int targetScreenX = 400, targetScreenY = 600;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView statusLabel;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForegroundNotification();
        setupOverlays();

        if (intent != null && intent.hasExtra("RESULT_CODE")) {
            int resultCode = intent.getIntExtra("RESULT_CODE", Activity.RESULT_CANCELED);
            Intent data = intent.getParcelableExtra("DATA");
            MediaProjectionManager projectionManager = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            if (projectionManager != null && data != null) {
                mediaProjection = projectionManager.getMediaProjection(resultCode, data);
                startScreenCapture();
            }
        }
        return START_NOT_STICKY;
    }

    private void startForegroundNotification() {
        String channelId = "auto_shoot_channel";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    channelId,
                    "AI Auto-Shoot Overlay",
                    NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
        Notification.Builder builder = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? new Notification.Builder(this, channelId)
                : new Notification.Builder(this);

        Notification notification = builder
                .setContentTitle("AI Vanish Auto-Shoot Active")
                .setContentText("Monitoring screen target...")
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .build();

        startForeground(1, notification);
    }

    private void startScreenCapture() {
        if (mediaProjection == null) return;
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        screenWidth = metrics.widthPixels;
        screenHeight = metrics.heightPixels;
        screenDensity = metrics.densityDpi;

        imageReader = ImageReader.newInstance(screenWidth, screenHeight, PixelFormat.RGBA_8888, 2);
        virtualDisplay = mediaProjection.createVirtualDisplay(
                "ScreenCapture",
                screenWidth,
                screenHeight,
                screenDensity,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.getSurface(),
                null,
                null
        );
    }

    private void setupOverlays() {
        if (panelView != null) return;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        int layoutFlag = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        crosshairView = new TextView(this);
        crosshairView.setText("🎯");
        crosshairView.setTextSize(28);
        crosshairView.setTextColor(Color.RED);

        targetParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        targetParams.gravity = Gravity.TOP | Gravity.START;
        targetParams.x = targetScreenX;
        targetParams.y = targetScreenY;

        crosshairView.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = targetParams.x;
                        initialY = targetParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        targetParams.x = initialX + (int) (event.getRawX() - initialTouchX);
                        targetParams.y = initialY + (int) (event.getRawY() - initialTouchY);
                        windowManager.updateViewLayout(crosshairView, targetParams);
                        return true;
                }
                return false;
            }
        });
        windowManager.addView(crosshairView, targetParams);

        panelView = new LinearLayout(this);
        panelView.setOrientation(LinearLayout.VERTICAL);
        panelView.setBackgroundColor(Color.parseColor("#E6101820"));
        panelView.setPadding(24, 20, 24, 20);

        TextView title = new TextView(this);
        title.setText("⚽ AI Vanish Auto-Shoot");
        title.setTextColor(Color.parseColor("#00E676"));
        title.setTextSize(14);
        panelView.addView(title);

        statusLabel = new TextView(this);
        statusLabel.setText("Place 🎯 on Football & Lock");
        statusLabel.setTextColor(Color.WHITE);
        statusLabel.setTextSize(11);
        panelView.addView(statusLabel);

        Button lockBtn = new Button(this);
        lockBtn.setText("LOCK & WATCH ICON");
        lockBtn.setOnClickListener(v -> toggleLockAndWatch(lockBtn));
        panelView.addView(lockBtn);

        Button closeBtn = new Button(this);
        closeBtn.setText("STOP OVERLAY");
        closeBtn.setOnClickListener(v -> stopSelf());
        panelView.addView(closeBtn);

        panelParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        panelParams.gravity = Gravity.TOP | Gravity.END;
        panelParams.x = 20;
        panelParams.y = 120;

        panelView.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = panelParams.x;
                        initialY = panelParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        panelParams.x = initialX - (int) (event.getRawX() - initialTouchX);
                        panelParams.y = initialY + (int) (event.getRawY() - initialTouchY);
                        windowManager.updateViewLayout(panelView, panelParams);
                        return true;
                }
                return false;
            }
        });
        windowManager.addView(panelView, panelParams);
    }

    private void toggleLockAndWatch(Button btn) {
        if (isMonitoring) {
            isMonitoring = false;
            btn.setText("LOCK & WATCH ICON");
            statusLabel.setText("Paused");
            return;
        }
        int[] loc = new int[2];
        crosshairView.getLocationOnScreen(loc);
        targetScreenX = loc[0] + crosshairView.getWidth() / 2;
        targetScreenY = loc[1] + crosshairView.getHeight() / 2;

        int sampleColor = getPixelColorAt(targetScreenX, targetScreenY);
        if (sampleColor == Color.TRANSPARENT) {
            Toast.makeText(this, "Grant Screen Capture permission first!", Toast.LENGTH_SHORT).show();
            return;
        }
        lockedPixelColor = sampleColor;
        isMonitoring = true;
        btn.setText("WATCHING (TAP TO STOP)");
        statusLabel.setText("Watching (" + targetScreenX + "," + targetScreenY + ")");
        startWatchLoop();
    }

    private void startWatchLoop() {
        handler.postDelayed(new Runnable() {
            @Override
                        public void run() {
                if (!isMonitoring) return;
                int currentColor = getPixelColorAt(targetScreenX, targetScreenY);
                if (currentColor != Color.TRANSPARENT && isColorDifferent(lockedPixelColor, currentColor)) {
                    isMonitoring = false;
                    statusLabel.setText("💥 ICON HIDDEN -> SHOOTING!");
                    if (AutoClickAccessibilityService.instance != null) {
                        AutoClickAccessibilityService.instance.performClick(targetScreenX, targetScreenY);
                    }
                    return;
                }
                handler.postDelayed(this, 100);
            }
        }, 100);
    }

    private int getPixelColorAt(int x, int y) {
        if (imageReader == null) return Color.TRANSPARENT;
        Image image = null;
        try {
            image = imageReader.acquireLatestImage();
            if (image == null) return Color.TRANSPARENT;

            Image.Plane[] planes = image.getPlanes();
            ByteBuffer buffer = planes[0].getBuffer();
            int pixelStride = planes[0].getPixelStride();
            int rowStride = planes[0].getRowStride();
            int rowPadding = rowStride - pixelStride * screenWidth;

            int safeX = Math.max(0, Math.min(x, screenWidth - 1));
            int safeY = Math.max(0, Math.min(y, screenHeight - 1));

            int offset = safeY * (screenWidth * pixelStride + rowPadding) + safeX * pixelStride;
            int r = buffer.get(offset) & 0xff;
            int g = buffer.get(offset + 1) & 0xff;
            int b = buffer.get(offset + 2) & 0xff;
            int a = buffer.get(offset + 3) & 0xff;

            return Color.argb(a, r, g, b);
        } catch (Exception e) {
            return Color.TRANSPARENT;
        } finally {
            if (image != null) {
                image.close();
            }
        }
    }

    private boolean isColorDifferent(int color1, int color2) {
        int diffR = Math.abs(Color.red(color1) - Color.red(color2));
        int diffG = Math.abs(Color.green(color1) - Color.green(color2));
        int diffB = Math.abs(Color.blue(color1) - Color.blue(color2));
        return (diffR + diffG + diffB) > 45;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        isMonitoring = false;
        if (panelView != null && windowManager != null) windowManager.removeView(panelView);
        if (crosshairView != null && windowManager != null) windowManager.removeView(crosshairView);
        if (virtualDisplay != null) virtualDisplay.release();
        if (imageReader != null) imageReader.close();
        if (mediaProjection != null) mediaProjection.stop();
    }
}

