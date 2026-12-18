package com.hussainkhan.droidify.activities;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.databinding.ActivitySettingsBinding;
import com.hussainkhan.droidify.DroidifyApp;
import com.hussainkhan.droidify.adapters.ToolchainAdapter;
import com.hussainkhan.droidify.builders.OfflineToolchainManager;
import com.hussainkhan.droidify.storage.FileManager;

public class SettingsActivity extends AppCompatActivity {

    private ActivitySettingsBinding binding;
    private SharedPreferences prefs;
    private FileManager fileManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, sys.top, 0, sys.bottom);
            return insets;
        });

        prefs = getSharedPreferences(DroidifyApp.PREFS_NAME, MODE_PRIVATE);
        fileManager = new FileManager(this);

        binding.toolbarSettings.setNavigationOnClickListener(v -> finish());

        int themeMode = prefs.getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        binding.swDarkMode.setChecked(themeMode == AppCompatDelegate.MODE_NIGHT_YES);
        binding.swOfflineMode.setChecked(prefs.getBoolean("strict_offline", true));
        binding.etDefaultAuthor.setText(prefs.getString("default_author", "Hussain Khan"));

        binding.swDarkMode.setOnCheckedChangeListener((btn, isChecked) -> {
            int mode = isChecked ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO;
            prefs.edit().putInt("theme_mode", mode).apply();
            AppCompatDelegate.setDefaultNightMode(mode);
        });

        binding.swOfflineMode.setOnCheckedChangeListener((btn, isChecked) ->
                prefs.edit().putBoolean("strict_offline", isChecked).apply());

        binding.btnSaveSettings.setOnClickListener(v -> {
            String author = binding.etDefaultAuthor.getText() == null
                    ? "" : binding.etDefaultAuthor.getText().toString().trim();
            if (author.isEmpty()) author = "Hussain Khan";
            prefs.edit()
                    .putString("default_author", author)
                    .putBoolean("strict_offline", binding.swOfflineMode.isChecked())
                    .apply();
            Toast.makeText(this, "Preferences saved.", Toast.LENGTH_SHORT).show();
        });

        OfflineToolchainManager toolchain = new OfflineToolchainManager(this);
        binding.rvToolchain.setLayoutManager(new LinearLayoutManager(this));
        binding.rvToolchain.setAdapter(new ToolchainAdapter(toolchain.getInstalledComponents()));

        refreshStorageStats();

        binding.btnClearCache.setOnClickListener(v -> {
            fileManager.clearCache();
            refreshStorageStats();
            Toast.makeText(this, "Temporary build cache cleared.", Toast.LENGTH_SHORT).show();
        });

        binding.btnSettingsAbout.setOnClickListener(v ->
                startActivity(new Intent(this, AboutActivity.class)));
    }

    private void refreshStorageStats() {
        long used = fileManager.getTotalAppStorageBytes();
        long cache = fileManager.calculateDirSize(getCacheDir());
        binding.tvStorageStats.setText("Workspace (Projects, Builds & Keys): "
                + FileManager.formatSize(used)
                + "\nTemporary Cache: " + FileManager.formatSize(cache));
    }
}
