package com.zc.ide.ui.splash;

import android.webkit.WebView;

/**
 * Renders the official ZCode animated geometric emblem + subtle three-dot loader
 * while CoreInstaller / ZCode Host starts up.
 */
public final class SplashLoadingHtml {

    private static final String ZCODE_LOGO_SVG =
            "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"54\" height=\"46\" fill=\"none\" viewBox=\"0 0 256 218\">"
            + "<path fill=\"currentColor\" d=\"M134.4 0.130152L116.48 25.6022C113.665 29.5699 109.054 32.0019 104.064 32.0019H6.3999V0C6.3999 0.130149 134.4 0.130152 134.4 0.130152Z\">"
            + "<animate attributeName=\"opacity\" dur=\"1.5s\" repeatCount=\"indefinite\" values=\"1;0.35;1\"/>"
            + "</path>"
            + "<path fill=\"currentColor\" d=\"M256 0.130127L102.401 217.732H0L153.599 0.130127H256Z\">"
            + "<animate attributeName=\"opacity\" begin=\"0.75s\" dur=\"1.5s\" repeatCount=\"indefinite\" values=\"1;0.35;1\"/>"
            + "</path>"
            + "<path fill=\"currentColor\" d=\"M121.601 217.732L139.65 192.134C142.465 188.166 147.076 185.734 152.067 185.734H249.604V217.736H121.601V217.732Z\">"
            + "<animate attributeName=\"opacity\" dur=\"1.5s\" repeatCount=\"indefinite\" values=\"1;0.35;1\"/>"
            + "</path>"
            + "</svg>";

    private SplashLoadingHtml() {
    }

    public static String getLoadingHtml(String foregroundColor, String backgroundColor) {
        return "<!DOCTYPE html>\n"
                + "<html>\n"
                + "<head>\n"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n"
                + "<style>\n"
                + "  :root { --bg: " + backgroundColor + "; --fg: " + foregroundColor + "; }\n"
                + "  html, body {\n"
                + "    margin: 0; padding: 0; height: 100%; width: 100%;\n"
                + "    background: var(--bg); color: var(--fg);\n"
                + "    display: flex; flex-direction: column; gap: 20px;\n"
                + "    align-items: center; justify-content: center;\n"
                + "    overflow: hidden; -webkit-user-select: none;\n"
                + "  }\n"
                + "  .zc-shell {\n"
                + "    width: 92px; height: 92px; border-radius: 24px;\n"
                + "    background: linear-gradient(180deg, #000000 0%, #151718 100%);\n"
                + "    border: 1px solid rgba(255,255,255,0.1);\n"
                + "    box-shadow: 0 18px 28px rgba(0,0,0,0.28);\n"
                + "    display: flex; align-items: center; justify-content: center;\n"
                + "    color: #ffffff;\n"
                + "  }\n"
                + "  @keyframes dot-bounce {\n"
                + "    0%, 100% { transform: translateY(0); opacity: 0.4; }\n"
                + "    25% { transform: translateY(-3px); opacity: 1; }\n"
                + "    50% { transform: translateY(0); opacity: 0.4; }\n"
                + "  }\n"
                + "  .animate-dot-bounce {\n"
                + "    display: inline-block; width: 4.5px; height: 4.5px; border-radius: 50%;\n"
                + "    background-color: var(--fg);\n"
                + "    animation: dot-bounce 1.4s ease-in-out infinite;\n"
                + "  }\n"
                + "</style>\n"
                + "</head>\n"
                + "<body>\n"
                + "  <div class=\"zc-shell\">" + ZCODE_LOGO_SVG + "</div>\n"
                + "  <span style=\"display:inline-flex;align-items:center;gap:5px;height:16px;padding:0 4px;\" aria-label=\"Loading\">\n"
                + "    <span class=\"animate-dot-bounce\" style=\"animation-delay:0ms;\"></span>\n"
                + "    <span class=\"animate-dot-bounce\" style=\"animation-delay:140ms;\"></span>\n"
                + "    <span class=\"animate-dot-bounce\" style=\"animation-delay:280ms;\"></span>\n"
                + "  </span>\n"
                + "</body>\n"
                + "</html>\n";
    }

    public static void load(WebView splashView, String foregroundColor, String backgroundColor) {
        if (splashView == null) {
            return;
        }
        splashView.loadDataWithBaseURL(null, getLoadingHtml(foregroundColor, backgroundColor),
                "text/html", "utf-8", null);
    }
}
