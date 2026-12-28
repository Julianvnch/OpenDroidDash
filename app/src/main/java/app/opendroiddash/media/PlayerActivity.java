package app.opendroiddash.media;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.Map;

import app.opendroiddash.R;
import app.opendroiddash.apps.AppIcons;
import app.opendroiddash.fields.Field;
import app.opendroiddash.library.LibraryActivity;
import app.opendroiddash.sound.SoundActivity;
import app.opendroiddash.speed.SpeedMonitor;
import app.opendroiddash.speed.SpeedView;
import app.opendroiddash.street.StreetInfo;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.ui.Palette;
import app.opendroiddash.util.Background;
import app.opendroiddash.util.Launch;

/** Laufende Musik groß: Cover, Licht in dessen Farben und alle Tasten. Tempo und Limit bleiben sichtbar. */
public final class PlayerActivity extends BaseActivity {
    private static final String EXTRA_FROM = "from";
    private static final long GROW_MS = 340;
    /** Manche Apps melden erst den Titel und kurz danach das Cover. */
    private static final long COVER_WAIT_MS = 400;
    private static final float COVER_RADIUS_DP = 14;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable showCover = this::showCover;
    private NowPlaying music;
    private SpeedMonitor speed;
    private SpeedView speedView;
    private CoverView coverView;
    private LightView light;
    private ProgressView progress;
    private Track track;
    /** Bild, das gerade groß zu sehen ist, oder null beim Platzhalter. */
    private Bitmap shownSource;
    private Map<Field, Field.Content> contents;
    private String sourceApp = "";
    private Bitmap sourceIcon;
    private boolean leaving;

    /** @param cover kleines Cover, aus dem das große herauswächst */
    public static Intent from(Context context, View cover) {
        int[] at = new int[2];
        cover.getLocationInWindow(at);
        return new Intent(context, PlayerActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_FROM, new Rect(at[0], at[1], at[0] + cover.getWidth(), at[1] + cover.getHeight()));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
        light = new LightView(this);
        addBackdrop(light);
        speedView = findViewById(R.id.speed);
        speedView.setCompact();
        speed = new SpeedMonitor(this, this::showSpeed);
        coverView = findViewById(R.id.cover);
        coverView.setOnSwipe(this::skip);
        allowOverflow(coverView);
        progress = findViewById(R.id.progress);
        progress.setAccent(look().accent);
        music = new NowPlaying(this, getResources().getDimensionPixelSize(R.dimen.cover_large),
                dp(COVER_RADIUS_DP), this::show);
        findViewById(R.id.back).setOnClickListener(v -> leave());
        findViewById(R.id.equalizer).setOnClickListener(v -> {
            startActivity(new Intent(this, SoundActivity.class));
            overridePendingTransition(0, 0);
        });
        findViewById(R.id.play).setOnClickListener(v -> {
            if (track != null) {
                track.togglePlay();
            }
        });
        findViewById(R.id.play).setBackground(new RippleDrawable(ColorStateList.valueOf(0x40000000), circle(), null));
        findViewById(R.id.next).setOnClickListener(v -> skip(1));
        findViewById(R.id.previous).setOnClickListener(v -> skip(-1));
        if (savedInstanceState == null) {
            grow();
        }
    }

    private static Drawable circle() {
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(Palette.text());
        return circle;
    }

    /** Kein Eintrag der Symbolleiste. */
    @Override
    protected int railItem() {
        return 0;
    }

    @Override
    protected void onStart() {
        super.onStart();
        speed.start();
    }

