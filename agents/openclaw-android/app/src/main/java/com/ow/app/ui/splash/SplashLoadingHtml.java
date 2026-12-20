package com.ow.app.ui.splash;

import android.webkit.WebView;

/**
 * Renders the official OpenClaw animated lobster mascot + subtle three-dot loader
 * while CoreInstaller / OpenClaw Gateway starts up.
 */
public final class SplashLoadingHtml {

    private static final String OPENCLAW_LOGO_SVG =
            "<svg viewBox=\"0 0 120 120\" width=\"64\" height=\"64\" fill=\"none\" xmlns=\"http://www.w3.org/2000/svg\">"
            + "<defs>"
            + "<linearGradient id=\"lobster-gradient\" x1=\"0%\" y1=\"0%\" x2=\"100%\" y2=\"100%\">"
            + "<stop offset=\"0%\" stop-color=\"#ff4d4d\"/>"
            + "<stop offset=\"100%\" stop-color=\"#991b1b\"/>"
            + "</linearGradient>"
            + "</defs>"
            + "<g>"
            + "<animateTransform attributeName=\"transform\" type=\"translate\" additive=\"sum\""
            + " values=\"0 0; 0 -5; 0 0\" keyTimes=\"0; 0.5; 1\" dur=\"4s\" repeatCount=\"indefinite\""
            + " calcMode=\"spline\" keySplines=\"0.42 0 0.58 1; 0.42 0 0.58 1\"/>"
            + "<path d=\"M60 10 C30 10 15 35 15 55 C15 75 30 95 45 100 L45 110 L55 110 L55 100 C55 100 60 102 65 100 L65 110 L75 110 L75 100 C90 95 105 75 105 55 C105 35 90 10 60 10Z\" fill=\"url(#lobster-gradient)\"/>"
            + "<path d=\"M20 45 C5 40 0 50 5 60 C10 70 20 65 25 55 C28 48 25 45 20 45Z\" fill=\"url(#lobster-gradient)\">"
            + "<animateTransform attributeName=\"transform\" type=\"rotate\""
            + " values=\"0 26 53; 0 26 53; -8 26 53; 0 26 53; 0 26 53\" keyTimes=\"0; 0.85; 0.9; 0.95; 1\""
            + " dur=\"4s\" repeatCount=\"indefinite\""
            + " calcMode=\"spline\" keySplines=\"0.42 0 0.58 1; 0.42 0 0.58 1; 0.42 0 0.58 1; 0.42 0 0.58 1\"/>"
            + "</path>"
            + "<path d=\"M100 45 C115 40 120 50 115 60 C110 70 100 65 95 55 C92 48 95 45 100 45Z\" fill=\"url(#lobster-gradient)\">"
            + "<animateTransform attributeName=\"transform\" type=\"rotate\""
            + " values=\"0 94 53; 0 94 53; -8 94 53; 0 94 53; 0 94 53\" keyTimes=\"0; 0.85; 0.9; 0.95; 1\""
            + " dur=\"4s\" begin=\"0.2s\" repeatCount=\"indefinite\""
            + " calcMode=\"spline\" keySplines=\"0.42 0 0.58 1; 0.42 0 0.58 1; 0.42 0 0.58 1; 0.42 0 0.58 1\"/>"
            + "</path>"
            + "<path d=\"M45 15 Q35 5 30 8\" stroke=\"#ff4d4d\" stroke-width=\"3\" stroke-linecap=\"round\">"
            + "<animateTransform attributeName=\"transform\" type=\"rotate\""
            + " values=\"0 37.5 11; -3 37.5 11; 3 37.5 11; 0 37.5 11\" keyTimes=\"0; 0.25; 0.75; 1\""
            + " dur=\"2s\" repeatCount=\"indefinite\""
            + " calcMode=\"spline\" keySplines=\"0.42 0 0.58 1; 0.42 0 0.58 1; 0.42 0 0.58 1\"/>"
            + "</path>"
            + "<path d=\"M75 15 Q85 5 90 8\" stroke=\"#ff4d4d\" stroke-width=\"3\" stroke-linecap=\"round\">"
            + "<animateTransform attributeName=\"transform\" type=\"rotate\""
            + " values=\"0 82.5 11; -3 82.5 11; 3 82.5 11; 0 82.5 11\" keyTimes=\"0; 0.25; 0.75; 1\""
            + " dur=\"2s\" repeatCount=\"indefinite\""
            + " calcMode=\"spline\" keySplines=\"0.42 0 0.58 1; 0.42 0 0.58 1; 0.42 0 0.58 1\"/>"
            + "</path>"
            + "<circle cx=\"45\" cy=\"35\" r=\"6\" fill=\"#050810\"/>"
            + "<circle cx=\"75\" cy=\"35\" r=\"6\" fill=\"#050810\"/>"
            + "<circle cx=\"46\" cy=\"34\" r=\"2.5\" fill=\"#00e5cc\">"
            + "<animate attributeName=\"opacity\" values=\"1; 1; 0.3; 1\" keyTimes=\"0; 0.9; 0.95; 1\" dur=\"3s\" repeatCount=\"indefinite\"/>"
            + "</circle>"
            + "<circle cx=\"76\" cy=\"34\" r=\"2.5\" fill=\"#00e5cc\">"
            + "<animate attributeName=\"opacity\" values=\"1; 1; 0.3; 1\" keyTimes=\"0; 0.9; 0.95; 1\" dur=\"3s\" repeatCount=\"indefinite\"/>"
            + "</circle>"
            + "</g>"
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
                + "    font-family: system-ui, -apple-system, sans-serif;\n"
                + "  }\n"
                + "  .ow-shell {\n"
                + "    width: 96px; height: 96px; border-radius: 26px;\n"
                + "    background: radial-gradient(circle at 30% 20%, #1d212b 0%, #0e1015 100%);\n"
                + "    border: 1px solid rgba(255,77,77,0.22);\n"
                + "    box-shadow: 0 18px 34px rgba(0,0,0,0.34), 0 0 24px rgba(255,77,77,0.12);\n"
                + "    display: flex; align-items: center; justify-content: center;\n"
                + "  }\n"
                + "  .ow-brand {\n"
                + "    font-size: 16px; font-weight: 600; letter-spacing: -0.01em; opacity: 0.9;\n"
                + "  }\n"
                + "  @keyframes dot-bounce {\n"
                + "    0%, 100% { transform: translateY(0); opacity: 0.35; }\n"
                + "    25% { transform: translateY(-3px); opacity: 1; }\n"
                + "    50% { transform: translateY(0); opacity: 0.35; }\n"
                + "  }\n"
                + "  .animate-dot-bounce {\n"
                + "    display: inline-block; width: 5px; height: 5px; border-radius: 50%;\n"
                + "    background-color: #ff4d4d;\n"
                + "    animation: dot-bounce 1.4s ease-in-out infinite;\n"
                + "  }\n"
                + "</style>\n"
                + "</head>\n"
                + "<body>\n"
                + "  <div class=\"ow-shell\">" + OPENCLAW_LOGO_SVG + "</div>\n"
                + "  <div class=\"ow-brand\">OpenClaw</div>\n"
                + "  <span style=\"display:inline-flex;align-items:center;gap:6px;height:16px;padding:0 4px;\" aria-label=\"Loading\">\n"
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
