package com.davkatravel.admin;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Window;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.core.view.WindowInsetsControllerCompat;

import com.getcapacitor.BridgeActivity;
import com.getcapacitor.BridgeWebViewClient;

public class MainActivity extends BridgeActivity {
    private long lastBackPressTime = 0;

    private static final String NATIVE_DOWNLOAD_HOOK_JS =
        "(function(){" +
        "  if (window.__davkaNativeHooked) return;" +
        "  window.__davkaNativeHooked = true;" +
        "  document.addEventListener('click', function(e) {" +
        "    var a = e.target && e.target.closest ? e.target.closest('a[download]') : null;" +
        "    if (a && window.DavkaNative) {" +
        "      e.preventDefault();" +
        "      e.stopPropagation();" +
        "      var href = a.getAttribute('href') || a.href || '';" +
        "      var fname = a.getAttribute('download') || ('Davka_Ticket_' + Date.now() + '.jpg');" +
        "      if (href) { window.DavkaNative.saveImage(href, fname); }" +
        "    }" +
        "  }, true);" +
        "})();";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        int darkBg = Color.parseColor("#00040f");
        Window window = getWindow();
        window.setStatusBarColor(darkBg);
        window.setNavigationBarColor(darkBg);
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(window, window.getDecorView());
        controller.setAppearanceLightStatusBars(false);
        controller.setAppearanceLightNavigationBars(false);

        WebView webView = getBridge().getWebView();
        webView.setBackgroundColor(darkBg);

        WebSettings settings = webView.getSettings();
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setDomStorageEnabled(true);

        webView.addJavascriptInterface(new DavkaNativeBridge(this), "DavkaNative");

        getBridge().setWebViewClient(new BridgeWebViewClient(getBridge()) {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                view.evaluateJavascript(NATIVE_DOWNLOAD_HOOK_JS, null);
            }
        });

        webView.postDelayed(() -> webView.evaluateJavascript(NATIVE_DOWNLOAD_HOOK_JS, null), 1200);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                WebView wv = getBridge() != null ? getBridge().getWebView() : null;
                if (wv != null && wv.canGoBack()) {
                    wv.goBack();
                } else {
                    long now = System.currentTimeMillis();
                    if (now - lastBackPressTime < 2000) {
                        finish();
                    } else {
                        lastBackPressTime = now;
                        Toast.makeText(MainActivity.this, "Tekan sekali lagi untuk keluar", Toast.LENGTH_SHORT).show();
                    }
                }
            }
        });
    }
}
