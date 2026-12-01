package com.example.hesabak;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

abstract class ThemedActivity extends Activity {
    private static final String THEME = "theme";
    static final int DARK = 0;
    static final int LIGHT = 1;
    static final int SYSTEM = 2;

    private int appliedTheme;

    @Override
    protected void attachBaseContext(Context context) {
        appliedTheme = themePreferences(context).getInt(THEME, DARK);
        super.attachBaseContext(context);
        if (appliedTheme != SYSTEM) {
            Configuration override = new Configuration();
            override.uiMode = appliedTheme == LIGHT
                    ? Configuration.UI_MODE_NIGHT_NO : Configuration.UI_MODE_NIGHT_YES;
            applyOverrideConfiguration(override);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshTheme();
    }

    final int selectedTheme() {
        return themePreferences(this).getInt(THEME, DARK);
    }

    final void selectTheme(int theme) {
        themePreferences(this).edit().putInt(THEME, theme).apply();
        refreshTheme();
    }

    private void refreshTheme() {
        if (selectedTheme() != appliedTheme) {
            recreate();
        }
    }

    private static SharedPreferences themePreferences(Context context) {
        return context.getSharedPreferences("appearance", Context.MODE_PRIVATE);
    }
}
