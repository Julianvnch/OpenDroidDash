package app.opendroiddash.phone;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.HeaderViewListAdapter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import app.opendroiddash.R;
import app.opendroiddash.media.ProgressView;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.ui.KeyPad;
import app.opendroiddash.ui.PagerView;
import app.opendroiddash.ui.SwitchView;
import app.opendroiddash.ui.TileDrawable;
import app.opendroiddash.util.Background;
import app.opendroiddash.util.Launch;

/** Telefon und Musik des Handys über das Bluetooth des Radios: wählen, Kontakte, Anrufe, Musik, Geräte. */
public final class PhoneActivity extends BaseActivity implements PagerView.Pages {
    private static final int REQUEST_BOOK = 1;
    private static final String KEY_TAB = "tab";
    private static final String KEY_FAVORITES = "favorites";
    private static final String STATE_NUMBER = "number";
    private static final String MUSIC_SCREEN = "BtMusicActivity";

    private static final int DIAL = 0;
    private static final int CONTACTS = 1;
    private static final int CALLS = 2;
    private static final int MUSIC = 3;
    private static final int DEVICES = 4;
    private static final int[] TABS = {R.id.tab_dial, R.id.tab_contacts, R.id.tab_calls, R.id.tab_music, R.id.tab_devices};
    private static final int[] TAB_NAMES = {R.string.phone_dial, R.string.phone_contacts, R.string.phone_calls,
            R.string.phone_music, R.string.phone_devices};

    /** Erst bei längeren Listen lohnt sich der Griff mit den Buchstaben. */
    private static final int LONG_LIST = 40;
    private static final int MAX_DIGITS = 24;
    /** Das Handy schickt Kontakte nach und nach; kommt so lange nichts Neues, ist es fertig. */
    private static final long DOWNLOAD_STEP_MS = 2500;
    private static final int DOWNLOAD_STEPS = 12;
    private static final int DOWNLOAD_QUIET_STEPS = 3;
    private static final long REMOVE_MS = 4000;

    /** Zuletzt gelesenes Telefonbuch, damit die Seite sofort wieder da ist. */
    private static PhoneBook book = PhoneBook.empty();
    /** Handy, zu dem {@link #book} gehört, oder null. */
    private static String bookOf;

    private final View[] pages = new View[2];
    private final Runnable tick = this::showCall;
    private final Runnable downloadStep = this::continueDownload;
    private final CarBluetooth.Listener onBluetooth = this::show;
    private CarBluetooth bluetooth;
    private PagerView pager;
    private int tab;
    private String number = "";
    /** Während eines Gesprächs stehen im Feld die gesendeten Töne statt einer Nummer. */
    private boolean inCall;
    /** Gerät, dessen Löschen gerade bestätigt werden soll, oder null. */
    private String removing;
    /** Laufender Auftrag an das Handy oder 0. */
    private int downloading;
    private int downloadSteps;
    private int quietSteps;
    /** Das Handy hat auf den letzten Auftrag nichts geschickt. */
    private boolean downloadEmpty;
    private boolean soundTaken;
    private Favorites favorites;
    /** Nummer der Kachel, deren Entfernen gerade bestätigt werden soll, oder null. */
    private String droppedFavorite;
    private boolean rationaleBefore;

    /** true für die Bluetooth-App des Radios. */
    public static boolean replaces(ComponentName app) {
        return CarBluetooth.APP.equals(app.getPackageName());
    }

    /** true, wenn diese Seite die App des Herstellers ersetzt. Merkt sich dabei deren Musikseite. */
    public static boolean replaces(Context context, ComponentName app) {
        if (!replaces(app) || !CarBluetooth.isAvailable(context)) {
            return false;
        }
        if (app.getClassName().endsWith(MUSIC_SCREEN)) {
            showMusicNext(context);
        }
        return true;
    }

