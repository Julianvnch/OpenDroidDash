package app.opendroiddash.radio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class StationsTest {
    private final List<Station> list = standard();

    private static List<Station> standard() {
        Logo.set(Arrays.asList(Logo.parse("98.3 | Alpha FM | #FF3B30", 0), Logo.parse("93.2|Beta Classic", 7),
                Logo.parse("103.0, 97.6 | Gamma | 34C759", 0), Logo.parse("106.6 | Delta | #0A84FF | logo_delta", 0)));
        return Stations.standard();
    }

    @Test
    public void sprungGehtNachEigenerReihenfolgeUndLaeuftUm() {
        assertEquals("Beta Classic", Stations.next(list, 98300, true).name());
        assertEquals("Delta", Stations.next(list, 98300, false).name());
        assertEquals("Gamma", Stations.next(list, 93200, true).name());
        assertEquals("Delta", Stations.next(list, 103000, true).name());
        assertEquals("Alpha FM", Stations.next(list, 99900, true).name());
        assertEquals("Delta", Stations.next(list, 99900, false).name());
        assertNull(Stations.next(Collections.<Station>emptyList(), 98300, true));
        assertNull(Stations.next(Collections.singletonList(new Station(98300, "")), 98300, true));
    }

    @Test
    public void zeilenAusPersonalXml() {
        assertEquals("[103000, 97600]", Arrays.toString(Logo.at(97600).frequencies));
        assertEquals("Gamma", Logo.at(97600).title);
        assertEquals(0xFF34C759, Logo.at(97600).color);
        assertEquals(0, Logo.at(93200).color);
        assertNull(Logo.parse("98.3", 0));
        assertNull(Logo.parse("98.3 | ", 0));
        assertNull(Logo.parse("598.3 | Zu hoch", 0));
        assertNull(Logo.parse("abc | Keine Zahl", 0));
        assertNull(Logo.parse("98.3 | Falsche Farbe | #GGGGGG", 0));
    }

    @Test
    public void langeNamenInZweiZeilen() {
        assertEquals("[Beta, Classic]", Arrays.toString(LogoImages.lines("Beta Classic")));
        assertEquals("[Alpha FM]", Arrays.toString(LogoImages.lines("Alpha FM")));
        assertEquals("[Unteilbarername]", Arrays.toString(LogoImages.lines("Unteilbarername")));
    }

    @Test
    public void speichernUndLesenErgibtDasselbe() {
        list.add(Station.withFile(107900, "Mein Sender.png"));
        assertEquals(list, Stations.parse(Stations.format(list)));
        assertEquals(0, Stations.parse("kaputt\n|\n12|x\n").size());
    }

    @Test
    public void namenUndVorschlag() {
        assertEquals("Gamma", Station.suggested(97600).name());
        assertEquals("", Station.suggested(99900).name());
        assertEquals("99,9", Station.suggested(99900).label());
        assertEquals("Mein Sender", Station.withFile(99900, "Mein Sender.png").name());
    }

    @Test
    public void eingestellterSenderKommtNurDazuWennErFehlt() {
        assertEquals(list.size(), Stations.including(list, 98300).size());
        assertEquals(list.size() + 1, Stations.including(list, 99900).size());
        assertEquals(list.size(), Stations.including(list, 531).size());
    }
}
