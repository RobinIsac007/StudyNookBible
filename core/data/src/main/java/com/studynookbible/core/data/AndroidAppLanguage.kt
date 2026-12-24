package com.studynookbible.core.data

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.studynookbible.core.domain.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject

/**
 * Android 13+ keeps the choice itself (and shows it in the phone's settings);
 * before that it is saved here and applied to each activity by [wrap].
 */
class AndroidAppLanguage @Inject constructor(@ApplicationContext private val context: Context) : AppLanguage {
    override fun current(): String? =
        if (Build.VERSION.SDK_INT >= 33) context.getSystemService(LocaleManager::class.java).applicationLocales.takeUnless { it.isEmpty }?.get(0)?.language
        else saved(context)

    override fun set(tag: String?) {
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java).applicationLocales =
                tag?.let(LocaleList::forLanguageTags) ?: LocaleList.getEmptyLocaleList()
        } else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).apply()
        }
    }

    companion object {
        private const val PREFS = "app_language"
        private const val KEY = "tag"

        private fun saved(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)

        /** [base] showing the chosen language, for an activity's attachBaseContext before Android 13. */
        fun wrap(base: Context): Context {
            if (Build.VERSION.SDK_INT >= 33) return base
            val locale = Locale.forLanguageTag(saved(base) ?: return base)
            Locale.setDefault(locale)
            return base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocale(locale) })
        }
    }
}
