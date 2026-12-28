package app.opendroiddash.phone;

/** Eine Nummer aus dem Telefonbuch des Handys. */
final class Contact {
    final String name;
    final String number;

    Contact(String name, String number) {
        this.name = name;
        this.number = number;
    }
}
