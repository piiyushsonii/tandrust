package com.tandrust.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.tandrust.app.R

class TandrustWidgetProvider : AppWidgetProvider() {
  override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
    val prefs = context.getSharedPreferences("tandrust_widget_prefs", Context.MODE_PRIVATE)
    val kcalLeft = prefs.getInt("kcal_left", -1)
    val proteinG = prefs.getInt("protein_g", 0)
    val waterMl = prefs.getInt("water_ml", 0)

    for (appWidgetId in appWidgetIds) {
      val views = RemoteViews(context.packageName, R.layout.tandrust_widget).apply {
        setTextViewText(R.id.widget_kcal, if (kcalLeft >= 0) "$kcalLeft kcal left" else "Open Tandrust")
        setTextViewText(R.id.widget_macros, "Protein ${proteinG}g · Water ${String.format("%.2f", waterMl / 1000.0)}L")
      }
      appWidgetManager.updateAppWidget(appWidgetId, views)
    }
  }
}
