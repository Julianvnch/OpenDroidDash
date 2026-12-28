package app.opendroiddash.backup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class ArchiveTest {
    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();
    private File data;
    private File settings;
    private File zip;

    @Before
    public void setUp() throws IOException {
        data = temp.newFolder("files");
        settings = temp.newFolder("shared_prefs");
        zip = temp.newFile("sicherung.zip");
        put(data, "tankbuch.csv", "100;80000;2800;5000;1\n200;80500;2500;4500;1\n");
        put(data, "fahrten/100.fahrt", "alt");
        put(data, "fahrten/200.fahrt", "neu");
        put(data, "fahrten/uebersicht.txt", "50 900 60\n100 1000 60\n");
        put(data, "strassen.gefahren", "straßen");
        put(data, "logos/Alpha FM.png", "bild");
        put(data, "musikangaben.txt", "nicht sichern");
        put(settings, "style.xml", "rot");
        put(settings, "crash.xml", "nicht sichern");
    }

    private static void put(File folder, String name, String text) throws IOException {
        File file = new File(folder, name);
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), text.getBytes("UTF-8"));
    }

    private static String get(File folder, String name) throws IOException {
        return new String(Files.readAllBytes(new File(folder, name).toPath()), "UTF-8");
    }

    private void save() throws IOException {
        try (FileOutputStream out = new FileOutputStream(zip)) {
            Archive.write(data, settings, 1234, out);
        }
    }

    @Test
    public void aufEinemLeerenRadioIstAllesWiederDa() throws IOException {
        save();
        Archive.Info info = Archive.readInfo(zip);
        assertEquals(1234, info.time);
        assertEquals(3, info.trips); // Zwei in der Übersicht, dazu die neueste.
        assertEquals(2, info.refuels);

        File ready = new File(temp.getRoot(), "bereit");
        Archive.unpack(zip, ready);
        File newData = temp.newFolder("neu");
        File newSettings = new File(temp.getRoot(), "neue_prefs");
        assertEquals(200, Archive.apply(ready, newData, newSettings));
        assertEquals("100;80000;2800;5000;1\n200;80500;2500;4500;1\n", get(newData, "tankbuch.csv"));
        assertEquals("neu", get(newData, "fahrten/200.fahrt"));
        assertEquals("straßen", get(newData, "strassen.gefahren"));
        assertEquals("bild", get(newData, "logos/Alpha FM.png"));
        assertEquals("rot", get(newSettings, "style.xml"));
        assertFalse(new File(newData, "musikangaben.txt").exists());
        assertFalse(new File(newSettings, "crash.xml").exists());
    }

    @Test
    public void neuereFahrtenUndTankfuellungenBleiben() throws IOException {
        save();
        put(data, "tankbuch.csv", "200;1;1;1;1\n300;81000;2000;3600;1\n");
        put(data, "tankbuch.csv.bak", "halb");
        put(data, "fahrten/300.fahrt", "danach");
        put(data, "fahrten/uebersicht.txt", "200 5000 600\n");
        put(settings, "style.xml", "blau");
        File ready = new File(temp.getRoot(), "bereit");
        Archive.unpack(zip, ready);
        Archive.apply(ready, data, settings);
        // Noch einmal, als wäre der Strom ausgefallen.
        Archive.apply(ready, data, settings);
        assertEquals("100;80000;2800;5000;1\n200;80500;2500;4500;1\n300;81000;2000;3600;1\n",
                get(data, "tankbuch.csv"));
        assertFalse(new File(data, "tankbuch.csv.bak").exists());
        assertEquals("danach", get(data, "fahrten/300.fahrt"));
        assertEquals("50 900 60\n100 1000 60\n200 5000 600\n", get(data, "fahrten/uebersicht.txt"));
        assertEquals("rot", get(settings, "style.xml"));
    }

    @Test
    public void fremdeUndBeschaedigteDateien() throws IOException {
        File evil = temp.newFile("fremd.zip");
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(evil))) {
            for (String name : new String[]{"opendroiddash-backup.txt", "daten/../../boese.txt", "daten/logos/../../x",
                    "einstellungen/crash.xml", "daten/logos/a.png"}) {
                out.putNextEntry(new ZipEntry(name));
                out.write(1);
                out.closeEntry();
            }
        }
        File ready = new File(temp.getRoot(), "bereit");
        Archive.unpack(evil, ready);
        assertTrue(new File(ready, "daten/logos/a.png").isFile());
        assertEquals(1, ready.list().length);
        assertFalse(new File(temp.getRoot(), "boese.txt").exists());

        save();
        try (RandomAccessFile file = new RandomAccessFile(zip, "rw")) {
            file.seek(file.length() / 3);
            file.write(new byte[40]);
        }
        try {
            Archive.unpack(zip, null);
            fail("Beschädigte Sicherung nicht erkannt");
        } catch (IOException | IllegalArgumentException e) {
            // So soll es sein.
        }
    }
}
