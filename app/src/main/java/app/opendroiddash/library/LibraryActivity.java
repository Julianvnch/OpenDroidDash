package app.opendroiddash.library;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.GridView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.util.List;

import app.opendroiddash.R;
import app.opendroiddash.media.NowPlaying;
import app.opendroiddash.media.PlayerActivity;
import app.opendroiddash.media.Track;
import app.opendroiddash.trips.TripTexts;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.ui.PagerView;
import app.opendroiddash.ui.TileDrawable;
import app.opendroiddash.util.Background;
import app.opendroiddash.util.Launch;

/** Eigene Musik auf dem Radio und auf USB-Sticks: Titel, Alben, Interpreten und Ordner zum Wischen. */
public final class LibraryActivity extends BaseActivity implements PagerView.Pages {
    private static final int REQUEST_STORAGE = 2;
    private static final String KEY_TAB = "tab";
    private static final int[] TABS = {R.id.tab_songs, R.id.tab_albums, R.id.tab_artists, R.id.tab_folders};
    private static final int[] TAB_NAMES = {R.string.songs, R.string.albums, R.string.artists, R.string.folders};
    /** Erst bei längeren Listen lohnt sich der Griff mit den Buchstaben. */
    private static final int LONG_LIST = 40;

    /** Alles Gefundene, sortiert und gruppiert. */
    private static final class Contents {
        final List<Song> songs;
        final List<Group> albums;
        final List<Group> artists;
        final List<Group> folders;

        final List<String> unread;

        Contents(Library library) {
            songs = library.songs;
            unread = library.unread;
            albums = Group.of(songs, Group.Kind.ALBUM);
            artists = Group.of(songs, Group.Kind.ARTIST);
            folders = Group.of(songs, Group.Kind.FOLDER);
        }

        List<Group> groups(int tab) {
            return tab == 1 ? albums : tab == 2 ? artists : folders;
        }
    }

    /** Zuletzt gefundene Musik, damit die Seite sofort wieder da ist. */
    private static Contents contents;

