package app.opendroiddash;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Map;

import app.opendroiddash.car.CarImage;
import app.opendroiddash.car.Greeting;
import app.opendroiddash.car.GreetingView;
import app.opendroiddash.fields.Field;
import app.opendroiddash.map.LiveMapView;
import app.opendroiddash.media.NowPlaying;
import app.opendroiddash.media.PlayerActivity;
import app.opendroiddash.media.Track;
import app.opendroiddash.phone.PhoneActivity;
import app.opendroiddash.phone.PhoneMusic;
import app.opendroiddash.radio.FmRadio;
import app.opendroiddash.radio.RadioField;
import app.opendroiddash.sound.Sound;
import app.opendroiddash.speed.SpeedMonitor;
import app.opendroiddash.speed.SpeedView;
import app.opendroiddash.street.StreetInfo;
import app.opendroiddash.street.StreetView;
import app.opendroiddash.trips.RoadsActivity;
import app.opendroiddash.trips.TripService;
import app.opendroiddash.trips.TripTexts;
import app.opendroiddash.trips.TripsActivity;
import app.opendroiddash.ui.AmbientView;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.util.Launch;

/** Startoberfläche. Läuft als normale App und, über den HomeAlias, als Launcher. */
public final class MainActivity extends BaseActivity {
    private static final int REQUEST_LOCATION = 1;
    private static final Field[] FIELDS = {Field.LARGE, Field.MIDDLE, Field.SMALL};
    private static final int[] FIELD_VIEWS = {R.id.field_large, R.id.field_middle, R.id.field_small};
    /** Das Musikfeld ist breiter als die anderen, solange es Titel und Tasten zeigt. */
    private static final float MUSIC_WEIGHT = 2;
    private static final long FADE_MS = 160;
    private static final float NARROW_TEXT_DP = 96;

