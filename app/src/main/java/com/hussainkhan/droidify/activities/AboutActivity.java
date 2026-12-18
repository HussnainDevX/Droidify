package com.hussainkhan.droidify.activities;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.R;
import com.example.databinding.ActivityAboutBinding;
import com.hussainkhan.droidify.utils.IntentUtils;

public class AboutActivity extends AppCompatActivity {

    private ActivityAboutBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityAboutBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, sys.top, 0, sys.bottom);
            return insets;
        });

        binding.toolbarAbout.setNavigationOnClickListener(v -> finish());
        binding.btnAboutTelegram.setOnClickListener(v ->
                IntentUtils.openExternalUrl(this, getString(R.string.telegram_url)));
        binding.btnAboutWhatsapp.setOnClickListener(v ->
                IntentUtils.openExternalUrl(this, getString(R.string.whatsapp_url)));
    }
}
