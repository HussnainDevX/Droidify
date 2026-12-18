package com.hussainkhan.droidify.activities;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.R;
import com.example.databinding.ActivityCreateProjectBinding;
import com.hussainkhan.droidify.managers.ProjectManager;
import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.storage.FileManager;
import com.hussainkhan.droidify.utils.ValidationUtils;

import java.io.File;

public class CreateProjectActivity extends AppCompatActivity {

    private ActivityCreateProjectBinding binding;
    private ProjectManager projectManager;
    private FileManager fileManager;
    private String pickedIconCachePath = "";
    private boolean userEditedPackage = false;

    private final ActivityResultLauncher<PickVisualMediaRequest> iconPicker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    try {
                        File tmp = new File(getCacheDir(), "icon_" + System.currentTimeMillis() + ".png");
                        fileManager.copyUriToFile(uri, tmp);
                        Bitmap bmp = BitmapFactory.decodeFile(tmp.getAbsolutePath());
                        if (bmp != null) {
                            pickedIconCachePath = tmp.getAbsolutePath();
                            binding.ivNewAppIcon.setPadding(0, 0, 0, 0);
                            binding.ivNewAppIcon.setImageBitmap(bmp);
                        }
                    } catch (Exception e) {
                        Toast.makeText(this, "Could not load icon: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityCreateProjectBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return insets;
        });

        projectManager = new ProjectManager(this);
        fileManager = new FileManager(this);

        String savedAuthor = getSharedPreferences(com.hussainkhan.droidify.DroidifyApp.PREFS_NAME, MODE_PRIVATE)
                .getString("default_author", "Hussain Khan");
        binding.etProjAuthor.setText(savedAuthor);

        binding.toolbarCreate.setNavigationOnClickListener(v -> finish());

        String[] themes = {"Light", "Dark", "System"};
        binding.spinnerProjTheme.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, themes));

        String preTemplate = getIntent().getStringExtra("template_id");
        if ("ecommerce".equals(preTemplate)) binding.rbEcommerce.setChecked(true);
        else if ("portfolio".equals(preTemplate)) binding.rbPortfolio.setChecked(true);
        else if ("tasks".equals(preTemplate)) binding.rbTasks.setChecked(true);

        binding.cardPickIcon.setOnClickListener(v -> iconPicker.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()
        ));

        binding.etProjPackage.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) userEditedPackage = true;
        });

        binding.etProjName.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!userEditedPackage) {
                    String author = textOf(binding.etProjAuthor);
                    binding.etProjPackage.setText(ValidationUtils.suggestPackageName(s == null ? "" : s.toString(), author));
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        binding.btnCreateProjectSubmit.setOnClickListener(v -> submitProject());
    }

    private void submitProject() {
        String name = textOf(binding.etProjName);
        String pkg = textOf(binding.etProjPackage);
        String verName = textOf(binding.etProjVersionName);
        String verCodeStr = textOf(binding.etProjVersionCode);
        String author = textOf(binding.etProjAuthor);
        String desc = textOf(binding.etProjDesc);
        String entry = textOf(binding.etProjEntry);

        if (name.isEmpty()) {
            binding.etProjName.setError(getString(R.string.error_empty_project_name));
            return;
        }
        if (!ValidationUtils.isValidPackageName(pkg)) {
            binding.tilPackageName.setError(getString(R.string.error_invalid_package));
            return;
        }
        binding.tilPackageName.setError(null);

        int verCode = 1;
        try {
            verCode = Math.max(1, Integer.parseInt(verCodeStr));
        } catch (NumberFormatException ignored) {
        }

        String theme = binding.spinnerProjTheme.getSelectedItem().toString().toLowerCase();
        boolean splash = binding.switchSplash.isChecked();

        String templateId = "blank";
        int checkedId = binding.rgTemplate.getCheckedRadioButtonId();
        if (checkedId == R.id.rbEcommerce) templateId = "ecommerce";
        else if (checkedId == R.id.rbPortfolio) templateId = "portfolio";
        else if (checkedId == R.id.rbTasks) templateId = "tasks";

        try {
            DroidifyProject created = projectManager.createProject(
                    name, pkg, verName, verCode, desc, author, entry, theme, splash, templateId, pickedIconCachePath);
            Toast.makeText(this, "Project '" + created.name + "' created!", Toast.LENGTH_SHORT).show();
            Intent i = new Intent(this, CodeEditorActivity.class);
            i.putExtra("project_id", created.id);
            startActivity(i);
            finish();
        } catch (Exception e) {
            Toast.makeText(this, "Creation failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private String textOf(android.widget.EditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }
}
