package com.hussainkhan.droidify;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.appcompat.app.AppCompatDelegate;

import org.bouncycastle.jce.provider.BouncyCastleProvider;

import java.security.Security;

public class DroidifyApp extends Application {

    public static final String PREFS_NAME = "droidify_prefs";
    public static final String CHANNEL_BUILDS = "droidify_builds";

    @Override
    public void onCreate() {
        super.onCreate();
        registerSecurityProvider();
        applySavedTheme();
        createNotificationChannels();
    }

    private void registerSecurityProvider() {
        try {
            if (Security.getProvider("BC") == null ||
                    !(Security.getProvider("BC") instanceof BouncyCastleProvider)) {
                Security.removeProvider("BC");
                Security.insertProviderAt(new BouncyCastleProvider(), 1);
            }
        } catch (Throwable ignored) {
        }
    }

    private void applySavedTheme() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int mode = prefs.getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_BUILDS,
                    "Build Completions",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            channel.setDescription("Notifications when APK or AAB builds finish");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) {
                nm.createNotificationChannel(channel);
            }
        }
    }
}
