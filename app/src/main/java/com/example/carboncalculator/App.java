package com.example.carboncalculator;

import android.app.Application;
import android.content.Context;
import java.io.File;

public class App extends Application {
    
    @Override
    public void onCreate() {
        super.onCreate();
        // Initialize OSMDroid via direct method calls — avoids type mismatch
        org.osmdroid.config.Configuration.getInstance()
            .setUserAgentValue(getPackageName());
        org.osmdroid.config.Configuration.getInstance()
            .setOsmdroidBasePath(new File(getCacheDir(), "osmdroid"));
        org.osmdroid.config.Configuration.getInstance()
            .setOsmdroidTileCache(new File(getCacheDir(), "osmdroid/tiles"));
    }
    
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.onAttach(base));
    }
}
