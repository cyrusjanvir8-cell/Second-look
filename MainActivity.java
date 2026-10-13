package com.secondlook.app;

import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
  private volatile String insetValues = "0,0";

  @Override
  public void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    final Window w = getWindow();
    WindowCompat.setDecorFitsSystemWindows(w, false);
    w.setStatusBarColor(Color.TRANSPARENT);
    w.setNavigationBarColor(Color.TRANSPARENT);
    if (Build.VERSION.SDK_INT >= 28) {
      w.getAttributes().layoutInDisplayCutoutMode =
          WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
    }
    if (Build.VERSION.SDK_INT >= 29) {
      w.setNavigationBarContrastEnforced(false);
    }
    boolean night = (getResources().getConfiguration().uiMode
        & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    WindowInsetsControllerCompat c = WindowCompat.getInsetsController(w, w.getDecorView());
    c.setAppearanceLightStatusBars(!night);
    c.setAppearanceLightNavigationBars(!night);

    final WebView web = getBridge().getWebView();
    web.addJavascriptInterface(new Object() {
      @JavascriptInterface
      public String get() {
        return insetValues;
      }
    }, "AndroidInsets");

    ViewCompat.setOnApplyWindowInsetsListener(w.getDecorView(), (v, insets) -> {
      Insets bars = insets.getInsets(
          WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
      Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
      boolean imeOn = insets.isVisible(WindowInsetsCompat.Type.ime());
      float d = getResources().getDisplayMetrics().density;
      int bottomPx = imeOn ? 0 : bars.bottom;
      insetValues = Math.round(bars.top / d) + "," + Math.round(bottomPx / d);
      ViewGroup.LayoutParams lp = web.getLayoutParams();
      if (lp instanceof ViewGroup.MarginLayoutParams) {
        ViewGroup.MarginLayoutParams m = (ViewGroup.MarginLayoutParams) lp;
        int want = imeOn ? ime.bottom : 0;
        if (m.bottomMargin != want) {
          m.bottomMargin = want;
          web.setLayoutParams(m);
        }
      }
      web.post(() -> web.evaluateJavascript(
          "window.__applyInsets&&window.__applyInsets()", null));
      return insets;
    });
  }
}
