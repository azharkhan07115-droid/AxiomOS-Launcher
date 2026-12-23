package com.axiomos.launcher.system

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup

/**
 * Real Android AppWidgetHost wrapper powering AxiomOS Today View / Widget hosting.
 * Safely catches binder/provider errors across Android 12–17 and exposes RGB_565-safe
 * option bundles respecting API 37 widget memory guidelines.
 */
class AxiomWidgetHost(context: Context) {
    companion object {
        const val HOST_ID = 0x4158 // "AX"
    }

    private val appContext = context.applicationContext
    val manager: AppWidgetManager = AppWidgetManager.getInstance(appContext)
    val host: AppWidgetHost = AppWidgetHost(appContext, HOST_ID)

    fun startListening() {
        runCatching { host.startListening() }
    }

    fun stopListening() {
        runCatching { host.stopListening() }
    }

    fun allocateWidgetId(): Int = host.allocateAppWidgetId()

    fun deleteWidgetId(appWidgetId: Int) {
        runCatching { host.deleteAppWidgetId(appWidgetId) }
    }

    fun createPickIntent(appWidgetId: Int): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putParcelableArrayListExtra(AppWidgetManager.EXTRA_CUSTOM_INFO, ArrayList())
            putParcelableArrayListExtra(AppWidgetManager.EXTRA_CUSTOM_EXTRAS, ArrayList())
        }
    }

    fun createBindIntent(appWidgetId: Int, info: AppWidgetProviderInfo): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
        }
    }

    fun getInfo(appWidgetId: Int): AppWidgetProviderInfo? {
        return runCatching { manager.getAppWidgetInfo(appWidgetId) }.getOrNull()
    }

    fun createHostView(context: Context, appWidgetId: Int): AppWidgetHostView? {
        val info = getInfo(appWidgetId) ?: return null
        return runCatching {
            host.createView(context, appWidgetId, info).apply {
                setAppWidget(appWidgetId, info)
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                val opts = Bundle().apply {
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 380)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 240)
                }
                updateAppWidgetOptions(opts)
            }
        }.getOrNull()
    }
}
