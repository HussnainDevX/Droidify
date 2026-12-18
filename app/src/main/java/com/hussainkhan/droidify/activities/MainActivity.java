package com.hussainkhan.droidify.activities;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.AnimationUtils;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.example.R;
import com.example.databinding.ActivityMainBinding;
import com.hussainkhan.droidify.fragments.FilesFragment;
import com.hussainkhan.droidify.fragments.HomeFragment;
import com.hussainkhan.droidify.fragments.ProfileFragment;
import com.hussainkhan.droidify.fragments.ProjectsFragment;
import com.hussainkhan.droidify.utils.IntentUtils;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private boolean welcomeShownThisLaunch = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.mainRoot, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.fragmentContainer.setPadding(0, sys.top, 0, 0);
            binding.bottomAppBar.setPadding(0, 0, 0, sys.bottom);
            return insets;
        });

        if (savedInstanceState == null) {
            loadFragment(new HomeFragment());
        } else {
            welcomeShownThisLaunch = savedInstanceState.getBoolean("welcome_shown", true);
        }

        binding.bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) {
                loadFragment(new HomeFragment());
                return true;
            } else if (id == R.id.nav_projects) {
                loadFragment(new ProjectsFragment());
                return true;
            } else if (id == R.id.nav_files) {
                loadFragment(new FilesFragment());
                return true;
            } else if (id == R.id.nav_profile) {
                loadFragment(new ProfileFragment());
                return true;
            }
            return false;
        });

        binding.fabBuildCenter.setOnClickListener(v ->
                startActivity(new Intent(this, BuildCenterActivity.class)));

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (binding.bottomNav.getSelectedItemId() != R.id.nav_home) {
                    binding.bottomNav.setSelectedItemId(R.id.nav_home);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        if (!welcomeShownThisLaunch) {
            welcomeShownThisLaunch = true;
            new Handler(Looper.getMainLooper()).postDelayed(this::showDeveloperWelcomePopup, 350L);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("welcome_shown", welcomeShownThisLaunch);
    }

    public void switchTab(int menuItemId) {
        binding.bottomNav.setSelectedItemId(menuItemId);
    }

    private void loadFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }

    public void showDeveloperWelcomePopup() {
        if (isFinishing() || isDestroyed()) return;
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_welcome_developer);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.setCancelable(true);

        var rootView = dialog.findViewById(android.R.id.content);
        if (rootView != null) {
            rootView.startAnimation(AnimationUtils.loadAnimation(this, R.anim.dialog_enter));
        }

        dialog.findViewById(R.id.btnJoinTelegram).setOnClickListener(v ->
                IntentUtils.openExternalUrl(this, getString(R.string.telegram_url)));

        dialog.findViewById(R.id.btnJoinWhatsapp).setOnClickListener(v ->
                IntentUtils.openExternalUrl(this, getString(R.string.whatsapp_url)));

        dialog.findViewById(R.id.btnClosePopup).setOnClickListener(v -> dialog.dismiss());
        dialog.findViewById(R.id.btnCloseTop).setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }
}
