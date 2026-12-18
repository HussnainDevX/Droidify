package com.hussainkhan.droidify.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.databinding.ActivityCodeEditorBinding;
import com.hussainkhan.droidify.adapters.FileAdapter;
import com.hussainkhan.droidify.managers.HTMLImporter;
import com.hussainkhan.droidify.managers.ProjectManager;
import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.models.ProjectFileItem;
import com.hussainkhan.droidify.storage.FileManager;
import com.hussainkhan.droidify.utils.CodeHighlighter;
import com.hussainkhan.droidify.utils.ValidationUtils;
import com.hussainkhan.droidify.webview.WebViewManager;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

public class CodeEditorActivity extends AppCompatActivity {

    private ActivityCodeEditorBinding binding;
    private ProjectManager projectManager;
    private FileManager fileManager;
    private DroidifyProject project;
    private File wwwRoot;
    private File currentExplorerDir;
    private File activeFile;

    private boolean suppressTextWatch = false;
    private boolean splitPreviewOpen = false;
    private final Deque<String> undoStack = new ArrayDeque<>();
    private final Handler autoSaveHandler = new Handler(Looper.getMainLooper());
    private final Runnable autoSaveRunnable = () -> saveActiveFile(true);

    private final ActivityResultLauncher<String[]> importAssetLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null && wwwRoot != null) {
                    try {
                        String name = new HTMLImporter(this).queryDisplayName(uri);
                        if (name == null || name.isEmpty()) name = "asset_" + System.currentTimeMillis();
                        File targetDir = (currentExplorerDir != null && currentExplorerDir.exists())
                                ? currentExplorerDir
                                : wwwRoot;
                        File dest = fileManager.resolveSafeChild(targetDir, name);
                        fileManager.copyUriToFile(uri, dest);
                        refreshExplorer();
                        Toast.makeText(this, "Imported " + name, Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityCodeEditorBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            int horiz = (int) (6 * getResources().getDisplayMetrics().density);
            binding.editorTopBar.setPadding(horiz, sys.top, horiz, 0);
            v.setPadding(sys.left, 0, sys.right, sys.bottom);
            return insets;
        });

        projectManager = new ProjectManager(this);
        fileManager = new FileManager(this);

        String projectId = getIntent().getStringExtra("project_id");
        project = projectManager.getProjectById(projectId);
        if (project == null) {
            List<DroidifyProject> all = projectManager.getAllProjects();
            if (!all.isEmpty()) project = all.get(0);
        }
        if (project == null) {
            Toast.makeText(this, "No project found.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        wwwRoot = fileManager.getWebRoot(project.projectDirPath);
        currentExplorerDir = wwwRoot;
        binding.rvEditorFiles.setLayoutManager(new LinearLayoutManager(this));

        if (getResources().getConfiguration().screenWidthDp >= 600) {
            ViewGroup.LayoutParams lp = binding.explorerPane.getLayoutParams();
            lp.width = (int) (240 * getResources().getDisplayMetrics().density);
            binding.explorerPane.setLayoutParams(lp);
        }
        binding.explorerPane.setVisibility(View.VISIBLE);

        binding.btnEditorBack.setOnClickListener(v -> {
            saveActiveFile(true);
            finish();
        });
        binding.btnToggleExplorer.setOnClickListener(v -> {
            boolean show = binding.explorerPane.getVisibility() != View.VISIBLE;
            if (show && splitPreviewOpen && getResources().getConfiguration().screenWidthDp < 600) {
                splitPreviewOpen = false;
                binding.splitPreviewPane.setVisibility(View.GONE);
            }
            binding.explorerPane.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) {
                refreshExplorer();
                binding.rvEditorFiles.requestLayout();
            }
        });
        binding.btnToggleSearch.setOnClickListener(v ->
                binding.searchReplaceBar.setVisibility(
                        binding.searchReplaceBar.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        binding.btnSplitPreview.setOnClickListener(v -> toggleSplitPreview());
        binding.btnEditorSave.setOnClickListener(v -> saveActiveFile(false));
        binding.btnEditorRun.setOnClickListener(v -> {
            saveActiveFile(true);
            Intent i = new Intent(this, WebPreviewActivity.class);
            i.putExtra("project_id", project.id);
            startActivity(i);
        });

        binding.btnExplorerUp.setOnClickListener(v -> navigateExplorerUp());
        binding.btnExplorerNewFile.setOnClickListener(v -> showCreateDialog(false));
        binding.btnExplorerNewFolder.setOnClickListener(v -> showCreateDialog(true));
        binding.btnExplorerImport.setOnClickListener(v -> importAssetLauncher.launch(new String[]{"*/*"}));
        binding.btnImportCodeAsset.setOnClickListener(v -> importAssetLauncher.launch(new String[]{"*/*"}));
        binding.btnUndoCode.setOnClickListener(v -> performUndo());
        binding.btnSnippetDiv.setOnClickListener(v -> insertSnippet("<div class=\"box\">\n  \n</div>"));
        binding.btnSnippetBtn.setOnClickListener(v -> insertSnippet("<button type=\"button\">Click</button>"));
        binding.btnEditorConfig.setOnClickListener(v -> {
            Intent i = new Intent(this, AppConfigActivity.class);
            i.putExtra("project_id", project.id);
            startActivity(i);
        });
        binding.btnEditorPerms.setOnClickListener(v -> {
            Intent i = new Intent(this, PermissionManagerActivity.class);
            i.putExtra("project_id", project.id);
            startActivity(i);
        });

        binding.btnReplaceAll.setOnClickListener(v -> performSearchReplace());

        binding.etCodeEditor.addTextChangedListener(new TextWatcher() {
            private String beforeSnapshot = "";

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                if (!suppressTextWatch) beforeSnapshot = s.toString();
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (suppressTextWatch) return;
                if (count == 1 && start < s.length() && s.charAt(start) == '\n') {
                    applyAutoIndent(start);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (suppressTextWatch) return;
                if (!beforeSnapshot.equals(s.toString())) {
                    if (undoStack.size() > 25) undoStack.removeLast();
                    undoStack.push(beforeSnapshot);
                }
                updateLineNumbers(s.toString());
                CodeHighlighter.highlight(s, activeFile != null ? activeFile.getName() : "index.html");
                updateLintBanner(s.toString());
                binding.tvEditorSaveState.setText("Modified (auto-saving...)");
                autoSaveHandler.removeCallbacks(autoSaveRunnable);
                autoSaveHandler.postDelayed(autoSaveRunnable, 1200L);
            }
        });

        refreshExplorer();
        String requestedPath = getIntent().getStringExtra("file_path");
        File initial = requestedPath != null ? new File(requestedPath) : new File(wwwRoot, project.entryFile);
        if (!initial.exists()) initial = new File(wwwRoot, "index.html");
        openFileInEditor(initial);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (splitPreviewOpen) {
            binding.splitWebView.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (splitPreviewOpen) {
            binding.splitWebView.onPause();
        }
        saveActiveFile(true);
    }

    @Override
    protected void onDestroy() {
        autoSaveHandler.removeCallbacks(autoSaveRunnable);
        binding.splitWebView.stopLoading();
        binding.splitWebView.destroy();
        super.onDestroy();
    }

    private void navigateExplorerUp() {
        if (currentExplorerDir != null && wwwRoot != null && !currentExplorerDir.equals(wwwRoot)) {
            File parent = currentExplorerDir.getParentFile();
            if (parent != null && parent.getAbsolutePath().startsWith(wwwRoot.getAbsolutePath())) {
                currentExplorerDir = parent;
                refreshExplorer();
            }
        }
    }

    private void refreshExplorer() {
        if (wwwRoot == null) return;
        if (currentExplorerDir == null || !currentExplorerDir.exists() || !currentExplorerDir.isDirectory()) {
            currentExplorerDir = wwwRoot;
        }
        String rel = currentExplorerDir.getAbsolutePath().substring(wwwRoot.getAbsolutePath().length());
        rel = rel.replace(File.separatorChar, '/');
        binding.tvExplorerPath.setText("/www" + (rel.isEmpty() ? "" : rel));

        boolean canGoUp = !currentExplorerDir.equals(wwwRoot);
        binding.btnExplorerUp.setEnabled(canGoUp);
        binding.btnExplorerUp.setAlpha(canGoUp ? 1f : 0.45f);

        List<ProjectFileItem> entries = fileManager.listFiles(wwwRoot, currentExplorerDir);
        binding.tvExplorerEmpty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
        binding.rvEditorFiles.setVisibility(entries.isEmpty() ? View.GONE : View.VISIBLE);

        binding.rvEditorFiles.setAdapter(new FileAdapter(entries, true, new FileAdapter.OnFileClickListener() {
            @Override
            public void onFileClick(ProjectFileItem item) {
                File clicked = new File(item.absolutePath);
                if (item.isDirectory) {
                    currentExplorerDir = clicked;
                    refreshExplorer();
                } else if (isImageExt(item.extension)) {
                    showImagePreview(clicked);
                } else {
                    saveActiveFile(true);
                    openFileInEditor(clicked);
                }
            }

            @Override
            public void onFileOptions(ProjectFileItem item, View anchor) {
                showExplorerOptionsMenu(item, anchor);
            }
        }));
    }

    private void showExplorerOptionsMenu(ProjectFileItem item, View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        if (!item.isDirectory) {
            menu.getMenu().add("Open / Edit");
        }
        menu.getMenu().add("Rename");
        menu.getMenu().add("Properties");
        menu.getMenu().add("Delete");
        menu.setOnMenuItemClickListener(m -> {
            String title = m.getTitle().toString();
            File f = new File(item.absolutePath);
            if ("Open / Edit".equals(title)) {
                if (isImageExt(item.extension)) {
                    showImagePreview(f);
                } else {
                    saveActiveFile(true);
                    openFileInEditor(f);
                }
            } else if ("Rename".equals(title)) {
                EditText et = new EditText(this);
                et.setText(f.getName());
                new AlertDialog.Builder(this)
                        .setTitle("Rename")
                        .setView(et)
                        .setPositiveButton("Save", (d, w) -> {
                            try {
                                String newName = et.getText().toString().trim();
                                boolean wasActive = activeFile != null && activeFile.getAbsolutePath().equals(f.getAbsolutePath());
                                if (fileManager.renameFile(f, newName)) {
                                    if (wasActive && f.getParentFile() != null) {
                                        activeFile = fileManager.resolveSafeChild(f.getParentFile(), newName);
                                        binding.tvEditorFileName.setText(activeFile.getName());
                                    }
                                    refreshExplorer();
                                }
                            } catch (Exception e) {
                                Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            } else if ("Properties".equals(title)) {
                SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
                new AlertDialog.Builder(this)
                        .setTitle(item.name)
                        .setMessage("Path: /www/" + item.relativePath
                                + "\nSize: " + FileManager.formatSize(item.sizeBytes)
                                + "\nModified: " + df.format(new Date(item.lastModified)))
                        .setPositiveButton("OK", null)
                        .show();
            } else if ("Delete".equals(title)) {
                new AlertDialog.Builder(this)
                        .setTitle("Delete " + item.name + "?")
                        .setPositiveButton("Delete", (d, w) -> {
                            boolean deletedActive = activeFile != null && activeFile.getAbsolutePath().equals(f.getAbsolutePath());
                            fileManager.deleteRecursive(f);
                            if (deletedActive) {
                                activeFile = null;
                                binding.tvEditorFileName.setText("No file selected");
                                suppressTextWatch = true;
                                binding.etCodeEditor.setText("");
                                updateLineNumbers("");
                                suppressTextWatch = false;
                            }
                            refreshExplorer();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
            return true;
        });
        menu.show();
    }

    private void openFileInEditor(File file) {
        if (file == null || !file.exists() || file.isDirectory()) return;
        activeFile = file;
        binding.tvEditorFileName.setText(file.getName());
        undoStack.clear();
        try {
            String content = fileManager.readTextFile(file);
            suppressTextWatch = true;
            binding.etCodeEditor.setText(content);
            CodeHighlighter.highlight(binding.etCodeEditor.getText(), file.getName());
            updateLineNumbers(content);
            updateLintBanner(content);
            suppressTextWatch = false;
            binding.tvEditorSaveState.setText("Loaded offline");
        } catch (Exception e) {
            suppressTextWatch = false;
            Toast.makeText(this, "Cannot edit binary file: " + file.getName(), Toast.LENGTH_SHORT).show();
        }
    }

    private void saveActiveFile(boolean silent) {
        if (activeFile == null) return;
        try {
            String content = binding.etCodeEditor.getText() == null ? "" : binding.etCodeEditor.getText().toString();
            fileManager.writeTextFile(activeFile, content);
            projectManager.updateProject(project);
            binding.tvEditorSaveState.setText("Saved offline");
            if (splitPreviewOpen) {
                binding.splitWebView.loadUrl(WebViewManager.getEntryUrl(project));
            }
            if (!silent) {
                Toast.makeText(this, "Saved " + activeFile.getName(), Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            if (!silent) Toast.makeText(this, "Save error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleSplitPreview() {
        saveActiveFile(true);
        splitPreviewOpen = !splitPreviewOpen;
        binding.splitPreviewPane.setVisibility(splitPreviewOpen ? View.VISIBLE : View.GONE);
        if (splitPreviewOpen) {
            binding.explorerPane.setVisibility(View.GONE);
            WebViewManager.configureOfflinePreview(this, binding.splitWebView, wwwRoot, project, null);
            binding.splitWebView.loadUrl(WebViewManager.getEntryUrl(project));
        }
    }

    private void updateLineNumbers(String text) {
        int lines = 1;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') lines++;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= lines; i++) {
            sb.append(i);
            if (i < lines) sb.append('\n');
        }
        binding.tvLineNumbers.setText(sb.toString());
    }

    private void updateLintBanner(String code) {
        if (activeFile == null) return;
        List<String> issues = ValidationUtils.lintCode(activeFile.getName(), code);
        if (issues.isEmpty()) {
            binding.tvEditorLintBanner.setVisibility(View.GONE);
        } else {
            binding.tvEditorLintBanner.setText(issues.get(0));
            binding.tvEditorLintBanner.setVisibility(View.VISIBLE);
        }
    }

    private void applyAutoIndent(int newlineIdx) {
        Editable ed = binding.etCodeEditor.getText();
        if (ed == null || newlineIdx <= 0) return;
        String text = ed.toString();
        int lineStart = text.lastIndexOf('\n', newlineIdx - 1) + 1;
        StringBuilder indent = new StringBuilder();
        for (int i = lineStart; i < newlineIdx; i++) {
            char c = text.charAt(i);
            if (c == ' ' || c == '\t') indent.append(c);
            else break;
        }
        if (newlineIdx > 0 && text.charAt(newlineIdx - 1) == '{') {
            indent.append("  ");
        }
        if (indent.length() > 0) {
            suppressTextWatch = true;
            ed.insert(newlineIdx + 1, indent.toString());
            suppressTextWatch = false;
        }
    }

    private void performUndo() {
        if (!undoStack.isEmpty()) {
            String prev = undoStack.pop();
            suppressTextWatch = true;
            binding.etCodeEditor.setText(prev);
            binding.etCodeEditor.setSelection(prev.length());
            updateLineNumbers(prev);
            CodeHighlighter.highlight(binding.etCodeEditor.getText(), activeFile != null ? activeFile.getName() : "");
            suppressTextWatch = false;
        }
    }

    private void performSearchReplace() {
        String find = binding.etFindText.getText() == null ? "" : binding.etFindText.getText().toString();
        String repl = binding.etReplaceText.getText() == null ? "" : binding.etReplaceText.getText().toString();
        if (find.isEmpty()) return;
        String cur = binding.etCodeEditor.getText().toString();
        if (!cur.contains(find)) {
            Toast.makeText(this, "No match found.", Toast.LENGTH_SHORT).show();
            return;
        }
        binding.etCodeEditor.setText(cur.replace(find, repl));
        Toast.makeText(this, "Replaced all occurrences.", Toast.LENGTH_SHORT).show();
    }

    private void insertSnippet(String snippet) {
        int pos = Math.max(0, binding.etCodeEditor.getSelectionStart());
        binding.etCodeEditor.getText().insert(pos, snippet);
    }

    private void showCreateDialog(boolean folder) {
        if (wwwRoot == null) return;
        File targetDir = (currentExplorerDir != null && currentExplorerDir.exists()) ? currentExplorerDir : wwwRoot;
        EditText et = new EditText(this);
        et.setHint(folder ? "Folder name (e.g. assets)" : "File name (e.g. about.html)");
        new AlertDialog.Builder(this)
                .setTitle(folder ? "Create Folder" : "Create File")
                .setView(et)
                .setPositiveButton("Create", (d, w) -> {
                    String rel = et.getText().toString().trim();
                    if (rel.isEmpty()) return;
                    try {
                        if (folder) {
                            fileManager.createFolder(targetDir, rel);
                            refreshExplorer();
                        } else {
                            File f = fileManager.resolveSafeChild(targetDir, rel);
                            if (!f.exists()) {
                                fileManager.writeTextFile(f, "");
                            }
                            refreshExplorer();
                            openFileInEditor(f);
                        }
                    } catch (Exception e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showImagePreview(File imageFile) {
        ImageView iv = new ImageView(this);
        iv.setPadding(24, 24, 24, 24);
        iv.setAdjustViewBounds(true);
        Bitmap bmp = BitmapFactory.decodeFile(imageFile.getAbsolutePath());
        iv.setImageBitmap(bmp);
        new AlertDialog.Builder(this)
                .setTitle(imageFile.getName())
                .setView(iv)
                .setPositiveButton("Close", null)
                .show();
    }

    private boolean isImageExt(String ext) {
        return "png".equals(ext) || "jpg".equals(ext) || "jpeg".equals(ext)
                || "webp".equals(ext) || "gif".equals(ext);
    }
}
