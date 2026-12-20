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
    private TextView timeView, dateView, dayView, tempView, conditionView, placeView, humidityView, weatherIconView;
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
        LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setGravity(Gravity.CENTER);
        root.setPadding(dp(20),dp(18),dp(20),dp(14));
        root.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            new int[]{Color.rgb(2,7,20),Color.rgb(10,12,39),Color.rgb(2,10,23)}));
        LinearLayout header=new LinearLayout(this); header.setGravity(Gravity.CENTER_VERTICAL); header.setPadding(dp(3),dp(2),dp(3),dp(14));
        LinearLayout brand=new LinearLayout(this); brand.setOrientation(1);
        brand.addView(text("SMART DESK CLOCK",16,WHITE,true)); brand.addView(text("WAKTU • TANGGAL • CUACA",9,Color.rgb(112,164,202),true));
        header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView settings=text("⚙",22,WHITE,true); settings.setBackground(rounded(Color.rgb(18,35,65),Color.rgb(0,174,235),22));
        settings.setPadding(dp(13),dp(8),dp(13),dp(8)); settings.setOnClickListener(v->showSettings()); header.addView(settings); root.addView(header);
        LinearLayout card=new LinearLayout(this); card.setOrientation(1); card.setGravity(Gravity.CENTER);
        card.setPadding(dp(14),dp(18),dp(14),dp(18)); card.setBackground(rounded(Color.rgb(3,8,22),Color.rgb(0,139,221),30));
        dateView=text("",15,Color.rgb(211,226,246),true); card.addView(dateView,new LinearLayout.LayoutParams(-1,dp(30)));
        centerLayout=new LinearLayout(this); centerLayout.setGravity(Gravity.CENTER); centerLayout.setOrientation(1);
        timeView=text("00:00:00",clockSize,accentColor,true); timeView.setSingleLine(true); timeView.setShadowLayer(dp(5),0,0,accentColor);
        analogView=new AnalogClockView(); sevenView=new SevenSegmentView();
        LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,0,1); fp.topMargin=dp(8);fp.bottomMargin=dp(8);
        card.addView(centerLayout,fp);
        LinearLayout dayRow=new LinearLayout(this); dayRow.setGravity(Gravity.CENTER); dayRow.setPadding(dp(15),dp(9),dp(15),dp(9));
        dayRow.setBackground(rounded(Color.rgb(13,35,70),Color.rgb(0,145,225),24));
        dayRow.addView(text("◷  ",14,WHITE,true)); dayView=text("",15,WHITE,true); dayRow.addView(dayView);
        card.addView(dayRow,new LinearLayout.LayoutParams(-2,dp(42)));
        boolean landscape = getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout weather=new LinearLayout(this); weather.setOrientation(1); weather.setPadding(dp(16),dp(12),dp(16),dp(10));
        weather.setBackground(rounded(Color.rgb(8,24,48),Color.rgb(0,119,190),24));
        LinearLayout top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        weatherIconView=text("☀",38,Color.rgb(255,205,54),true);
        top.addView(weatherIconView,new LinearLayout.LayoutParams(dp(58),dp(58)));
        LinearLayout info=new LinearLayout(this);info.setOrientation(1);tempView=text("--°C",30,WHITE,true);
        conditionView=text("Memuat informasi cuaca…",12,Color.rgb(202,218,240),false);conditionView.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
        info.addView(tempView);info.addView(conditionView);top.addView(info,new LinearLayout.LayoutParams(0,-2,1));weather.addView(top);
        View line=new View(this);line.setBackgroundColor(Color.rgb(39,73,110));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(1));lp.topMargin=dp(5);weather.addView(line,lp);
        LinearLayout stats=new LinearLayout(this);stats.setGravity(Gravity.CENTER_VERTICAL);placeView=text(city,13,accentColor,true);
        humidityView=text("Kelembapan --%",13,WHITE,false);stats.addView(placeView,new LinearLayout.LayoutParams(0,dp(32),1));stats.addView(humidityView);weather.addView(stats);
        if (landscape) {
            LinearLayout content = new LinearLayout(this);
            content.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(-1, 0, 1);
            contentParams.topMargin = dp(2);
            root.addView(content, contentParams);
            content.addView(card, new LinearLayout.LayoutParams(0, -1, 1));
            LinearLayout.LayoutParams weatherParams = new LinearLayout.LayoutParams(dp(245), -1);
            weatherParams.leftMargin = dp(14);
            content.addView(weather, weatherParams);
            weather.setGravity(Gravity.CENTER_VERTICAL);
            weather.setPadding(dp(16), dp(18), dp(16), dp(18));
        } else {
            root.addView(card,new LinearLayout.LayoutParams(-1,0,1));
            LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(-1,dp(116));
            wp.topMargin=dp(14);
            root.addView(weather,wp);
        }
        LinearLayout footer=new LinearLayout(this);footer.setGravity(Gravity.CENTER);footer.setPadding(0,dp(10),0,0);
        footer.addView(text("◉  "+(clockMode==0?"DIGITAL":"ANALOG")+"     •     STYLE "+(digitalStyle+1)+"     •     LAYAR AKTIF",10,Color.rgb(132,180,211),true));
        root.addView(footer,new LinearLayout.LayoutParams(-1,dp(30)));setContentView(root);applyClockAppearance();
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
                final int weatherCode = current.getInt("weather_code");
                final String condition = weatherText(weatherCode);
                final String weatherIcon = weatherIcon(weatherCode);
                runOnUiThread(() -> {
                    tempView.setText(temp); humidityView.setText(humidity); conditionView.setText(condition); placeView.setText(city);
                    weatherIconView.setText(weatherIcon);
                    preferences.edit().putString("widget_temp", temp).putString("widget_condition", condition).putString("widget_icon", weatherIcon)
                        .putString("widget_humidity", humidity).apply();
                    ClockWidgetProvider.updateAll(MainActivity.this);
                });
            } catch (Exception e) {
                // Show a useful diagnostic instead of incorrectly blaming every failure on internet.
                final String detail = e.getClass().getSimpleName() +
                    (e.getMessage() == null ? "" : ": " + e.getMessage());
                runOnUiThread(() -> {
                    conditionView.setText("Gagal cuaca: " + detail);
                    weatherIconView.setText("？");
                    tempView.setText("--°C");
                    humidityView.setText("  •  Kelembapan --%  ");
                    preferences.edit().putString("widget_temp", "--°C")
                        .putString("widget_condition", "Cuaca belum tersedia").putString("widget_icon", "？")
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

    // WMO weather interpretation codes returned by Open-Meteo.
    private String weatherText(int code) {
        if (code == 0) return "Cerah";
        if (code == 1) return "Cerah berawan";
        if (code == 2) return "Berawan sebagian";
        if (code == 3) return "Berawan";
        if (code == 45 || code == 48) return "Berkabut";
        if (code >= 51 && code <= 57) return "Gerimis";
        if (code >= 61 && code <= 67) return "Hujan";
        if (code >= 71 && code <= 77) return "Salju";
        if (code >= 80 && code <= 82) return "Hujan deras";
        if (code == 85 || code == 86) return "Hujan salju";
        if (code == 95 || code == 96 || code == 99) return "Badai petir";
        return "Cuaca tidak diketahui";
    }

    private String weatherIcon(int code) {
        if (code == 0) return "☀";
        if (code == 1) return "🌤";
        if (code == 2) return "⛅";
        if (code == 3) return "☁";
        if (code == 45 || code == 48) return "🌫";
        if (code >= 51 && code <= 57) return "🌦";
        if (code >= 61 && code <= 67) return "🌧";
        if (code >= 71 && code <= 77) return "❄";
        if (code >= 80 && code <= 82) return "🌧";
        if (code == 85 || code == 86) return "🌨";
        if (code == 95 || code == 96 || code == 99) return "⛈";
        return "？";
    }

    private void showSettings() {
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(20),dp(14),dp(20),dp(10));
        box.setBackgroundColor(Color.rgb(5,13,31));
        TextView heading=text("PERSONALISASI TAMPILAN",12,Color.rgb(0,196,235),true);
        heading.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);box.addView(heading,new LinearLayout.LayoutParams(-1,dp(34)));
        TextView sizeLabel=text("Ukuran jam  •  "+clockSize+" sp",14,WHITE,true);sizeLabel.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
        SeekBar sizeSeek=new SeekBar(this);sizeSeek.setMax(140);sizeSeek.setProgress(Math.max(0,Math.min(140,clockSize-80)));
        sizeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar v,int p,boolean user){clockSize=80+p;sizeLabel.setText("Ukuran jam  •  "+clockSize+" sp");timeView.setTextSize(clockSize);applyClockAppearance();preferences.edit().putInt("clock_size",clockSize).apply();}
            public void onStartTrackingTouch(SeekBar v){} public void onStopTrackingTouch(SeekBar v){}
        });
        TextView brightLabel=text("Kecerahan layar  •  "+brightness+"%",14,WHITE,true);brightLabel.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
        SeekBar brightSeek=new SeekBar(this);brightSeek.setMax(100);brightSeek.setProgress(brightness);
        brightSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar v,int p,boolean user){brightness=Math.max(5,p);brightLabel.setText("Kecerahan layar  •  "+brightness+"%");setBrightness(brightness);preferences.edit().putInt("brightness",brightness).apply();}
            public void onStartTrackingTouch(SeekBar v){} public void onStopTrackingTouch(SeekBar v){}
        });
        box.addView(sizeLabel);box.addView(sizeSeek);box.addView(brightLabel);box.addView(brightSeek);
        View divider=new View(this);divider.setBackgroundColor(Color.rgb(36,65,99));LinearLayout.LayoutParams dpLine=new LinearLayout.LayoutParams(-1,dp(1));dpLine.topMargin=dp(10);dpLine.bottomMargin=dp(8);box.addView(divider,dpLine);
        addSettingButton(box,"Jenis jam  ·  "+(clockMode==0?"Digital":"Analog"),()->chooseOption("Jenis jam",new String[]{"Digital","Analog"},clockMode,value->{clockMode=value;preferences.edit().putInt("clock_mode",value).apply();applyClockAppearance();}));
        addSettingButton(box,"Gaya digital  ·  "+digitalStyleName(),()->chooseOption("Gaya jam digital",new String[]{"Modern Neon","Seven Segment","Minimalis"},digitalStyle,value->{digitalStyle=value;preferences.edit().putInt("digital_style",value).apply();applyClockAppearance();}));
        addSettingButton(box,"Tema warna  ·  pilih aksen",()->{
            String[] names={"Biru Cyan","Hijau Neon","Ungu","Merah","Oranye","Putih"};
            int[] colors={Color.rgb(0,196,235),Color.rgb(0,230,118),Color.rgb(180,100,255),Color.rgb(255,75,85),Color.rgb(255,165,0),Color.WHITE};
            new AlertDialog.Builder(this).setTitle("Tema warna").setItems(names,(d,w)->{accentColor=colors[w];preferences.edit().putInt("accent_color",accentColor).apply();applyClockAppearance();}).show();
        });
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("PENGATURAN JAM").setView(box).setPositiveButton("SIMPAN", (d,w)->enterImmersive()).create();
        dialog.setOnShowListener(d->{dialog.getWindow().setBackgroundDrawableResource(android.R.color.black);dialog.getButton(-1).setTextColor(Color.rgb(0,196,235));});
        dialog.show();dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.rgb(5,13,31)));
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
