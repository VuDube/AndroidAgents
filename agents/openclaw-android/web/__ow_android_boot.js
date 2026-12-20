/* OpenClaw for Android — WebView Compatibility Polyfills, Native Bridge & Settings Integration
 *
 * Exposes window.__OW_ANDROID_PLATFORM__ for OpenClaw Control UI on Android:
 *  - Auto-dismisses native Android splash once <openclaw-app> renders interactive DOM
 *  - Syncs OpenClaw's 11 themes (light/dark/beacon/etc.) with Android system bars & dynamic icon
 *  - Handles WebSocket background-resume recovery & visualViewport keyboard resizing
 *  - Mounts native Android ARM64 Plugins Marketplace (live GitHub sync -> ~/.openclaw/openclaw.json)
 *    and Production OTA Updates (GitHub Releases Yhoanes/openclaw-android) inside OpenClaw Settings
 *
 * Zero floating buttons, zero external popups, zero hardcoded secrets.
 */
(function () {
  "use strict";

  // 0. Idempotent WebView Compatibility Polyfills (Chromium < 120 / HarmonyOS)
  if (typeof AbortSignal !== "undefined" && typeof AbortSignal.any !== "function") {
    AbortSignal.any = function (signals) {
      var controller = new AbortController();
      var list = Array.prototype.slice.call(signals || []);
      for (var i = 0; i < list.length; i++) {
        var sig = list[i];
        if (sig && sig.aborted) {
          controller.abort(sig.reason);
          return controller.signal;
        }
      }
      for (var j = 0; j < list.length; j++) {
        (function (s) {
          if (!s || typeof s.addEventListener !== "function") return;
          s.addEventListener("abort", function () {
            if (!controller.signal.aborted) controller.abort(s.reason);
          }, { once: true });
        })(list[j]);
      }
      return controller.signal;
    };
  }

  if (typeof AbortSignal !== "undefined" && typeof AbortSignal.timeout !== "function") {
    AbortSignal.timeout = function (ms) {
      var controller = new AbortController();
      setTimeout(function () {
        try {
          controller.abort(new DOMException("The operation timed out.", "TimeoutError"));
        } catch (_) {
          controller.abort();
        }
      }, ms);
      return controller.signal;
    };
  }

  if (typeof Promise !== "undefined" && typeof Promise.withResolvers !== "function") {
    Promise.withResolvers = function () {
      var resolve, reject;
      var promise = new Promise(function (res, rej) {
        resolve = res;
        reject = rej;
      });
      return { promise: promise, resolve: resolve, reject: reject };
    };
  }

  if (typeof Object.hasOwn !== "function") {
    Object.hasOwn = function (obj, prop) {
      return Object.prototype.hasOwnProperty.call(obj, prop);
    };
  }

  if (!Array.prototype.toSorted) {
    Object.defineProperty(Array.prototype, "toSorted", {
      value: function (compareFn) {
        var copy = Array.prototype.slice.call(this);
        return compareFn !== undefined ? copy.sort(compareFn) : copy.sort();
      },
      writable: true,
      configurable: true
    });
  }

  if (!Array.prototype.toReversed) {
    Object.defineProperty(Array.prototype, "toReversed", {
      value: function () {
        return Array.prototype.slice.call(this).reverse();
      },
      writable: true,
      configurable: true
    });
  }

  if (typeof window.crypto !== "undefined" && typeof window.crypto.randomUUID !== "function"
      && typeof window.crypto.getRandomValues === "function") {
    window.crypto.randomUUID = function () {
      var buf = new Uint8Array(16);
      window.crypto.getRandomValues(buf);
      buf[6] = (buf[6] & 0x0f) | 0x40;
      buf[8] = (buf[8] & 0x3f) | 0x80;
      var hex = [];
      for (var i = 0; i < 16; i++) hex.push((buf[i] + 0x100).toString(16).slice(1));
      return hex.slice(0, 4).join("") + "-" + hex.slice(4, 6).join("") + "-"
        + hex.slice(6, 8).join("") + "-" + hex.slice(8, 10).join("") + "-" + hex.slice(10, 16).join("");
    };
  }
})();

