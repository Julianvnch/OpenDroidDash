package app.opendroiddash.util;

import android.content.Context;
import android.text.format.DateFormat;

import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import app.opendroiddash.R;

/**
 * Schreibweise von Zahlen und Tagen in der Sprache der Texte. Neue Sprache: Ordner {@code values-xx} anlegen, der
 * Eintrag {@code language} darin schaltet auch Zahlen und Datum um. Die Vorgabe gilt nur für Tests ohne Android.
 */
public final class Words {
    private static Locale locale = Locale.GERMANY;
    private static String today = "Heute";
    private static String yesterday = "Gestern";
    private static String currency = "€";
    private static String dayAndMonth = "dd.MM.";

    private Words() {
    }

    public static void load(Context context) {
        locale = new Locale(context.getString(R.string.language), Locale.getDefault().getCountry());
        today = context.getString(R.string.today);
        yesterday = context.getString(R.string.yesterday);
        currency = context.getString(R.string.personal_currency);
        dayAndMonth = pattern("ddMM");
    }

    public static Locale locale() {
        return locale;
    }

    public static String format(String pattern, Object... values) {
        return String.format(locale, pattern, values);
    }

    /** Komma oder Punkt vor den Nachkommastellen. */
    public static char comma() {
        return DecimalFormatSymbols.getInstance(locale).getDecimalSeparator();
    }

    public static String money(String pattern, double amount) {
        return format(pattern, amount) + " " + currency();
    }

    public static String currency() {
        return currency;
    }

    public static String date(String pattern, long time) {
        return new SimpleDateFormat(pattern, locale).format(new Date(time));
    }

    /** Übliche Reihenfolge von Tag, Monat und Jahr, etwa für "yMMMd". */
    public static String pattern(String skeleton) {
        return DateFormat.getBestDateTimePattern(locale, skeleton);
    }

    /** Kurz ohne Jahr, "12.03." oder "12/03". */
    public static String dayAndMonth() {
        return dayAndMonth;
    }

    /** „Heute“, „Gestern“ oder das Datum nach dem Muster. */
    public static String day(String pattern, long time) {
        String now = date("yyyyDDD", System.currentTimeMillis());
        String before = date("yyyyDDD", System.currentTimeMillis() - 24L * 60 * 60 * 1000);
        String day = date("yyyyDDD", time);
        return day.equals(now) ? today : day.equals(before) ? yesterday : date(pattern, time);
    }
}
