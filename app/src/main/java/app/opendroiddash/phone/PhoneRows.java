package app.opendroiddash.phone;

import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.SectionIndexer;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import app.opendroiddash.R;
import app.opendroiddash.library.Letters;

/** Zeilen der Telefonseite: Kontakte, Anrufe und Geräte sehen gleich aus. */
abstract class PhoneRows<T> extends BaseAdapter {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFA6A9AE;

    final PhoneActivity page;
    final List<T> items;

    private PhoneRows(PhoneActivity page, List<T> items) {
        this.page = page;
        this.items = items;
    }

    abstract void show(View row, T item);

    @Override
    public View getView(int position, View row, ViewGroup parent) {
        View view = row != null ? row : page.inflateRow(parent);
        show(view, items.get(position));
        return view;
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public T getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    /** @param icon 0 für die Anfangsbuchstaben des Titels */
    void show(View row, int icon, String title, String details, String time) {
        ImageView image = row.findViewById(R.id.phone_icon);
        TextView initials = row.findViewById(R.id.phone_initials);
        String letters = icon == 0 ? Numbers.initials(title) : "";
        initials.setText(letters);
        image.setVisibility(letters.isEmpty() ? View.VISIBLE : View.GONE);
        if (letters.isEmpty()) {
            image.setImageResource(icon == 0 ? R.drawable.ic_call : icon);
        }
        TextView name = row.findViewById(R.id.phone_name);
        name.setText(title);
        name.setTextColor(WHITE);
        TextView second = row.findViewById(R.id.phone_details);
        second.setText(details);
        second.setTextColor(GRAY);
        second.setVisibility(details.isEmpty() ? View.GONE : View.VISIBLE);
        ((TextView) row.findViewById(R.id.phone_time)).setText(time);
        row.findViewById(R.id.phone_remove).setVisibility(View.GONE);
        row.findViewById(R.id.phone_star).setVisibility(View.GONE);
    }

    static final class Contacts extends PhoneRows<Contact> implements SectionIndexer {
        private final Letters letters;

        Contacts(PhoneActivity page, List<Contact> contacts) {
            super(page, contacts);
            List<String> names = new ArrayList<>(contacts.size());
            for (Contact contact : contacts) {
                names.add(contact.name);
            }
            letters = new Letters(names);
        }

        @Override
        void show(View row, Contact contact) {
            String number = PhoneBook.format(contact.number);
            show(row, 0, contact.name, number.equals(contact.name) ? "" : number, "");
            page.showStar(row.findViewById(R.id.phone_star), contact);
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
    }

    static final class Calls extends PhoneRows<PastCall> {
        private final PhoneBook book;

        Calls(PhoneActivity page, PhoneBook book) {
            super(page, book.calls);
            this.book = book;
        }

        @Override
        void show(View row, PastCall call) {
            String known = call.name.isEmpty() ? book.nameOf(call.number) : call.name;
            String number = PhoneBook.format(call.number);
            String title = known.isEmpty() ? number : known;
            show(row, call.kind == PastCall.Kind.DIALED ? R.drawable.ic_call_out : call.kind == PastCall.Kind.RECEIVED
                            ? R.drawable.ic_call_in : R.drawable.ic_call_missed,
                    call.count > 1 ? title + " (" + call.count + ")" : title, known.isEmpty() ? "" : number,
                    Numbers.when(call.time, System.currentTimeMillis(), page.getString(R.string.yesterday)));
            if (call.kind == PastCall.Kind.MISSED) {
                ((TextView) row.findViewById(R.id.phone_name)).setTextColor(page.getColorOf(R.color.missed));
            }
        }
    }

    /** Erst gekoppelte Handys, dann neu gefundene. */
    static final class Devices extends PhoneRows<BtDevice> {
        private final CarBluetooth bluetooth;

        Devices(PhoneActivity page, CarBluetooth bluetooth, List<BtDevice> devices) {
            super(page, devices);
            this.bluetooth = bluetooth;
        }

        void replace(List<BtDevice> devices) {
            items.clear();
            items.addAll(devices);
            notifyDataSetChanged();
        }

        @Override
        void show(View row, BtDevice device) {
            boolean connected = device.is(bluetooth.status().phone);
            boolean paired = bluetooth.isPaired(device);
            show(row, paired ? R.drawable.ic_phone : R.drawable.ic_plus, device.name,
                    page.getString(bluetooth.isBusy(device) ? R.string.phone_please_wait : connected
                            ? R.string.phone_connected : paired ? R.string.phone_paired : R.string.phone_new), "");
            if (connected && !bluetooth.isBusy(device)) {
                ((TextView) row.findViewById(R.id.phone_details)).setTextColor(page.getColorOf(R.color.connected));
            }
            page.showRemove(row.findViewById(R.id.phone_remove), device, paired);
        }
    }
}