    private GreetingView greeting;
    private StartPages pages;
    private LiveMapView map;
    private SpeedView speedView;
    private SpeedMonitor speed;
    private NowPlaying music;
    /** Musik, die über Bluetooth vom Handy kommt. */
    private PhoneMusic phoneMusic;
    private FmRadio radio;
    private final FmRadio.Listener onRadio = this::updateStartFields;
    /** Cover, um das herum die Seite ausgeblendet ist, während die große Ansicht offen ist. */
    private View faded;
    private Track track;
    private Map<Field, Field.Content> contents;
    private SpeedMonitor.State speedState = SpeedMonitor.State.SEARCHING;
    /** Merkt sich, ob Android die Standortfrage überhaupt noch anzeigt. */
    private boolean rationaleBefore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        speedView = findViewById(R.id.speed);
        speedView.setOnClickListener(v -> fixSpeed());
        speed = new SpeedMonitor(this, this::showSpeed);
        music = new NowPlaying(this, getResources().getDimensionPixelSize(R.dimen.cover), dp(8), playing -> {
            track = playing;
            updateStartFields();
        });
        phoneMusic = new PhoneMusic(this, this::updateStartFields);
        radio = FmRadio.get(this);
        findViewById(R.id.trip_row).setOnClickListener(v -> openPage(TripsActivity.class));
        AmbientView ambient = findViewById(R.id.ambient);
        ambient.showAroundCar();
        ambient.setVisibility(look().black ? View.GONE : View.VISIBLE);
        greeting = findViewById(R.id.greeting);
        greeting.setUp(findViewById(R.id.scene), new View[]{ambient, findViewById(R.id.frame_ambient)},
                new View[]{findViewById(R.id.start_controls), findViewById(R.id.rail), findViewById(R.id.rail_line)});
        map = findViewById(R.id.map);
        map.setAccent(look().accent);
        map.setOnClickListener(v -> openPage(RoadsActivity.class));
        pages = new StartPages(this, look().black
                ? new View[]{findViewById(R.id.scene), findViewById(R.id.frame_ambient)}
                : new View[]{findViewById(R.id.scene), findViewById(R.id.frame_ambient), ambient},
                findViewById(R.id.map_page), new View[]{findViewById(R.id.mark_car), findViewById(R.id.mark_map)},
                map::setActive);
    }

    @Override
    protected int railItem() {
        return R.id.rail_home;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    /** Die Anzeige läuft nur, solange die Startseite sichtbar ist; Fahrten zeichnet der Dienst weiter auf. */
    @Override
    protected void onStart() {
        super.onStart();
        CarImage.show(findViewById(R.id.scene), look().black);
        if (Greeting.isDue(this)) {
            pages.showCar();
            greeting.start(pages::restore);
        } else {
            pages.restore();
        }
        speed.start();
        TripService.start(this);
        radio.addListener(onRadio, RadioField.POLL_MS);
        phoneMusic.start();
    }

    @Override
    protected void onStop() {
        super.onStop();
        greeting.end();
        Greeting.left(this);
        pages.stop();
        speed.stop();
        radio.removeListener(onRadio);
        phoneMusic.stop();
    }

    /** Nicht in onStart: Nach kurzem Verdecken, etwa durch die Freigabe, liefe das nicht noch einmal. */
    @Override
    protected void onResume() {
        super.onResume();
        Sound.get(this).refresh(); // Nach dem Aufwachen des Radios kann der Ton neu gestartet sein.
        music.start();
        if (faded != null) {
            fadeAround(faded, 1);
            faded = null;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        music.stop();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (greeting.skip(event)) {
            return true;
        }
        StartPages.Touch touch = pages.touch(event);
        if (touch == StartPages.Touch.STARTED) {
            // Die Taste unter dem Finger soll nicht auslösen.
            MotionEvent cancel = MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
        }
        return touch != StartPages.Touch.OTHER || super.dispatchTouchEvent(event);
    }

    /** Als Launcher gibt es kein "Zurück": Dahinter läge nur ein leerer Bildschirm. */
    @Override
    public void onBackPressed() {
        if (!getIntent().hasCategory(Intent.CATEGORY_HOME)) {
            super.onBackPressed();
        }
    }

    @Override
    protected void showFields(Map<Field, Field.Content> contents) {
        super.showFields(contents);
        this.contents = contents;
        showStartFields();
    }

    private void updateStartFields() {
        if (contents != null) {
            showStartFields();
        }
    }

    private void showStartFields() {
        Field station = radioField();
        Field phone = station == null ? phoneField() : null;
        Field playing = station == null && phone == null ? musicField() : null;
        for (int i = 0; i < FIELDS.length; i++) {
            View view = findViewById(FIELD_VIEWS[i]);
            RadioField.clear(view);
            showField(FIELD_VIEWS[i], FIELDS[i], contents.get(FIELDS[i]), FIELDS[i] == playing,
                    playing != null || station != null || phone != null);
            if (FIELDS[i] == station) {
                ((LinearLayout.LayoutParams) view.getLayoutParams()).weight = MUSIC_WEIGHT;
                RadioField.show(view, radio, look().accent);
            } else if (FIELDS[i] == phone) {
                ((LinearLayout.LayoutParams) view.getLayoutParams()).weight = MUSIC_WEIGHT;
                phoneMusic.show(view);
                view.setOnClickListener(v -> {
                    phoneMusic.openNext();
                    openPage(PhoneActivity.class);
                });
            }
        }
    }

    /** Feld, das den laufenden Sender zeigt, oder null. Spielt gerade Musik, hat diese Vorrang. */
    private Field radioField() {
        boolean music = track != null && track.playing && !FmRadio.PACKAGE.equals(track.app);
        if (!music && RadioField.isPlaying(radio)) {
            for (Field field : FIELDS) {
                Field.Content content = contents.get(field);
                if (content.app != null && FmRadio.PACKAGE.equals(content.app.getPackageName())) {
                    return field;
                }
            }
        }
        return null;
    }

    /** Feld, das die Musik des Handys zeigt: das Musikfeld, sonst das der Bluetooth-App, oder null. */
    private Field phoneField() {
        boolean playing = track != null && track.playing;
        if (!phoneMusic.isShown(playing || RadioField.isPlaying(radio), track != null)) {
            return null;
        }
        Field phone = null;
        for (Field field : FIELDS) {
            Field.Content content = contents.get(field);
            if (content.function == Field.Function.MUSIC) {
                return field;
            }
            if (phone == null && content.app != null && PhoneActivity.replaces(content.app)) {
                phone = field;
            }
        }
        return phone;
    }

    /** Feld, das den laufenden Titel zeigt: das der spielenden App, sonst das Musikfeld, oder null. */
    private Field musicField() {
        Field music = null;
        for (Field field : track == null ? new Field[0] : FIELDS) {
            Field.Content content = contents.get(field);
            if (content.app != null && content.app.getPackageName().equals(track.app)) {
                return field;
            }
            if (content.function == Field.Function.MUSIC && music == null) {
                music = field;
            }
        }
        return music;
    }

    private void showField(int id, Field field, Field.Content content, boolean playing, boolean narrow) {
        View view = findViewById(id);
        ((LinearLayout.LayoutParams) view.getLayoutParams()).weight = playing ? MUSIC_WEIGHT : 1;
        view.requestLayout();
        TextView title = view.findViewById(R.id.field_title);
        TextView line = view.findViewById(R.id.field_missing);
        ImageView icon = view.findViewById(R.id.field_icon);
        ImageButton play = view.findViewById(R.id.field_play);
        View next = view.findViewById(R.id.field_next);
        title.setText(playing ? track.title : content.title);
        title.setMaxLines(playing ? 2 : 1);
        title.setTextSize(playing ? 24 : 28);
        if (narrow && !playing) {
            shrink(title);
        }
        line.setText(playing ? track.artist : getString(narrow ? R.string.not_found_short : R.string.not_found));
        line.setVisibility((playing ? !track.artist.isEmpty() : content.isMissing()) ? View.VISIBLE : View.GONE);
        play.setVisibility(playing ? View.VISIBLE : View.GONE);
        next.setVisibility(playing ? View.VISIBLE : View.GONE);
        if (!playing || track.cover == null) {
            setIcon(icon, content);
        } else {
            icon.setImageBitmap(track.cover);
        }
        if (!playing) {
            view.setOnClickListener(v -> openField(field, content));
            return;
        }
        Track shown = track;
        play.setImageResource(shown.playing ? R.drawable.ic_pause : R.drawable.ic_play);
        play.setContentDescription(getString(shown.playing ? R.string.pause : R.string.play));
        play.setOnClickListener(v -> shown.togglePlay());
        next.setOnClickListener(v -> shown.next());
        view.setOnClickListener(v -> {
            startActivity(PlayerActivity.from(this, icon));
            overridePendingTransition(0, 0); // Das Cover wächst aus dem Feld heraus.
            fadeAround(icon, 0);
            faded = icon;
        });
    }

    /** Blendet alles auf der Seite außer dem Cover, das in die große Ansicht wächst. */
    private void fadeAround(View cover, float alpha) {
        View keep = cover;
        while (keep.getId() != R.id.page) {
            ViewGroup group = (ViewGroup) keep.getParent();
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                // Das Umgebungslicht liegt auf beiden Seiten und die Straße blendet sich selbst.
                if (child != keep && child.getId() != R.id.street_box) {
                    child.animate().alpha(alpha).setDuration(FADE_MS);
                }
            }
            keep = group;
        }
    }

    /** Neben dem breiten Musikfeld bleibt wenig Platz für Namen. */
    private void shrink(TextView title) {
        for (int size = 28; size > 22 && title.getPaint().measureText(title.getText().toString()) > dp(NARROW_TEXT_DP);
                size--) {
            title.setTextSize(size - 1);
        }
    }

    private void showSpeed(SpeedMonitor.State state, int kmh, StreetInfo street) {
        speedState = state;
        TripService.Live trip = TripService.live();
        ((TextView) findViewById(R.id.trip_text)).setText(trip == null ? getString(R.string.trips)
                : TripTexts.kilometers(trip.meters) + " · " + TripTexts.duration(trip.seconds));
        ((StreetView) findViewById(R.id.street_box)).show(street);
        Location location = SpeedMonitor.location();
        if (state == SpeedMonitor.State.OK && location != null) {
            map.move(location, kmh);
        } else {
            map.lost();
        }
        switch (state) {
            case OK:
                speedView.showSpeed(kmh, street.limit);
                break;
            case NO_PERMISSION:
                speedView.showMessage(getString(R.string.speed_no_permission));
                break;
            case GPS_OFF:
                speedView.showMessage(getString(R.string.speed_gps_off));
                break;
            case NO_GPS_DEVICE:
                speedView.showMessage(getString(R.string.speed_no_device));
                break;
            default:
                speedView.showMessage(getString(R.string.speed_searching));
        }
    }

    /** Tippen auf das Instrument behebt, was der Anzeige fehlt. */
    private void fixSpeed() {
        if (speedState == SpeedMonitor.State.NO_PERMISSION && Build.VERSION.SDK_INT >= 23) {
            rationaleBefore = shouldShowRequestPermissionRationale(
                    Manifest.permission.ACCESS_FINE_LOCATION);
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQUEST_LOCATION);
        } else if (speedState == SpeedMonitor.State.GPS_OFF) {
            Launch.start(this, new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        if (requestCode != REQUEST_LOCATION || results.length == 0) {
            return;
        }
        if (results[0] == PackageManager.PERMISSION_GRANTED) {
            speed.stop();
            speed.start();
            TripService.start(this);
        } else if (Build.VERSION.SDK_INT >= 23 && !rationaleBefore
                && !shouldShowRequestPermissionRationale(
                Manifest.permission.ACCESS_FINE_LOCATION)) {
            // Android fragt nicht mehr: Die Freigabe geht nur noch über die App-Info.
            Launch.appInfo(this, getPackageName());
        }
    }
}
