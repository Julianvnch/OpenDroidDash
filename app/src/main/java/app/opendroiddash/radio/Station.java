package app.opendroiddash.radio;

/** Ein Sender: Frequenz und zugeordnetes Logo. */
final class Station {
    private static final String FILE = "file:";
    private static final char SEPARATOR = '|';

    final int khz;
    /** Titel eines {@link Logo}, "file:" mit Dateiname bei eigenem Bild oder leer. */
    final String image;

    Station(int khz, String image) {
        this.khz = khz;
        this.image = image;
    }

    /** Mit dem Logo, das laut personal.xml zu dieser Frequenz gehört, sonst ohne. */
    static Station suggested(int khz) {
        Logo logo = Logo.at(khz);
        return new Station(khz, logo == null ? "" : logo.title);
    }

    static Station withFile(int khz, String fileName) {
        return new Station(khz, FILE + fileName);
    }

    /** @return null, wenn kein mitgeliefertes Logo gewählt ist */
    Logo logo() {
        return Logo.named(image);
    }

    /** @return Dateiname des eigenen Bilds oder null */
    String file() {
        return image.startsWith(FILE) ? image.substring(FILE.length()) : null;
    }

    /** Name des Senders oder leer. */
    String name() {
        Logo logo = logo();
        String file = file();
        if (logo != null) {
            return logo.title;
        }
        return file == null ? "" : file.replaceFirst("\\.[^.]*$", "");
    }

    /** Name, ersatzweise die Frequenz. */
    String label() {
        return name().isEmpty() ? Frequency.text(khz) : name();
    }

    String write() {
        return khz + String.valueOf(SEPARATOR) + image;
    }

    /** @return null bei unlesbarem Eintrag */
    static Station read(String line) {
        int at = line.indexOf(SEPARATOR);
        try {
            int khz = Integer.parseInt(line.substring(0, Math.max(at, 0)));
            return Frequency.isFm(khz) ? new Station(khz, line.substring(at + 1)) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Station && ((Station) other).khz == khz && ((Station) other).image.equals(image);
    }

    @Override
    public int hashCode() {
        return khz * 31 + image.hashCode();
    }
}
