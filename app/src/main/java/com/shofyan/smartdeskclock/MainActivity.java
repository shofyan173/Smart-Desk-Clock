package com.shofyan.smartdeskclock;

import android.app.Activity;
import android.content.SharedPreferences;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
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
    private LinearLayout centerLayout;
    private View analogView, sevenView;
    private String currentTime = "00:00:00";
    private int accentColor = Color.rgb(0, 196, 235);
    private int clockMode = 0; // 0 digital, 1 analog
    private int digitalStyle = 0; // 0 modern, 1 seven segment, 2 minimal
    private int brightness = 30;
    private int clockSize = 150;
    private SharedPreferences preferences;
    private String city = "Purbalingga";
    private double latitude = -7.3881, longitude = 109.3637;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("clock_settings", MODE_PRIVATE);
        brightness = preferences.getInt("brightness", 30);
        clockSize = preferences.getInt("clock_size", 150);
        accentColor = preferences.getInt("accent_color", Color.rgb(0, 196, 235));
        clockMode = preferences.getInt("clock_mode", 0);
        digitalStyle = preferences.getInt("digital_style", 0);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildScreen();
        enterImmersive();
        updateClock();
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
        root.setPadding(dp(22), dp(18), dp(22), dp(18));
        android.graphics.drawable.GradientDrawable backdrop = new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            new int[]{Color.rgb(7, 17, 31), Color.rgb(10, 29, 48), Color.rgb(4, 10, 20)});
        root.setBackground(backdrop);

        // Header: compact branding and a clearly separated settings control.
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(4), dp(2), dp(4), dp(14));
        LinearLayout brandBlock = new LinearLayout(this);
        brandBlock.setOrientation(LinearLayout.VERTICAL);
        TextView brand = text("SMART DESK CLOCK", 17, WHITE, true);
        brand.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        TextView tagline = text("WAKTU • TANGGAL • CUACA", 9, Color.rgb(125, 164, 190), true);
        tagline.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        brandBlock.addView(brand);
        brandBlock.addView(tagline);
        header.addView(brandBlock, new LinearLayout.LayoutParams(0, -2, 1));
        TextView settings = text("⚙  SETELAN", 12, WHITE, true);
        settings.setPadding(dp(15), dp(10), dp(15), dp(10));
        settings.setBackground(rounded(Color.rgb(23, 48, 68), Color.rgb(47, 91, 119), 24));
        settings.setOnClickListener(v -> showSettings());
        header.addView(settings, new LinearLayout.LayoutParams(-2, -2));
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        // Main clock card. Existing digital, analog and seven-segment faces remain intact.
        LinearLayout clockCard = new LinearLayout(this);
        clockCard.setOrientation(LinearLayout.VERTICAL);
        clockCard.setGravity(Gravity.CENTER);
        clockCard.setPadding(dp(12), dp(12), dp(12), dp(12));
        clockCard.setBackground(rounded(Color.rgb(14, 32, 49), Color.rgb(32, 75, 101), 28));
        centerLayout = new LinearLayout(this);
        centerLayout.setGravity(Gravity.CENTER);
        centerLayout.setOrientation(LinearLayout.VERTICAL);
        timeView = text("00:00:00", clockSize, accentColor, true);
        timeView.setSingleLine(true);
        timeView.setGravity(Gravity.CENTER);
        timeView.setShadowLayer(dp(3), 0, 0, accentColor);
        analogView = new AnalogClockView();
        sevenView = new SevenSegmentView();
        clockCard.addView(centerLayout, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout dateRow = new LinearLayout(this);
        dateRow.setGravity(Gravity.CENTER);
        dateRow.setPadding(0, dp(8), 0, dp(4));
        dateView = text("", 19, WHITE, true);
        dayView = text("", 19, accentColor, true);
        dateRow.addView(dateView);
        dateRow.addView(text("   •   ", 15, Color.rgb(102, 147, 176), false));
        dateRow.addView(dayView);
        clockCard.addView(dateRow, new LinearLayout.LayoutParams(-1, dp(38)));
        root.addView(clockCard, new LinearLayout.LayoutParams(-1, 0, 1));

        // Weather information in a distinct, readable panel.
        LinearLayout weatherCard = new LinearLayout(this);
        weatherCard.setGravity(Gravity.CENTER_VERTICAL);
        weatherCard.setPadding(dp(18), dp(10), dp(18), dp(10));
        weatherCard.setBackground(rounded(Color.rgb(17, 43, 62), Color.rgb(37, 91, 119), 22));
        LinearLayout weatherInfo = new LinearLayout(this);
        weatherInfo.setOrientation(LinearLayout.VERTICAL);
        weatherInfo.setGravity(Gravity.CENTER_VERTICAL);
        tempView = text("--°C", 29, WHITE, true);
        tempView.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        conditionView = text("Memuat informasi cuaca…", 12, Color.rgb(145, 199, 221), false);
        conditionView.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        conditionView.setMaxLines(2);
        weatherInfo.addView(tempView);
        weatherInfo.addView(conditionView);
        weatherCard.addView(weatherInfo, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout weatherMeta = new LinearLayout(this);
        weatherMeta.setOrientation(LinearLayout.VERTICAL);
        weatherMeta.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        placeView = text(city, 13, accentColor, true);
        placeView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        humidityView = text("Kelembapan --%", 11, WHITE, false);
        humidityView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        weatherMeta.addView(placeView);
        weatherMeta.addView(humidityView);
        weatherCard.addView(weatherMeta, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams weatherParams = new LinearLayout.LayoutParams(-1, dp(82));
        weatherParams.topMargin = dp(14);
        root.addView(weatherCard, weatherParams);

        TextView footer = text("●  LAYAR AKTIF     •     PEMBARUAN CUACA OTOMATIS", 10,
            Color.rgb(111, 157, 183), true);
        footer.setPadding(0, dp(12), 0, 0);
        root.addView(footer, new LinearLayout.LayoutParams(-1, dp(32)));
        setContentView(root);
        applyClockAppearance();
    }

    private android.graphics.drawable.GradientDrawable rounded(int color, int stroke, int radiusDp) {
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radiusDp));
        shape.setStroke(dp(1), stroke);
        return shape;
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
        currentTime = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(now);
        timeView.setText(currentTime);
        dateView.setText(new SimpleDateFormat("dd MMMM yyyy", new Locale("id", "ID")).format(now));
        dayView.setText(new SimpleDateFormat("EEEE", new Locale("id", "ID")).format(now));
        if (analogView != null) analogView.invalidate();
        if (sevenView != null) sevenView.invalidate();
        if (timeView != null && clockMode == 0 && digitalStyle != 1) fitDigitalText();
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
                connection.setRequestMethod("GET");
                connection.setRequestProperty("Accept", "application/json");
                connection.setRequestProperty("User-Agent", "SmartDeskClock/1.0 (Android)");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setUseCaches(false);
                int responseCode = connection.getResponseCode();
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    throw new java.io.IOException("HTTP " + responseCode);
                }
                InputStream in = connection.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096]; int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                in.close();
                JSONObject current = new JSONObject(out.toString("UTF-8")).getJSONObject("current");
                final String temp = Math.round(current.getDouble("temperature_2m")) + "°C";
                final String humidity = "  •  Kelembapan " + current.getInt("relative_humidity_2m") + "%  ";
                final String condition = weatherText(current.getInt("weather_code"));
                runOnUiThread(() -> {
                    tempView.setText(temp); humidityView.setText(humidity); conditionView.setText(condition); placeView.setText(city);
                    preferences.edit().putString("widget_temp", temp).putString("widget_condition", condition)
                        .putString("widget_humidity", humidity).apply();
                    ClockWidgetProvider.updateAll(MainActivity.this);
                });
            } catch (Exception e) {
                // Show a useful diagnostic instead of incorrectly blaming every failure on internet.
                final String detail = e.getClass().getSimpleName() +
                    (e.getMessage() == null ? "" : ": " + e.getMessage());
                runOnUiThread(() -> {
                    conditionView.setText("Gagal cuaca: " + detail);
                    tempView.setText("--°C");
                    humidityView.setText("  •  Kelembapan --%  ");
                    preferences.edit().putString("widget_temp", "--°C")
                        .putString("widget_condition", "Cuaca belum tersedia")
                        .putString("widget_humidity", "Kelembapan --%").apply();
                    ClockWidgetProvider.updateAll(MainActivity.this);
                });
            } finally {
                if (connection != null) connection.disconnect();
                // Retry periodically so weather recovers after internet becomes available.
                handler.postDelayed(weatherTask, 5 * 60 * 1000L);
            }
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
                applyClockAppearance();
                preferences.edit().putInt("clock_size", clockSize).commit();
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
        addSettingButton(box, "Jenis jam: " + (clockMode == 0 ? "Digital" : "Analog"), () ->
            chooseOption("Jenis jam", new String[]{"Digital", "Analog"}, clockMode, value -> {
                clockMode = value; preferences.edit().putInt("clock_mode", value).commit();
                applyClockAppearance();
            }));
        addSettingButton(box, "Tampilan digital: " + digitalStyleName(), () ->
            chooseOption("Tampilan jam digital", new String[]{"Modern", "Seven Segment", "Minimalis"}, digitalStyle, value -> {
                digitalStyle = value; preferences.edit().putInt("digital_style", value).commit();
                applyClockAppearance();
            }));
        addSettingButton(box, "Warna tema", () -> {
            String[] names = {"Biru cyan", "Hijau neon", "Ungu", "Merah", "Oranye", "Putih"};
            int[] colors = {Color.rgb(0,196,235), Color.rgb(0,230,118), Color.rgb(180,100,255),
                Color.rgb(255,75,85), Color.rgb(255,165,0), Color.WHITE};
            new AlertDialog.Builder(this).setTitle("Pilih warna tema").setItems(names, (d, which) -> {
                accentColor = colors[which];
                preferences.edit().putInt("accent_color", accentColor).commit();
                applyClockAppearance();
            }).show();
        });
        new AlertDialog.Builder(this).setTitle("Pengaturan jam").setView(box)
            .setPositiveButton("Selesai", (d,w) -> enterImmersive()).show();
    }

    private interface ChoiceAction { void onChoice(int value); }

    private void chooseOption(String title, String[] items, int selected, ChoiceAction action) {
        new AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(items, selected, (dialog, which) -> {
            dialog.dismiss(); action.onChoice(which); showSettings();
        }).setNegativeButton("Batal", null).show();
    }

    private void addSettingButton(LinearLayout box, String label, Runnable action) {
        TextView button = text(label + "   ›", 16, accentColor, true);
        button.setGravity(Gravity.CENTER_VERTICAL);
        button.setPadding(dp(4), dp(10), dp(4), dp(10));
        button.setOnClickListener(v -> action.run());
        box.addView(button, new LinearLayout.LayoutParams(-1, dp(48)));
    }

    private String digitalStyleName() {
        return digitalStyle == 1 ? "Seven Segment" : digitalStyle == 2 ? "Minimalis" : "Modern";
    }

    private void applyClockAppearance() {
        if (timeView == null || centerLayout == null || analogView == null || sevenView == null) return;
        timeView.setTextColor(accentColor);
        if (dateView != null) dateView.setTextColor(accentColor);
        if (dayView != null) dayView.setTextColor(accentColor);
        if (conditionView != null) conditionView.setTextColor(accentColor);
        if (placeView != null) placeView.setTextColor(accentColor);
        timeView.setTextSize(clockSize);
        if (digitalStyle == 1) {
            timeView.setTypeface(Typeface.create("monospace", Typeface.BOLD));
            timeView.setShadowLayer(dp(2), 0, 0, accentColor);
            timeView.setTextScaleX(1.12f);
        } else if (digitalStyle == 2) {
            timeView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            timeView.setShadowLayer(0, 0, 0, Color.TRANSPARENT);
            timeView.setTextScaleX(0.92f);
        } else {
            timeView.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            timeView.setShadowLayer(dp(3), 0, 0, accentColor);
            timeView.setTextScaleX(1f);
        }
        View active = clockMode == 1 ? analogView : (digitalStyle == 1 ? sevenView : timeView);
        View[] faces = {timeView, sevenView, analogView};
        for (View face : faces) {
            if (face.getParent() == centerLayout) centerLayout.removeView(face);
        }
        centerLayout.addView(active, new LinearLayout.LayoutParams(-1, -1));
        active.setVisibility(View.VISIBLE);
        active.requestLayout();
        active.invalidate();
        centerLayout.requestLayout();
        centerLayout.invalidate();
        if (active == timeView) fitDigitalText();
    }

    private void fitDigitalText() {
        if (timeView == null || timeView.getWidth() <= 0) return;
        Paint measure = new Paint(Paint.ANTI_ALIAS_FLAG);
        measure.setTypeface(timeView.getTypeface());
        measure.setTextSize(timeView.getTextSize());
        float available = timeView.getWidth() - dp(16);
        float width = measure.measureText(currentTime);
        timeView.setTextScaleX(width > available ? available / width : 1f);
    }

    private class SevenSegmentView extends View {
        private final Paint segmentPaint = new Paint(3);
        private final int[][] map = {
            {1,1,1,1,1,1,0},{0,1,1,0,0,0,0},{1,1,0,1,1,0,1},
            {1,1,1,1,0,0,1},{0,1,1,0,0,1,1},{1,0,1,1,0,1,1},
            {1,0,1,1,1,1,1},{1,1,1,0,0,0,0},{1,1,1,1,1,1,1},
            {1,1,1,1,0,1,1}
        };
        SevenSegmentView() { super(MainActivity.this); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            String value = currentTime;
            float h = Math.min(Math.min(dp(clockSize) * 0.72f, getHeight() * 0.72f), getWidth() / 4.1f);
            float digitW = h * 0.55f, gap = h * 0.07f, thick = Math.max(dp(2), h * 0.075f);
            float total = digitW * 6 + gap * 8 + thick * 2;
            float x = (getWidth() - total) / 2f, y = (getHeight() - h) / 2f;
            segmentPaint.setColor(accentColor); segmentPaint.setStyle(Paint.Style.FILL);
            segmentPaint.setShadowLayer(dp(3), 0, 0, accentColor);
            for (int i=0; i<value.length(); i++) {
                char ch = value.charAt(i);
                if (ch == ':') {
                    float r = thick * 0.55f;
                    canvas.drawCircle(x + r, y + h*0.34f, r, segmentPaint);
                    canvas.drawCircle(x + r, y + h*0.70f, r, segmentPaint);
                    x += gap + thick;
                    continue;
                }
                int digit = ch - '0';
                if (digit >= 0 && digit <= 9) drawDigit(canvas,x,y,digitW,h,thick,map[digit]);
                x += digitW + gap;
            }
        }
        private void drawDigit(Canvas c,float x,float y,float w,float h,float t,int[] on) {
            float mid = y + h/2f;
            float[][] seg = {
                {x+t/2,y,x+w-t/2,y+t}, {x+w-t,y+t/2,x+w,mid-t/2},
                {x+w-t,mid+t/2,x+w,y+h-t/2}, {x+t/2,y+h-t,x+w-t/2,y+h},
                {x,mid+t/2,x+t, y+h-t/2}, {x,y+t/2,x+t,mid-t/2},
                {x+t/2,mid-t/2,x+w-t/2,mid+t/2}
            };
            for (int i=0;i<7;i++) if (on[i] == 1) c.drawRoundRect(seg[i][0],seg[i][1],seg[i][2],seg[i][3],t/2,t/2,segmentPaint);
        }
    }

    private class AnalogClockView extends View {
        private final Paint paint = new Paint(3);
        AnalogClockView() { super(MainActivity.this); setLayerType(View.LAYER_TYPE_SOFTWARE, null); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float radius = Math.min(getWidth(), getHeight()) * 0.39f;
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(2));
            paint.setColor(accentColor); canvas.drawCircle(cx, cy, radius, paint);
            for (int i = 0; i < 60; i++) {
                double a = Math.PI * i / 30.0;
                float outer = radius - dp(3);
                float inner = radius - (i % 5 == 0 ? dp(12) : dp(6));
                paint.setStrokeWidth(i % 5 == 0 ? dp(2) : dp(1));
                canvas.drawLine(cx + (float)Math.sin(a)*inner, cy - (float)Math.cos(a)*inner,
                    cx + (float)Math.sin(a)*outer, cy - (float)Math.cos(a)*outer, paint);
            }
            java.util.Calendar c = java.util.Calendar.getInstance();
            float sec = c.get(java.util.Calendar.SECOND);
            float min = c.get(java.util.Calendar.MINUTE) + sec/60f;
            float hour = (c.get(java.util.Calendar.HOUR_OF_DAY)%12) + min/60f;
            drawHand(canvas,cx,cy,radius*0.48f,hour/6f,dp(4),accentColor);
            drawHand(canvas,cx,cy,radius*0.70f,min/30f,dp(3),WHITE);
            drawHand(canvas,cx,cy,radius*0.78f,sec/30f,dp(1),Color.RED);
            paint.setStyle(Paint.Style.FILL); paint.setColor(accentColor);
            canvas.drawCircle(cx,cy,dp(4),paint);
        }
        private void drawHand(Canvas canvas,float cx,float cy,float length,float angle,float width,int color) {
            double a = Math.PI * angle;
            paint.setColor(color); paint.setStrokeWidth(width); paint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(cx,cy,cx+(float)Math.sin(a)*length,cy-(float)Math.cos(a)*length,paint);
        }
    }

    private void setBrightness(int value) {
        WindowManager.LayoutParams params = getWindow().getAttributes();
        params.screenBrightness = value / 100f;
        getWindow().setAttributes(params);
    }
    private int dp(int value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }
    @Override protected void onResume() {
        super.onResume();
        enterImmersive();
        // Refresh immediately when the app returns to foreground.
        handler.removeCallbacks(weatherTask);
        fetchWeather();
    }
    @Override protected void onDestroy() { super.onDestroy(); handler.removeCallbacksAndMessages(null); executor.shutdownNow(); }
}
