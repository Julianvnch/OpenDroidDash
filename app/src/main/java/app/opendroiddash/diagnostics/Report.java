package app.opendroiddash.diagnostics;

import java.util.ArrayList;
import java.util.List;

/** Diagnosedaten in Abschnitten, für Anzeige und Textexport. */
final class Report {
    static final class Section {
        final String title;
        final List<String[]> rows = new ArrayList<>();

        private Section(String title) {
            this.title = title;
        }

        Section row(String name, Object value) {
            String text = value == null ? "" : value.toString().trim();
            rows.add(new String[]{name, text.isEmpty() ? "not available" : text});
            return this;
        }
    }

    final List<Section> sections = new ArrayList<>();

    Section section(String title) {
        Section section = new Section(title);
        sections.add(section);
        return section;
    }

    String toText() {
        StringBuilder text = new StringBuilder();
        for (Section section : sections) {
            text.append("== ").append(section.title).append(" ==\n");
            for (String[] row : section.rows) {
                text.append(row[0]).append(": ").append(row[1]).append('\n');
            }
            text.append('\n');
        }
        return text.toString();
    }
}
