package com.comfortdials.data

import android.content.Context
import com.comfortdials.model.DataSource

class DataSourcePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun get(): DataSource {
        val stored = prefs.getString(KEY_DATA_SOURCE, DataSource.Device.name)
        return runCatching { DataSource.valueOf(stored!!) }.getOrDefault(DataSource.Device)
    }

    fun set(source: DataSource) {
        prefs.edit().putString(KEY_DATA_SOURCE, source.name).apply()
    }

    companion object {
        private const val PREFS_NAME = "comfort_meter"
        private const val KEY_DATA_SOURCE = "data_source"
    }
}
