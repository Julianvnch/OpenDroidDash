package app.opendroiddash.phone;

import android.Manifest;
import android.accounts.Account;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.CallLog;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.telephony.PhoneNumberUtils;
import android.util.Log;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import app.opendroiddash.util.Words;

/**
 * Kontakte und Anrufliste des Handys. Der Bluetooth-Dienst des Radios legt sie in Androids
 * Telefonbuch ab, unter einem Konto mit der Adresse des Handys. OpenDroidDash liest sie nur.
 */
final class PhoneBook {
    static final String[] PERMISSIONS = {Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG};

    private static final String TAG = "PhoneBook";
    private static final String ACCOUNT_TYPE = "com.android.bluetooth.pbapsink";
    private static final int MAX_CALLS = 300;

    final List<Contact> contacts;
    final List<PastCall> calls;
    private final Map<String, String> names = new HashMap<>();

    private PhoneBook(List<Contact> contacts, List<PastCall> calls) {
        this.contacts = contacts;
        this.calls = calls;
        for (Contact contact : contacts) {
            names.put(Numbers.key(contact.number), contact.name);
        }
    }

    static PhoneBook empty() {
        return new PhoneBook(Collections.<Contact>emptyList(), Collections.<PastCall>emptyList());
    }

    static boolean isAllowed(Context context) {
        if (Build.VERSION.SDK_INT >= 23) {
            for (String permission : PERMISSIONS) {
                if (context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Name zu einer Nummer oder "". */
    String nameOf(String number) {
        String name = names.get(Numbers.key(number));
        return name == null || number.isEmpty() ? "" : name;
    }

    /** Lesbar gegliedert, sonst unverändert. */
    static String format(String number) {
        String formatted = PhoneNumberUtils.formatNumber(number, "DE");
        return formatted == null ? number : formatted;
    }

    /**
     * Nicht im UI-Thread.
     *
     * @param address Adresse des Handys, nur dessen Einträge zählen
     */
    static PhoneBook load(Context context, String address) {
        if (!isAllowed(context)) {
            return empty();
        }
        return new PhoneBook(readContacts(context, address), readCalls(context, address));
    }

    private static List<Contact> readContacts(Context context, String address) {
        List<Contact> contacts = new ArrayList<>();
        Set<String> known = new HashSet<>();
        try (Cursor cursor = query(context, Phone.CONTENT_URI, new String[]{Phone.DISPLAY_NAME, Phone.NUMBER},
                "account_name=? AND account_type=?", new String[]{address, ACCOUNT_TYPE}, null)) {
            while (cursor != null && cursor.moveToNext()) {
                String number = text(cursor, 1);
                String name = text(cursor, 0);
                if (!number.isEmpty() && known.add(name + "|" + Numbers.key(number))) {
                    contacts.add(new Contact(name.isEmpty() ? format(number) : name, number));
                }
            }
        }
        Collator collator = Collator.getInstance(Words.locale());
        Collections.sort(contacts, (one, other) -> collator.compare(one.name, other.name));
        return contacts;
    }

    private static List<PastCall> readCalls(Context context, String address) {
        List<PastCall> calls = new ArrayList<>();
        String account = String.valueOf(new Account(address, ACCOUNT_TYPE).hashCode());
        try (Cursor cursor = query(context, CallLog.Calls.CONTENT_URI, new String[]{CallLog.Calls.NUMBER,
                        CallLog.Calls.CACHED_NAME, CallLog.Calls.DATE, CallLog.Calls.TYPE},
                "subscription_id=? OR subscription_id=?", new String[]{account, address}, "date DESC")) {
            while (cursor != null && calls.size() < MAX_CALLS && cursor.moveToNext()) {
                String number = text(cursor, 0);
                if (!number.isEmpty()) {
                    int type = cursor.getInt(3);
                    calls.add(new PastCall(type == CallLog.Calls.OUTGOING_TYPE ? PastCall.Kind.DIALED
                            : type == CallLog.Calls.INCOMING_TYPE ? PastCall.Kind.RECEIVED : PastCall.Kind.MISSED,
                            text(cursor, 1), number, cursor.getLong(2), 1));
                }
            }
        }
        return PastCall.grouped(calls);
    }

    private static Cursor query(Context context, Uri uri, String[] columns, String where, String[] values,
            String order) {
        try {
            return context.getContentResolver().query(uri, columns, where, values, order);
        } catch (RuntimeException e) { // Firmware ohne Telefonbuch oder mit abweichenden Spalten.
            Log.w(TAG, "Abfrage " + uri, e);
            return null;
        }
    }

    private static String text(Cursor cursor, int column) {
        String text = cursor.getString(column);
        return text == null ? "" : text.trim();
    }
}
