package com.taile.knot;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** A request-owned overlay: closing one request cannot hide another request's spinner. */
final class LoadingIndicator {
    private final FrameLayout overlay;
    private LoadingIndicator(Activity activity) {
        int dp = (int) (24 * activity.getResources().getDisplayMetrics().density);
        overlay = new FrameLayout(activity);
        overlay.setBackgroundColor(0x99FDEBED);
        overlay.setClickable(true);
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        ProgressBar spinner = new ProgressBar(activity);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(Color.rgb(241,111,128)));
        spinner.setContentDescription("Đang tải dữ liệu");
        content.addView(spinner, new LinearLayout.LayoutParams(dp * 2, dp * 2));
        TextView label = new TextView(activity);
        label.setText("Đang xử lý…");
        label.setPadding(0, dp / 2, 0, 0);
        label.setTextColor(Color.DKGRAY);
        content.addView(label);
        overlay.addView(content, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        ((ViewGroup) activity.findViewById(android.R.id.content)).addView(overlay,
                new ViewGroup.LayoutParams(-1, -1));
    }
    static LoadingIndicator show(Activity activity) { return new LoadingIndicator(activity); }
    void hide() {
        if (overlay.getParent() instanceof ViewGroup) ((ViewGroup) overlay.getParent()).removeView(overlay);
    }
}
