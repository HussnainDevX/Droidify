package com.hussainkhan.droidify.activities;

import android.app.AlertDialog;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.databinding.ActivitySigningManagerBinding;
import com.hussainkhan.droidify.database.ProjectDatabase;
import com.hussainkhan.droidify.models.KeystoreInfo;
import com.hussainkhan.droidify.signing.KeystoreManager;
import com.hussainkhan.droidify.storage.FileManager;
import com.hussainkhan.droidify.utils.IntentUtils;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class SigningManagerActivity extends AppCompatActivity {

    private ActivitySigningManagerBinding binding;
    private ProjectDatabase db;
    private KeystoreManager keystoreManager;
    private FileManager fileManager;

    private List<KeystoreInfo> keystores = new ArrayList<>();
    private KeystoreInfo currentKeystore;
    private byte[] pendingBackupBytes;

    private final ActivityResultLauncher<String[]> importKeystorePicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) promptImportKeystore(uri);
            });

    private final ActivityResultLauncher<String> saveEncryptedBackupLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/octet-stream"), uri -> {
                if (uri != null && pendingBackupBytes != null) {
                    try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                        if (out != null) {
                            out.write(pendingBackupBytes);
                            Toast.makeText(this, "Encrypted keystore backup saved.", Toast.LENGTH_SHORT).show();
                        }
                    } catch (Exception e) {
                        Toast.makeText(this, "Backup failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    } finally {
                        pendingBackupBytes = null;
                    }
                }
            });

    private final ActivityResultLauncher<String[]> restoreBackupPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) promptRestoreBackup(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivitySigningManagerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, sys.top, 0, sys.bottom);
            return insets;
        });

        db = ProjectDatabase.getInstance(this);
        keystoreManager = new KeystoreManager(this);
        fileManager = new FileManager(this);

        binding.toolbarSigning.setNavigationOnClickListener(v -> finish());

        binding.spinnerKeystores.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (pos >= 0 && pos < keystores.size()) {
                    currentKeystore = keystores.get(pos);
                    renderKeystoreInfo(currentKeystore);
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        binding.btnCopySha256.setOnClickListener(v -> {
            if (currentKeystore != null) {
                IntentUtils.copyToClipboard(this, "SHA-256 Fingerprint", currentKeystore.sha256);
            } else {
                Toast.makeText(this, "No keystore selected.", Toast.LENGTH_SHORT).show();
            }
        });

        binding.btnBackupKeystore.setOnClickListener(v -> {
            if (currentKeystore == null) {
                Toast.makeText(this, "Create or import a keystore first.", Toast.LENGTH_SHORT).show();
                return;
            }
            promptBackupPassword(currentKeystore);
        });

        binding.btnRestoreKeystore.setOnClickListener(v ->
                restoreBackupPicker.launch(new String[]{"*/*"}));

        binding.btnGenerateKeystore.setOnClickListener(v -> generateNewKeystore());

        binding.btnImportKeystore.setOnClickListener(v ->
                importKeystorePicker.launch(new String[]{"*/*"}));

        reloadKeystores();
    }

    private void reloadKeystores() {
        keystores = db.getAllKeystores();
        List<String> labels = new ArrayList<>();
        for (KeystoreInfo k : keystores) {
            labels.add(k.name + " (" + k.alias + ")");
        }
        if (labels.isEmpty()) {
            labels.add("No Keystores Configured");
            currentKeystore = null;
            binding.tvKeystoreDetails.setText("No signing keystore created yet.\nGenerate a new RSA-2048 release keystore below.");
        }
        binding.spinnerKeystores.setAdapter(
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
        if (!keystores.isEmpty()) {
            currentKeystore = keystores.get(0);
            renderKeystoreInfo(currentKeystore);
        }
    }

    private void renderKeystoreInfo(KeystoreInfo k) {
        if (k == null) return;
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        String details = "Type: " + k.storeType + "  •  Alias: " + k.alias
                + "\nSubject: " + k.subjectDn
                + "\nValid: " + fmt.format(new Date(k.validFrom)) + " to " + fmt.format(new Date(k.validUntil))
                + "\nSHA-1:   " + k.sha1
                + "\nSHA-256: " + k.sha256;
        binding.tvKeystoreDetails.setText(details);
    }

    private void generateNewKeystore() {
        String name = textOf(binding.etKsName);
        String alias = textOf(binding.etKsAlias);
        String storePass = textOf(binding.etKsStorePass);
        String keyPass = textOf(binding.etKsKeyPass);
        String cn = textOf(binding.etKsCn);
        String yearsStr = textOf(binding.etKsYears);

        if (name.isEmpty()) name = "release-key";
        if (alias.isEmpty()) alias = "upload";
        if (storePass.length() < 6) {
            binding.etKsStorePass.setError("Minimum 6 characters required");
            return;
        }
        if (keyPass.isEmpty()) keyPass = storePass;
        if (keyPass.length() < 6) {
            binding.etKsKeyPass.setError("Minimum 6 characters required");
            return;
        }
        int years = 25;
        try {
            years = Math.max(1, Math.min(100, Integer.parseInt(yearsStr)));
        } catch (NumberFormatException ignored) {
        }

        try {
            KeystoreInfo info = keystoreManager.generateKeystore(
                    name,
                    alias,
                    storePass.toCharArray(),
                    keyPass.toCharArray(),
                    years,
                    cn.isEmpty() ? "Hussain Khan" : cn,
                    "Droidify Studio",
                    "PK",
                    true
            );
            binding.etKsStorePass.setText("");
            binding.etKsKeyPass.setText("");
            reloadKeystores();
            Toast.makeText(this, "RSA-2048 keystore generated: " + info.name, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Generation failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void promptImportKeystore(Uri uri) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 8);

        EditText etName = new EditText(this);
        etName.setHint("Display Name (e.g. Upload Key)");
        layout.addView(etName);

        EditText etAlias = new EditText(this);
        etAlias.setHint("Key Alias (optional)");
        layout.addView(etAlias);

        EditText etStorePass = new EditText(this);
        etStorePass.setHint("Keystore Password");
        etStorePass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(etStorePass);

        EditText etKeyPass = new EditText(this);
        etKeyPass.setHint("Key Password (blank = same)");
        etKeyPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(etKeyPass);

        new AlertDialog.Builder(this)
                .setTitle("Import Keystore (.jks / .p12 / .bks)")
                .setView(layout)
                .setPositiveButton("Import", (d, w) -> {
                    try {
                        File temp = new File(getCacheDir(), "import_ks_" + System.currentTimeMillis());
                        fileManager.copyUriToFile(uri, temp);
                        String dName = textOf(etName);
                        if (dName.isEmpty()) dName = "Imported Keystore";
                        String alias = textOf(etAlias);
                        String sp = etStorePass.getText() == null ? "" : etStorePass.getText().toString();
                        String kp = etKeyPass.getText() == null ? "" : etKeyPass.getText().toString();
                        if (kp.isEmpty()) kp = sp;
                        keystoreManager.importKeystore(temp, dName, alias, sp.toCharArray(), kp.toCharArray(), true);
                        temp.delete();
                        reloadKeystores();
                        Toast.makeText(this, "Keystore imported successfully.", Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "Import error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void promptBackupPassword(KeystoreInfo ks) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 8);

        EditText etPass = new EditText(this);
        etPass.setHint("Backup Encryption Passphrase (min 8 chars)");
        etPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(etPass);

        new AlertDialog.Builder(this)
                .setTitle("Create Encrypted .dkey Backup")
                .setMessage("Your keystore will be encrypted using PBKDF2-SHA256 + AES-256-GCM.")
                .setView(layout)
                .setPositiveButton("Export", (d, w) -> {
                    String pass = etPass.getText() == null ? "" : etPass.getText().toString();
                    if (pass.length() < 8) {
                        Toast.makeText(this, "Passphrase must be at least 8 characters.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        pendingBackupBytes = keystoreManager.createEncryptedBackup(ks, pass.toCharArray());
                        saveEncryptedBackupLauncher.launch(ks.name.replaceAll("[^a-zA-Z0-9_-]", "_") + ".dkey");
                    } catch (Exception e) {
                        Toast.makeText(this, "Backup error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void promptRestoreBackup(Uri uri) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 8);

        EditText etBackupPass = new EditText(this);
        etBackupPass.setHint("Backup Encryption Passphrase");
        etBackupPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(etBackupPass);

        EditText etStorePass = new EditText(this);
        etStorePass.setHint("Original Keystore Password");
        etStorePass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(etStorePass);

        EditText etKeyPass = new EditText(this);
        etKeyPass.setHint("Original Key Password (blank = same)");
        etKeyPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(etKeyPass);

        new AlertDialog.Builder(this)
                .setTitle("Restore Encrypted .dkey Backup")
                .setView(layout)
                .setPositiveButton("Restore", (d, w) -> {
                    try (InputStream is = getContentResolver().openInputStream(uri)) {
                        if (is == null) throw new IllegalStateException("Unable to read file.");
                        byte[] bytes = FileManager.readAllBytes(is);
                        String bp = etBackupPass.getText() == null ? "" : etBackupPass.getText().toString();
                        String sp = etStorePass.getText() == null ? "" : etStorePass.getText().toString();
                        String kp = etKeyPass.getText() == null ? "" : etKeyPass.getText().toString();
                        if (kp.isEmpty()) kp = sp;
                        keystoreManager.restoreEncryptedBackup(bytes, bp.toCharArray(), sp.toCharArray(), kp.toCharArray());
                        reloadKeystores();
                        Toast.makeText(this, "Keystore restored & verified!", Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "Restore failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String textOf(EditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }
}
