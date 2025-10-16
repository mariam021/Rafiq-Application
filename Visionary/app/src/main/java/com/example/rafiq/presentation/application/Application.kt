package com.example.rafiq.presentation.application

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class VisionApp : Application(){
    override fun onCreate() {
        super.onCreate()

//        val prefs = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
//        val isDarkMode = prefs.getBoolean("dark_mode", false)
//
//        AppCompatDelegate.setDefaultNightMode(
//            if (isDarkMode) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
//        )
    }
}