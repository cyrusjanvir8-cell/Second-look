package com.secondlook.app;

import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Display;
import android.view.View;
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
  private volatile int refreshHz = 60;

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
    applyBarAppearance();

    final WebView web = getBridge().getWebView();
    web.setOverScrollMode(View.OVER_SCROLL_NEVER);
    web.addJavascriptInterface(new Object() {
      @JavascriptInterface
      public String get() {
        return insetValues;
      }
    }, "AndroidInsets");
    web.addJavascriptInterface(new Object() {
      @JavascriptInterface
      public int hz() {
        return refreshHz;
      }
    }, "AndroidDisplay");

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

    requestHighRefreshRate();
  }

  // Many phones hold third-party apps at 60 Hz unless the app asks for a faster
  // display mode. Pick the highest refresh rate the panel offers at its current
  // resolution (120 Hz on most modern phones) and request it for this window.
  private void requestHighRefreshRate() {
    try {
      Display display = getWindowManager().getDefaultDisplay();
      if (display == null) return;
      float best = display.getRefreshRate();
      WindowManager.LayoutParams lp = getWindow().getAttributes();
      if (Build.VERSION.SDK_INT >= 23) {
        Display.Mode current = display.getMode();
        Display.Mode pick = current;
        for (Display.Mode m : display.getSupportedModes()) {
          if (m.getPhysicalWidth() == current.getPhysicalWidth()
              && m.getPhysicalHeight() == current.getPhysicalHeight()
              && m.getRefreshRate() > pick.getRefreshRate() + 0.5f) {
            pick = m;
          }
        }
        lp.preferredDisplayModeId = pick.getModeId();
        best = pick.getRefreshRate();
      }
      lp.preferredRefreshRate = best;
      getWindow().setAttributes(lp);
      refreshHz = Math.round(best);
    } catch (Throwable ignored) {
      // Keep the system default if the display can't be queried.
    }
  }

  private void applyBarAppearance() {
    Window w = getWindow();
    boolean night = (getResources().getConfiguration().uiMode
        & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    WindowInsetsControllerCompat c = WindowCompat.getInsetsController(w, w.getDecorView());
    c.setAppearanceLightStatusBars(!night);
    c.setAppearanceLightNavigationBars(!night);
  }

  @Override
  public void onResume() {
    super.onResume();
    requestHighRefreshRate();
  }

  @Override
  public void onWindowFocusChanged(boolean hasFocus) {
    super.onWindowFocusChanged(hasFocus);
    if (hasFocus) requestHighRefreshRate();
  }

  // Switching light/dark while the app is open used to leave the status and
  // navigation bar icons the wrong colour until the next launch.
  @Override
  public void onConfigurationChanged(Configuration newConfig) {
    super.onConfigurationChanged(newConfig);
    applyBarAppearance();
  }
}