    private final Parcelable[] scrolled = new Parcelable[TABS.length];
    private final BroadcastReceiver storage = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            load();
        }
    };
    private NowPlaying music;
    private Track track;
    private PagerView pager;
    private View groupPage;
    private int tab;
    private Group group;
    private boolean rationaleBefore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_library);
        tab = prefs().getInt(KEY_TAB, 0);
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            TextView view = findViewById(TABS[i]);
            view.setText(TAB_NAMES[i]);
            view.setOnClickListener(v -> {
                if (index == tab + 1 || index == tab - 1) {
                    pager.turnBy(index - tab);
                } else {
                    pager.show(index, TABS.length);
                }
            });
        }
        pager = findViewById(R.id.pager);
        pager.setUp(createPage(), createPage(), this);
        groupPage = findViewById(R.id.group_page);
        findViewById(R.id.back).setOnClickListener(v -> closeGroup());
        findViewById(R.id.group_play).setOnClickListener(v -> play(group.songs, 0, false));
        findViewById(R.id.group_shuffle).setOnClickListener(v -> shuffle(group.songs));
        findViewById(R.id.allow).setOnClickListener(v -> askForAccess());
        setUpBar();
        if (savedInstanceState == null && !isAllowed()) {
            askForAccess();
        }
    }

    private void setUpBar() {
        ImageView cover = findViewById(R.id.bar_cover);
        music = new NowPlaying(this, getResources().getDimensionPixelSize(R.dimen.cover_bar), dp(8), this::showTrack)
                .ownOnly();
        findViewById(R.id.player_bar).setOnClickListener(v -> {
            startActivity(PlayerActivity.from(this, cover));
            overridePendingTransition(0, 0); // Das Cover wächst aus der Leiste heraus.
        });
        findViewById(R.id.bar_previous).setOnClickListener(v -> track.previous());
        findViewById(R.id.bar_play).setOnClickListener(v -> track.togglePlay());
        findViewById(R.id.bar_next).setOnClickListener(v -> track.next());
    }

    private View createPage() {
        View page = getLayoutInflater().inflate(R.layout.view_library_page, pager, false);
        page.setTag(-1);
        return page;
    }

    /** Kein Eintrag der Symbolleiste. */
    @Override
    protected int railItem() {
        return 0;
    }

    @Override
    @SuppressLint("UnspecifiedRegisterReceiverFlag") // Von fremden Apps käme höchstens ein unnötiges Neuladen.
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(Intent.ACTION_MEDIA_MOUNTED);
        filter.addAction(Intent.ACTION_MEDIA_UNMOUNTED);
        filter.addAction(Intent.ACTION_MEDIA_BAD_REMOVAL);
        filter.addAction(Intent.ACTION_MEDIA_SCANNER_FINISHED);
        filter.addDataScheme("file");
        registerReceiver(storage, filter);
        show();
        load();
    }

    @Override
    protected void onStop() {
        super.onStop();
        unregisterReceiver(storage);
    }

    @Override
    protected void onResume() {
        super.onResume();
        music.start();
    }

    @Override
    protected void onPause() {
        super.onPause();
        music.stop();
    }

    @Override
    public void onBackPressed() {
        if (group != null) {
            closeGroup();
        } else {
            super.onBackPressed();
        }
    }

    private boolean isAllowed() {
        return Build.VERSION.SDK_INT < 23
                || checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void askForAccess() {
        if (Build.VERSION.SDK_INT >= 23) {
            rationaleBefore = shouldShowRequestPermissionRationale(Manifest.permission.READ_EXTERNAL_STORAGE);
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, REQUEST_STORAGE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        if (requestCode != REQUEST_STORAGE || results.length == 0) {
            return;
        }
        if (results[0] == PackageManager.PERMISSION_GRANTED) {
            show();
            load();
        } else if (Build.VERSION.SDK_INT >= 23 && !rationaleBefore
                && !shouldShowRequestPermissionRationale(Manifest.permission.READ_EXTERNAL_STORAGE)) {
            // Android fragt nicht mehr: Die Freigabe geht nur noch über die App-Info.
            Launch.appInfo(this, getPackageName());
        }
    }

    private void load() {
        if (!isAllowed()) {
            return;
        }
        PlaybackService.restore(this);
        Context app = getApplicationContext();
        Background.run(() -> new Contents(Library.load(app)), loaded -> {
            contents = loaded;
            if (isDestroyed()) {
                return;
            }
            show();
            Tags.read(app, loaded.unread, () -> {
                if (!isDestroyed()) {
                    load();
                }
            });
        });
    }

    /** Baut die Listen neu auf und bleibt dabei an derselben Stelle. */
    private void show() {
        boolean allowed = isAllowed();
        boolean empty = !allowed || contents == null || contents.songs.isEmpty();
        findViewById(R.id.message_box).setVisibility(empty ? View.VISIBLE : View.GONE);
        findViewById(R.id.allow).setVisibility(allowed ? View.GONE : View.VISIBLE);
        ((TextView) findViewById(R.id.message)).setText(!allowed ? R.string.music_no_access
                : contents == null ? R.string.loading : R.string.music_none);
        if (group != null) {
            group = empty ? null : sameGroup();
        }
        findViewById(R.id.tabs).setVisibility(group == null ? View.VISIBLE : View.GONE);
        findViewById(R.id.group_header).setVisibility(group == null ? View.GONE : View.VISIBLE);
        pager.setVisibility(empty || group != null ? View.GONE : View.VISIBLE);
        groupPage.setVisibility(group == null ? View.GONE : View.VISIBLE);
        if (group != null) {
            showGroup();
        }
        if (empty) {
            onPageChanged(tab, TABS.length);
        } else {
            pager.show(tab, TABS.length);
        }
    }

    /** Dieselbe Gruppe nach dem Neuladen, oder null, wenn ihr Stick fehlt. */
    private Group sameGroup() {
        for (Group now : contents.groups(tab)) {
            if (now.key.equals(group.key)) {
                return now;
            }
        }
        return null;
    }

    private void openGroup(Group opened) {
        group = opened;
        groupPage.setTag(null); // Neue Gruppe, also oben beginnen.
        show();
    }

    private void closeGroup() {
        group = null;
        show();
    }

    private void showGroup() {
        ((TextView) findViewById(R.id.group_name)).setText(name(group, tab));
        ((TextView) findViewById(R.id.group_details)).setText(details(group));
        ListView list = groupPage.findViewById(R.id.list);
        Parcelable position = group.key.equals(groupPage.getTag()) ? list.onSaveInstanceState() : null;
        groupPage.setTag(group.key);
        fill(list, new Rows.Songs(this, group.songs), position);
        list.setOnItemClickListener((parent, view, index, id) -> play(group.songs, index, isShuffling()));
    }

    private String details(Group group) {
        String details = count(group.songs.size());
        long duration = 0;
        for (Song song : group.songs) {
            if (song.duration == 0) {
                return details;
            }
            duration += song.duration;
        }
        String artist = tab == 1 ? group.artist() : "";
        return (artist.isEmpty() ? "" : artist + " · ") + details + " · " + TripTexts.duration((int) (duration / 1000));
    }

    String count(int songs) {
        return getResources().getQuantityString(R.plurals.song_count, songs, songs);
    }

    String name(Group group, int tab) {
        return !group.name.isEmpty() ? group.name
                : getString(tab == 1 ? R.string.unknown_album : R.string.unknown_artist);
    }

    @Override
    public void bind(View page, int target) {
        ListView list = page.findViewById(R.id.list);
        GridView grid = page.findViewById(R.id.grid);
        int before = (int) page.getTag();
        if (before >= 0) {
            scrolled[before] = (before == 1 ? grid : list).onSaveInstanceState();
        }
        page.setTag(target);
        boolean albums = target == 1;
        list.setVisibility(albums ? View.GONE : View.VISIBLE);
        grid.setVisibility(albums ? View.VISIBLE : View.GONE);
        if (target == 0) {
            bindSongs(list);
            return;
        }
        List<Group> groups = contents.groups(target);
        showShuffleAll(list, false);
        AbsListView view = albums ? grid : list;
        fill(view, new Rows.Groups(this, groups, target), scrolled[target]);
        view.setOnItemClickListener((parent, row, index, id) -> openGroup(groups.get(index)));
    }

    private void bindSongs(ListView list) {
        List<Song> songs = contents.songs;
        list.setAdapter(null);
        showShuffleAll(list, true);
        fill(list, new Rows.Songs(this, songs), scrolled[0]);
        list.setOnItemClickListener((parent, view, index, id) -> play(songs, index - list.getHeaderViewsCount(), isShuffling()));
    }

    /** Erste Zeile der Titel; die Ansichten wechseln beim Blättern zwischen den Listen. */
    private void showShuffleAll(ListView list, boolean visible) {
        View row = (View) list.getTag();
        if (row == null && visible) {
            row = getLayoutInflater().inflate(R.layout.item_shuffle_all, list, false);
            applyLook(row);
            row.findViewById(R.id.shuffle_all).setOnClickListener(v -> shuffle(contents.songs));
            list.setTag(row);
        }
        if (row != null) {
            list.removeHeaderView(row);
        }
        if (visible) {
            ((TextView) row.findViewById(R.id.song_count)).setText(count(contents.songs.size()));
            list.addHeaderView(row, null, false);
        }
    }

    private static void fill(AbsListView view, ListAdapter adapter, Parcelable position) {
        view.setAdapter(adapter);
        view.setFastScrollEnabled(adapter.getCount() > LONG_LIST);
        view.setFastScrollAlwaysVisible(adapter.getCount() > LONG_LIST);
        if (position != null) {
            view.onRestoreInstanceState(position);
        }
    }

    @Override
    public void onPageChanged(int page, int count) {
        tab = page;
        prefs().edit().putInt(KEY_TAB, page).apply();
        for (int i = 0; i < TABS.length; i++) {
            TileDrawable.setActive(findViewById(TABS[i]), i == page);
        }
    }

    private SharedPreferences prefs() {
        return getSharedPreferences("music", MODE_PRIVATE);
    }

    /** Ein angetippter Titel ändert die Reihenfolge nicht, eingeschalteter Zufall bleibt an. */
    private boolean isShuffling() {
        return new SavedQueue(this).shuffle();
    }

    private void shuffle(List<Song> songs) {
        play(songs, (int) (Math.random() * songs.size()), true);
    }

    private void play(List<Song> songs, int start, boolean shuffle) {
        PlaybackService.play(this, songs, start, shuffle);
    }

    /** Laufender Titel oder null. */
    Track track() {
        return track;
    }

    int accent() {
        return look().accent;
    }

    /** Für die Zeilen der Listen. */
    View inflateRow(int layout, ViewGroup parent) {
        View row = getLayoutInflater().inflate(layout, parent, false);
        applyLook(row);
        return row;
    }

    private void showTrack(Track now) {
        boolean marks = now == null || track == null || now.playing != track.playing || !now.id.equals(track.id);
        track = now;
        findViewById(R.id.player_bar).setVisibility(now == null ? View.GONE : View.VISIBLE);
        if (now != null) {
            ((TextView) findViewById(R.id.bar_title)).setText(now.title);
            TextView artist = findViewById(R.id.bar_artist);
            artist.setText(now.artist);
            artist.setVisibility(now.artist.isEmpty() ? View.GONE : View.VISIBLE);
            ImageView cover = findViewById(R.id.bar_cover);
            if (now.cover == null) {
                cover.setImageResource(R.drawable.cover_empty);
            } else {
                cover.setImageBitmap(now.cover);
            }
            ImageButton play = findViewById(R.id.bar_play);
            play.setImageResource(now.playing ? R.drawable.ic_pause : R.drawable.ic_play);
            play.setContentDescription(getString(now.playing ? R.string.pause : R.string.play));
            View next = findViewById(R.id.bar_next);
            next.setEnabled(now.hasNext());
            next.setAlpha(now.hasNext() ? 1 : 0.3f);
        }
        if (marks) {
            Rows.refresh(pager);
            Rows.refresh(groupPage);
        }
    }
}
