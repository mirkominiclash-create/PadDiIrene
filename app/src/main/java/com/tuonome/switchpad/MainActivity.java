package com.tuonome.switchpad;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

public class MainActivity extends AppCompatActivity {

    private HidGamepadHelper gamepadHelper;
    private PadEffectsView effectsView;
    private TextView statusText;

    @SuppressLint("ClickableViewAccessibility")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_ADVERTISE
                }, 101);
            }
        }

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int W = dm.widthPixels;
        int H = dm.heightPixels;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#111118"));

        // 1. ANALOGICO SINISTRO (Pedone Nero ♟ - Alto Sinistra)
        AnalogStickView leftStick = new AnalogStickView(this);
        leftStick.setStickStyle(Color.parseColor("#CC00E5FF"), "♟");
        FrameLayout.LayoutParams leftStickParams = new FrameLayout.LayoutParams((int)(W * 0.34), (int)(H * 0.48), Gravity.TOP | Gravity.START);
        leftStickParams.setMargins((int)(W * 0.14), (int)(H * 0.08), 0, 0);
        root.addView(leftStick, leftStickParams);

        // 2. ANALOGICO DESTRO (Pedone Bianco ♙ - Basso Destra)
        AnalogStickView rightStick = new AnalogStickView(this);
        rightStick.setStickStyle(Color.parseColor("#CCFF2A85"), "♙");
        FrameLayout.LayoutParams rightStickParams = new FrameLayout.LayoutParams((int)(W * 0.34), (int)(H * 0.48), Gravity.BOTTOM | Gravity.END);
        rightStickParams.setMargins(0, 0, (int)(W * 0.14), (int)(H * 0.04));
        root.addView(rightStick, rightStickParams);

        // Barra stato centrale
        statusText = new TextView(this);
        statusText.setText("Inizializzazione Pad di Irene...");
        statusText.setTextColor(Color.LTGRAY);
        statusText.setTextSize(13f);
        FrameLayout.LayoutParams statusParams = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP | Gravity.CENTER_HORIZONTAL
        );
        statusParams.topMargin = (int)(H * 0.14);
        root.addView(statusText, statusParams);

        gamepadHelper = new HidGamepadHelper(this, (status, connected) -> runOnUiThread(() -> {
            statusText.setText(status);
            statusText.setTextColor(connected ? Color.parseColor("#00E676") : Color.LTGRAY);
            if (connected && effectsView != null) {
                effectsView.triggerEffect(W / 2f, H / 2f, PadEffectsView.EffectType.QUEEN);
            }
        }));

        leftStick.setOnStickMoveListener(new AnalogStickView.OnStickMoveListener() {
            @Override public void onMove(byte x, byte y) { gamepadHelper.setLeftStick(x, y); }
            @Override public void onStickClick(boolean pressed) { gamepadHelper.setButton(HidGamepadHelper.BTN_L3, pressed); }
        });

        rightStick.setOnStickMoveListener(new AnalogStickView.OnStickMoveListener() {
            @Override public void onMove(byte x, byte y) { gamepadHelper.setRightStick(x, y); }
            @Override public void onStickClick(boolean pressed) { gamepadHelper.setButton(HidGamepadHelper.BTN_R3, pressed); }
        });

        // 3. GRILLETTI IMPILATI A SINISTRA: "6" (sopra) e Cavallo "♞" (sotto)
        int trigW = (int)(W * 0.13);
        int trigH = (int)(H * 0.16);
        addPadButton(root, "6", trigW, trigH, Gravity.TOP | Gravity.START, 20, 18, 0, 0, "#3300E5FF", false, HidGamepadHelper.BTN_6_MIRA, PadEffectsView.EffectType.FIRE);
        addPadButton(root, "♞", trigW, trigH, Gravity.TOP | Gravity.START, 20, 28 + trigH, 0, 0, "#33FFD700", false, HidGamepadHelper.BTN_CAVALLO_L, PadEffectsView.EffectType.HORSE);

        // 4. GRILLETTI IMPILATI A DESTRA: "7" (sopra) e Regina "♛" (sotto)
        addPadButton(root, "7", trigW, trigH, Gravity.TOP | Gravity.END, 0, 18, 20, 0, "#33FF2A85", false, HidGamepadHelper.BTN_7_SPARA, PadEffectsView.EffectType.FIRE);
        addPadButton(root, "♛", trigW, trigH, Gravity.TOP | Gravity.END, 0, 28 + trigH, 20, 0, "#33E040FB", false, HidGamepadHelper.BTN_REGINA_R, PadEffectsView.EffectType.QUEEN);

        // 5. TASTI DI SISTEMA AL CENTRO IN ALTO: Mappa e Menu
        int sysW = (int)(W * 0.08);
        int sysH = (int)(H * 0.10);
        addPadButton(root, "🗺️", sysW, sysH, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, 16, (int)(W * 0.06), 0, "#25FFFFFF", true, HidGamepadHelper.BTN_MAPPA, null);
        addPadButton(root, "☰", sysW, sysH, Gravity.TOP | Gravity.CENTER_HORIZONTAL, (int)(W * 0.06), 16, 0, 0, "#25FFFFFF", true, HidGamepadHelper.BTN_MENU, null);

        // 6. D-PAD (Basso Sinistra)
        int dSize = (int)(H * 0.13);
        int dBaseX = (int)(W * 0.14);
        int dBaseY = (int)(H * 0.06);
        addPadButton(root, "▲", dSize, dSize, Gravity.BOTTOM | Gravity.START, dBaseX + dSize, 0, 0, dBaseY + dSize * 2, "#28FFFFFF", true, HidGamepadHelper.BTN_DPAD_UP, null);
        addPadButton(root, "▼", dSize, dSize, Gravity.BOTTOM | Gravity.START, dBaseX + dSize, 0, 0, dBaseY, "#28FFFFFF", true, HidGamepadHelper.BTN_DPAD_DOWN, null);
        addPadButton(root, "◀", dSize, dSize, Gravity.BOTTOM | Gravity.START, dBaseX, 0, 0, dBaseY + dSize, "#28FFFFFF", true, HidGamepadHelper.BTN_DPAD_LEFT, null);
        addPadButton(root, "▶", dSize, dSize, Gravity.BOTTOM | Gravity.START, dBaseX + dSize * 2, 0, 0, dBaseY + dSize, "#28FFFFFF", true, HidGamepadHelper.BTN_DPAD_RIGHT, null);

        // 7. ROMBO TASTI AZIONE (Alto Destra): G, A, Y, 🖕🏻 con Arcobaleno!
        int bSize = (int)(H * 0.15);
        int bBaseX = (int)(W * 0.16);
        int bBaseY = (int)(H * 0.07);
        addPadButton(root, "G", bSize, bSize, Gravity.TOP | Gravity.END, 0, bBaseY, bBaseX + bSize, 0, "#55FFD600", true, HidGamepadHelper.BTN_G_PICCONE, PadEffectsView.EffectType.RAINBOW);
        addPadButton(root, "A", bSize, bSize, Gravity.TOP | Gravity.END, 0, bBaseY + bSize, bBaseX, 0, "#55FF3D00", true, HidGamepadHelper.BTN_A_ABBASSA, PadEffectsView.EffectType.RAINBOW);
        addPadButton(root, "Y", bSize, bSize, Gravity.TOP | Gravity.END, 0, bBaseY + bSize * 2, bBaseX + bSize, 0, "#5500E676", true, HidGamepadHelper.BTN_Y_SALTA, PadEffectsView.EffectType.RAINBOW);
        addPadButton(root, "🖕🏻", bSize, bSize, Gravity.TOP | Gravity.END, 0, bBaseY + bSize, bBaseX + bSize * 2, 0, "#55AA00FF", true, HidGamepadHelper.BTN_DITO_RIC, PadEffectsView.EffectType.RAINBOW);

        // 8. LIVELLO EFFETTI SPECIALI SOPRA A TUTTO
        effectsView = new PadEffectsView(this);
        effectsView.setClickable(false);
        root.addView(effectsView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        setContentView(root);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void addPadButton(FrameLayout parent, String label, int w, int h, int gravity,
                              int left, int top, int right, int bottom, String bgColor,
                              boolean isRound, int hidMask, PadEffectsView.EffectType effect) {
        TextView btn = new TextView(this);
        btn.setText(label);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(22f);
        btn.setGravity(Gravity.CENTER);

        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.parseColor(bgColor));
        shape.setCornerRadius(isRound ? w / 2f : 28f);
        shape.setStroke(2, Color.parseColor("#44FFFFFF"));
        btn.setBackground(shape);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(w, h, gravity);
        params.setMargins(left, top, right, bottom);
        parent.addView(btn, params);

        btn.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    v.setAlpha(0.55f);
                    gamepadHelper.setButton(hidMask, true);
                    if (effect != null && effectsView != null) {
                        int[] loc = new int[2];
                        v.getLocationOnScreen(loc);
                        effectsView.triggerEffect(loc[0] + v.getWidth() / 2f, loc[1] + v.getHeight() / 2f, effect);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.setAlpha(1.0f);
                    gamepadHelper.setButton(hidMask, false);
                    return true;
            }
            return false;
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (gamepadHelper != null) gamepadHelper.cleanup();
    }
}
