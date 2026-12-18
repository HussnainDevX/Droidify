package com.hussainkhan.droidify.activities;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.databinding.ActivityTemplatesBinding;
import com.hussainkhan.droidify.adapters.TemplateAdapter;
import com.hussainkhan.droidify.managers.TemplateManager;

public class TemplatesActivity extends AppCompatActivity {

    private ActivityTemplatesBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityTemplatesBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, sys.top, 0, sys.bottom);
            return insets;
        });

        binding.toolbarTemplates.setNavigationOnClickListener(v -> finish());
        binding.rvTemplates.setLayoutManager(new LinearLayoutManager(this));
        binding.rvTemplates.setAdapter(new TemplateAdapter(TemplateManager.getTemplates(), item -> {
            Intent i = new Intent(this, CreateProjectActivity.class);
            i.putExtra("template_id", item.id);
            startActivity(i);
            finish();
        }));
    }
}
