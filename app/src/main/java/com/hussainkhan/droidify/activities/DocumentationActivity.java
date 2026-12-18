package com.hussainkhan.droidify.activities;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.R;
import com.example.databinding.ActivityDocumentationBinding;
import com.google.android.material.card.MaterialCardView;

public class DocumentationActivity extends AppCompatActivity {

    private ActivityDocumentationBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityDocumentationBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, sys.top, 0, sys.bottom);
            return insets;
        });

        binding.toolbarDocs.setNavigationOnClickListener(v -> finish());

        addDocSection(
                "1. Offline APK & AAB Engine",
                "Droidify compiles and signs real Android packages completely offline on your device:\n" +
                        "• APK Output: Patches binary AndroidManifest.xml and resources.arsc, embeds your HTML/CSS/JS tree into assets/www/, runs 4-byte ZipAlign, and signs with APK Signature Scheme v1 + v2.\n" +
                        "• AAB Output: Generates BundleConfig.pb, Protobuf base/manifest/AndroidManifest.xml, Protobuf base/resources.pb, base/dex/classes.dex, and JAR-signs with your upload key."
        );

        addDocSection(
                "2. Web Project Structure & Paths",
                "• Always use relative paths (e.g. href=\"css/style.css\", src=\"js/app.js\", src=\"assets/logo.png\").\n" +
                        "• Droidify loads your web app over https://appassets.androidplatform.net/assets/ using WebViewAssetLoader rules.\n" +
                        "• Avoid leading slashes like /css/style.css so sub-folders and assets resolve identically in Live Preview and compiled APKs."
        );

        addDocSection(
                "3. Permissions & WebRTC Capabilities",
                "• Use Permission Manager to toggle only the permissions your app legitimately needs (Camera, Microphone, Location, Notifications, Bluetooth, Vibration, etc.).\n" +
                        "• Generated apps prompt the user safely before granting WebView Camera, Audio, or HTML5 Geolocation requests.\n" +
                        "• Media and document pickers use Android's Photo Picker and Storage Access Framework without requesting broad storage permissions."
        );

        addDocSection(
                "4. Signing Keys & Google Play Submission",
                "• Create an RSA-2048 keystore in Signing Manager before building a Release APK or AAB.\n" +
                        "• Store an encrypted .dkey backup safely offline — Google Play requires future app updates to be signed with the same upload key.\n" +
                        "• Check App Configuration -> Play Store Readiness Checklist before uploading your .aab to Google Play Console. Final publication approval depends on Google Play review."
        );

        addDocSection(
                "5. Troubleshooting Builds",
                "• Invalid Package ID: Use at least two lowercase segments separated by dots (e.g. com.hussainkhan.myapp).\n" +
                        "• Entry HTML Missing: Ensure index.html (or your configured entry file) exists inside the project's www folder.\n" +
                        "• App Not Installed on Android: Uninstall any earlier build signed with a different key, or enable 'Install unknown apps' for Droidify."
        );
    }

    private void addDocSection(String title, String body) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);
        card.setRadius(dp(20));
        card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.droidify_surface));
        card.setStrokeColor(ContextCompat.getColor(this, R.color.droidify_outline));
        card.setStrokeWidth(dp(1));
        card.setCardElevation(dp(1));

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        inner.setPadding(pad, pad, pad, pad);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(ContextCompat.getColor(this, R.color.droidify_primary));
        tvTitle.setTextSize(16f);
        tvTitle.setTypeface(tvTitle.getTypeface(), android.graphics.Typeface.BOLD);
        inner.addView(tvTitle);

        TextView tvBody = new TextView(this);
        tvBody.setText(body);
        tvBody.setTextColor(ContextCompat.getColor(this, R.color.droidify_text_primary));
        tvBody.setTextSize(13.5f);
        tvBody.setLineSpacing(dp(4), 1.0f);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        bodyLp.topMargin = dp(8);
        tvBody.setLayoutParams(bodyLp);
        inner.addView(tvBody);

        card.addView(inner);
        binding.docsContainer.addView(card);
    }

    private int dp(int val) {
        return Math.round(val * getResources().getDisplayMetrics().density);
    }
}
