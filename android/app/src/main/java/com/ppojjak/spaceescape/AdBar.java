package com.ppojjak.spaceescape;

import android.app.Activity;
import android.graphics.Insets;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.MobileAds;

/**
 * 화면 맨 아래 배너 광고 (구글 AdMob).
 * 앱 화면(WebView)과 광고를 위아래로 나눠서, 광고가 앱 내용을 덮지 않아요.
 *
 * showWhen: 광고를 보여도 되는 화면인지 앱 화면에 물어보는 자바스크립트 한 줄.
 *           이 값이 참일 때만 광고가 보여요(예: 게임 플레이 중에는 거짓).
 * 글자를 입력하느라 키보드가 올라온 동안에도 숨겨요.
 */
public final class AdBar extends FrameLayout {
    /** 구글이 주는 테스트 배너. ▶로 실행할 때 써서, 내 광고를 내가 누르는 사고를 막아요. */
    private static final String TEST_UNIT = "ca-app-pub-3940256099942544/9214589741";
    private static final long CHECK_MS = 250;
    /** 광고가 막 나타났을 때 실수로 누르지 않게 잠깐 터치를 막는 시간 */
    private static final long GUARD_MS = 800;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private WebView web;
    private final String script;
    private final int gap;
    private AdView adView;
    private boolean sdkReady, loaded, running;
    private long shownAt;
    private int navBar;

    private AdBar(Activity activity, WebView web, String unitId, String showWhen, int background) {
        super(activity);
        this.web = web;
        this.script = "(function(){try{return !!(" + showWhen + ")}catch(e){return false}})()";
        this.gap = Math.round(8 * getResources().getDisplayMetrics().density);
        setBackgroundColor(background);
        setVisibility(GONE);

        AdSize size = bannerSize(activity);
        setPadding(0, gap, 0, 0);
        setMinimumHeight(size.getHeightInPixels(activity) + gap);
        adView = new AdView(activity);
        adView.setAdUnitId(BuildConfig.DEBUG ? TEST_UNIT : unitId);
        adView.setAdSize(size);
        addView(adView, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL | Gravity.TOP));

        // 광고 준비는 앱 시작을 막지 않게 뒤에서 해요
        new Thread(() -> MobileAds.initialize(activity, status -> handler.post(() -> {
            sdkReady = true;
            loadIfNeeded();
        }))).start();
    }

    /**
     * content(앱 화면) 자리에 [앱 화면 / 광고]를 위아래로 쌓은 칸을 넣고, 그 칸을 돌려줘요.
     * content가 이미 화면에 붙어 있으면 그 자리에 바꿔 끼워요.
     *
     * @param edgeToEdge 앱 화면이 내비게이션 바 밑까지 그려지는 앱이면 true
     */
    public static AdBar attach(Activity activity, View content, WebView web, String unitId,
                               String showWhen, int background, boolean edgeToEdge) {
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        ViewGroup parent = (ViewGroup) content.getParent();
        if (parent != null) {
            int at = parent.indexOfChild(content);
            ViewGroup.LayoutParams lp = content.getLayoutParams();
            parent.removeView(content);
            parent.addView(column, at, lp);
        }
        column.addView(content, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        AdBar bar = new AdBar(activity, web, unitId, showWhen, background);
        column.addView(bar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        if (edgeToEdge && Build.VERSION.SDK_INT >= 30) {
            column.setOnApplyWindowInsetsListener((v, insets) -> {
                int types = WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout();
                Insets bars = insets.getInsets(types);
                bar.setNavBar(bars.bottom);
                if (bar.getVisibility() != VISIBLE) return v.onApplyWindowInsets(insets);
                // 광고가 내비게이션 바 자리까지 맡으니, 앱 화면에는 아래 여백이 없다고 알려 줘요
                return new WindowInsets.Builder(insets)
                        .setInsets(WindowInsets.Type.systemBars(), Insets.of(bars.left, bars.top, bars.right, 0))
                        .setInsets(WindowInsets.Type.displayCutout(), Insets.of(bars.left, bars.top, bars.right, 0))
                        .build();
            });
        }
        return bar;
    }

    /** 이미 있는 세로 칸(LinearLayout) 맨 아래에 광고만 붙여요. */
    public static AdBar below(Activity activity, LinearLayout column, WebView web, String unitId,
                              String showWhen, int background) {
        AdBar bar = new AdBar(activity, web, unitId, showWhen, background);
        column.addView(bar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        return bar;
    }

    /** WebView를 새로 만들었을 때 알려 줘요(없으면 null). */
    public void setWeb(WebView web) {
        this.web = web;
    }

    /** setContentView에 넣을 칸 */
    public View column() {
        return (View) getParent();
    }

    /** 태블릿을 돌려도 그대로 쓸 수 있게 짧은 변에 맞춰요 */
    @SuppressWarnings("deprecation")
    static AdSize bannerSize(Activity a) {
        return AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(a,
                a.getResources().getConfiguration().smallestScreenWidthDp);
    }

    private void setNavBar(int bottom) {
        if (navBar == bottom) return;
        navBar = bottom;
        setPadding(0, gap, 0, navBar);
        setMinimumHeight(bannerSize((Activity) getContext()).getHeightInPixels(getContext()) + gap + navBar);
    }

    private final Runnable check = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            if (web == null) show(false);
            else web.evaluateJavascript(script, value -> {
                if (running) show("true".equals(value) && !keyboardOpen());
            });
            handler.postDelayed(this, CHECK_MS);
        }
    };

    private boolean keyboardOpen() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsets i = getRootWindowInsets();
            return i != null && i.isVisible(WindowInsets.Type.ime());
        }
        android.graphics.Rect r = new android.graphics.Rect();
        View root = getRootView();
        root.getWindowVisibleDisplayFrame(r);
        return r.height() > 0 && r.height() < root.getHeight() * 0.75f;
    }

    private void show(boolean on) {
        if (on == (getVisibility() == VISIBLE)) return;
        setVisibility(on ? VISIBLE : GONE);
        if (on) shownAt = SystemClock.uptimeMillis();
        if (adView != null) {
            if (on) adView.resume();
            else adView.pause();
        }
        ((View) getParent()).requestApplyInsets();
        loadIfNeeded();
    }

    private void loadIfNeeded() {
        if (loaded || !sdkReady || adView == null || getVisibility() != VISIBLE) return;
        loaded = true;
        adView.loadAd(new AdRequest.Builder().build());
    }

    private boolean guarding() {
        return SystemClock.uptimeMillis() - shownAt < GUARD_MS;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        return guarding();
    }

    @Override
    @SuppressWarnings("ClickableViewAccessibility")
    public boolean onTouchEvent(MotionEvent e) {
        return true;
    }

    public void resume() {
        if (running) return;
        running = true;
        if (adView != null && getVisibility() == VISIBLE) adView.resume();
        handler.post(check);
    }

    public void pause() {
        running = false;
        handler.removeCallbacks(check);
        if (adView != null) adView.pause();
    }

    public void destroy() {
        pause();
        if (adView != null) {
            adView.destroy();
            adView = null;
        }
    }
}
