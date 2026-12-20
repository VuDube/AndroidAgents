package com.ow.app.ui.webview;

import android.content.Context;
import android.net.Uri;
import android.util.Log;
import android.webkit.WebResourceResponse;

import com.ow.app.core.CoreRuntimeState;
import com.ow.app.util.IoUtil;
import com.ow.app.util.LoopbackHost;
import com.ow.app.util.MimeTypes;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

/**
 * Hybrid loopback asset & capability-token injection layer for OpenClaw on Android:
 *  1. Neutralizes PWA ServiceWorker (`/sw.js`) so fresh native boot scripts always run.
 *  2. Serves Android helper assets (`/__ow_android_boot.js`, `/__ow_plugins_catalog.json`,
 *     `/openclaw-icon.png`) directly from `filesDir/web/`.
 *  3. Passes `/assets/*`, `/themes/*`, `/control-ui-config.json`, `/healthz`, APIs, and
 *     WebSocket RPCs directly to OpenClaw Gateway (`127.0.0.1:<port>`).
 *  4. Intercepts main-frame Control UI HTML documents to inject WebView polyfills,
 *     auto-seed the Keystore-backed Gateway WebSocket auth token into `sessionStorage`
 *     (`openclaw.control.token.v1:ws://127.0.0.1:<port>`), freeze `window.Android`,
 *     and load `/__ow_android_boot.js`.
 */
public final class LocalAssetServer {

    private static final String TAG = "WebViewHost";
    private static volatile String hostThemeHint = "dark";

    public static void setHostThemeHint(String mode) {
        if (mode != null && !mode.isEmpty()) {
            hostThemeHint = mode;
        }
    }

    public WebResourceResponse intercept(Context context, Uri uri, String method,
                                         int enginePort, boolean isForMainFrame,
                                         String bridgeAuthToken) {
        return intercept(context, uri, method, enginePort, isForMainFrame, bridgeAuthToken, null);
    }

    public WebResourceResponse intercept(Context context, Uri uri, String method,
                                         int enginePort, boolean isForMainFrame,
                                         String bridgeAuthToken, String rawBindingName) {
        if (uri == null || !"GET".equalsIgnoreCase(method)) {
            return null;
        }
        if (!LoopbackHost.isCoreOrigin(uri, enginePort)) {
            return null;
        }
        String path = uri.getPath();
        if (path == null || path.isEmpty()) {
            path = "/";
        }

        // 1. Neutralize PWA ServiceWorker so updates and Android bridges never get stale-cached
        if ("/sw.js".equals(path) || path.endsWith("/sw.js")) {
            Log.i(TAG, "neutralized ServiceWorker script: " + path);
            String unregSw = "self.addEventListener('install',function(){self.skipWaiting();});"
                    + "self.addEventListener('activate',function(e){e.waitUntil("
                    + "caches.keys().then(function(k){return Promise.all(k.map(function(n){return caches.delete(n);}));})"
                    + ".then(function(){return self.registration.unregister();}));});";
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "application/javascript; charset=UTF-8");
            headers.put("Cache-Control", "no-store");
            headers.put("Service-Worker-Allowed", "/");
            return new WebResourceResponse("application/javascript", "UTF-8", 200, "OK",
                    headers, new ByteArrayInputStream(unregSw.getBytes(StandardCharsets.UTF_8)));
        }

