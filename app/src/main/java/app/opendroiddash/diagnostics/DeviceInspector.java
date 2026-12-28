package app.opendroiddash.diagnostics;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.media.session.MediaController;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.WindowManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import app.opendroiddash.apps.AppRepository;
import app.opendroiddash.fields.AppFinder;
import app.opendroiddash.fields.Field;
import app.opendroiddash.home.HomeController;
import app.opendroiddash.media.NowPlaying;
import app.opendroiddash.safety.CrashGuard;
import app.opendroiddash.sound.Sound;
import app.opendroiddash.util.Words;

/** Sammelt Geräteinformationen, ausschließlich lesend. Nicht im UI-Thread aufrufen. */
final class DeviceInspector {
    private final Context context;
    private final PackageManager pm;

    /** @param appContext keine Activity: deren Pixeldichte ist an den Entwurf angepasst. */
    DeviceInspector(Context appContext) {
        context = appContext;
        pm = appContext.getPackageManager();
    }

    Report inspect() {
        Report report = new Report();
        android(report.section("Android"));
        processor(report.section("Processor"));
        memory(report.section("Memory"));
        display(report.section("Display"));
        hardware(report.section("Hardware"));
        launchers(report.section("Launcher, CarPlay and radio"));
        apps(report.section("Launchable apps"));
        vendorPackages(report.section("Vendor packages"));
        String crash = CrashGuard.lastCrash(context);
        if (crash != null) {
            report.section("Last crash").row("Details", crash);
        }
        return report;
    }

    private void android(Report.Section s) {
        int api = Build.VERSION.SDK_INT;
        int proven = AndroidVersions.provenApi();
        boolean plausible = AndroidVersions.isPlausible(Build.VERSION.RELEASE, api)
                && proven <= api && !(api >= 26 && proven < 26);
        String expected = AndroidVersions.releaseFor(api);
        s.row("Displayed version", Build.VERSION.RELEASE)
                .row("API level", api + (expected == null ? "" : " (= Android " + expected + ")"))
                .row("System classes present up to at least", proven == 0 ? null : "API " + proven)
                .row("Verdict", plausible ? "version and API level match"
                        : "MISMATCH: the displayed version is probably wrong")
                .row("Security patch", Build.VERSION.SDK_INT >= 23
                        ? Build.VERSION.SECURITY_PATCH : null)
                .row("Kernel", System.getProperty("os.version"))
                .row("Build", Build.DISPLAY)
                .row("Fingerprint", Build.FINGERPRINT)
                .row("OpenDroidDash", version(context.getPackageName()));
    }

    private void processor(Report.Section s) {
        s.row("Platform (ro.board.platform)", systemProperty("ro.board.platform"))
                .row("MediaTek platform", systemProperty("ro.mediatek.platform"))
                .row("SoC model", Build.VERSION.SDK_INT >= 31 ? Build.SOC_MODEL : null)
                .row("Hardware", Build.HARDWARE)
                .row("Hardware (/proc/cpuinfo)", cpuInfoHardware())
                .row("Board", Build.BOARD)
                .row("Architectures (ABI)", TextUtils.join(", ", Build.SUPPORTED_ABIS))
                .row("Kernel architecture", System.getProperty("os.arch"))
                .row("Active cores", Runtime.getRuntime().availableProcessors())
                .row("Present cores", firstLine("/sys/devices/system/cpu/present"))
                .row("Maximum clock", maxFrequency());
    }

    private void memory(Report.Section s) {
        ActivityManager manager =
                (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        manager.getMemoryInfo(memory);
        StatFs data = new StatFs(Environment.getDataDirectory().getPath());
        s.row("RAM total (usable by Android)", megabytes(memory.totalMem))
                .row("RAM free", megabytes(memory.availMem))
                .row("Low RAM device", manager.isLowRamDevice() ? "yes" : "no")
                .row("Memory limit per app", manager.getMemoryClass() + " MB")
                .row("Storage total", megabytes(data.getTotalBytes()))
                .row("Storage free", megabytes(data.getAvailableBytes()));
    }

    @SuppressWarnings("deprecation") // Der Ersatz existiert erst ab API 30.
    private void display(Report.Section s) {
        Display display = ((WindowManager) context.getSystemService(Context.WINDOW_SERVICE))
                .getDefaultDisplay();
        DisplayMetrics real = new DisplayMetrics();
        display.getRealMetrics(real);
        DisplayMetrics usable = new DisplayMetrics();
        display.getMetrics(usable);
        Configuration config = context.getResources().getConfiguration();
        s.row("Resolution", real.widthPixels + " × " + real.heightPixels + " px")
                .row("Usable by apps", usable.widthPixels + " × " + usable.heightPixels + " px")
                .row("Density", real.densityDpi + " dpi (factor " + real.density + ")")
                .row("Size in dp", config.screenWidthDp + " × " + config.screenHeightDp
                        + ", smallest width " + config.smallestScreenWidthDp)
                .row("Refresh rate",
                        Words.format("%.1f Hz", display.getRefreshRate()));
    }

    private void hardware(Report.Section s) {
        s.row("Manufacturer", Build.MANUFACTURER)
                .row("Model", Build.MODEL)
                .row("Device / product", Build.DEVICE + " / " + Build.PRODUCT)
                .row("GPS", feature(PackageManager.FEATURE_LOCATION_GPS))
                .row("Bluetooth", feature(PackageManager.FEATURE_BLUETOOTH))
                .row("Wi-Fi", feature(PackageManager.FEATURE_WIFI))
                .row("USB host", feature(PackageManager.FEATURE_USB_HOST))
                .row("Multitouch", feature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH));
    }

