package com.shofyan.smartdeskclock;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ClockWidgetProvider extends AppWidgetProvider {
    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) updateOne(context, manager, id);
    }
    private static void updateOne(Context context, AppWidgetManager manager, int id) {
        android.content.SharedPreferences prefs = context.getSharedPreferences("clock_settings", Context.MODE_PRIVATE);
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.clock_widget);
        views.setTextViewText(R.id.widget_time, new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
        views.setTextViewText(R.id.widget_date, new SimpleDateFormat("EEEE, dd MMMM yyyy", new Locale("id", "ID")).format(new Date()));
        views.setTextViewText(R.id.widget_icon, prefs.getString("widget_icon", "？"));
        views.setTextViewText(R.id.widget_weather, prefs.getString("widget_temp", "--°C") + "  •  " +
            prefs.getString("widget_condition", "Cuaca belum tersedia"));
        views.setTextViewText(R.id.widget_humidity, prefs.getString("widget_humidity", "Kelembapan --%"));
        manager.updateAppWidget(id, views);
    }
    public static void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, ClockWidgetProvider.class));
        for (int id : ids) updateOne(context, manager, id);
    }
}