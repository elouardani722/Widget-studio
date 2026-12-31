package com.widgetstudio.app

import android.app.Application
import androidx.datastore.preferences.preferencesDataStore
import com.widgetstudio.app.data.ProjectDatabase
import com.widgetstudio.app.data.ProjectRepository

val Application.settingsDataStore by preferencesDataStore(name = "settings")

class WidgetStudioApplication : Application() {
    val projectRepository by lazy { ProjectRepository(ProjectDatabase.get(this).projects()) }
}