    @Override
    protected void onStop() {
        super.onStop();
        speed.stop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        music.start();
        if (track == null) {
            show(null);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        music.stop();
        handler.removeCallbacks(showCover);
    }

    @Override
    protected void showFields(Map<Field, Field.Content> contents) {
        super.showFields(contents);
        this.contents = contents;
        sourceApp = "";
        showSource();
    }

    private void showSpeed(SpeedMonitor.State state, int kmh, StreetInfo street) {
        if (state == SpeedMonitor.State.OK) {
            speedView.showSpeed(kmh, street.limit);
        } else {
            speedView.showMessage("");
        }
    }

    private void skip(int direction) {
        if (track == null || !(direction > 0 ? track.hasNext() : track.hasPrevious())) {
            return;
        }
        coverView.setDirection(direction);
        if (direction > 0) {
            track.next();
        } else {
            track.previous();
        }
    }

    private void show(Track now) {
        boolean changed = now == null || !now.sameTitle(track);
        boolean first = track == null;
        track = now;
        findViewById(R.id.player).setVisibility(now == null ? View.INVISIBLE : View.VISIBLE);
        findViewById(R.id.empty).setVisibility(now == null ? View.VISIBLE : View.GONE);
        handler.removeCallbacks(showCover);
        if (now == null) {
            shownSource = null;
            light.show(null);
            showAmbient(true);
            findViewById(R.id.source).setVisibility(View.INVISIBLE);
            return;
        }
        if (now.source != null || first) {
            if (first || now.source != shownSource) {
                showCover();
            }
        } else if (changed || shownSource != null) {
            handler.postDelayed(showCover, COVER_WAIT_MS);
        }
        if (changed) {
            text(R.id.track_title, now.title);
            text(R.id.track_artist, now.artist);
            View texts = findViewById(R.id.track_texts);
            texts.setAlpha(first ? 1 : 0);
            texts.animate().alpha(1).setDuration(260);
        }
        text(R.id.track_album, now.album.equals(now.title) ? "" : now.album);
        ImageButton play = findViewById(R.id.play);
        play.setImageResource(now.playing ? R.drawable.ic_pause : R.drawable.ic_play);
        play.setColorFilter(Palette.surface());
        play.setContentDescription(getString(now.playing ? R.string.pause : R.string.play));
        enable(R.id.next, now.hasNext());
        enable(R.id.previous, now.hasPrevious());
        extra(R.id.extra_left, 0);
        extra(R.id.extra_right, 1);
        coverView.setPlaying(now.playing);
        progress.show(now);
        showSource();
    }

    private void showCover() {
        shownSource = track.source;
        if (track.cover != null) {
            coverView.show(track.cover, CoverLight.glow(track.cover));
        } else {
            coverView.show(placeholder(), null);
        }
        boolean colored = track.cover != null && !look().black;
        light.show(colored ? CoverLight.backdrop(track.cover) : null);
        showAmbient(!colored);
    }

    /** Ohne Cover: dunkles Glas mit dem Symbol der App. */
    private Bitmap placeholder() {
        int size = getResources().getDimensionPixelSize(R.dimen.cover_large);
        float radius = dp(COVER_RADIUS_DP);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        paint.setShader(new LinearGradient(0, 0, 0, size, 0xFF2A2E37, 0xFF101216, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(0, 0, size, size, radius, radius, paint);
        paint.setShader(new LinearGradient(0, 0, 0, size, 0x3DFFFFFF, 0x12FFFFFF, Shader.TileMode.CLAMP));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1));
        canvas.drawRoundRect(dp(0.5f), dp(0.5f), size - dp(0.5f), size - dp(0.5f), radius, radius, paint);
        if (sourceIcon != null) {
            int half = Math.round(dp(72));
            canvas.drawBitmap(sourceIcon, null, new Rect(size / 2 - half, size / 2 - half, size / 2 + half,
                    size / 2 + half), new Paint(Paint.FILTER_BITMAP_FLAG));
        }
        return bitmap;
    }

    private void text(int id, String text) {
        TextView view = findViewById(id);
        view.setText(text);
        view.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void enable(int id, boolean enabled) {
        View button = findViewById(id);
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1 : 0.3f);
    }

    /** Eigene Taste der App mit deren Symbol. */
    private void extra(int id, int index) {
        ImageButton button = findViewById(id);
        Drawable icon = null;
        if (index < track.extras.size()) {
            PlaybackState.CustomAction action = track.extras.get(index);
            icon = icon(track.app, action.getIcon());
            button.setContentDescription(action.getName());
            button.setOnClickListener(v -> track.run(action));
        }
        button.setImageDrawable(icon);
        button.setVisibility(icon == null ? View.INVISIBLE : View.VISIBLE);
    }

    private Drawable icon(String app, int resource) {
        try {
            Drawable icon = getPackageManager().getResourcesForApplication(app).getDrawable(resource, null).mutate();
            icon.setTint(Palette.text());
            return icon;
        } catch (PackageManager.NameNotFoundException | RuntimeException e) { // Fremde App, fehlerhaftes Symbol.
            Log.w("OpenDroidDash", "Taste ohne Symbol", e);
            return null;
        }
    }

    /** Woher die Musik kommt; ein Tipp öffnet die App. */
    private void showSource() {
        if (track == null || contents == null || track.app.equals(sourceApp)) {
            return;
        }
        sourceApp = track.app;
        String app = track.app;
        boolean library = app.equals(getPackageName());
        Field.Content own = ownName(app);
        int ownIcon = library ? R.drawable.app_music : own == null ? 0 : own.iconRes;
        Context context = getApplicationContext();
        int size = getResources().getDimensionPixelSize(R.dimen.app_icon) * 3 / 2;
        String[] name = {library ? getString(R.string.music) : own == null ? "" : own.title};
        Intent open = getPackageManager().getLaunchIntentForPackage(app);
        Background.run(() -> {
            if (ownIcon != 0) {
                return AppIcons.own(context, ownIcon, size);
            }
            try {
                PackageManager pm = context.getPackageManager();
                name[0] = pm.getApplicationInfo(app, 0).loadLabel(pm).toString();
                ActivityInfo info = open == null ? null : open.resolveActivityInfo(pm, 0);
                return info == null ? AppIcons.own(context, R.drawable.app_music, size)
                        : AppIcons.load(context, info, name[0], size);
            } catch (PackageManager.NameNotFoundException e) {
                return AppIcons.own(context, R.drawable.app_music, size);
            }
        }, icon -> {
            if (isDestroyed() || track == null || !track.app.equals(app)) {
                return;
            }
            sourceIcon = icon;
            View source = findViewById(R.id.source);
            source.setVisibility(View.VISIBLE);
            source.setClickable(open != null);
            source.setContentDescription(getString(R.string.open_app, name[0]));
            source.setOnClickListener(open == null ? null : v -> {
                if (library) {
                    openPage(LibraryActivity.class);
                } else {
                    Launch.app(this, open.getComponent());
                }
            });
            ((ImageView) findViewById(R.id.source_icon)).setImageBitmap(icon);
            ((TextView) findViewById(R.id.source_name)).setText(name[0]);
            if (track.cover == null) {
                showCover();
            }
        });
    }

    /** CarPlay und Radio heißen wie auf der Startseite, nicht wie die App dahinter. */
    private Field.Content ownName(String app) {
        for (Field.Content content : contents.values()) {
            if ((content.function == Field.Function.CARPLAY || content.function == Field.Function.RADIO)
                    && content.app != null && content.app.getPackageName().equals(app)) {
                return content;
            }
        }
        return null;
    }

    /** Das Cover wächst aus dem Feld der Startseite, der Rest blendet dazu. */
    private void grow() {
        coverView.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                coverView.getViewTreeObserver().removeOnPreDrawListener(this);
                if (atField()) {
                    coverView.animate().translationX(0).translationY(0).scaleX(1).scaleY(1)
                            .setInterpolator(new DecelerateInterpolator(2)).setDuration(GROW_MS);
                }
                for (View view : around()) {
                    view.setAlpha(0);
                    view.animate().alpha(1).setStartDelay(view == light ? 0 : GROW_MS / 4).setDuration(GROW_MS);
                }
                return true;
            }
        });
    }

    /** Setzt das große Cover auf Platz und Größe des kleinen. */
    private boolean atField() {
        Rect from = getIntent().getParcelableExtra(EXTRA_FROM);
        if (from == null || from.isEmpty()) {
            return false;
        }
        float scale = from.width() / getResources().getDimension(R.dimen.cover_large);
        int[] at = new int[2];
        coverView.getLocationInWindow(at);
        coverView.setScaleX(scale);
        coverView.setScaleY(scale);
        coverView.setTranslationX(from.exactCenterX() - at[0] - coverView.getWidth() / 2f);
        coverView.setTranslationY(from.exactCenterY() - at[1] - coverView.getHeight() / 2f);
        return true;
    }

    private View[] around() {
        return new View[]{light, findViewById(R.id.header), findViewById(R.id.player_side)};
    }

    /** Zurück ins Feld, nur wenn dahinter die Startseite liegt. */
    private void leave() {
        Rect from = getIntent().getParcelableExtra(EXTRA_FROM);
        if (leaving || from == null || track == null) {
            finish();
            return;
        }
        leaving = true;
        for (View view : around()) {
            view.animate().alpha(0).setStartDelay(0).setDuration(GROW_MS / 2);
        }
        int[] at = new int[2];
        coverView.getLocationInWindow(at);
        float scale = from.width() / getResources().getDimension(R.dimen.cover_large);
        coverView.animate().scaleX(scale).scaleY(scale)
                .translationX(from.exactCenterX() - at[0] - coverView.getWidth() / 2f)
                .translationY(from.exactCenterY() - at[1] - coverView.getHeight() / 2f)
                .setInterpolator(new DecelerateInterpolator(1.4f)).setDuration(GROW_MS * 2 / 3)
                .withEndAction(() -> {
                    finish();
                    overridePendingTransition(0, 0);
                });
    }

    @Override
    public void onBackPressed() {
        leave();
    }
}
