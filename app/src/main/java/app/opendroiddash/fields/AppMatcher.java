package app.opendroiddash.fields;

/** Bewertet, ob eine App gesucht ist. 0 = nein, sonst gilt: je höher, desto sicherer. */
interface AppMatcher {
    int NONE = 0;

    int score(String packageName, String label, boolean systemApp);
}
