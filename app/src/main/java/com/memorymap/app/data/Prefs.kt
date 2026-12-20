package com.memorymap.app.data

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("memorymap", Context.MODE_PRIVATE)

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) { sp.edit().putBoolean("onboarded", v).apply() }

    /** 0 = follow system, 1 = light, 2 = dark */
    var themeMode: Int
        get() = sp.getInt("theme", 0)
        set(v) { sp.edit().putInt("theme", v).apply(); applyTheme() }

    fun applyTheme() {
        AppCompatDelegate.setDefaultNightMode(
            when (themeMode) {
                1 -> AppCompatDelegate.MODE_NIGHT_NO
                2 -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }

    companion object {
        /** "" = follow system language, otherwise a BCP-47 tag such as "en" or "id". */
        fun setLanguage(tag: String) {
            AppCompatDelegate.setApplicationLocales(
                if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag)
            )
        }

        fun currentLanguage(): String {
            val l = AppCompatDelegate.getApplicationLocales()
            if (l.isEmpty) return ""
            val lang = l[0]?.language ?: return ""
            return if (lang == "in") "id" else lang
        }
    }
}