        // 2. Serve custom Android bridge assets under /__ow_* or /openclaw-icon.png from filesDir/web (or APK assets fallback)
        if (path.startsWith("/__ow_") || "/openclaw-icon.png".equals(path)) {
            String relPath = path.substring(1);
            if (relPath.contains("..") || relPath.contains("/") || relPath.contains("\\")) {
                return null;
            }
            String mime = MimeTypes.getMimeType(relPath);
            String encoding = MimeTypes.isTextMime(mime) ? "UTF-8" : null;
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", encoding != null ? (mime + "; charset=" + encoding) : mime);
            headers.put("Cache-Control", "no-store");
            headers.put("X-Content-Type-Options", "nosniff");

            File webDir = new File(context.getFilesDir(), "web");
            File target = new File(webDir, relPath);
            try {
                String canonicalWeb = webDir.getCanonicalPath();
                String canonicalTarget = target.getCanonicalPath();
                if (canonicalTarget.startsWith(canonicalWeb + File.separator)
                        && target.isFile() && target.canRead()) {
                    InputStream bis = new BufferedInputStream(new FileInputStream(target), 32 * 1024);
                    return new WebResourceResponse(mime, encoding, 200, "OK", headers, bis);
                }
            } catch (Exception e) {
                Log.w(TAG, "filesDir serve fallback for " + path + ": " + e.getMessage());
            }
            try {
                InputStream assetIn = context.getAssets().open("web/" + relPath);
                return new WebResourceResponse(mime, encoding, 200, "OK", headers, assetIn);
            } catch (Exception e) {
                Log.w(TAG, "failed serving " + path + " from filesDir and assets: " + e.getMessage());
            }
            return null;
        }

        // 2b. Patch SolidJS 2.0 M.flush() scheduler bug where an uncaught exception (e.g. RangeError
        //     after browser OAuth return) leaves Qt=true forever and freezes modal Close buttons.
        if (path.startsWith("/assets/solid-runtime-") && path.endsWith(".js")) {
            WebResourceResponse patched = fetchAndPatchSolidRuntime(uri);
            if (patched != null) {
                return patched;
            }
        }

        // 3. Intercept main-frame SPA HTML documents (`/`, `/index.html`, `/chat`, `/settings`, `/new`, etc.)
        if (isForMainFrame && isControlUiHtmlRoute(path)) {
            return fetchAndInjectIndexHtml(uri, enginePort, bridgeAuthToken, rawBindingName);
        }

