package com.plugahead.companion.sample;

import com.plugahead.companion.Connector;
import com.plugahead.companion.Station;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Stand-in for your own data source. In a real app this is replaced by whatever you already have:
 * your backend client, a cached snapshot, or your local database.
 */
final class SampleStations {

    static List<Station> all() {
        List<Station> stations = new ArrayList<Station>();

        // One free DC, one in use, one AC out of service.
        stations.add(new Station("10033", "Highway Courtyard Hub", "NH-48, Ajmer Road", "2026-11-11T09:12:00Z",
                Arrays.asList(
                        new Connector("1", Connector.Type.CCS2, 60, Connector.Status.AVAILABLE),
                        new Connector("2", Connector.Type.CCS2, 60, Connector.Status.CHARGING),
                        new Connector("3", Connector.Type.TYPE2, 7, Connector.Status.UNAVAILABLE))));

        // GB/T DC free, AC free. The AC is never counted as the DC answer.
        stations.add(new Station("10077", "Sample Highway Hub", "NH-58, Meerut Road", "2026-11-11T09:10:00Z",
                Arrays.asList(
                        new Connector("1", Connector.Type.GBT, 50, Connector.Status.AVAILABLE),
                        new Connector("2", Connector.Type.WALL, 3.3, Connector.Status.AVAILABLE))));

        // A name two stations share: the caller's hint decides, or it is told to choose.
        stations.add(new Station("20001", "Twin Plaza", "Sector 62, Noida", "2026-11-11T09:05:00Z",
                Arrays.asList(new Connector("1", Connector.Type.CCS2, 30, Connector.Status.AVAILABLE))));
        stations.add(new Station("20002", "Twin Plaza", "Sector 18, Noida", "2026-11-11T09:05:00Z",
                Arrays.asList(new Connector("1", Connector.Type.CCS2, 30, Connector.Status.UNAVAILABLE))));

        // Your app cannot say right now: it must never be reported as free, or as down.
        stations.add(new Station("30001", "Unknown State Chowk", "Bypass Road", "2026-11-11T09:00:00Z",
                Arrays.asList(new Connector("1", Connector.Type.CCS2, 60, Connector.Status.UNKNOWN))));

        return stations;
    }

    static Station byId(String id) {
        for (Station station : all()) if (station.id.equals(id)) return station;
        return null;
    }

    static List<Station> byName(String name) {
        List<Station> matches = new ArrayList<Station>();
        String wanted = squash(name);
        for (Station station : all()) if (squash(station.name).equals(wanted)) matches.add(station);
        return matches;
    }

    /** Compare names the way a driver reads them, not byte for byte. */
    static String squash(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private SampleStations() { }
}
