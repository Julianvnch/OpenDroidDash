package app.opendroiddash.apps;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import app.opendroiddash.R;

/**
 * Eigene Symbole für gängige Apps wie Kalender oder Kamera, damit die App-Übersicht einheitlich
 * aussieht. Marken wie Spotify oder Google Maps behalten ihr Logo.
 */
enum AppSymbols {
    CARPLAY(R.drawable.app_carplay, "zlink|zlink\\d|carplay|androidauto", "zlink"),
    RADIO(R.drawable.app_radio, "radio|fm|fmradio|radiofm|ukw|ukwradio|funk", "fmradio"),
    BLUETOOTH(R.drawable.app_bluetooth, "bluetooth|bt|btmusic|btmusik|bluetoothmusic|bluetoothmusik", ""),
    PHONE(R.drawable.app_phone, "telefon|phone|btphone|bttelefon|bluetoothphone|bluetoothtelefon", "dialer"),
    CONTACTS(R.drawable.app_contacts, "kontakte|contacts|telefonbuch|phonebook", "contacts"),
    MESSAGES(R.drawable.app_messages, "nachrichten|messages|messaging|sms|smsmms", "messaging|mms"),
    MUSIC(R.drawable.app_music, "musik|music|musikplayer|musicplayer|audioplayer", "music"),
    VIDEO(R.drawable.app_video, "video|videos|videoplayer|movies|filme", "video|videoplayer"),
    NAVIGATION(R.drawable.app_navigation, "navigation|navi|gps", ""),
    CALENDAR(R.drawable.app_calendar, "kalender|calendar", "calendar"),
    CAMERA(R.drawable.app_camera, "kamera|camera|rückfahrkamera|dashcam|dvr", "camera|camera2"),
    CLOCK(R.drawable.app_clock, "uhr|clock|wecker|alarm", "deskclock"),
    FILES(R.drawable.app_files, "dateien|files|dateimanager|filemanager|explorer|esdateiexplorer"
            + "|downloads", "documentsui|filemanager"),
    GALLERY(R.drawable.app_gallery, "galerie|gallery|bilder|fotos|photos", "gallery|gallery3d"),
    CALCULATOR(R.drawable.app_calculator, "rechner|taschenrechner|calculator", "calculator|calculator2"),
    BROWSER(R.drawable.app_browser, "browser|internet", "browser|browser2"),
    MAIL(R.drawable.app_mail, "email|mail", "email"),
    SEARCH(R.drawable.app_search, "suche|search", "quicksearchbox"),
    RECORDER(R.drawable.app_recorder, "recorder|soundrecorder|voicerecorder|diktiergerät", "soundrecorder"),
    SOUND(R.drawable.app_sound, "equalizer|eq|dsp|klang|sound|audio|ausgleich", "equalizer|dsp"),
    WEATHER(R.drawable.app_weather, "wetter|weather", "weather"),
    MANUAL(R.drawable.app_manual, "anweisungen|anleitung|handbuch|manual|userguide", "autouserguide"),
    CAR_SETTINGS(R.drawable.app_carsettings, "autoeinstellungen|carsettings|fahrzeugeinstellungen", "autosetting"),
    VIDEO_IN(R.drawable.app_videoin, "avin|aux|auxin|videoin", ""),
    CAR_INFO(R.drawable.app_carinfo, "carinfo|fahrzeuginfo|fahrzeug|auto", "autocan"),
    CANBUS(R.drawable.app_canbus, "canbus|canbusupgrade|canbusupdate", "canupgrade"),
    MCU(R.drawable.app_mcu, "mcu|mcuupgrade|mcuupdate", "mcuupgrade"),
    UPDATE(R.drawable.app_update, "lokalesupgrade|lokalesupdate|systemupdate|upgrade|update", "autoupdate"),
    SCREENSAVER(R.drawable.app_screensaver, "screensaver|bildschirmschoner", "screensaver"),
    STEERING_WHEEL(R.drawable.app_steering, "swc|lenkradtasten|steeringwheel", "swc"),
    THEME(R.drawable.app_theme, "theme|themes|design|designs", "themepicker"),
    TYRES(R.drawable.app_tyres, "tpms|reifendruck", ""),
    SETTINGS(R.drawable.app_settings, "einstellungen|settings|setup", "settings");

    /** Apps mit bekanntem Logo, auch wenn ihr Name allgemein klingt („Fotos“). */
    private static final List<String> BRANDS = Arrays.asList("com.google.android.apps.photos",
            "com.google.android.apps.youtube.music", "com.google.android.apps.maps",
            "com.spotify.music");

    private final int icon;
    private final String labels;
    private final String packageParts;

    AppSymbols(int icon, String labels, String packageParts) {
        this.icon = icon;
        this.labels = labels;
        this.packageParts = packageParts;
    }

    /**
     * Symbol der App oder 0. Der Name zählt vor dem Paket. Das Paket zählt nur bei
     * vorinstallierten Apps und nur mit seinem letzten Teil.
     */
    static int find(String packageName, String label, boolean systemApp) {
        if (BRANDS.contains(packageName)) {
            return 0;
        }
        String name = label.toLowerCase(Locale.ROOT).replaceAll("[\\s_/&-]", "");
        for (AppSymbols symbol : values()) {
            if (name.matches(symbol.labels)) {
                return symbol.icon;
            }
        }
        String part = packageName.substring(packageName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        for (AppSymbols symbol : values()) {
            if (systemApp && part.matches(symbol.packageParts)) {
                return symbol.icon;
            }
        }
        return 0;
    }
}
