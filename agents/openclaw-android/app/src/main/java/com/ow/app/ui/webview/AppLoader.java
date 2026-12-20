package com.ow.app.ui.webview;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;
import android.webkit.CookieManager;
import android.webkit.WebView;

import com.ow.app.bridge.AndroidBridge;
import com.ow.app.core.CoreRuntimeState;
import com.ow.app.runtime.RuntimeConfig;
import com.ow.app.runtime.RuntimePaths;
import com.ow.app.theme.ThemeManager;

import java.io.File;
import java.net.URLEncoder;

/**
 * Loads the local OpenClaw Control UI loopback origin (`http://127.0.0.1:<port>/#token=...`).
 * LocalAssetServer also pre-seeds `sessionStorage["openclaw.control.token.v1:ws://127.0.0.1:<port>"]`
 * before Control UI ES modules execute, ensuring zero-prompt authenticated first paint.
 */
public final class AppLoader {

    private static final String TAG = "WebViewHost";

    private AppLoader() {
    }

    public static void load(Context context, WebView webView, ThemeManager theme,
                            AndroidBridge bridge) {
        int port = bridge.getEnginePort();
        if (theme != null) {
            theme.applyToWebView(webView);
        }

        String origin = "http://127.0.0.1:" + port;
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                cm.setAcceptThirdPartyCookies(webView, false);
            }
        } catch (Exception e) {
            Log.w(TAG, "cookie setup warning: " + e.getMessage());
        }

        String resolvedTheme = (theme != null) ? theme.getTheme() : "dark";
        if (!"light".equals(resolvedTheme)) {
            resolvedTheme = "dark";
        }

        LocalAssetServer.setHostThemeHint(resolvedTheme);
        bridge.setCoreOriginActive(true);
        try {
            File defaultWs = new RuntimePaths(context).getDefaultWorkspaceDir();
            if (defaultWs != null && !defaultWs.isDirectory()) {
                defaultWs.mkdirs();
            }
        } catch (Exception e) {
            Log.w(TAG, "default workspace mkdirs warning: " + e.getMessage());
        }

        String url = origin + "/";
        String gwToken = CoreRuntimeState.csrfToken;
        if (gwToken != null && !gwToken.isEmpty()) {
            try {
                url = origin + "/#token=" + URLEncoder.encode(gwToken, "UTF-8");
            } catch (Exception ignored) {
            }
        }
        clearStaleHttpCacheOnce(context, webView);
        webView.loadUrl(url);
    }

    /**
     * Purges Chromium's HTTP disk cache once per patch stamp so immutable-cached bundles
     * (e.g. solid-runtime-*.js) are fetched fresh through LocalAssetServer without touching
     * localStorage, cookies, or OpenClaw credentials.
     */
    private static void clearStaleHttpCacheOnce(Context context, WebView webView) {
        try {
            SharedPreferences prefs = context.getSharedPreferences("ow_webview_cache", Context.MODE_PRIVATE);
            String expected = "sw_solid_patch_v2:" + RuntimeConfig.CORE_VERSION;
            if (!expected.equals(prefs.getString("stamp", null))) {
                webView.clearCache(true);
                prefs.edit().putString("stamp", expected).apply();
                Log.i(TAG, "cleared stale WebView HTTP cache for " + expected);
            }
        } catch (Throwable t) {
            Log.w(TAG, "clearStaleHttpCacheOnce warning: " + t.getMessage());
        }
    }
}