(function () {
  "use strict";

  function getHost() {
    var h = window.Android || window.AndroidBridge || null;
    if (h && !window.AndroidBridge) {
      try { window.AndroidBridge = h; } catch (_) {}
    }
    return h;
  }

  if (window.__OW_ANDROID_BOOTED__ && getHost()) return;

  var BRIDGE_TOKEN = typeof window.__OW_BRIDGE_TOKEN__ === "string" ? window.__OW_BRIDGE_TOKEN__ : "";
  try { delete window.__OW_BRIDGE_TOKEN__; } catch (e) { window.__OW_BRIDGE_TOKEN__ = ""; }

  window.__OW_ANDROID_BOOTED__ = true;

  // 1. Mobile Touch & Viewport CSS Polish
  function injectMobileCss() {
    if (document.getElementById("ow-android-mobile-css")) return;
    var style = document.createElement("style");
    style.id = "ow-android-mobile-css";
    style.textContent = [
      "button, a, [role='button'], input, select, textarea { touch-action: manipulation; }",
      ":root { --ow-vvh: 100dvh; }",
      ".ow-android-card { margin: 16px 0; padding: 16px 18px; border-radius: 14px; border: 1px solid rgba(128,128,128,0.22); background: rgba(128,128,128,0.06); font-family: inherit; }",
      ".ow-android-card h3 { margin: 0 0 6px; font-size: 15px; font-weight: 600; display: flex; align-items: center; justify-content: space-between; gap: 8px; }",
      ".ow-android-card p.ow-sub { margin: 0 0 12px; font-size: 13px; opacity: 0.72; line-height: 1.45; }",
      ".ow-android-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 10px 0; border-top: 1px solid rgba(128,128,128,0.14); flex-wrap: wrap; }",
      ".ow-android-btn { appearance: none; border: 1px solid rgba(128,128,128,0.28); background: rgba(128,128,128,0.12); color: inherit; border-radius: 10px; padding: 7px 12px; font-size: 13px; font-weight: 500; cursor: pointer; }",
      ".ow-android-btn--primary { background: #d13c3c; border-color: #d13c3c; color: #fff; }",
      ".ow-android-btn:disabled { opacity: 0.5; cursor: default; }",
      ".ow-plugin-grid { display: grid; gap: 10px; margin-top: 10px; }",
      ".ow-plugin-item { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; padding: 10px 12px; border-radius: 10px; border: 1px solid rgba(128,128,128,0.18); background: rgba(128,128,128,0.04); }",
      ".ow-plugin-meta { min-width: 0; flex: 1; }",
      ".ow-plugin-title { font-size: 13.5px; font-weight: 600; }",
      ".ow-plugin-desc { font-size: 12px; opacity: 0.72; margin-top: 2px; line-height: 1.4; }",
      ".ow-badge { display: inline-block; font-size: 11px; padding: 2px 7px; border-radius: 999px; background: rgba(209,60,60,0.15); color: #ff6b6b; font-weight: 600; }"
    ].join("\n");
    (document.head || document.documentElement).appendChild(style);
  }

  function syncVisualViewport() {
    try {
      if (window.visualViewport && window.visualViewport.height > 100) {
        document.documentElement.style.setProperty("--ow-vvh", Math.round(window.visualViewport.height) + "px");
      }
    } catch (_) {}
  }

  if (window.visualViewport) {
    window.visualViewport.addEventListener("resize", syncVisualViewport, { passive: true });
    syncVisualViewport();
  }

  // 2. Async callback registries for native Java Host bridges
  var dirCallbacks = Object.create(null);
  var pluginCallbacks = Object.create(null);
  var updateListeners = [];
  var seq = 1;

  window.__owOnDirectoryPicked = function (cbId, path) {
    var fn = dirCallbacks[cbId];
    if (fn) {
      delete dirCallbacks[cbId];
      try { fn(path && String(path).length > 0 ? String(path) : null); } catch (_) {}
    }
  };

  window.__owOnPluginOpDone = function (cbId, resultJson) {
    var fn = pluginCallbacks[cbId];
    if (fn) {
      delete pluginCallbacks[cbId];
      try {
        var parsed = typeof resultJson === "string" ? JSON.parse(resultJson) : resultJson;
        fn(parsed);
      } catch (e) {
        fn({ ok: false, error: String(e) });
      }
    }
  };

  window.__owOnUpdaterStateChanged = function (state) {
    for (var i = 0; i < updateListeners.length; i++) {
      try { updateListeners[i](state); } catch (_) {}
    }
  };

  // 3. Theme Sync: Mirror OpenClaw Control UI theme changes to Android system bars & launcher icon
  var lastReportedVisual = "";
  function syncHostThemeFromDom() {
    var h = getHost();
    if (!h || typeof h.onVisualThemeChanged !== "function") return;
    try {
      var mode = document.documentElement.getAttribute("data-theme-resolved")
        || document.documentElement.getAttribute("data-theme-mode")
        || (window.matchMedia && window.matchMedia("(prefers-color-scheme: light)").matches ? "light" : "dark");
      var normalized = mode === "light" ? "light" : "dark";
      if (normalized !== lastReportedVisual) {
        lastReportedVisual = normalized;
        h.onVisualThemeChanged(normalized);
      }
    } catch (_) {}
  }

  // 4. First-Paint Splash Dismissal once <openclaw-app> renders live UI
  var uiReadySent = false;
  function signalUiReady() {
    if (uiReadySent) return;
    var h = getHost();
    if (!h || typeof h.onUiReady !== "function") return;
    uiReadySent = true;
    syncHostThemeFromDom();
    try { h.onUiReady(); } catch (_) {}
  }

  function watchUiMount() {
    function dismissOnNextPaint() {
      if (uiReadySent) return;
      if (typeof requestAnimationFrame === "function") {
        requestAnimationFrame(function () {
          requestAnimationFrame(signalUiReady);
        });
      } else {
        setTimeout(signalUiReady, 60);
      }
    }
    var attempts = 0;
    function check() {
      if (uiReadySent) return;
      attempts++;
      var app = document.querySelector("openclaw-app");
      var fallback = document.querySelector(".mount-fallback:not([hidden])");
      if (app || fallback || attempts >= 8) {
        dismissOnNextPaint();
        return;
      }
      setTimeout(check, 80);
    }
    if (document.readyState !== "loading") {
      check();
    } else {
      document.addEventListener("DOMContentLoaded", check, { once: true });
      setTimeout(check, 250);
    }
    setTimeout(signalUiReady, 900);
  }

  // 5. Public Android Platform Facade
  function callHostJson(methodName, args) {
    var h = getHost();
    if (!h || typeof h[methodName] !== "function") return null;
    try {
      var raw = h[methodName].apply(h, args || []);
      return typeof raw === "string" ? JSON.parse(raw) : raw;
    } catch (_) {
      return null;
    }
  }

  var platform = {
    pickDirectory: function () {
      return new Promise(function (resolve) {
        var h = getHost();
        if (!h || typeof h.pickProjectDirectoryAuth !== "function") return resolve(null);
        var id = "dir_" + (seq++);
        dirCallbacks[id] = resolve;
        try {
          h.pickProjectDirectoryAuth(BRIDGE_TOKEN, id);
        } catch (_) {
          delete dirCallbacks[id];
          resolve(null);
        }
      });
    },
    openExternal: function (url) {
      var h = getHost();
      if (h && typeof h.openUrlAuth === "function") {
        h.openUrlAuth(BRIDGE_TOKEN, String(url || ""));
      } else {
        window.open(url, "_blank", "noopener,noreferrer");
      }
    },
    onUiReady: signalUiReady,
    postNotification: function (title, body, tag) {
      var h = getHost();
      if (h && typeof h.postNotificationAuth === "function") {
        try { h.postNotificationAuth(BRIDGE_TOKEN, String(title || "OpenClaw"), String(body || ""), String(tag || "")); } catch (_) {}
      }
    },
    getConfig: function () {
      return callHostJson("getConfigAuth", [BRIDGE_TOKEN]) || {};
    },
    getUpdateState: function () {
      return Promise.resolve(callHostJson("getUpdateStateJson", []) || { type: "idle" });
    },
    checkUpdates: function () {
      var h = getHost();
      if (h && typeof h.checkForAppUpdates === "function") {
        h.checkForAppUpdates(true);
      }
      return Promise.resolve();
    },
    applyUpdate: function () {
      var h = getHost();
      if (h && typeof h.applyAppUpdateAuth === "function") {
        h.applyAppUpdateAuth(BRIDGE_TOKEN);
      }
      return Promise.resolve();
    },
    onUpdateStateChanged: function (cb) {
      if (typeof cb === "function") updateListeners.push(cb);
      return function () {
        var idx = updateListeners.indexOf(cb);
        if (idx >= 0) updateListeners.splice(idx, 1);
      };
    },
    listPlugins: function (forceRefresh) {
      return new Promise(function (resolve) {
        var h = getHost();
        if (!h) return resolve({ plugins: [], installed: {} });
        function finishWithCatalog(cat) {
          try {
            var stateRaw = typeof h.listAndroidPluginsAuth === "function"
              ? h.listAndroidPluginsAuth(BRIDGE_TOKEN) : "{}";
            var st = JSON.parse(stateRaw || "{}");
            resolve({
              plugins: Array.isArray(cat && cat.plugins) ? cat.plugins : [],
              installed: (st && st.plugins) ? st.plugins : (st || {})
            });
          } catch (_) {
            resolve({ plugins: Array.isArray(cat && cat.plugins) ? cat.plugins : [], installed: {} });
          }
        }
        try {
          if (forceRefresh && typeof h.fetchPluginsCatalogAsync === "function") {
            var cbId = "cat_" + (seq++);
            pluginCallbacks[cbId] = function (cat) { finishWithCatalog(cat || {}); };
            h.fetchPluginsCatalogAsync(BRIDGE_TOKEN, cbId, true);
            return;
          }
          var catRaw = typeof h.getPluginsCatalogJson === "function" ? h.getPluginsCatalogJson() : "{}";
          finishWithCatalog(JSON.parse(catRaw || "{}"));
        } catch (_) {
          resolve({ plugins: [], installed: {} });
        }
      });
    },
    installPlugin: function (p) {
      return new Promise(function (resolve) {
        var h = getHost();
        if (!h || typeof h.installMarketplacePluginAsync !== "function") {
          return resolve({ ok: false, error: "Bridge unavailable" });
        }
        var cbId = "plg_" + (seq++);
        pluginCallbacks[cbId] = resolve;
        var name = typeof p === "string" ? p : String(p.name || p.id || "");
        var url = typeof p === "object" && p ? String(p.archiveUrl || p.url || "") : "";
        var catId = typeof p === "object" && p ? String(p.id || name) : name;
        var mkt = typeof p === "object" && p ? String(p.marketplace || "openclaw-android") : "openclaw-android";
        var ver = typeof p === "object" && p ? String(p.version || "1.0.0") : "1.0.0";
        h.installMarketplacePluginAsync(BRIDGE_TOKEN, cbId, name, url, catId, mkt, ver);
      });
    },
    removePlugin: function (name) {
      return new Promise(function (resolve) {
        var h = getHost();
        if (!h || typeof h.uninstallMarketplacePluginAsync !== "function") {
          return resolve({ ok: false, error: "Bridge unavailable" });
        }
        var cbId = "plg_" + (seq++);
        pluginCallbacks[cbId] = resolve;
        h.uninstallMarketplacePluginAsync(BRIDGE_TOKEN, cbId, String(name || ""));
      });
    },
    restartGateway: function () {
      var h = getHost();
      if (h && typeof h.restartGatewayAuth === "function") {
        try { h.restartGatewayAuth(BRIDGE_TOKEN); } catch (_) {}
      }
    }
  };

  window.__OW_ANDROID_PLATFORM__ = platform;

  // 6. Native Settings Integration (route-aware: OTA on /settings/updates & /settings/connection,
  //    ARM64 MCP Plugins on /settings/plugins & /settings/mcp, never on /settings/model-setup)
  function isSpanishUi() {
    try {
      var lang = document.documentElement.getAttribute("lang") || navigator.language || "";
      return /^es(\b|-)/i.test(lang);
    } catch (_) {
      return false;
    }
  }

  function getAndroidSettingsMode() {
    var p = (window.location && window.location.pathname) || "/";
    if (/^\/settings\/model-setup(\/|$)/.test(p)) return null;
    if (/^\/settings\/updates(\/|$)/.test(p)) return "ota";
    if (/^\/settings\/plugins(\/|$)/.test(p)) return "plugins-top";
    if (/^\/settings\/mcp(\/|$)/.test(p) || /^\/mcp(\/|$)/.test(p)) return "plugins";
    if (/^\/settings\/(connection|gateway|general|about|android)(\/|$)/.test(p)
        || p === "/settings" || p === "/settings/") return "both";
    return null;
  }

  var latestNativeOtaState = { type: "idle" };
  function applyOtaStatusToDom(st) {
    if (st) latestNativeOtaState = st;
    syncUpstreamUpdateBadges();
    var el = document.getElementById("ow-ota-status");
    var checkBtn = document.getElementById("ow-btn-check-ota");
    var applyBtn = document.getElementById("ow-btn-apply-ota");
    if (!el || !st) return;
    var es = isSpanishUi();
    var t = st.type || "idle";
    var busy = (t === "checking for updates" || t === "downloading" || t === "available for download");
    if (checkBtn) checkBtn.disabled = busy;
    if (t === "checking for updates") {
      el.textContent = es ? "Consultando GitHub Releases..." : "Checking GitHub Releases...";
    } else if (t === "available for download") {
      el.textContent = (es ? "Nueva versión disponible: v" : "Update available: v") + (st.version || "") + (es ? " — preparando descarga..." : " — preparing download...");
    } else if (t === "downloading") {
      el.textContent = (es ? "Descargando v" : "Downloading v") + (st.version || "") + " (" + (st.progress || 0) + "%)...";
    } else if (t === "ready") {
      el.textContent = (es ? "Actualización lista: v" : "Update ready: v") + (st.version || "") + (es ? " — toca «Instalar y reiniciar»" : " — tap Restart to update");
      if (applyBtn) applyBtn.style.display = "inline-block";
    } else if (st.error || st.result === "error") {
      el.textContent = (es ? "Error al comprobar: " : "Update check failed: ") + (st.error || (es ? "sin conexión con GitHub" : "unable to reach GitHub"));
    } else if (st.result === "up-to-date" || st.lastCheckResult === "up-to-date") {
      var inst = st.installedVersion || "2026.12.1";
      el.textContent = es
        ? "Estás al día (v" + inst + ") — no hay versiones más recientes en GitHub Releases"
        : "Up to date (v" + inst + ") — no newer GitHub Release available";
    } else if (st.result || st.lastCheckResult) {
      el.textContent = st.result || st.lastCheckResult;
    } else {
      el.textContent = es ? "Verificación de firma RSA-4096 de producción activa" : "Signed RSA-4096 release verification enabled";
    }
  }
  function syncUpstreamUpdateBadges() {
    try {
      var hasNativeUpdate = latestNativeOtaState
        && (latestNativeOtaState.type === "ready" || latestNativeOtaState.type === "available for download");
      // Hide misleading desktop npm "DISPONIBLE" / "AVAILABLE" pill in the profile menu unless Android APK OTA is ready
      var nodes = document.querySelectorAll("button, a, [role='menuitem']");
      for (var i = 0; i < nodes.length; i++) {
        var el = nodes[i];
        var txt = (el.textContent || "").trim();
        if (!/(Actualizaciones|Updates)/i.test(txt)) continue;
        var spans = el.querySelectorAll("span");
        for (var j = 0; j < spans.length; j++) {
          var st = (spans[j].textContent || "").trim();
          if (/^(DISPONIBLE|AVAILABLE|UPDATE)$/i.test(st)) {
            spans[j].style.display = hasNativeUpdate ? "" : "none";
          }
        }
      }
      // On /settings/updates, hide upstream desktop/npm update cards so only the real Android OTA updater is shown
      var path = (window.location && window.location.pathname) || "/";
      var main = document.querySelector("openclaw-app main") || document.querySelector("main");
      if (/^\/settings\/updates(\/|$)/.test(path) && main) {
        var kids = main.children;
        for (var k = 0; k < kids.length; k++) {
          var child = kids[k];
          if (child.id === "ow-android-settings-root") continue;
          child.setAttribute("data-ow-hidden-npm-updater", "1");
          child.style.display = "none";
        }
      } else if (main) {
        var hidden = main.querySelectorAll("[data-ow-hidden-npm-updater='1']");
        for (var h = 0; h < hidden.length; h++) {
          hidden[h].removeAttribute("data-ow-hidden-npm-updater");
          hidden[h].style.display = "";
        }
      }
    } catch (_) {}
  }

  function renderAndroidSettingsSection(container, mode) {
    if (!container) return;
    var existing = document.getElementById("ow-android-settings-root");
    if (existing) {
      if (existing.getAttribute("data-ow-mode") === mode) return;
      if (existing.parentNode) existing.parentNode.removeChild(existing);
    }

    var es = isSpanishUi();
    var root = document.createElement("section");
    root.id = "ow-android-settings-root";
    root.setAttribute("data-ow-mode", mode);
    root.style.cssText = (mode === "plugins-top")
      ? "max-width:960px;margin:16px auto 12px;padding:0 16px;"
      : "max-width:960px;margin:20px auto 48px;padding:0 16px;";

    var cfg = platform.getConfig();
    var verLabel = "v" + (cfg.appVersion || "2026.12.1") + (cfg.devMode ? " (Dev)" : (es ? " (Producción)" : " (Production)"));

    var showOta = (mode === "ota" || mode === "both");
    var showPlugins = (mode === "plugins" || mode === "plugins-top" || mode === "both");

    // Card 1: Android Runtime & Native GitHub Releases OTA Updates
    if (showOta) {
      var otaCard = document.createElement("div");
      otaCard.className = "ow-android-card";
      otaCard.innerHTML =
        "<h3><span>" + (es ? "OpenClaw para Android — Actualizaciones OTA" : "OpenClaw for Android Host") + "</span><span class='ow-badge'>" + verLabel + "</span></h3>"
        + "<p class='ow-sub'>" + (es
            ? "Motor nativo ARM64 Node v24 + Bionic (" + (cfg.packageName || "com.ow.app") + ") · Puerto " + (cfg.enginePort || 18789) + ". En Android las actualizaciones se instalan por APK firmado desde GitHub Releases (no mediante npm de escritorio)."
            : "Standalone native ARM64 Node v24 + Bionic userspace (" + (cfg.packageName || "com.ow.app") + ") · Port " + (cfg.enginePort || 18789) + ". Android updates are delivered via RSA-4096 signed APK releases.")
        + "</p>"
        + "<div class='ow-android-row'><div><strong>" + (es ? "Actualizaciones de la app (GitHub OTA)" : "App Updates (GitHub OTA)") + "</strong><div id='ow-ota-status' style='font-size:12px;opacity:.75'>" + (es ? "Verificación de firma RSA-4096 de producción activa" : "Signed RSA-4096 release verification enabled") + "</div></div>"
        + "<div style='display:flex;gap:8px;flex-wrap:wrap'><button id='ow-btn-check-ota' class='ow-android-btn'>" + (es ? "Buscar actualizaciones" : "Check for updates") + "</button><button id='ow-btn-apply-ota' class='ow-android-btn ow-android-btn--primary' style='display:none'>" + (es ? "Instalar y reiniciar" : "Restart to update") + "</button></div></div>"
        + "<div class='ow-android-row'><div><strong>" + (es ? "Servicio Gateway local" : "Gateway Service") + "</strong><div style='font-size:12px;opacity:.75'>" + (es ? "Reinicia el Gateway local de OpenClaw tras instalar plugins MCP o cambiar canales" : "Restart local OpenClaw Gateway after changing MCP servers or channels") + "</div></div>"
        + "<button id='ow-btn-restart-gw' class='ow-android-btn'>" + (es ? "Reiniciar Gateway" : "Restart Gateway") + "</button></div>";
      root.appendChild(otaCard);
    }

    // Card 2: Native ARM64 MCP Plugins Marketplace
    if (showPlugins) {
      var plgCard = document.createElement("div");
      plgCard.className = "ow-android-card";
      plgCard.innerHTML =
        "<h3><span>" + (es ? "Catálogo de Plugins MCP ARM64 (Android)" : "Android ARM64 MCP Plugins") + "</span><div style='display:flex;gap:8px;flex-wrap:wrap'><button id='ow-btn-refresh-plg' class='ow-android-btn'>" + (es ? "Sincronizar" : "Refresh") + "</button><button id='ow-btn-restart-gw-plg' class='ow-android-btn'>" + (es ? "Reiniciar Gateway" : "Restart Gateway") + "</button></div></h3>"
        + "<p class='ow-sub'>" + (es
            ? "Servidores MCP nativos en Rust ARM64 de 1 toque. Se instalan en <code>~/.openclaw/plugins-hub/</code> y se registran automáticamente en <code>~/.openclaw/openclaw.json</code> y <code>~/.openclaw/skills/</code>."
            : "1-Tap native ARM64 Rust MCP servers installed in <code>~/.openclaw/plugins-hub/</code> and synced into <code>~/.openclaw/openclaw.json</code> and <code>~/.openclaw/skills/</code>.")
        + "</p>"
        + "<div id='ow-plugin-list' class='ow-plugin-grid'><div style='font-size:13px;opacity:.7'>" + (es ? "Cargando catálogo ARM64..." : "Loading catalog...") + "</div></div>";
      root.appendChild(plgCard);
    }

    if ((mode === "ota" || mode === "plugins-top") && container.firstChild) {
      container.insertBefore(root, container.firstChild);
    } else {
      container.appendChild(root);
    }

    if (showOta) {
      platform.getUpdateState().then(applyOtaStatusToDom);
      var checkBtn = document.getElementById("ow-btn-check-ota");
      if (checkBtn) checkBtn.addEventListener("click", function () { platform.checkUpdates(); });
      var applyBtn = document.getElementById("ow-btn-apply-ota");
      if (applyBtn) applyBtn.addEventListener("click", function () { platform.applyUpdate(); });
      var restartBtn = document.getElementById("ow-btn-restart-gw");
      if (restartBtn) restartBtn.addEventListener("click", function () { platform.restartGateway(); });
    }

    function loadPlugins(force) {
      var listEl = document.getElementById("ow-plugin-list");
      if (!listEl) return;
      listEl.innerHTML = "<div style='font-size:13px;opacity:.7'>" + (es ? "Sincronizando catálogo ARM64..." : "Syncing ARM64 catalog...") + "</div>";
      platform.listPlugins(force).then(function (data) {
        listEl.innerHTML = "";
        if (!data.plugins || !data.plugins.length) {
          listEl.innerHTML = "<div style='font-size:13px;opacity:.7'>" + (es ? "No hay plugins en el catálogo." : "No plugins in catalog.") + "</div>";
          return;
        }
        data.plugins.forEach(function (p) {
          var id = p.name || p.id || "";
          var isInst = Boolean(data.installed && data.installed[id]);
          var row = document.createElement("div");
          row.className = "ow-plugin-item";
          var meta = document.createElement("div");
          meta.className = "ow-plugin-meta";
          var title = document.createElement("div");
          title.className = "ow-plugin-title";
          var cleanTitle = String(p.displayName || p.title || id).replace(/^AGY\s+/i, "").trim();
          title.textContent = cleanTitle + (p.version ? " v" + p.version : "");
          var desc = document.createElement("div");
          desc.className = "ow-plugin-desc";
          desc.textContent = (es && p.descriptionEs) ? p.descriptionEs : (p.description || "");
          meta.appendChild(title);
          meta.appendChild(desc);

          var btn = document.createElement("button");
          btn.className = "ow-android-btn" + (isInst ? "" : " ow-android-btn--primary");
          btn.textContent = isInst ? (es ? "Quitar" : "Remove") : (es ? "Instalar" : "Install");
          btn.addEventListener("click", function () {
            btn.disabled = true;
            btn.textContent = isInst ? (es ? "Quitando..." : "Removing...") : (es ? "Instalando..." : "Installing...");
            var op = isInst ? platform.removePlugin(id) : platform.installPlugin(p);
            op.then(function () { loadPlugins(false); });
          });

          row.appendChild(meta);
          row.appendChild(btn);
          listEl.appendChild(row);
        });
      });
    }

    if (showPlugins) {
      var refBtn = document.getElementById("ow-btn-refresh-plg");
      if (refBtn) refBtn.addEventListener("click", function () { loadPlugins(true); });
      var restartPlgBtn = document.getElementById("ow-btn-restart-gw-plg");
      if (restartPlgBtn) restartPlgBtn.addEventListener("click", function () { platform.restartGateway(); });
      loadPlugins(false);
    }
  }

  function tryMountSettingsCard() {
    var mode = getAndroidSettingsMode();
    var existing = document.getElementById("ow-android-settings-root");
    syncUpstreamUpdateBadges();
    if (!mode) {
      if (existing && existing.parentNode) existing.parentNode.removeChild(existing);
      return;
    }
    if (existing && existing.getAttribute("data-ow-mode") === mode) return;
    var main = document.querySelector("openclaw-app main") || document.querySelector("main");
    if (main) {
      renderAndroidSettingsSection(main, mode);
      syncUpstreamUpdateBadges();
    }
  }

  function hookSpaNavigation() {
    if (window.__OW_HISTORY_HOOKED__) return;
    window.__OW_HISTORY_HOOKED__ = true;
    try {
      var origPush = history.pushState;
      var origReplace = history.replaceState;
      history.pushState = function () {
        var r = origPush.apply(this, arguments);
        setTimeout(tryMountSettingsCard, 60);
        return r;
      };
      history.replaceState = function () {
        var r = origReplace.apply(this, arguments);
        setTimeout(tryMountSettingsCard, 60);
        return r;
      };
    } catch (_) {}
  }

  // 7. ServiceWorker Cleanup, SolidJS Diagnostics & Stuck OAuth/Wizard Modal Recovery
  function purgeStaleServiceWorkers() {
    try {
      if (navigator.serviceWorker && typeof navigator.serviceWorker.getRegistrations === "function") {
        var hadController = Boolean(navigator.serviceWorker.controller);
        navigator.serviceWorker.getRegistrations().then(function (regs) {
          var tasks = [];
          for (var i = 0; i < regs.length; i++) {
            try { tasks.push(regs[i].unregister()); } catch (_) {}
          }
          if (window.caches && typeof window.caches.keys === "function") {
            tasks.push(window.caches.keys().then(function (keys) {
              return Promise.all(keys.map(function (k) { return window.caches.delete(k); }));
            }).catch(function () {}));
          }
          if (hadController && !sessionStorage.getItem("__ow_sw_purged_v1")) {
            Promise.all(tasks).finally(function () {
              try { sessionStorage.setItem("__ow_sw_purged_v1", "1"); } catch (_) {}
              try { window.location.reload(); } catch (_) {}
            });
          }
        }).catch(function () {});
      }
    } catch (_) {}
  }

  var solidRuntimeCrashed = false;
  function installModalRecoveryGuard() {
    if (window.__OW_MODAL_GUARD__) return;
    window.__OW_MODAL_GUARD__ = true;

    function recordRuntimeError(kind, err, msg, src) {
      try {
        var text = String(msg || (err && err.message) || err || "");
        var stack = (err && err.stack) ? String(err.stack) : "";
        var srcStr = String(src || "");
        if (/solid-runtime|Maximum call stack|REACTIVITY_HALTED/i.test(text + "\n" + stack + "\n" + srcStr)) {
          solidRuntimeCrashed = true;
        }
        if (stack) {
          console.error("[OW_ERR:" + kind + "] " + text + "\n" + stack.split("\n").slice(0, 12).join("\n"));
        }
      } catch (_) {}
    }

    window.addEventListener("error", function (ev) {
      recordRuntimeError("error", ev && ev.error, ev && ev.message, ev && ev.filename);
    });
    window.addEventListener("unhandledrejection", function (ev) {
      var reason = ev && ev.reason;
      recordRuntimeError("rejection", reason, reason && reason.message ? reason.message : String(reason || ""), "");
    });

    function isModalCurrentlyOpen(modal) {
      if (!modal || !modal.isConnected) return false;
      var sr = modal.shadowRoot;
      var dlg = sr ? sr.querySelector("dialog[open]") : null;
      return Boolean(dlg || modal.open || modal.hasAttribute("open"));
    }

    function forceCloseStuckModal(modal) {
      try {
        var sr = modal && modal.shadowRoot;
        var dlg = sr ? sr.querySelector("dialog[open]") : null;
        if (dlg && typeof dlg.close === "function") dlg.close();
        if (modal) {
          modal.open = false;
          modal.removeAttribute("open");
        }
      } catch (_) {}
      if (solidRuntimeCrashed) {
        // Fallback if SolidJS runtime itself halted: reload cleanly while preserving saved credentials.
        setTimeout(function () {
          try { window.location.reload(); } catch (_) {}
        }, 60);
      } else if (modal && modal.parentNode) {
        try { modal.style.display = "none"; } catch (_) {}
      }
    }

    function scheduleCloseCheck(modal) {
      if (!modal) return;
      setTimeout(function () {
        if (isModalCurrentlyOpen(modal)) {
          forceCloseStuckModal(modal);
        }
      }, 300);
    }

    document.addEventListener("click", function (ev) {
      try {
        var target = ev.target;
        var btn = target && target.closest ? target.closest("button") : null;
        if (!btn) return;
        var modal = btn.closest ? btn.closest("openclaw-modal-dialog") : null;
        if (!modal) return;
        var isDoneModal = Boolean(modal.querySelector(".model-setup-wizard--done"));
        var label = ((btn.textContent || "") + " " + (btn.getAttribute("aria-label") || "")).trim();
        var isCloseBtn = btn.classList.contains("oc-dialog__close")
          || btn.classList.contains("model-setup-wizard__close")
          || /^(cerrar|close|cancelar|cancel|listo|done)$/i.test(label);
        if (!isCloseBtn && !solidRuntimeCrashed) return;
        if (!isDoneModal && !solidRuntimeCrashed) return;
        scheduleCloseCheck(modal);
      } catch (_) {}
    }, true);

    document.addEventListener("modal-cancel", function (ev) {
      try {
        var modal = ev.target && ev.target.closest ? ev.target.closest("openclaw-modal-dialog") : null;
        if (modal && (solidRuntimeCrashed || modal.querySelector(".model-setup-wizard--done"))) {
          scheduleCloseCheck(modal);
        }
      } catch (_) {}
    }, true);
  }

  // 8. Observers for Theme, SPA navigation & Background Resume
  function init() {
    purgeStaleServiceWorkers();
    injectMobileCss();
    watchUiMount();
    hookSpaNavigation();
    installModalRecoveryGuard();

    platform.getUpdateState().then(applyOtaStatusToDom);
    platform.onUpdateStateChanged(applyOtaStatusToDom);

    try {
      var mo = new MutationObserver(function () {
        syncHostThemeFromDom();
        tryMountSettingsCard();
      });
      mo.observe(document.documentElement, { attributes: true, attributeFilter: ["data-theme", "data-theme-mode", "data-theme-resolved"] });
      if (document.body) {
        mo.observe(document.body, { childList: true, subtree: true });
      }
    } catch (_) {}

    window.addEventListener("popstate", function () { setTimeout(tryMountSettingsCard, 80); });
    document.addEventListener("visibilitychange", function () {
      if (!document.hidden) {
        syncHostThemeFromDom();
        window.dispatchEvent(new Event("ow:host-resume"));
      }
    });
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init, { once: true });
  } else {
    init();
  }
})();