        return null;
    }

    private static boolean isControlUiHtmlRoute(String path) {
        if ("/".equals(path) || "/index.html".equals(path)) {
            return true;
        }
        if (path.startsWith("/assets/") || path.startsWith("/themes/")
                || path.startsWith("/fonts/") || path.startsWith("/provider-icons/")
                || path.startsWith("/__openclaw") || path.startsWith("/api/")
                || path.startsWith("/health") || path.startsWith("/ready")) {
            return false;
        }
        int lastSlash = path.lastIndexOf('/');
        String tail = lastSlash >= 0 ? path.substring(lastSlash + 1) : path;
        return !tail.contains(".");
    }

    private WebResourceResponse fetchAndInjectIndexHtml(Uri uri, int enginePort,
                                                        String bridgeAuthToken, String rawBindingName) {
        HttpURLConnection conn = null;
        try {
            String html = null;
            String path = uri.getPath();
            String query = uri.getQuery();
            if (("/".equals(path) || path == null || path.isEmpty())
                    && (query == null || query.isEmpty())) {
                html = CoreRuntimeState.consumeCachedInitialHtml();
            }
            if (html == null || html.isEmpty()) {
                conn = (HttpURLConnection) new URL(uri.toString()).openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(2500);
                conn.setReadTimeout(5000);
                conn.setInstanceFollowRedirects(true);
                conn.setRequestProperty("Accept", "text/html,application/xhtml+xml");

                int status = conn.getResponseCode();
                String contentType = conn.getContentType();
                if (status != 200 || contentType == null || !contentType.toLowerCase().contains("text/html")) {
                    return null;
                }
                try (InputStream in = conn.getInputStream()) {
                    html = IoUtil.readAll(in, "UTF-8");
                }
            }

            String tokenInit = (bridgeAuthToken != null && !bridgeAuthToken.isEmpty())
                    ? "window.__OW_BRIDGE_TOKEN__=" + JSONObject.quote(bridgeAuthToken) + ";"
                    : "";
            String rawBinding = (rawBindingName != null && !rawBindingName.isEmpty())
                    ? JSONObject.quote(rawBindingName)
                    : "\"Android\"";

            // Auto-seed OpenClaw Gateway WebSocket auth token into sessionStorage BEFORE Control UI
            // modules execute (matches openclaw.control.token.v1:<normalizedGatewayUrl> contract).
            String gwToken = CoreRuntimeState.csrfToken;
            String wsSeedJs = "";
            if (gwToken != null && !gwToken.isEmpty()) {
                String qTok = JSONObject.quote(gwToken);
                String ws127 = JSONObject.quote("openclaw.control.token.v1:ws://127.0.0.1:" + enginePort);
                String wsLoc = JSONObject.quote("openclaw.control.token.v1:ws://localhost:" + enginePort);
                wsSeedJs = "try{"
                        + "var t=" + qTok + ";"
                        + "sessionStorage.setItem(" + ws127 + ",t);"
                        + "sessionStorage.setItem(" + wsLoc + ",t);"
                        + "var proto=location.protocol==='https:'?'wss://':'ws://';"
                        + "sessionStorage.setItem('openclaw.control.token.v1:'+proto+location.host,t);"
                        + "}catch(e){}";
            }

            String facadeScript = "\n    <script data-cfasync=\"false\">(function(){"
                    + "if(typeof Promise.withResolvers!=='function'){"
                    + "Promise.withResolvers=function(){var res,rej,p=new Promise(function(a,b){res=a;rej=b;});return{promise:p,resolve:res,reject:rej};};"
                    + "}"
                    + "try{if(navigator.serviceWorker&&navigator.serviceWorker.getRegistrations){"
                    + "var hadCtrl=!!navigator.serviceWorker.controller;"
                    + "navigator.serviceWorker.getRegistrations().then(function(rs){"
                    + "var ps=[];for(var i=0;i<rs.length;i++)ps.push(rs[i].unregister());"
                    + "if(window.caches&&caches.keys)ps.push(caches.keys().then(function(ks){return Promise.all(ks.map(function(k){return caches.delete(k);}));}).catch(function(){}));"
                    + "if(hadCtrl&&!sessionStorage.getItem('__ow_sw_purged_v1')){Promise.all(ps).finally(function(){try{sessionStorage.setItem('__ow_sw_purged_v1','1');}catch(e){}try{location.reload();}catch(e){}});}"
                    + "}).catch(function(){});"
                    + "}}catch(e){}"
                    + wsSeedJs
                    + "window.__OW_HOST_THEME__=" + JSONObject.quote(hostThemeHint) + ";"
                    + "window.__OW_ENGINE_PORT__=" + enginePort + ";"
                    + tokenInit
                    + "var rn=" + rawBinding + ";"
                    + "var raw=window[rn];"
                    + "if(raw){"
                    + "try{delete window[rn];}catch(e){window[rn]=undefined;}"
                    + "var facade={};"
                    + "for(var k in raw){"
                    + "(function(m){if(typeof raw[m]==='function'){facade[m]=function(){return raw[m].apply(raw,arguments);};}})(k);"
                    + "}"
                    + "try{"
                    + "Object.freeze(facade);"
                    + "Object.defineProperty(window,'Android',{value:facade,writable:false,configurable:false,enumerable:true});"
                    + "Object.defineProperty(window,'AndroidBridge',{value:facade,writable:false,configurable:false,enumerable:true});"
                    + "}catch(e){window.Android=facade;window.AndroidBridge=facade;}"
                    + "}"
                    + "try{var cs=document.currentScript;if(cs){cs.textContent='';if(cs.parentNode)cs.parentNode.removeChild(cs);}}catch(e){}"
                    + "})();</script>\n";

            String headInjection = facadeScript
                    + (html.contains("/__ow_android_boot.js") ? "" : "    <script data-cfasync=\"false\" src=\"/__ow_android_boot.js\" defer></script>\n");
            int headIdx = html.indexOf("<head>");
            if (headIdx >= 0) {
                html = html.substring(0, headIdx + 6) + headInjection + html.substring(headIdx + 6);
            } else {
                html = headInjection + html;
            }

            byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "text/html; charset=UTF-8");
            headers.put("Cache-Control", "no-store");
            headers.put("X-Content-Type-Options", "nosniff");
            return new WebResourceResponse(
                    "text/html", "UTF-8", 200, "OK", headers, new ByteArrayInputStream(bytes));
        } catch (Exception e) {
            Log.w(TAG, "fetchAndInjectIndexHtml fallback: " + e.getMessage());
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static final Pattern SOLID_FLUSH_RE = Pattern.compile(
            "([A-Za-z_$][\\w$]*)=(?:[A-Za-z_$][\\w$]*)\\.[A-Za-z_$][\\w$]*>=(?:[A-Za-z_$][\\w$]*)\\.[A-Za-z_$][\\w$]*\\|\\|([A-Za-z_$][\\w$]*)\\.length!==0,this\\.run\\(1\\),this\\.run\\(2\\)\\}finally\\{this\\.q=!1,([A-Za-z_$][\\w$]*)=null\\}");

    private WebResourceResponse fetchAndPatchSolidRuntime(Uri uri) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(uri.toString()).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(2500);
            conn.setReadTimeout(5000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("Accept", "application/javascript,*/*");
            conn.setRequestProperty("Accept-Encoding", "identity");

            int status = conn.getResponseCode();
            if (status != 200) {
                return null;
            }
            String js;
            try (InputStream rawIn = conn.getInputStream();
                 InputStream in = "gzip".equalsIgnoreCase(conn.getContentEncoding())
                         ? new GZIPInputStream(rawIn) : rawIn) {
                js = IoUtil.readAll(in, "UTF-8");
            }
            if (js == null || js.isEmpty()) {
                return null;
            }
            String target = "this.run(1),this.run(2)}finally{this.q=!1,Jt=null}";
            String replacement = "this.run(1),this.run(2)}catch(t){"
                    + "try{"
                    + "for(let r=0;r<=k.et;r++){let i=k.$e[r];k.$e[r]=void 0;for(let a=0;i!==void 0&&a<4096;a++){let o=i.be;i.R&=-25,i.We=i,i.be=void 0,i=o}}"
                    + "k.et=0,k.Ge=0,k.p=!1;"
                    + "try{wt()}catch(r){sn.length=0}"
                    + "Xt.length=0,Zt.length=0,this.un[0].length=0,this.un[1].length=0;"
                    + "}catch(r){}"
                    + "Qt=!1;throw t"
                    + "}finally{this.q=!1,Jt=null}";
            boolean patched = js.contains(target);
            if (patched) {
                js = js.replace(target, replacement);
            } else {
                Matcher m = SOLID_FLUSH_RE.matcher(js);
                if (m.find()) {
                    String qtVar = m.group(1);
                    String snVar = m.group(2);
                    String jtVar = m.group(3);
                    String matched = m.group(0);
                    String dynRep = matched.replace(
                            "this.run(1),this.run(2)}finally{this.q=!1," + jtVar + "=null}",
                            "this.run(1),this.run(2)}catch(t){try{" + snVar + ".length=0;this.un[0].length=0;this.un[1].length=0;}catch(r){}"
                                    + qtVar + "=!1;throw t}finally{this.q=!1," + jtVar + "=null}");
                    js = js.substring(0, m.start()) + dynRep + js.substring(m.end());
                    patched = true;
                }
            }
            Log.i(TAG, "served " + uri.getPath() + " (solid-runtime Qt guard patched=" + patched + ")");
            byte[] bytes = js.getBytes(StandardCharsets.UTF_8);
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "application/javascript; charset=UTF-8");
            headers.put("Cache-Control", "no-store");
            headers.put("X-Content-Type-Options", "nosniff");
            return new WebResourceResponse(
                    "application/javascript", "UTF-8", 200, "OK", headers, new ByteArrayInputStream(bytes));
        } catch (Exception e) {
            Log.w(TAG, "fetchAndPatchSolidRuntime fallback: " + e.getMessage());
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
