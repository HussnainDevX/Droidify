package com.hussainkhan.droidify.webview;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.webkit.ConsoleMessage;
import android.webkit.GeolocationPermissions;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewAssetLoader;

import com.hussainkhan.droidify.models.DroidifyProject;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class WebViewManager {

    public interface Callback {
        void onPageTitle(String title);
        void onConsoleLog(String level, String message);
        void onFileChooser(ValueCallback<Uri[]> callback, WebChromeClient.FileChooserParams params);
        void onPermissionRequested(PermissionRequest request);
        void onGeolocationRequested(String origin, GeolocationPermissions.Callback callback);
        void onShowFullscreenView(View view, WebChromeClient.CustomViewCallback callback);
        void onHideFullscreenView();
        void onDownloadRequested(String url, String contentDisposition, String mimetype);
    }

    public static final String PREVIEW_DOMAIN = "appassets.androidplatform.net";

    @SuppressLint("SetJavaScriptEnabled")
    public static void configureOfflinePreview(Context context,
                                              WebView webView,
                                              File wwwRoot,
                                              DroidifyProject project,
                                              Callback callback) {
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(project == null || project.jsEnabled);
        ws.setDomStorageEnabled(project == null || project.domStorageEnabled);
        ws.setDatabaseEnabled(true);
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        ws.setSupportZoom(project != null && project.zoomEnabled);
        ws.setBuiltInZoomControls(project != null && project.zoomEnabled);
        ws.setDisplayZoomControls(false);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ws.setSafeBrowsingEnabled(false);
        }

        WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
                .setDomain(PREVIEW_DOMAIN)
                .addPathHandler("/assets/", path -> {
                    try {
                        String clean = path;
                        if (clean.isEmpty() || "/".equals(clean)) {
                            clean = project != null ? project.entryFile : "index.html";
                        }
                        File target = new File(wwwRoot, clean);
                        String rootCanonical = wwwRoot.getCanonicalPath();
                        String targetCanonical = target.getCanonicalPath();
                        if (!targetCanonical.startsWith(rootCanonical + File.separator) && !targetCanonical.equals(rootCanonical)) {
                            return null;
                        }
                        if (!target.exists() || target.isDirectory()) return null;
                        InputStream is = new FileInputStream(target);
                        return new WebResourceResponse(guessMimeType(clean), "UTF-8", is);
                    } catch (Exception e) {
                        return null;
                    }
                })
                .build();

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                WebResourceResponse res = assetLoader.shouldInterceptRequest(url);
                if (res != null) {
                    return res;
                }
                if (url != null && PREVIEW_DOMAIN.equals(url.getHost())) {
                    return new WebResourceResponse(
                            "text/plain",
                            "UTF-8",
                            404,
                            "Not Found",
                            null,
                            new ByteArrayInputStream(new byte[0])
                    );
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                if (callback != null) {
                    callback.onConsoleLog("ERROR", "WebView renderer restarted");
                }
                return true;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri == null) return false;
                if (PREVIEW_DOMAIN.equals(uri.getHost())) {
                    return false;
                }
                if (project == null || project.externalBrowser) {
                    try {
                        Intent i = new Intent(Intent.ACTION_VIEW, uri);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(i);
                        return true;
                    } catch (ActivityNotFoundException ignored) {
                    }
                }
                return false;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (callback != null) callback.onPageTitle(title);
            }

            @Override
            public boolean onConsoleMessage(ConsoleMessage cm) {
                if (callback != null) {
                    callback.onConsoleLog(cm.messageLevel().name(), cm.message() + " (L" + cm.lineNumber() + ")");
                }
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
                if (callback != null) {
                    callback.onFileChooser(filePathCallback, fileChooserParams);
                    return true;
                }
                return false;
            }

            @Override
            public void onPermissionRequest(PermissionRequest request) {
                if (callback != null) {
                    callback.onPermissionRequested(request);
                } else {
                    request.deny();
                }
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                if (callback != null) {
                    callback.onGeolocationRequested(origin, cb);
                } else {
                    cb.invoke(origin, false, false);
                }
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback cb) {
                if (callback != null) callback.onShowFullscreenView(view, cb);
            }

            @Override
            public void onHideCustomView() {
                if (callback != null) callback.onHideFullscreenView();
            }
        });

        webView.setDownloadListener((url, userAgent, contentDisposition, mimetype, contentLength) -> {
            if (callback != null) callback.onDownloadRequested(url, contentDisposition, mimetype);
        });
    }

    public static String getEntryUrl(DroidifyProject project) {
        String entry = (project != null && project.entryFile != null && !project.entryFile.isEmpty())
                ? project.entryFile : "index.html";
        if (entry.startsWith("/")) entry = entry.substring(1);
        return "https://" + PREVIEW_DOMAIN + "/assets/" + entry;
    }

    private static String guessMimeType(String path) {
        String lower = path.toLowerCase(Locale.US);
        if (lower.endsWith(".html") || lower.endsWith(".htm")) return "text/html";
        if (lower.endsWith(".css")) return "text/css";
        if (lower.endsWith(".js") || lower.endsWith(".mjs")) return "application/javascript";
        if (lower.endsWith(".json")) return "application/json";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".woff2")) return "font/woff2";
        if (lower.endsWith(".woff")) return "font/woff";
        if (lower.endsWith(".ttf")) return "font/ttf";
        if (lower.endsWith(".otf")) return "font/otf";
        if (lower.endsWith(".mp4")) return "video/mp4";
        if (lower.endsWith(".mp3")) return "audio/mpeg";
        if (lower.endsWith(".wasm")) return "application/wasm";
        return "application/octet-stream";
    }
}
