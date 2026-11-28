package com.splav.tv;

import android.animation.ObjectAnimator;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.util.Random;

/**
 * Сплав как системная заставка («фоновый режим») телевизора или проектора.
 * Выбирается в настройках устройства: Экран → Заставка → Сплав.
 * Показывает обложку играющего трека, название и часы; картинка медленно плывёт, чтобы экран не выгорал.
 * Нажатие любой кнопки пульта возвращает туда, где вы были.
 */
public class SplavDream extends DreamService {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private LinearLayout box;
    private ImageView cover;
    private TextView title, artist, hint;
    private GradientDrawable bg;
    private Object lastCover;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);   // любая кнопка закрывает заставку
        setFullscreen(true);
        setScreenBright(true);

        FrameLayout root = new FrameLayout(this);
        bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] { Color.parseColor("#2A0A10"), Color.parseColor("#030304") });
        root.setBackground(bg);

        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);

        cover = new ImageView(this);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackgroundColor(Color.parseColor("#17171C"));
        cover.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(22)); }
        });
        cover.setClipToOutline(true);
        box.addView(cover, new LinearLayout.LayoutParams(dp(260), dp(260)));

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setPadding(dp(44), 0, 0, 0);

        TextClock clock = new TextClock(this);
        clock.setFormat24Hour("H:mm"); clock.setFormat12Hour("h:mm");
        clock.setTextColor(Color.argb(220, 236, 235, 238));
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 64);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        text.addView(clock);

        title = label(30, Typeface.BOLD, Color.parseColor("#ECEBEE"));
        title.setMaxLines(2); title.setPadding(0, dp(18), 0, 0);
        text.addView(title);
        artist = label(19, Typeface.NORMAL, Color.argb(160, 236, 235, 238));
        artist.setPadding(0, dp(6), 0, 0);
        text.addView(artist);
        hint = label(14, Typeface.NORMAL, Color.argb(110, 236, 235, 238));
        hint.setPadding(0, dp(22), 0, 0);
        text.addView(hint);

        box.addView(text, new LinearLayout.LayoutParams(dp(520), ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        root.addView(box, lp);
        setContentView(root);
    }

    private TextView label(int sp, int style, int color) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(Typeface.create("sans-serif", style));
        t.setTextColor(color);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setSingleLine(false);
        t.setMaxLines(1);
        return t;
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        refresh.run();
        drift.run();
    }

    @Override
    public void onDreamingStopped() {
        ui.removeCallbacksAndMessages(null);
        super.onDreamingStopped();
    }

    // раз в 2 секунды сверяемся, что играет
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            String t = PlaybackService.nowTitle;
            boolean playing = PlaybackService.nowPlaying && t != null;
            title.setText(t != null ? t : "Сплав");
            artist.setText(t != null ? (PlaybackService.nowArtist == null ? "" : PlaybackService.nowArtist) : "Музыка ждёт вас");
            hint.setText(playing ? "Играет в Сплаве" : (t != null ? "На паузе" : "Нажмите любую кнопку, чтобы вернуться"));
            Object c = PlaybackService.nowCover;
            if (c != lastCover) {
                lastCover = c;
                if (c != null) cover.setImageBitmap(PlaybackService.nowCover);
                else cover.setImageResource(R.mipmap.ic_launcher);
            }
            ui.postDelayed(this, 2000);
        }
    };

    // картинка медленно плывёт по экрану, чтобы не выжигалась
    private final Runnable drift = new Runnable() {
        @Override public void run() {
            View root = (View) box.getParent();
            if (root == null) { ui.postDelayed(this, 1000); return; }
            float maxX = Math.max(0, (root.getWidth() - box.getWidth()) / 2f - dp(40));
            float maxY = Math.max(0, (root.getHeight() - box.getHeight()) / 2f - dp(30));
            float x = (rnd.nextFloat() * 2 - 1) * maxX, y = (rnd.nextFloat() * 2 - 1) * maxY;
            for (String prop : new String[] { "translationX", "translationY" }) {
                ObjectAnimator a = ObjectAnimator.ofFloat(box, prop, prop.equals("translationX") ? x : y);
                a.setDuration(25000);
                a.setInterpolator(new AccelerateDecelerateInterpolator());
                a.start();
            }
            ui.postDelayed(this, 30000);
        }
    };

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
