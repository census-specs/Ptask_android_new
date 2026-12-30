package com.example

import android.app.Application
import com.example.data.GeminiAssistantService
import com.example.data.PtaskDatabase
import com.example.data.PtaskPreferences
import com.example.data.PtaskRepository
import com.example.data.SupabaseService

class AppContainer(app: Application) {
    val database: PtaskDatabase = PtaskDatabase.get(app)
    val prefs: PtaskPreferences = PtaskPreferences(app)
    val repository: PtaskRepository = PtaskRepository(database, prefs)
    val supabase: SupabaseService = SupabaseService()
    val assistant: GeminiAssistantService = GeminiAssistantService()
}

class PtaskApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
