package org.andhole.android

import android.content.Context
import org.andhole.android.data.db.AppDatabase
import org.andhole.android.data.db.DatabaseProvider
import org.andhole.android.data.prefs.AppPreferences

class AppContainer(
    context: Context,
) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy { DatabaseProvider.get(appContext) }
    val preferences: AppPreferences by lazy { AppPreferences(appContext) }
}
