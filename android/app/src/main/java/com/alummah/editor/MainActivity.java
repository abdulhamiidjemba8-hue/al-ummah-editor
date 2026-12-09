package com.alummah.editor;

import android.app.DownloadManager;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.URLUtil;
import android.webkit.WebView;
import android.widget.Toast;
import com.getcapacitor.BridgeActivity;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Wait for Bridge WebView to be ready
        getBridge().addWebViewListener(new com.getcapacitor.Bridge.WebViewListener() {
            @Override
            public void onPageFinished(WebView webView, String url) {
                setupWebView(webView);
            }
        });
    }

    private void setupWebView(WebView webView) {
        // FIX 1: Allow local files - for profile.jpg
        webView.getSettings().setAllowFileAccess(true);
        webView.getSettings().setAllowContentAccess(true);
        webView.getSettings().setAllowFileAccessFromFileURLs(true);
        webView.getSettings().setAllowUniversalAccessFromFileURLs(true);
        webView.getSettings().setMixedContentMode(android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setMediaPlaybackRequiresUserGesture(false);

        // FIX 2: JS Bridge - matches your HTML: window.AndroidSave.saveVideo(dataUrl, fileName)
        webView.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void saveVideo(String dataUrl, String fileName) {
                runOnUiThread(() -> saveBase64ToDownloads(dataUrl, fileName));
            }
            @JavascriptInterface
            public void saveFile(String dataUrl, String fileName) {
                runOnUiThread(() -> saveBase64ToDownloads(dataUrl, fileName));
            }
        }, "AndroidSave");

        // Also add as "Android" - your HTML tries both names
        webView.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void saveVideo(String dataUrl, String fileName) {
                runOnUiThread(() -> saveBase64ToDownloads(dataUrl, fileName));
            }
        }, "Android");

        // FIX 3: Normal http download - fallback
        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimetype, long contentLength) {
                if (url.startsWith("blob:")) {
                    // Blob cannot be downloaded by DownloadManager - JS bridge handles it
                    // Trigger JS to convert blob -> base64 -> AndroidSave
                    webView.evaluateJavascript(
                        "(()=>{ try{ let a=document.getElementById('download'); if(a && a.href){ fetch(a.href).then(r=>r.blob()).then(b=>{ let fr=new FileReader(); fr.onload=()=>{ try{ (window.AndroidSave||window.Android).saveVideo(fr.result, '"+URLUtil.guessFileName(url, contentDisposition, mimetype)+"'); }catch(e){} }; fr.readAsDataURL(b); }); } }catch(e){} })();",
                        null);
                    return;
                }
                DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
                req.setMimeType(mimetype);
                req.addRequestHeader("User-Agent", userAgent);
                req.setDescription("Downloading Al Ummah Video");
                req.setTitle(URLUtil.guessFileName(url, contentDisposition, mimetype));
                req.allowScanningByMediaScanner();
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(url, contentDisposition, mimetype));
                DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
                dm.enqueue(req);
                Toast.makeText(MainActivity.this, "Downloading...", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void saveBase64ToDownloads(String dataUrl, String fileName) {
        try {
            if (fileName == null || fileName.isEmpty()) fileName = "al-ummah-" + System.currentTimeMillis() + ".mp4";
            if (!fileName.endsWith(".mp4")) fileName += ".mp4";

            // data:video/mp4;base64,XXXX
            String base64 = dataUrl;
            if (dataUrl.contains(",")) base64 = dataUrl.substring(dataUrl.indexOf(",") + 1);
            byte[] bytes = Base64.decode(base64, Base64.DEFAULT);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Video.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
                values.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/AlUmmah");
                values.put(MediaStore.Video.Media.IS_PENDING, 1);
                Uri uri = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
                if (uri != null) {
                    OutputStream out = getContentResolver().openOutputStream(uri);
                    out.write(bytes); out.close();
                    values.clear(); values.put(MediaStore.Video.Media.IS_PENDING, 0);
                    getContentResolver().update(uri, values, null, null);
                }
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "AlUmmah");
                if (!dir.exists()) dir.mkdirs();
                File file = new File(dir, fileName);
                FileOutputStream fos = new FileOutputStream(file);
                fos.write(bytes); fos.close();
            }
            Toast.makeText(this, "✅ Saved to Downloads/AlUmmah/" + fileName, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "❌ Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
