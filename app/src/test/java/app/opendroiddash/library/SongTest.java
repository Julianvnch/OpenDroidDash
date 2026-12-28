package app.opendroiddash.library;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class SongTest {
    @Test
    public void readsArtistAndTitleFromTheFileName() {
        check("U2 - Ordinary Love.flac", "U2", "Ordinary Love");
        check("03. Queen - Don't Stop Me Now.mp3", "Queen", "Don't Stop Me Now");
        check("La_Isla_Bonita-Madonna.mp3", "", "La Isla Bonita-Madonna");
        check("99 Luftballons.mp3", "", "99 Luftballons");
        check("AC-DC - T.N.T.mp3", "AC-DC", "T.N.T");
    }

    private static void check(String file, String artist, String title) {
        Song song = Song.fromFile("/storage/1234/Musik/" + file);
        assertEquals(artist, song.artist);
        assertEquals(title, song.title);
    }

    @Test
    public void survivesSavingAndLoading() {
        Song song = Song.fromLine(new Song("/a/b.mp3", "Zwei\nZeilen", "", "Al\tbum", 1234, 7).toLine());
        assertEquals("/a/b.mp3", song.path);
        assertEquals("Zwei Zeilen", song.title);
        assertEquals("Al bum", song.album);
        assertEquals(1234, song.duration);
        assertEquals(7, song.number);
        assertNull(Song.fromLine("kaputt"));
        assertEquals(3, Tags.number("3/12"));
        assertEquals(0, Tags.number(""));
        assertNull(Song.fromLine("a\tb\tc\td\tx\t1"));
    }

    @Test
    public void groupsSongs() {
        List<Song> songs = Arrays.asList(
                new Song("/s/A/2.mp3", "Zwei", "Anna", "Meer", 0, 2),
                new Song("/s/A/1.mp3", "Eins", "Bert", "meer", 0, 1),
                new Song("/t/A/x.mp3", "Ohne", "", "", 0, 0),
                new Song("/t/Ä/y.mp3", "Oben", "Änne", "Berg", 0, 0));
        List<Group> albums = Group.of(songs, Group.Kind.ALBUM);
        assertEquals("Berg", albums.get(0).name);
        assertEquals("Änne", albums.get(0).artist());
        assertEquals("Eins", albums.get(1).songs.get(0).title);
        assertEquals("verschiedene Interpreten", "", albums.get(1).artist());
        assertEquals("Unbekanntes am Ende", "", albums.get(2).name);
        assertEquals("Änne", Group.of(songs, Group.Kind.ARTIST).get(1).name);
        assertEquals("gleichnamige Ordner bleiben getrennt", 3, Group.of(songs, Group.Kind.FOLDER).size());
    }
}
