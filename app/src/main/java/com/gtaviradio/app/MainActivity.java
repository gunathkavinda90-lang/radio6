package com.gtaviradio.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.view.View;
import android.webkit.MimeTypeMap;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import android.webkit.JavascriptInterface;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
  static final String HOST = "appassets.androidplatform.net";
  static final boolean EXT = true;
  static final boolean CAR = true;
  static MainActivity inst;
  String carJs = "";
  WebView w;
  Uri tree;
  final HashMap<String, HashMap<String, String>> dirs = new HashMap<>();

  class Br {
    @JavascriptInterface public void u(String t, String a, boolean p) { PlayerService.upd(t, a, p); }
  }

  static void cmd(final String c) {
    final MainActivity a = inst;
    if (a != null) a.runOnUiThread(new Runnable() { public void run() { a.w.evaluateJavascript("window.__cmd&&window.__cmd('" + c + "')", null); } });
  }

  static class Lim extends FilterInputStream {
    long left;
    Lim(InputStream i, long l) { super(i); left = l; }
    @Override public int read() throws IOException { if (left <= 0) return -1; int c = super.read(); if (c >= 0) left--; return c; }
    @Override public int read(byte[] b, int o, int l) throws IOException { if (left <= 0) return -1; int c = super.read(b, o, (int) Math.min(l, left)); if (c > 0) left -= c; return c; }
  }

  @Override protected void onCreate(Bundle s) {
    super.onCreate(s);
    w = new WebView(this);
    setContentView(w);
    WebSettings ws = w.getSettings();
    ws.setJavaScriptEnabled(true);
    ws.setDomStorageEnabled(true);
    ws.setMediaPlaybackRequiresUserGesture(false);
    ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
    ws.setAllowFileAccess(false);
    w.setWebViewClient(new WebViewClient() {
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return serve(r); }
      @Override public void onPageFinished(WebView v, String u) { if (CAR) v.evaluateJavascript(carJs, null); }
    });
    getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    inst = this;
    if (CAR) {
      try {
        InputStream cs = getAssets().open("car.js");
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] bf = new byte[4096];
        int k;
        while ((k = cs.read(bf)) > 0) bo.write(bf, 0, k);
        cs.close();
        carJs = bo.toString("UTF-8");
      } catch (IOException e) { }
      w.addJavascriptInterface(new Br(), "AC");
      if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT))
        WebViewCompat.addDocumentStartJavaScript(w, carJs, java.util.Collections.singleton("https://" + HOST));
      if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
      startService(new Intent(this, PlayerService.class));
    }
    String t = getSharedPreferences("cfg", 0).getString("tree", null);
    if (t != null) {
      Uri u = Uri.parse(t);
      for (UriPermission up : getContentResolver().getPersistedUriPermissions()) if (up.getUri().equals(u)) tree = u;
    }
    if (EXT && tree == null) {
      Toast.makeText(this, "Select the folder you copied to this phone", Toast.LENGTH_LONG).show();
      Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
      i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
      startActivityForResult(i, 7);
    } else start();
  }

  void start() { w.loadUrl("https://" + HOST + "/www/gta6-radio-29-stations-no-mid-dj.html"); }

  @Override protected void onActivityResult(int q, int c, Intent d) {
    super.onActivityResult(q, c, d);
    if (q == 7) {
      if (c == RESULT_OK && d != null && d.getData() != null) {
        tree = d.getData();
        getContentResolver().takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        getSharedPreferences("cfg", 0).edit().putString("tree", tree.toString()).apply();
      }
      start();
    }
  }

  synchronized Uri find(String rel) {
    try {
      String id = DocumentsContract.getTreeDocumentId(tree);
      for (String seg : rel.split("/")) {
        HashMap<String, String> m = dirs.get(id);
        if (m == null) {
          m = new HashMap<>();
          Uri u = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id);
          try (Cursor c = getContentResolver().query(u, new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            while (c != null && c.moveToNext()) m.put(c.getString(1), c.getString(0));
          }
          dirs.put(id, m);
        }
        id = m.get(seg);
        if (id == null) return null;
      }
      return DocumentsContract.buildDocumentUriUsingTree(tree, id);
    } catch (Exception e) { return null; }
  }

  WebResourceResponse serve(WebResourceRequest r) {
    if (!HOST.equals(r.getUrl().getHost())) return null;
    String p = r.getUrl().getPath();
    if (p == null || p.length() < 2) return null;
    p = p.substring(1);
    try {
      InputStream in = null;
      FileInputStream fin = null;
      long n = -1;
      AssetManager am = getAssets();
      try {
        in = am.open(p, AssetManager.ACCESS_STREAMING);
        try (AssetFileDescriptor f = am.openFd(p)) { n = f.getLength(); } catch (IOException e) { }
      } catch (IOException e) { in = null; }
      if (in == null && tree != null && p.startsWith("www/")) {
        Uri u = find(p.substring(4));
        if (u != null) {
          ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(u, "r");
          if (pfd != null) { n = pfd.getStatSize(); fin = new ParcelFileDescriptor.AutoCloseInputStream(pfd); in = fin; }
        }
      }
      if (in == null) return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", new HashMap<String, String>(), new ByteArrayInputStream(new byte[0]));
      int d = p.lastIndexOf('.');
      String mt = d < 0 ? null : MimeTypeMap.getSingleton().getMimeTypeFromExtension(p.substring(d + 1).toLowerCase(Locale.ROOT));
      if (mt == null) mt = "application/octet-stream";
      String enc = mt.startsWith("text/") || mt.contains("javascript") || mt.contains("json") || mt.contains("xml") ? "utf-8" : null;
      Map<String, String> h = new HashMap<>();
      h.put("Accept-Ranges", "bytes");
      String rg = r.getRequestHeaders().get("Range");
      if (rg != null && n > 0 && rg.startsWith("bytes=")) {
        String[] a = rg.substring(6).split("-", 2);
        if (!a[0].isEmpty()) {
          long st = Long.parseLong(a[0]);
          long en = (a.length > 1 && !a[1].isEmpty()) ? Math.min(Long.parseLong(a[1]), n - 1) : n - 1;
          if (st <= en) {
            if (fin != null) fin.getChannel().position(st);
            else { long k = st; while (k > 0) { long sk = in.skip(k); if (sk <= 0) break; k -= sk; } }
            h.put("Content-Range", "bytes " + st + "-" + en + "/" + n);
            h.put("Content-Length", String.valueOf(en - st + 1));
            return new WebResourceResponse(mt, enc, 206, "Partial Content", h, new Lim(in, en - st + 1));
          }
        }
      }
      return new WebResourceResponse(mt, enc, 200, "OK", h, in);
    } catch (Exception e) {
      return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", new HashMap<String, String>(), new ByteArrayInputStream(new byte[0]));
    }
  }

  @Override public void onBackPressed() { if (w.canGoBack()) w.goBack(); else if (CAR) moveTaskToBack(true); else super.onBackPressed(); }
  @Override protected void onPause() { super.onPause(); if (!CAR) w.onPause(); }
  @Override protected void onResume() { super.onResume(); w.onResume(); }
  @Override protected void onDestroy() { if (inst == this) inst = null; if (CAR) stopService(new Intent(this, PlayerService.class)); w.destroy(); super.onDestroy(); }
}
