package app.opendroiddash.library;

import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.SectionIndexer;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import app.opendroiddash.R;
import app.opendroiddash.media.ProgressView;
import app.opendroiddash.media.Track;

/** Zeilen und Kacheln der Musikseite, samt Buchstaben zum schnellen Blättern. */
abstract class Rows<T> extends BaseAdapter implements SectionIndexer {
    private static final int WHITE = 0xFFFFFFFF;

    final LibraryActivity page;
    private final List<T> items;
    private final int layout;
    private final Letters letters;

    private Rows(LibraryActivity page, List<T> items, int layout, List<String> names) {
        this.page = page;
        this.items = items;
        this.layout = layout;
        letters = new Letters(names);
    }

    /** Zeichnet sichtbare Zeilen neu, etwa nach einem Titelwechsel. */
    static void refresh(View view) {
        if (view instanceof AbsListView) {
            ((AbsListView) view).invalidateViews();
        } else if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                refresh(((ViewGroup) view).getChildAt(i));
            }
        }
    }

    abstract void show(View row, T item);

    @Override
    public View getView(int position, View row, ViewGroup parent) {
        View view = row != null ? row : page.inflateRow(layout, parent);
        show(view, items.get(position));
        return view;
    }

    static void text(View row, int id, String text) {
        TextView view = row.findViewById(id);
        view.setText(text);
        view.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    static void cover(View row, String path) {
        ImageView view = row.findViewById(R.id.cover);
        Covers.show(view, path, view.getLayoutParams().width);
    }

    /** Hebt hervor, was gerade läuft. */
    void mark(View row, boolean current) {
        ((TextView) row.findViewById(R.id.song_title))
                .setTextColor(current ? page.accent() : WHITE);
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public Object getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public Object[] getSections() {
        return letters.names;
    }

    @Override
    public int getPositionForSection(int section) {
        return letters.start(section);
    }

    @Override
    public int getSectionForPosition(int position) {
        return letters.sectionAt(position);
    }

    static final class Songs extends Rows<Song> {
        Songs(LibraryActivity page, List<Song> songs) {
            super(page, songs, R.layout.item_song, titles(songs));
        }

        private static List<String> titles(List<Song> songs) {
            List<String> titles = new ArrayList<>(songs.size());
            for (Song song : songs) {
                titles.add(song.title);
            }
            return titles;
        }

        @Override
        void show(View row, Song song) {
            Track track = page.track();
            boolean current = track != null && song.path.equals(track.id);
            text(row, R.id.song_title, song.title);
            text(row, R.id.song_artist, song.artist);
            text(row, R.id.song_duration, song.duration == 0 ? "" : ProgressView.time(song.duration));
            cover(row, song.path);
            mark(row, current);
            PlayingView playing = row.findViewById(R.id.song_playing);
            playing.setVisibility(current ? View.VISIBLE : View.GONE);
            playing.show(page.accent(), current && track.playing);
        }
    }

    static final class Groups extends Rows<Group> {
        private final int tab;

        Groups(LibraryActivity page, List<Group> groups, int tab) {
            super(page, groups, tab == 1 ? R.layout.item_album : R.layout.item_song, names(groups));
            this.tab = tab;
        }

        private static List<String> names(List<Group> groups) {
            List<String> names = new ArrayList<>(groups.size());
            for (Group group : groups) {
                names.add(group.name);
            }
            return names;
        }

        @Override
        void show(View row, Group group) {
            text(row, R.id.song_title, page.name(group, tab));
            String artist = tab == 1 ? group.artist() : "";
            text(row, R.id.song_artist, artist.isEmpty() ? page.count(group.songs.size()) : artist);
            cover(row, group.songs.get(0).path);
            mark(row, page.track() != null && group.contains(page.track().id));
            if (tab != 1) {
                row.findViewById(R.id.song_more).setVisibility(View.VISIBLE);
            }
        }
    }
}
