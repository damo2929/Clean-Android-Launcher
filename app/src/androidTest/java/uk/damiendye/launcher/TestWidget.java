// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.widget.RemoteViews;

import uk.damiendye.launcher.test.R;

/**
 * Shows the time at which it last updated itself. Tapping it updates it, like a lock's button.
 * It runs in the test app's own process, as another app's widget would. In Java, because Kotlin's
 * library is only in the launcher's APK and cannot be used from that process.
 */
public class TestWidget extends AppWidgetProvider {
    static final String UPDATE = "uk.damiendye.launcher.test.UPDATE";

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (UPDATE.equals(intent.getAction())) update(context);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        update(context);
    }

    private static void update(Context context) {
        Intent tapped = new Intent(UPDATE).setClass(context, TestWidget.class);
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.test_widget);
        views.setOnClickPendingIntent(
                R.id.test_widget_time, PendingIntent.getBroadcast(context, 0, tapped, PendingIntent.FLAG_IMMUTABLE));
        views.setTextViewText(R.id.test_widget_time, String.valueOf(SystemClock.uptimeMillis()));
        AppWidgetManager.getInstance(context).updateAppWidget(new ComponentName(context, TestWidget.class), views);
    }
}
