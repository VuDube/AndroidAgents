package com.ow.app.ui.webview;

import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.util.Log;
import android.webkit.ServiceWorkerClient;
import android.webkit.ServiceWorkerController;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;

import com.ow.app.bridge.AndroidBridge;
import com.ow.app.oauth.OAuthManager;
import com.ow.app.theme.ThemeManager;
import com.ow.app.util.CoreUrl;
import com.ow.app.util.LoopbackHost;

import java.util.Locale;
import java.util.Map;

/**
 * Builds and configures the single WebView that hosts *our* patched UI
 * (assets/web/index.html). The HTML is injected inline but based at the core's
 * https origin. The native object is exposed as `Android`.
 */
public final class WebViewHost {

    public interface Listener {
        void onPageFinished(String url);
    }

    private final Context context;
    private final ThemeManager theme;
    private final OAuthManager oauth;
    private final AndroidBridge bridge;
    private final WebView webView;
    private Listener listener;

    public WebViewHost(Context context, ThemeManager theme, OAuthManager oauth,
                       AndroidBridge bridge, OwWebChromeClient.FileChooserCallback fileChooserCallback) {
        this.context = context;
        this.theme = theme;
        this.oauth = oauth;
        this.bridge = bridge;
        this.webView = WebViewFactory.create(context, bridge, theme);
        final LocalAssetServer assetServer = new LocalAssetServer();
        this.webView.setWebChromeClient(new OwWebChromeClient(
                new PopupWindowHandler(context, oauth), fileChooserCallback, bridge));
        this.webView.setWebViewClient(new OwWebViewClient(
                context, oauth, assetServer, bridge, new Listener() {
            @Override
            public void onPageFinished(String url) {
                if (WebViewHost.this.listener != null) {
                    WebViewHost.this.listener.onPageFinished(url);
                }
            }
        }));
        installServiceWorkerClient(context.getApplicationContext(), assetServer, bridge);
        this.webView.setDownloadListener(new android.webkit.DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition,
                                        String mimetype, long contentLength) {
                if (com.ow.app.ui.MainActivity.activeActivity != null) {
                    com.ow.app.ui.download.FileDownloader.handleDownload(
                            com.ow.app.ui.MainActivity.activeActivity, webView, url,
                            userAgent, contentDisposition, mimetype, contentLength,
                            bridge != null ? bridge.getBridgeAuthToken() : null);
                }
            }
        });
    }

    public WebViewHost(Context context, ThemeManager theme, OAuthManager oauth,
                       AndroidBridge bridge) {
        this(context, theme, oauth, bridge, null);
    }

    /**
     * Routes ServiceWorker script fetches (`/sw.js`) and any active SW subresource requests
     * through {@link LocalAssetServer}, which WebViewClient.shouldInterceptRequest cannot see.
     */
    private static void installServiceWorkerClient(final Context appContext,
                                                   final LocalAssetServer assetServer,
                                                   final AndroidBridge bridge) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return;
        }
        try {
            ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient() {
                @Override
                public WebResourceResponse shouldInterceptRequest(WebResourceRequest request) {
                    if (request == null || request.getUrl() == null) {
                        return null;
                    }
                    Uri reqUri = request.getUrl();
                    int port = bridge.getEnginePort();
                    if (!LoopbackHost.isCoreOrigin(reqUri, port)) {
                        if (LoopbackHost.isLoopback(reqUri)) {
                            return OwWebViewClient.blockedResponse();
                        }
                        return null;
                    }
                    boolean isMain = request.isForMainFrame() || isNavigationHeaders(request.getRequestHeaders());
                    return assetServer.intercept(
                            appContext,
                            reqUri,
                            request.getMethod(),
                            port,
                            isMain,
                            bridge.getBridgeAuthToken(),
                            bridge.getRawInterfaceName());
                }
            });
        } catch (Throwable t) {
            Log.w("WebViewHost", "ServiceWorkerController setup warning: " + t.getMessage());
        }
    }

    private static boolean isNavigationHeaders(Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) {
            return false;
        }
        for (Map.Entry<String, String> e : headers.entrySet()) {
            String k = e.getKey();
            String v = e.getValue();
            if (k == null || v == null) {
                continue;
            }
            if ("sec-fetch-mode".equalsIgnoreCase(k) && "navigate".equalsIgnoreCase(v.trim())) {
                return true;
            }
            if ("sec-fetch-dest".equalsIgnoreCase(k) && "document".equalsIgnoreCase(v.trim())) {
                return true;
            }
            if ("accept".equalsIgnoreCase(k) && v.toLowerCase(Locale.ROOT).contains("text/html")) {
                return true;
            }
        }
        return false;
    }

    public WebView getWebView() {
        return webView;
    }

    /** Releases WebView renderer caches; safe to call repeatedly. */
    public void freeMemory() {
        WebViewLifecycle.freeMemory(webView);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public static String startUrl(int port) {
        return CoreUrl.startUrl(port);
    }

    public static String startUrl(int port, String csrfToken) {
        return CoreUrl.startUrl(port, csrfToken);
    }

    /** Loads our asset UI with the app config injected ahead of every app script. */
    public void loadApp() {
        AppLoader.load(context, webView, theme, bridge);
    }

    /** Detaches JS interfaces, callbacks, parent view, and destroys the underlying WebView cleanly. */
    public void destroy() {
        this.listener = null;
        try {
            webView.stopLoading();
        } catch (Throwable ignored) {
        }
        try {
            webView.setDownloadListener(null);
            webView.setWebChromeClient(null);
        } catch (Throwable ignored) {
        }
        try {
            webView.removeJavascriptInterface(bridge.getRawInterfaceName());
        } catch (Throwable ignored) {
        }
        try {
            if (webView.getParent() instanceof android.view.ViewGroup) {
                ((android.view.ViewGroup) webView.getParent()).removeView(webView);
            }
        } catch (Throwable ignored) {
        }
        try {
            webView.destroy();
        } catch (Throwable ignored) {
        }
    }
}