    private void launchers(Report.Section s) {
        s.row("OpenDroidDash is default", HomeController.isDefault(context) ? "yes" : "no");
        for (ResolveInfo info : HomeController.otherLaunchers(context)) {
            s.row("Launcher: " + info.loadLabel(pm), describe(info));
        }
        AppFinder finder = new AppFinder(context);
        ResolveInfo carPlay = finder.carPlay();
        s.row("ZLINK5", carPlay != null ? describe(carPlay)
                : AppFinder.isZlinkInstalled(context) ? "installed, but cannot be started"
                : "not found");
        ResolveInfo radio = finder.radio();
        s.row("FM radio app", radio == null ? "not found" : describe(radio));
        s.row("Equalizer", Sound.get(context).describe());
        List<MediaController> sessions = NowPlaying.active(context);
        s.row("Access to track titles", sessions == null ? "not allowed" : "allowed");
        for (MediaController session : sessions == null ? new ArrayList<MediaController>() : sessions) {
            s.row("Reports media", session.getPackageName()
                    + (session.getMetadata() == null ? ", without title" : ", with title"));
        }
        if (sessions != null && sessions.isEmpty()) {
            s.row("Reports media", "no app right now");
        }
        for (Map.Entry<Field, Field.Content> entry : Field.loadAll(context, 1).entrySet()) {
            Field.Content content = entry.getValue();
            s.row("Field " + entry.getKey().name(), content.title + (content.app == null ? ""
                    : ", " + content.app.flattenToShortString()));
        }
    }

    private void apps(Report.Section s) {
        for (ResolveInfo info : AppRepository.queryLaunchable(context)) {
            s.row(info.loadLabel(pm).toString(), describe(info));
        }
    }

    /** Auch Dienste ohne Startsymbol, die in der Liste der startbaren Apps fehlen. */
    private void vendorPackages(Report.Section s) {
        for (String name : new RadioApps(context).packages) {
            s.row(name, version(name));
        }
    }

    private String describe(ResolveInfo info) {
        return AppRepository.componentOf(info).flattenToShortString() + ", "
                + version(info.activityInfo.packageName);
    }

    private String version(String packageName) {
        try {
            PackageInfo info = pm.getPackageInfo(packageName, 0);
            return "Version " + info.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "version unknown";
        }
    }

    private String feature(String name) {
        return pm.hasSystemFeature(name) ? "reported" : "not reported";
    }

    private static String megabytes(long bytes) {
        return Words.format("%,d MB", bytes / (1024 * 1024));
    }

    private static String maxFrequency() {
        String khz = firstLine("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq");
        try {
            return khz == null ? null : Long.parseLong(khz) / 1000 + " MHz";
        } catch (NumberFormatException e) {
            return khz;
        }
    }

    private static String cpuInfoHardware() {
        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/cpuinfo"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("Hardware")) {
                    return line.substring(line.indexOf(':') + 1);
                }
            }
        } catch (IOException e) {
            // Von der Firmware gesperrt: wird als "nicht verfügbar" angezeigt.
        }
        return null;
    }

    private static String firstLine(String path) {
        File file = new File(path);
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            return reader.readLine();
        } catch (IOException e) {
            return null;
        }
    }

    /** getprop ist ein normaler Systembefehl und braucht weder Root noch Berechtigungen. */
    private static String systemProperty(String name) {
        try {
            Process process = new ProcessBuilder("getprop", name).start();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                return reader.readLine();
            } finally {
                process.destroy();
            }
        } catch (IOException e) {
            return null;
        }
    }
}
