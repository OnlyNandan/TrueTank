package com.truetank.app.data.remote

import com.truetank.app.BuildConfig

object SupabaseConfig {
    val url: String get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    val anonKey: String get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isConfigured: Boolean
        get() = url.startsWith("http") && anonKey.isNotBlank() && !url.contains("your-project")
}

