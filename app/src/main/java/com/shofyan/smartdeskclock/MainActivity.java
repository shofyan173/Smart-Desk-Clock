package com.shofyan.smartdeskclock;

import android.app.Activity;
import android.content.SharedPreferences;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private final int BG = Color.rgb(3, 7, 13), CYAN = Color.rgb(0, 196, 235), WHITE = Color.WHITE;
    private final Handler handler = new Handler();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TextView timeView, dateView, dayView, tempView, conditionView, placeView, humidityView;
    private String currentTime = "00:00:00";
    private int accentColor = Color.rgb(0, 196, 235);
    private int brightness = 30;
    private int clockSize = 92;
    private SharedPreferences preferences;
    private String city = "Purbalingga";
    private double latitude = -7.3881, longitude = 109.3637;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("clock_settings", MODE_PRIVATE);
        brightness = preferences.getInt("brightness", 30);
        clockSize = preferences.getInt("clock_size", 92);
        accentColor = preferences.getInt("accent_color", Color.rgb(0, 196, 235));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildScreen();
        enterImmersive();
        updateClock();
        fetchWeather();
        handler.postDelayed(weatherTask, 30 * 60 * 1000L);
    }

    private void enterImmersive() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(20), dp(12), dp(20), dp(12));
        root.setBackgroundColor(BG);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = text("◷  SMART DESK CLOCK", 18, CYAN, true);
        header.addView(brand, new LinearLayout.LayoutParams(0, dp(42), 1));
        TextView settings = text("⚙", 25, WHITE, true);
        settings.setGravity(Gravity.CENTER);
        settings.setOnClickListener(v -> showSettings());
        header.addView(settings, new LinearLayout.LayoutParams(dp(48), dp(42)));
        root.addView(header);

        LinearLayout center = new LinearLayout(this);
        center.setGravity(Gravity.CENTER);
        center.setOrientation(LinearLayout.VERTICAL);
        timeView = text("00:00:00", clockSize, accentColor, true);
        timeView.setSingleLine(true);
        timeView.setGravity(Gravity.CENTER);
        timeView.setShadowLayer(dp(3), 0, 0, accentColor);
        center.addView(timeView, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout weather = new LinearLayout(this);
        weather.setOrientation(LinearLayout.HORIZONTAL); weather.setGravity(Gravity.CENTER);
        tempView = text("--°C", 34, WHITE, true);
        conditionView = text("Memuat cuaca", 14, CYAN, false);
        weather.addView(tempView);
        weather.addView(conditionView, new LinearLayout.LayoutParams(-2, -2));
        center.addView(weather, new LinearLayout.LayoutParams(-1, dp(70)));
        root.addView(center, new LinearLayout.LayoutParams(-1, 0, 1));

        View divider = new View(this); divider.setBackgroundColor(CYAN);
        root.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        LinearLayout dateRow = new LinearLayout(this);
        dateRow.setGravity(Gravity.CENTER);
        dateView = text("", 23, WHITE, true);
        dayView = text("", 23, CYAN, true);
        dateRow.addView(dateView);
        dateRow.addView(text("  |  ", 20, CYAN, false));
        dateRow.addView(dayView);
        root.addView(dateRow, new LinearLayout.LayoutParams(-1, dp(65)));

        View divider2 = new View(this); divider2.setBackgroundColor(Color.rgb(30, 75, 100));
        root.addView(divider2, new LinearLayout.LayoutParams(-1, dp(1)));
        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.CENTER);
        placeView = text(city, 15, CYAN, true);
        humidityView = text("  •  Kelembapan --%  ", 14, WHITE, false);
        footer.addView(placeView); footer.addView(humidityView);
        footer.addView(text("•  LAYAR AKTIF", 13, CYAN, true));
        root.addView(footer, new LinearLayout.LayoutParams(-1, dp(48)));
        setContentView(root);
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextColor(color); t.setTextSize(size);
        t.setGravity(Gravity.CENTER); t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    private void updateClock() {
        Date now = new Date();
        timeView.setText(new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(now));
        dateView.setText(new SimpleDateFormat("dd MMMM yyyy", new Locale("id", "ID")).format(now));
        dayView.setText(new SimpleDateFormat("EEEE", new Locale("id", "ID")).format(now));
        fitClockText();
        handler.postDelayed(clockTask, 1000);
    }
    private final Runnable clockTask = this::updateClock;
    private final Runnable weatherTask = this::fetchWeather;

    private void fetchWeather() {
        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL("https://api.open-meteo.com/v1/forecast?latitude=" + latitude +
                    "&longitude=" + longitude + "&current=temperature_2m,relative_humidity_2m,weather_code&timezone=Asia%2FBangkok");
                connection = (HttpURLConnection) url.openConnection();
                connection.setConnectTimeout(10000); connection.setReadTimeout(10000);
                InputStream in = connection.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096]; int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                in.close();
                JSONObject current = new JSONObject(out.toString("UTF-8")).getJSONObject("current");
                final String temp = Math.round(current.getDouble("temperature_2m")) + "°C";
                final String humidity = "  •  Kelembapan " + current.getInt("relative_humidity_2m") + "%  ";
                final String condition = weatherText(current.getInt("weather_code"));
                runOnUiThread(() -> { tempView.setText(temp); humidityView.setText(humidity); conditionView.setText(condition); placeView.setText(city); });
            } catch (Exception e) {
                runOnUiThread(() -> conditionView.setText("Cuaca perlu internet"));
            } finally { if (connection != null) connection.disconnect(); }
        });
    }

    private String weatherText(int code) {
        if (code == 0) return "Cerah";
        if (code <= 3) return "Berawan";
        if (code <= 48) return "Berkabut";
        if (code <= 67) return "Hujan";
        if (code <= 77) return "Salju";
        if (code <= 82) return "Hujan";
        if (code <= 99) return "Badai";
        return "Cuaca";
    }

    private void showSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(22), dp(12), dp(22), dp(4));
        box.setOrientation(LinearLayout.VERTICAL);
        TextView sizeLabel = text("Ukuran angka jam: " + clockSize + " sp", 16, WHITE, false);
        SeekBar sizeSeek = new SeekBar(this);
        sizeSeek.setMax(140);
        sizeSeek.setProgress(Math.max(0, Math.min(140, clockSize - 80)));
        sizeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                clockSize = 80 + p;
                sizeLabel.setText("Ukuran angka jam: " + clockSize + " sp");
                timeView.setTextSize(clockSize);
                preferences.edit().putInt("clock_size", clockSize).apply();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        TextView brightnessLabel = text("Kecerahan layar: " + brightness + "%", 16, WHITE, false);
        SeekBar brightnessSeek = new SeekBar(this);
        brightnessSeek.setMax(100);
        brightnessSeek.setProgress(brightness);
        brightnessSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                brightness = Math.max(5, p);
                brightnessLabel.setText("Kecerahan layar: " + brightness + "%");
                setBrightness(brightness);
                preferences.edit().putInt("brightness", brightness).apply();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        box.addView(sizeLabel); box.addView(sizeSeek);
        box.addView(brightnessLabel); box.addView(brightnessSeek);
        addSettingButton(box, "Warna angka jam", () -> {
            String[] names = {"Biru cyan", "Hijau neon", "Ungu", "Merah", "Oranye", "Putih"};
            int[] colors = {Color.rgb(0,196,235), Color.rgb(0,230,118), Color.rgb(180,100,255),
                Color.rgb(255,75,85), Color.rgb(255,165,0), Color.WHITE};
            new AlertDialog.Builder(this).setTitle("Pilih warna angka jam").setItems(names, (d, which) -> {
                accentColor = colors[which];
                preferences.edit().putInt("accent_color", accentColor).apply();
                applyClockAppearance();
                showSettings();
            }).show();
        });
        new AlertDialog.Builder(this).setTitle("Pengaturan jam").setView(box)
            .setPositiveButton("Selesai", (d,w) -> enterImmersive()).show();
    }

    private void addSettingButton(LinearLayout box, String label, Runnable action) {
        TextView button = text(label + "   ›", 16, accentColor, true);
        button.setGravity(Gravity.CENTER_VERTICAL);
        button.setPadding(dp(4), dp(10), dp(4), dp(10));
        button.setOnClickListener(v -> action.run());
        box.addView(button, new LinearLayout.LayoutParams(-1, dp(48)));
    }

    private void applyClockAppearance() {
        if (timeView == null) return;
        timeView.setTextColor(accentColor);
        timeView.setShadowLayer(dp(3), 0, 0, accentColor);
        timeView.setTextSize(clockSize);
        timeView.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        fitClockText();
    }

    private void fitClockText() {
        if (timeView == null || timeView.getWidth() <= 0) return;
        PaintMeasure measure = new PaintMeasure(timeView.getTextSize(), timeView.getTypeface());
        float textWidth = measure.width(timeView.getText().toString());
        float available = timeView.getWidth() - dp(16);
        timeView.setTextScaleX(textWidth > available ? available / textWidth : 1f);
    }

    private static class PaintMeasure {
        private final android.graphics.Paint paint = new android.graphics.Paint();
        PaintMeasure(float size, Typeface typeface) {
            paint.setTextSize(size);
            paint.setTypeface(typeface);
        }
        float width(String value) { return paint.measureText(value); }
    }

    private void setBrightness(int value) {
        WindowManager.LayoutParams params = getWindow().getAttributes();
        params.screenBrightness = value / 100f;
        getWindow().setAttributes(params);
    }
    private int dp(int value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }
    @Override protected void onResume() { super.onResume(); enterImmersive(); }
    @Override protected void onDestroy() { super.onDestroy(); handler.removeCallbacksAndMessages(null); executor.shutdownNow(); }
}
