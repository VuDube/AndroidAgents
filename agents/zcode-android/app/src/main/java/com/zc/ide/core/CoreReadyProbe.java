package com.zc.ide.core;

import android.util.Base64;
import android.util.Log;

import com.zc.ide.util.IoUtil;
import com.zc.ide.util.ProcessUtils;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Exchanges ZCode's loopback launch URL (`/?token=...`) for its `zcode_lite_token`
 * HttpOnly session cookie, verifies `/api/server-info`, and pre-fetches `GET /` HTML.
 */
public final class CoreReadyProbe {

    private static final String TAG = "CoreReadyProbe";
    public static final long READY_TIMEOUT_MS = 60_000L;

    private CoreReadyProbe() {
    }

    public static String basicAuthHeader(String password) {
        String raw = "zcode:" + (password != null ? password : "");
        return "Basic " + Base64.encodeToString(raw.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
    }

    public static boolean probeOnce(int port, String csrf) {
        String launchUrl = CoreRuntimeState.launchUrl;
        if (launchUrl == null || launchUrl.isEmpty()) {
            synchronized (CoreRuntimeState.LAUNCH_URL_LOCK) {
                launchUrl = CoreRuntimeState.launchUrl;
                if (launchUrl == null || launchUrl.isEmpty()) {
                    try {
                        CoreRuntimeState.LAUNCH_URL_LOCK.wait(120);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return false;
                    }
                    launchUrl = CoreRuntimeState.launchUrl;
                }
            }
            if (launchUrl == null || launchUrl.isEmpty()) {
                // Fallback probe directly using csrf token if ready line hasn't flushed yet
                try {
                    String tok = csrf != null ? URLEncoder.encode(csrf, "UTF-8") : "";
                    launchUrl = "http://127.0.0.1:" + port + (tok.isEmpty() ? "/" : "/?token=" + tok);
                } catch (Exception ignored) {
                    return false;
                }
            }
        }

        // Step 1: Exchange launch token -> HttpOnly zcode_lite_token Set-Cookie and capture root HTML
        if (CoreRuntimeState.sessionCookieHeader == null) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(launchUrl).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(1500);
                conn.setReadTimeout(2500);
                conn.setRequestProperty("Accept", "text/html,application/xhtml+xml");
                int status = conn.getResponseCode();
                if (status == 200 || status == 302 || status == 303) {
                    String setCookie = extractAuthSetCookie(conn.getHeaderFields());
                    if (setCookie != null && !setCookie.isEmpty()) {
                        CoreRuntimeState.sessionSetCookieRaw = setCookie;
                        int semi = setCookie.indexOf(';');
                        CoreRuntimeState.sessionCookieHeader = semi > 0
                                ? setCookie.substring(0, semi).trim()
                                : setCookie.trim();
                    }
                    if (status == 200) {
                        String ct = conn.getContentType();
                        if (ct != null && ct.toLowerCase().contains("text/html")) {
                            try (InputStream in = conn.getInputStream()) {
                                String html = IoUtil.readAll(in, "UTF-8");
                                if (html != null && !html.isEmpty()) {
                                    CoreRuntimeState.setCachedInitialHtml(html);
                                }
                            } catch (Exception ignored) {
                            }
                        }
                    }
                }
            } catch (Exception e) {
                Log.d(TAG, "token exchange retry: " + e.getMessage());
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }

        // Step 2: Verify authenticated /api/server-info returns 200 OK
        String cookieHdr = CoreRuntimeState.sessionCookieHeader;
        if (cookieHdr != null && !cookieHdr.isEmpty()) {
            HttpURLConnection apiConn = null;
            try {
                apiConn = (HttpURLConnection) new URL("http://127.0.0.1:" + port + "/api/server-info").openConnection();
                apiConn.setInstanceFollowRedirects(false);
                apiConn.setRequestMethod("GET");
                apiConn.setConnectTimeout(1500);
                apiConn.setReadTimeout(2500);
                apiConn.setRequestProperty("Cookie", cookieHdr);
                apiConn.setRequestProperty("Accept", "application/json");
                if (apiConn.getResponseCode() == 200) {
                    return true;
                }
            } catch (Exception ignored) {
            } finally {
                if (apiConn != null) {
                    apiConn.disconnect();
                }
            }
        }

        ProcessUtils.sleep(50);
        return false;
    }

    private static String extractAuthSetCookie(Map<String, List<String>> headers) {
        if (headers == null) return null;
        for (Map.Entry<String, List<String>> e : headers.entrySet()) {
            if (e.getKey() != null && "set-cookie".equalsIgnoreCase(e.getKey()) && e.getValue() != null) {
                for (String c : e.getValue()) {
                    if (c != null && c.startsWith("zcode_lite_token=")) {
                        return c;
                    }
                }
                if (!e.getValue().isEmpty()) {
                    return e.getValue().get(0);
                }
            }
        }
        return null;
    }

    public static void warmDefaultWorkspace(int port, String password, File workspaceDir) {
        if (workspaceDir != null && !workspaceDir.isDirectory()) {
            workspaceDir.mkdirs();
        }
    }

    public static String mintSessionToken(int port, String password) {
        return CoreRuntimeState.sessionCookieHeader != null ? CoreRuntimeState.sessionCookieHeader : password;
    }
}
