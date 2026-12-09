package com.ai.autoshoot;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    private static final int REQUEST_OVERLAY = 1001;
    private static final int REQUEST_SCREEN_CAPTURE = 1002;
    private MediaProjectionManager projectionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        projectionManager = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 64, 48, 48);

        TextView title = new TextView(this);
        title.setText("⚽ AI Floating Auto-Shoot");
        title.setTextSize(22);
        layout.addView(title);

        TextView desc = new TextView(this);
        desc.setText("\n1. Enable Floating Overlay\n2. Enable Auto-Click Accessibility\n3. Start Floating Radar over any app\n");
        desc.setTextSize(15);
        layout.addView(desc);

        Button btnOverlay = new Button(this);
        btnOverlay.setText("1. Grant Overlay Permission");
        btnOverlay.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivityForResult(intent, REQUEST_OVERLAY);
            } else {
                Toast.makeText(this, "Overlay already granted!", Toast.LENGTH_SHORT).show();
            }
        });
        layout.addView(btnOverlay);

        Button btnAccess = new Button(this);
        btnAccess.setText("2. Enable Accessibility Service");
        btnAccess.setOnClickListener(v -> {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        });
        layout.addView(btnAccess);

        Button btnStart = new Button(this);
        btnStart.setText("3. Start Floating Auto-Shoot");
        btnStart.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Please grant Overlay Permission first!", Toast.LENGTH_SHORT).show();
                return;
            }
            if (AutoClickAccessibilityService.instance == null) {
                Toast.makeText(this, "Please enable Accessibility Service first!", Toast.LENGTH_SHORT).show();
                return;
            }
            startActivityForResult(projectionManager.createScreenCaptureIntent(), REQUEST_SCREEN_CAPTURE);
        });
        layout.addView(btnStart);

        setContentView(layout);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_SCREEN_CAPTURE && resultCode == Activity.RESULT_OK && data != null) {
            Intent serviceIntent = new Intent(this, FloatingOverlayService.class);
            serviceIntent.putExtra("RESULT_CODE", resultCode);
            serviceIntent.putExtra("DATA", data);
            startForegroundService(serviceIntent);
            Toast.makeText(this, "Floating Radar Started! Open your target app.", Toast.LENGTH_LONG).show();
            moveTaskToBack(true);
        }
    }
}
