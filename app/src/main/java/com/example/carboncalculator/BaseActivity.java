package com.example.carboncalculator;

import android.content.Context;
import androidx.appcompat.app.AppCompatActivity;

public class BaseActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context base) {
        // Apply saved locale before the activity inflates any layout
        super.attachBaseContext(LocaleHelper.onAttach(base));
    }
}