    /** Beim nächsten Öffnen steht die Musik vorn. */
    static void showMusicNext(Context context) {
        prefs(context).edit().putInt(KEY_TAB, MUSIC).apply();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_phone);
        tab = prefs(this).getInt(KEY_TAB, DIAL);
        if (savedInstanceState != null) {
            number = savedInstanceState.getString(STATE_NUMBER, "");
        }
        favorites = Favorites.parse(prefs(this).getString(KEY_FAVORITES, ""));
        bluetooth = CarBluetooth.get(this);
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            TextView view = findViewById(TABS[i]);
            view.setText(TAB_NAMES[i]);
            view.setOnClickListener(v -> open(index));
        }
        pager = findViewById(R.id.pager);
        for (int i = 0; i < pages.length; i++) {
            pages[i] = createPage();
        }
        pager.setUp(pages[0], pages[1], this);
        findViewById(R.id.call_accept).setOnClickListener(v -> bluetooth.accept());
        findViewById(R.id.call_end).setOnClickListener(v -> bluetooth.hangUp());
        findViewById(R.id.call_switch).setOnClickListener(v -> bluetooth.switchAudio());
        findViewById(R.id.open_original).setOnClickListener(v -> openOriginal());
        pager.show(tab, TABS.length);
    }

    @Override
    protected int railItem() {
        return R.id.rail_phone;
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(STATE_NUMBER, number);
    }

    @Override
    protected void onStart() {
        super.onStart();
        bluetooth.open(onBluetooth, CarBluetooth.FAST_POLL_MS);
        loadBook();
    }

    @Override
    protected void onStop() {
        super.onStop();
        bluetooth.endSearch();
        bluetooth.close(onBluetooth);
        View root = findViewById(R.id.call_bar);
        root.removeCallbacks(tick);
        root.removeCallbacks(downloadStep);
        downloading = 0;
        removing = null;
        droppedFavorite = null;
        soundTaken = false;
    }

    private void open(int index) {
        if (index == tab + 1 || index == tab - 1) {
            pager.turnBy(index - tab);
        } else {
            pager.show(index, TABS.length);
        }
    }

    private void openOriginal() {
        Intent intent = getPackageManager().getLaunchIntentForPackage(CarBluetooth.APP);
        Launch.start(this, intent == null ? new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS) : intent);
    }

    // Seiten

    private View createPage() {
        View page = getLayoutInflater().inflate(R.layout.view_phone_page, pager, false);
        applyLook(page);
        page.setTag(-1);
        ((KeyPad) page.findViewById(R.id.dial_keys)).setUp(look(), 10, this::type,
                "1 2 3", "4 5 6", "7 8 9", "* 0+ #");
        page.findViewById(R.id.dial_delete).setOnClickListener(v -> {
            number = number.isEmpty() ? "" : number.substring(0, number.length() - 1);
            showNumber();
        });
        page.findViewById(R.id.dial_delete).setOnLongClickListener(v -> {
            number = "";
            showNumber();
            return true;
        });
        page.findViewById(R.id.dial_call).setOnClickListener(v -> callNumber());
        page.findViewById(R.id.dial_phone).setOnClickListener(v -> open(DEVICES));

        ViewGroup tiles = page.findViewById(R.id.dial_favorites);
        for (int i = 0; i < Favorites.MAX; i++) {
            ViewGroup row = (ViewGroup) tiles.getChildAt(i / 2);
            View tile = getLayoutInflater().inflate(R.layout.item_favorite, row, false);
            applyLook(tile);
            if (i % 2 == 1) {
                ((ViewGroup.MarginLayoutParams) tile.getLayoutParams()).setMarginStart((int) dp(12));
            }
            row.addView(tile);
        }

        ListView list = page.findViewById(R.id.list);
        View reload = getLayoutInflater().inflate(R.layout.item_phone_reload, list, false);
        applyLook(reload);
        reload.setOnClickListener(v -> download((int) page.getTag()));
        list.addHeaderView(reload);
        list.setOnItemClickListener((parent, view, position, id) -> {
            Object item = parent.getItemAtPosition(position);
            if (item instanceof Contact) {
                dial(((Contact) item).number);
            } else if (item instanceof PastCall) {
                dial(((PastCall) item).number);
            }
        });
        ((ListView) page.findViewById(R.id.devices)).setOnItemClickListener((parent, view, position, id) ->
                choose((BtDevice) parent.getItemAtPosition(position)));

        page.findViewById(R.id.music_previous).setOnClickListener(v -> bluetooth.control(CarBluetooth.MUSIC_PREVIOUS));
        page.findViewById(R.id.music_next).setOnClickListener(v -> bluetooth.control(CarBluetooth.MUSIC_NEXT));
        page.findViewById(R.id.music_play).setOnClickListener(v -> {
            if (bluetooth.music().playing) {
                bluetooth.control(CarBluetooth.MUSIC_PAUSE);
            } else {
                takeSound();
                bluetooth.control(CarBluetooth.MUSIC_PLAY);
            }
        });

        page.findViewById(R.id.devices_search).setOnClickListener(v -> bluetooth.search(!bluetooth.status().searching));
        page.findViewById(R.id.switch_power).setOnClickListener(v -> bluetooth.setEnabled(!bluetooth.status().enabled));
        page.findViewById(R.id.switch_connect).setOnClickListener(v ->
                bluetooth.setAutoConnect(!bluetooth.status().autoConnect));
        page.findViewById(R.id.switch_answer).setOnClickListener(v ->
                bluetooth.setAutoAnswer(!bluetooth.status().autoAnswer));
        page.findViewById(R.id.devices_original).setOnClickListener(v -> openOriginal());
        return page;
    }

    View inflateRow(ViewGroup parent) {
        View row = getLayoutInflater().inflate(R.layout.item_phone, parent, false);
        applyLook(row);
        return row;
    }

    int accent() {
        return look().accent;
    }

    @SuppressWarnings("deprecation") // Die neue Fassung gibt es erst ab Android 6.
    int getColorOf(int color) {
        return getResources().getColor(color);
    }

    @Override
    public void bind(View page, int index) {
        page.setTag(index);
        page.findViewById(R.id.section_dial).setVisibility(View.GONE);
        fill(page, true);
    }

    @Override
    public void onPageChanged(int page, int count) {
        tab = page;
        prefs(this).edit().putInt(KEY_TAB, page).apply();
        for (int i = 0; i < TABS.length; i++) {
            TileDrawable.setActive(findViewById(TABS[i]), i == page);
        }
        if (page != DEVICES && bluetooth.status().searching) {
            bluetooth.search(false);
        }
        followMusic();
    }

    /** Neuer Zustand vom Dienst. */
    private void show() {
        boolean failed = bluetooth.state() == CarBluetooth.State.FAILED;
        findViewById(R.id.phone_content).setVisibility(failed ? View.INVISIBLE : View.VISIBLE);
        findViewById(R.id.phone_failed).setVisibility(failed ? View.VISIBLE : View.GONE);
        if (inCall != (bluetooth.call() != null)) {
            inCall = !inCall;
            number = "";
        }
        BtDevice phone = bluetooth.status().phone;
        if (phone != null && !phone.address.equals(bookOf)) {
            bookOf = phone.address;
            book = PhoneBook.empty();
            downloadEmpty = false;
            loadBook();
        }
        for (View page : pages) {
            fill(page, false);
        }
        followMusic();
        showCall();
    }

    /** @param all auch Listen neu aufbauen, die sonst ihre Stelle verlören */
    private void fill(View page, boolean all) {
        int index = (int) page.getTag();
        if (index < 0) {
            return;
        }
        int problem = problem(index);
        boolean ok = problem == 0;
        visible(page, R.id.section_dial, index == DIAL);
        visible(page, R.id.section_list, ok && (index == CONTACTS || index == CALLS));
        visible(page, R.id.section_music, ok && index == MUSIC);
        visible(page, R.id.section_devices, index == DEVICES);
        visible(page, R.id.section_message, !ok);
        if (!ok) {
            showProblem(page, index, problem);
            return;
        }
        switch (index) {
            case DIAL:
                showDial(page);
                break;
            case MUSIC:
                showMusic(page);
                break;
            case DEVICES:
                showDevices(page);
                break;
            default:
                showList(page, index, all);
        }
    }

    private static void visible(View page, int id, boolean visible) {
        page.findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    // Was der Seite fehlt

    /** Text dessen, was der Seite fehlt, oder 0. */
    private int problem(int index) {
        CarBluetooth.Status status = bluetooth.status();
        if (index == DIAL || index == DEVICES) {
            return 0;
        } else if (bluetooth.state() == CarBluetooth.State.CONNECTING) {
            return R.string.phone_connecting;
        } else if (!status.enabled) {
            return R.string.phone_bluetooth_off;
        } else if (status.phone == null) {
            return R.string.phone_none;
        } else if (index == MUSIC) {
            return 0;
        } else if (!PhoneBook.isAllowed(this)) {
            return R.string.phone_needs_access;
        } else if (!(index == CONTACTS ? book.contacts : book.calls).isEmpty()) {
            return 0;
        } else if (downloading != 0) {
            return index == CONTACTS ? R.string.phone_loading_contacts : R.string.phone_loading_calls;
        } else if (downloadEmpty) {
            return R.string.phone_nothing_sent;
        }
        return index == CONTACTS ? R.string.phone_no_contacts : R.string.phone_no_calls;
    }

    private void showProblem(View page, int index, int problem) {
        ((TextView) page.findViewById(R.id.message)).setText(problem);
        TextView action = page.findViewById(R.id.message_action);
        action.setVisibility(View.VISIBLE);
        if (problem == R.string.phone_bluetooth_off) {
            action.setText(R.string.phone_turn_on);
            action.setOnClickListener(v -> bluetooth.setEnabled(true));
        } else if (problem == R.string.phone_none) {
            action.setText(R.string.phone_choose);
            action.setOnClickListener(v -> open(DEVICES));
        } else if (problem == R.string.phone_needs_access) {
            action.setText(R.string.music_allow);
            action.setOnClickListener(v -> askForAccess());
        } else if (problem == R.string.phone_no_contacts || problem == R.string.phone_no_calls
                || problem == R.string.phone_nothing_sent) {
            action.setText(R.string.phone_download);
            action.setOnClickListener(v -> download(index));
        } else {
            action.setVisibility(View.GONE);
        }
    }

    private void askForAccess() {
        if (Build.VERSION.SDK_INT >= 23) {
            rationaleBefore = shouldShowRequestPermissionRationale(PhoneBook.PERMISSIONS[0]);
            requestPermissions(PhoneBook.PERMISSIONS, REQUEST_BOOK);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        if (requestCode != REQUEST_BOOK || results.length == 0) {
            return;
        }
        boolean allowed = true;
        for (int result : results) {
            allowed &= result == PackageManager.PERMISSION_GRANTED;
        }
        if (allowed) {
            loadBook();
        } else if (Build.VERSION.SDK_INT >= 23 && !rationaleBefore
                && !shouldShowRequestPermissionRationale(PhoneBook.PERMISSIONS[0])) {
            // Android fragt nicht mehr: Die Freigabe geht nur noch über die App-Info.
            Launch.appInfo(this, getPackageName());
        }
        show();
    }

    // Wählen

    private void type(String key) {
        if (bluetooth.call() != null && !key.equals("+")) {
            bluetooth.sendTone(key.charAt(0));
        }
        if (number.length() < MAX_DIGITS) {
            number += key;
        }
        showNumber();
    }

    private void showNumber() {
        for (View page : pages) {
            if ((int) page.getTag() == DIAL) {
                showDial(page);
            }
        }
    }

    private void showDial(View page) {
        CarBluetooth.Status status = bluetooth.status();
        boolean connecting = bluetooth.state() == CarBluetooth.State.CONNECTING;
        boolean ready = status.phone != null && status.enabled;
        ((TextView) page.findViewById(R.id.dial_phone_name)).setText(ready ? status.phone.name
                : getString(!status.enabled ? R.string.phone_bluetooth_off_short : R.string.phone_none_short));
        TextView state = page.findViewById(R.id.dial_phone_state);
        state.setText(ready ? R.string.phone_connected : connecting ? R.string.phone_connecting : R.string.phone_choose);
        state.setTextColor(ready ? getColorOf(R.color.connected) : getColorOf(R.color.text_secondary));
        TextView digits = page.findViewById(R.id.dial_number);
        // Ganze Nummern gegliedert, solange der Text nicht zu lang wird.
        String shown = number.isEmpty() ? getString(R.string.phone_enter) : PhoneBook.format(number);
        digits.setText(shown);
        digits.setAlpha(number.isEmpty() ? 0.45f : 1);
        digits.setTextSize(number.isEmpty() ? 34 : shown.length() > 17 ? 32 : 42);
        boolean tiles = number.isEmpty() && bluetooth.call() == null && !favorites.contacts.isEmpty();
        visible(page, R.id.dial_number_box, !tiles);
        visible(page, R.id.dial_favorites, tiles);
        if (tiles) {
            showFavorites(page.findViewById(R.id.dial_favorites), ready);
        }
        ((TextView) page.findViewById(R.id.dial_name)).setText(number.isEmpty() && bluetooth.call() == null
                ? getString(R.string.phone_favorites_hint) : number.length() < 4 ? "" : book.nameOf(number));
        page.findViewById(R.id.dial_delete).setVisibility(number.isEmpty() ? View.INVISIBLE : View.VISIBLE);
        View call = page.findViewById(R.id.dial_call);
        call.setVisibility(bluetooth.call() == null && !tiles ? View.VISIBLE : View.GONE);
        call.setEnabled(ready);
        call.setAlpha(ready ? 1 : 0.35f);
    }

    /** Ohne Nummer erscheint die zuletzt gewählte, erst der zweite Tipp ruft an. */
    private void callNumber() {
        if (!number.isEmpty()) {
            dial(number);
            return;
        }
        for (PastCall call : book.calls) {
            if (call.kind == PastCall.Kind.DIALED) {
                number = call.number;
                showNumber();
                return;
            }
        }
    }

    private void dial(String number) {
        if (bluetooth.call() == null) {
            bluetooth.dial(number);
        }
    }

    // Lieblingskontakte

    private void showFavorites(ViewGroup rows, boolean ready) {
        int count = favorites.contacts.size();
        for (int i = 0; i < Favorites.MAX; i++) {
            View tile = ((ViewGroup) rows.getChildAt(i / 2)).getChildAt(i % 2);
            tile.setVisibility(i <= count ? View.VISIBLE : View.INVISIBLE);
            tile.setOnLongClickListener(null);
            tile.setLongClickable(false);
            TileDrawable.setActive(tile, false);
            if (i < count) {
                showFavorite(tile, favorites.contacts.get(i), ready);
            } else {
                // Die letzte Kachel führt zu den Sternen.
                nameTile(tile, "+", "");
                ((LinearLayout) tile).setGravity(Gravity.CENTER);
                tile.setContentDescription(getString(R.string.phone_favorite_add));
                tile.setAlpha(0.6f);
                tile.setOnClickListener(v -> open(CONTACTS));
            }
        }
    }

    private void showFavorite(View tile, Contact contact, boolean ready) {
        boolean asking = contact.number.equals(droppedFavorite);
        String[] lines = Favorites.lines(contact.name);
        ((LinearLayout) tile).setGravity(Gravity.CENTER_VERTICAL);
        nameTile(tile, lines[0], asking ? getString(R.string.phone_favorite_remove) : lines[1]);
        tile.setContentDescription(contact.name);
        TextView rest = tile.findViewById(R.id.favorite_rest);
        rest.setTextColor(getColorOf(asking ? R.color.missed : R.color.text_secondary));
        tile.setAlpha(ready || asking ? 1 : 0.45f);
        tile.setOnClickListener(v -> {
            if (contact.number.equals(droppedFavorite)) {
                droppedFavorite = null;
                favorites.remove(contact.number);
                favoritesChanged();
            } else if (ready) {
                dial(contact.number);
            }
        });
        tile.setOnLongClickListener(v -> {
            droppedFavorite = contact.number;
            findViewById(R.id.call_bar).postDelayed(() -> {
                if (contact.number.equals(droppedFavorite)) {
                    droppedFavorite = null;
                    showNumber();
                }
            }, REMOVE_MS);
            showNumber();
            return true;
        });
    }

    private static void nameTile(View tile, String name, String rest) {
        ((TextView) tile.findViewById(R.id.favorite_name)).setText(name);
        TextView second = tile.findViewById(R.id.favorite_rest);
        second.setText(rest);
        second.setVisibility(rest.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** Stern in der Zeile eines Kontakts. */
    void showStar(ImageView star, Contact contact) {
        boolean on = favorites.contains(contact.number);
        star.setVisibility(View.VISIBLE);
        star.setImageResource(on ? R.drawable.ic_star : R.drawable.ic_star_off);
        star.setImageAlpha(on ? 255 : 110);
        star.setContentDescription(getString(on ? R.string.phone_favorite_remove : R.string.phone_favorite_add));
        star.setOnClickListener(v -> {
            if (on) {
                favorites.remove(contact.number);
            } else if (!favorites.add(contact)) {
                Toast.makeText(this, R.string.phone_favorites_full, Toast.LENGTH_LONG).show();
                return;
            }
            favoritesChanged();
        });
    }

    private void favoritesChanged() {
        prefs(this).edit().putString(KEY_FAVORITES, favorites.format()).apply();
        for (View page : pages) {
            if ((int) page.getTag() == CONTACTS) {
                ListAdapter rows = ((ListView) page.findViewById(R.id.list)).getAdapter();
                if (rows != null) {
                    ((BaseAdapter) ((HeaderViewListAdapter) rows).getWrappedAdapter()).notifyDataSetChanged();
                }
            }
        }
        showNumber();
    }

    // Kontakte und Anrufe

    private void loadBook() {
        String address = bookOf;
        if (address == null) {
            return;
        }
        Context app = getApplicationContext();
        Background.run(() -> PhoneBook.load(app, address), loaded -> {
            if (isDestroyed() || !address.equals(bookOf)) {
                return;
            }
            boolean more = loaded.contacts.size() != book.contacts.size() || loaded.calls.size() != book.calls.size();
            quietSteps = more ? 0 : quietSteps;
            book = loaded;
            if (more) {
                for (View page : pages) {
                    fill(page, true);
                }
            } else {
                show();
            }
        });
    }

    private void showList(View page, int index, boolean all) {
        ListView list = page.findViewById(R.id.list);
        List<?> items = index == CONTACTS ? book.contacts : book.calls;
        ((TextView) page.findViewById(R.id.reload_text)).setText(downloading != 0 ? R.string.phone_updating
                : index == CONTACTS ? R.string.phone_update_contacts : R.string.phone_update_calls);
        if (all || list.getAdapter() == null || list.getTag() != items) {
            list.setTag(items);
            boolean letters = index == CONTACTS && items.size() >= LONG_LIST;
            list.setFastScrollEnabled(false); // Sonst bleiben die Buchstaben der vorigen Liste.
            list.setAdapter(index == CONTACTS ? new PhoneRows.Contacts(this, book.contacts)
                    : new PhoneRows.Calls(this, book));
            list.setFastScrollEnabled(letters);
            list.setFastScrollAlwaysVisible(letters);
        }
    }

    private void download(int index) {
        if (downloading != 0) {
            return;
        }
        downloading = index == CONTACTS ? CarBluetooth.DOWNLOAD_CONTACTS : CarBluetooth.DOWNLOAD_CALLS;
        downloadSteps = 0;
        quietSteps = 0;
        downloadEmpty = false;
        bluetooth.download(downloading);
        findViewById(R.id.call_bar).postDelayed(downloadStep, DOWNLOAD_STEP_MS);
        show();
    }

    private void continueDownload() {
        downloadSteps++;
        quietSteps++;
        List<?> items = downloading == CarBluetooth.DOWNLOAD_CONTACTS ? book.contacts : book.calls;
        if (downloadSteps >= DOWNLOAD_STEPS && quietSteps > 1 || !items.isEmpty() && quietSteps > DOWNLOAD_QUIET_STEPS) {
            downloading = 0;
            downloadEmpty = items.isEmpty();
            show();
        } else {
            loadBook();
            findViewById(R.id.call_bar).postDelayed(downloadStep, DOWNLOAD_STEP_MS);
        }
    }

    // Musik

    /** Läuft auf dem Handy schon Musik, gehört sie auf die Lautsprecher. */
    private void followMusic() {
        if (tab == MUSIC && bluetooth.music().playing && !soundTaken) {
            takeSound();
        }
    }

    private void takeSound() {
        soundTaken = true;
        bluetooth.takeSound();
    }

    private void showMusic(View page) {
        CarBluetooth.Music music = bluetooth.music();
        boolean titled = !music.title.isEmpty();
        ((TextView) page.findViewById(R.id.music_phone)).setText(bluetooth.status().phone.name);
        ((TextView) page.findViewById(R.id.music_title)).setText(titled ? music.title : getString(R.string.phone_no_title));
        TextView artist = page.findViewById(R.id.music_artist);
        artist.setText(titled ? music.artist : getString(R.string.phone_no_title_hint));
        TextView album = page.findViewById(R.id.music_album);
        album.setText(music.album);
        album.setVisibility(music.album.isEmpty() ? View.GONE : View.VISIBLE);
        ImageButton play = page.findViewById(R.id.music_play);
        play.setImageResource(music.playing ? R.drawable.ic_pause : R.drawable.ic_play);
        play.setContentDescription(getString(music.playing ? R.string.pause : R.string.play));
        ((TimeLine) page.findViewById(R.id.music_time)).show(music, accent());
    }

    // Geräte

    private void showDevices(View page) {
        CarBluetooth.Status status = bluetooth.status();
        List<BtDevice> devices = new ArrayList<>(status.paired);
        for (BtDevice found : bluetooth.found()) {
            if (!bluetooth.isPaired(found)) {
                devices.add(found);
            }
        }
        ListView list = page.findViewById(R.id.devices);
        PhoneRows.Devices rows = (PhoneRows.Devices) list.getAdapter();
        if (rows == null) {
            list.setAdapter(new PhoneRows.Devices(this, bluetooth, devices));
        } else {
            rows.replace(devices);
        }
        TextView empty = page.findViewById(R.id.devices_empty);
        empty.setVisibility(devices.isEmpty() ? View.VISIBLE : View.GONE);
        empty.setText(!status.enabled ? R.string.phone_bluetooth_off : status.searching ? R.string.phone_searching_hint
                : R.string.phone_none_paired);
        TextView search = page.findViewById(R.id.devices_search);
        search.setText(status.searching ? R.string.phone_searching : R.string.phone_search);
        search.setEnabled(status.enabled);
        search.setAlpha(status.enabled ? 1 : 0.4f);
        TileDrawable.setActive(search, status.searching);
        ((SwitchView) page.findViewById(R.id.power_state)).show(status.enabled, accent());
        ((SwitchView) page.findViewById(R.id.connect_state)).show(status.autoConnect, accent());
        ((SwitchView) page.findViewById(R.id.answer_state)).show(status.autoAnswer, accent());
        TextView radio = page.findViewById(R.id.devices_radio);
        radio.setText(status.pin.isEmpty() ? getString(R.string.phone_radio, status.name)
                : getString(R.string.phone_radio_pin, status.name, status.pin));
        radio.setVisibility(status.name.isEmpty() ? View.INVISIBLE : View.VISIBLE);
    }

    private void choose(BtDevice device) {
        if (bluetooth.isBusy(device)) {
            return;
        }
        if (device.is(bluetooth.status().phone)) {
            bluetooth.disconnect(device);
        } else if (bluetooth.isPaired(device)) {
            bluetooth.connect(device);
        } else {
            bluetooth.pair(device);
        }
    }

    /** Löschen braucht zwei Tipps: Der erste macht aus dem Papierkorb eine rote Taste. */
    void showRemove(View box, BtDevice device, boolean paired) {
        box.setVisibility(paired ? View.VISIBLE : View.GONE);
        boolean asking = device.address.equals(removing);
        box.findViewById(R.id.phone_remove_icon).setVisibility(asking ? View.GONE : View.VISIBLE);
        box.findViewById(R.id.phone_remove_text).setVisibility(asking ? View.VISIBLE : View.GONE);
        box.setOnClickListener(v -> {
            if (device.address.equals(removing)) {
                removing = null;
                bluetooth.unpair(device);
                return;
            }
            removing = device.address;
            findViewById(R.id.call_bar).postDelayed(() -> {
                if (device.address.equals(removing)) {
                    removing = null;
                    show();
                }
            }, REMOVE_MS);
            show();
        });
    }

    // Gespräch

    private void showCall() {
        View bar = findViewById(R.id.call_bar);
        bar.removeCallbacks(tick);
        Call call = bluetooth.call();
        boolean visible = call != null && bluetooth.state() != CarBluetooth.State.FAILED;
        bar.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (!visible) {
            return;
        }
        String name = book.nameOf(call.number);
        ((TextView) findViewById(R.id.call_name)).setText(!name.isEmpty() ? name
                : call.number.isEmpty() ? getString(R.string.phone_call) : PhoneBook.format(call.number));
        TextView state = findViewById(R.id.call_state);
        switch (call.state) {
            case DIALING:
                state.setText(R.string.phone_dialing);
                break;
            case RINGING:
                state.setText(R.string.phone_ringing);
                break;
            case HELD:
                state.setText(R.string.phone_held);
                break;
            default:
                state.setText(getString(bluetooth.status().talking ? R.string.phone_talking : R.string.phone_talking_on_phone,
                        ProgressView.time(SystemClock.elapsedRealtime() - call.since)));
                bar.postDelayed(tick, 1000);
        }
        boolean ringing = call.state == Call.State.RINGING;
        findViewById(R.id.call_accept).setVisibility(ringing ? View.VISIBLE : View.GONE);
        TextView change = findViewById(R.id.call_switch);
        change.setVisibility(call.state == Call.State.ACTIVE ? View.VISIBLE : View.GONE);
        change.setText(bluetooth.status().talking ? R.string.phone_to_phone : R.string.phone_to_car);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("phone", Context.MODE_PRIVATE);
    }
}
