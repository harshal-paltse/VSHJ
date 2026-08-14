package com.example.carboncalculator;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import java.util.Locale;

public class LocaleHelper {

    private static final String PREF_LANG = "app_language";

    /** Save chosen language code and return a context with that locale applied. */
    public static Context setLocale(Context context, String language) {
        persist(context, language);
        return updateResources(context, language);
    }

    /** Apply the saved locale — call this in every Activity's attachBaseContext. */
    public static Context onAttach(Context context) {
        String lang = getPersistedLocale(context);
        return updateResources(context, lang);
    }

    public static String getPersistedLocale(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE);
        return prefs.getString(PREF_LANG, "en");
    }

    private static void persist(Context context, String language) {
        SharedPreferences prefs = context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE);
        prefs.edit().putString(PREF_LANG, language).apply();
    }

    private static Context updateResources(Context context, String language) {
        Locale locale = new Locale(language);
        Locale.setDefault(locale);
        Resources res = context.getResources();
        Configuration config = new Configuration(res.getConfiguration());
        config.setLocale(locale);
        return context.createConfigurationContext(config);
    }
}
