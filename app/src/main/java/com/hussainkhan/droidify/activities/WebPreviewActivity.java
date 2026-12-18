package com.hussainkhan.droidify.activities;

import android.Manifest;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.GeolocationPermissions;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.databinding.ActivityWebPreviewBinding;
import com.hussainkhan.droidify.managers.ProjectManager;
import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.storage.FileManager;
import com.hussainkhan.droidify.webview.WebViewManager;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class WebPreviewActivity extends AppCompatActivity {

    private ActivityWebPreviewBinding binding;
    private DroidifyProject project;
    private ValueCallback<Uri[]> fileUploadCallback;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private View customView;

    private PermissionRequest pendingWebPerm;
    private String pendingGeoOrigin;
    private GeolocationPermissions.Callback pendingGeoCallback;

    private final ActivityResultLauncher<Intent> fileChooserLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), res -> {
                if (fileUploadCallback != null) {
                    Uri[] uris = WebChromeClient.FileChooserParams.parseResult(res.getResultCode(), res.getData());
                    fileUploadCallback.onReceiveValue(uris);
                    fileUploadCallback = null;
                }
            });

    private final ActivityResultLauncher<String[]> permLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), results -> {
                boolean allGranted = !results.isEmpty();
                for (Boolean b : results.values()) {
                    if (!Boolean.TRUE.equals(b)) allGranted = false;
                }
                if (pendingWebPerm != null) {
                    if (allGranted) pendingWebPerm.grant(pendingWebPerm.getResources());
                    else pendingWebPerm.deny();
                    pendingWebPerm = null;
                }
                if (pendingGeoCallback != null) {
                    boolean anyGranted = results.containsValue(Boolean.TRUE);
                    pendingGeoCallback.invoke(pendingGeoOrigin, anyGranted, false);
                    pendingGeoCallback = null;
                    pendingGeoOrigin = null;
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityWebPreviewBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int horiz = (int) (6 * getResources().getDisplayMetrics().density);
            binding.previewTopBar.setPadding(horiz, sys.top, horiz, 0);
            v.setPadding(sys.left, 0, sys.right, sys.bottom);
            return insets;
        });

        ProjectManager pm = new ProjectManager(this);
        project = pm.getProjectById(getIntent().getStringExtra("project_id"));
        if (project == null) {
            List<DroidifyProject> all = pm.getAllProjects();
            if (!all.isEmpty()) project = all.get(0);
        }
        if (project == null) {
            Toast.makeText(this, "Create a project first to preview.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        binding.tvPreviewTitle.setText(project.name + " (Offline Preview)");
        binding.btnPreviewBack.setOnClickListener(v -> finish());
        binding.btnPreviewReload.setOnClickListener(v -> binding.previewWebView.reload());
        binding.btnConsoleToggle.setOnClickListener(v ->
                binding.consoleDrawer.setVisibility(
                        binding.consoleDrawer.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));

        binding.chipMobileView.setOnClickListener(v -> resizePreviewFrame(410, ViewGroup.LayoutParams.MATCH_PARENT));
        binding.chipTabletView.setOnClickListener(v -> resizePreviewFrame(720, ViewGroup.LayoutParams.MATCH_PARENT));
        binding.chipLandscapeView.setOnClickListener(v -> resizePreviewFrame(ViewGroup.LayoutParams.MATCH_PARENT, 420));

        File wwwRoot = new FileManager(this).getWebRoot(project.projectDirPath);
        WebViewManager.configureOfflinePreview(this, binding.previewWebView, wwwRoot, project, new WebViewManager.Callback() {
            @Override
            public void onPageTitle(String title) {
                if (title != null && !title.isEmpty()) binding.tvPreviewTitle.setText(title);
            }

            @Override
            public void onConsoleLog(String level, String message) {
                binding.tvConsoleOutput.append("[" + level + "] " + message + "\n");
            }

            @Override
            public void onFileChooser(ValueCallback<Uri[]> cb, WebChromeClient.FileChooserParams params) {
                if (fileUploadCallback != null) fileUploadCallback.onReceiveValue(null);
                fileUploadCallback = cb;
                try {
                    fileChooserLauncher.launch(params.createIntent());
                } catch (Exception e) {
                    fileUploadCallback = null;
                }
            }

            @Override
            public void onPermissionRequested(PermissionRequest request) {
                runOnUiThread(() -> promptWebPermission(request));
            }

            @Override
            public void onGeolocationRequested(String origin, GeolocationPermissions.Callback cb) {
                runOnUiThread(() -> promptGeoPermission(origin, cb));
            }

            @Override
            public void onShowFullscreenView(View view, WebChromeClient.CustomViewCallback cb) {
                customView = view;
                customViewCallback = cb;
                binding.fullscreenMediaContainer.addView(view);
                binding.fullscreenMediaContainer.setVisibility(View.VISIBLE);
                binding.previewWebView.setVisibility(View.GONE);
            }

            @Override
            public void onHideFullscreenView() {
                if (customView != null) {
                    binding.fullscreenMediaContainer.removeView(customView);
                    binding.fullscreenMediaContainer.setVisibility(View.GONE);
                    binding.previewWebView.setVisibility(View.VISIBLE);
                    customView = null;
                    if (customViewCallback != null) customViewCallback.onCustomViewHidden();
                }
            }

            @Override
            public void onDownloadRequested(String url, String contentDisposition, String mimetype) {
                try {
                    DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
                    String fn = URLUtil.guessFileName(url, contentDisposition, mimetype);
                    req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fn);
                    req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                    if (dm != null) dm.enqueue(req);
                } catch (Exception e) {
                    Toast.makeText(WebPreviewActivity.this, "Download unavailable offline.", Toast.LENGTH_SHORT).show();
                }
            }
        });

        binding.previewWebView.loadUrl(WebViewManager.getEntryUrl(project));

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (project.backNavigation && binding.previewWebView.canGoBack()) {
                    binding.previewWebView.goBack();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private void resizePreviewFrame(int widthDp, int heightDp) {
        float density = getResources().getDisplayMetrics().density;
        ViewGroup.LayoutParams lp = binding.previewFrameCard.getLayoutParams();
        lp.width = widthDp < 0 ? widthDp : Math.min((int) (widthDp * density), getResources().getDisplayMetrics().widthPixels - 24);
        lp.height = heightDp < 0 ? heightDp : (int) (heightDp * density);
        binding.previewFrameCard.setLayoutParams(lp);
    }

    private void promptWebPermission(PermissionRequest request) {
        List<String> perms = new ArrayList<>();
        for (String res : request.getResources()) {
            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(res)) perms.add(Manifest.permission.CAMERA);
            if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(res)) perms.add(Manifest.permission.RECORD_AUDIO);
        }
        if (perms.isEmpty()) {
            request.deny();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("WebView Permission Request")
                .setMessage(project.name + " requests access to " + String.join(", ", perms) + ".")
                .setPositiveButton("Allow", (d, w) -> {
                    boolean allOk = true;
                    for (String p : perms) {
                        if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) allOk = false;
                    }
                    if (allOk) request.grant(request.getResources());
                    else {
                        pendingWebPerm = request;
                        permLauncher.launch(perms.toArray(new String[0]));
                    }
                })
                .setNegativeButton("Deny", (d, w) -> request.deny())
                .setCancelable(false)
                .show();
    }

    private void promptGeoPermission(String origin, GeolocationPermissions.Callback cb) {
        new AlertDialog.Builder(this)
                .setTitle("Location Access")
                .setMessage("Allow " + project.name + " to access device location?")
                .setPositiveButton("Allow", (d, w) -> {
                    boolean ok = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
                    if (ok) cb.invoke(origin, true, false);
                    else {
                        pendingGeoOrigin = origin;
                        pendingGeoCallback = cb;
                        permLauncher.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
                    }
                })
                .setNegativeButton("Deny", (d, w) -> cb.invoke(origin, false, false))
                .setCancelable(false)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        binding.previewWebView.onResume();
    }

    @Override
    protected void onPause() {
        binding.previewWebView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        binding.previewWebView.stopLoading();
        binding.previewWebView.setWebChromeClient(null);
        binding.previewWebView.destroy();
        super.onDestroy();
    }
}
