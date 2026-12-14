package com.example.composeapp

import android.app.Application
import android.webkit.CookieManager
import android.webkit.WebView

class SandboxApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Isolate WebView cookies, storage, and cache in a dedicated app-private suffix.
        WebView.setDataDirectorySuffix("antigravity_sandbox")
        CookieManager.getInstance().setAcceptCookie(true)
    }
}
