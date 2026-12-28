package app.opendroiddash.diagnostics;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class AppFilesTest {
    @Rule
    public final TemporaryFolder root = new TemporaryFolder();

    @Test
    public void eigenerOrdnerKommtKomplettMit() throws IOException {
        File apk = file("app/Radio/Radio.apk");
        File odex = file("app/Radio/oat/arm/Radio.odex");
        File lib = file("app/Radio/lib/arm/libfm.so");
        file("app/Musik/Musik.apk");
        assertEquals(new TreeSet<>(Arrays.asList(apk, odex, lib)),
                AppFiles.collect(apk, Collections.<String>emptyList()).files);
    }

    @Test
    public void ausGemeinsamemOrdnerNurDieEigenenDateien() throws IOException {
        File apk = file("app/Radio.apk");
        File odex = file("app/oat/arm/Radio.odex");
        file("app/Musik.apk");
        file("app/oat/arm/Musik.odex");
        file("app/oat/arm/RadioTest.odex");
        assertEquals(new TreeSet<>(Arrays.asList(apk, odex)),
                AppFiles.collect(apk, Collections.<String>emptyList()).files);
    }

    @Test
    public void teilApksUndBibliothekenKommenMit() throws IOException {
        File apk = file("app/Radio/base.apk");
        File split = file("app/Radio/split.apk");
        File framework = file("framework/hersteller.jar");
        assertEquals(new TreeSet<>(Arrays.asList(apk, split, framework)), AppFiles.collect(apk,
                Arrays.asList(split.getPath(), framework.getPath(), "/gibt/es/nicht")).files);
    }

    @Test
    public void zipEnthaeltAppBerichtUndFehlendeDateien() throws IOException {
        File apk = file("app/Radio/Radio.apk");
        File gone = file("app/Radio/oat/arm/Radio.odex");
        AppFiles files = AppFiles.collect(apk, Collections.<String>emptyList());
        assertTrue(gone.delete());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        files.writeZip(out, "Paket: x\n", "Bericht");
        Map<String, String> zip = unzip(out.toByteArray());
        assertEquals("Radio.apk", zip.get(apk.getPath().substring(1)));
        assertEquals("Bericht", zip.get("opendroiddash-report.txt"));
        assertTrue(zip.get("contents.txt").contains("UNREADABLE: " + gone.getPath()));
        assertEquals(3, zip.size());
    }

    @Test
    public void ohneLesbareApkGiltDerExportAlsGescheitert() throws IOException {
        File apk = file("app/Radio/Radio.apk");
        AppFiles files = AppFiles.collect(apk, Collections.<String>emptyList());
        assertTrue(apk.delete());
        try {
            files.writeZip(new ByteArrayOutputStream(), "", "");
            fail();
        } catch (IOException expected) {
            // Richtig: Ein ZIP ohne APK wäre nutzlos.
        }
    }

    /** Der Inhalt ist der Dateiname. */
    private File file(String path) throws IOException {
        File file = new File(root.getRoot(), path);
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), file.getName().getBytes(StandardCharsets.UTF_8));
        return file;
    }

    private static Map<String, String> unzip(byte[] bytes) throws IOException {
        Map<String, String> result = new TreeMap<>();
        ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes));
        ZipEntry entry;
        while ((entry = zip.getNextEntry()) != null) {
            result.put(entry.getName(), read(zip));
        }
        return result;
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int value;
        while ((value = in.read()) >= 0) {
            out.write(value);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
