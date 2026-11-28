package it.edoardo.mefood

import android.app.Application
import it.edoardo.mefood.data.AppDatabase
import it.edoardo.mefood.data.Prefs

class App : Application() {
    val db: AppDatabase by lazy { AppDatabase.create(this) }
    val prefs: Prefs by lazy { Prefs(this) }
}
