package com.plugahead.companion.sample;

import com.plugahead.companion.Connector;
import com.plugahead.companion.Station;
import com.plugahead.companion.StationRef;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Stand-in for your own data source. In a real app this is replaced by whatever you already have:
 * your backend client, a cached snapshot, or your local database.
 */
final class SampleStations {

    /** Invented coordinates, close enough together to demonstrate a nearby answer. */
    private static final double[][] COORDS = {
            {12.9711, 77.5905},   // sample-st-1
            {12.9750, 77.5940},   // sample-st-2
            {12.9800, 77.6000},   // sample-st-3
            {12.9850, 77.6050},   // sample-st-4
            {12.9600, 77.5800}    // sample-st-5
    };
    private static final String[] IDS = {"sample-st-1", "sample-st-2", "sample-st-3", "sample-st-4", "sample-st-5"};

    static List<Station> all() {
        List<Station> stations = new ArrayList<Station>();

        // One free DC, one in use, one AC out of service.
        stations.add(new Station("sample-st-1", "Example Charging Hub", "1 Example Road", "2026-11-11T09:12:00Z",
                Arrays.asList(
                        new Connector("1", Connector.Type.CCS2, 60, Connector.Status.AVAILABLE),
                        new Connector("2", Connector.Type.CCS2, 60, Connector.Status.CHARGING),
                        new Connector("3", Connector.Type.TYPE2, 7, Connector.Status.UNAVAILABLE))));

        // GB/T DC free, AC free. The AC is never counted as the DC answer.
        stations.add(new Station("sample-st-2", "Example Highway Hub", "2 Example Road", "2026-11-11T09:10:00Z",
                Arrays.asList(
                        new Connector("1", Connector.Type.GBT, 50, Connector.Status.AVAILABLE),
                        new Connector("2", Connector.Type.WALL, 3.3, Connector.Status.AVAILABLE))));

        // A name two stations share: the caller's hint decides, or it is told to choose.
        stations.add(new Station("sample-st-3", "Example Plaza", "North Example District", "2026-11-11T09:05:00Z",
                Arrays.asList(new Connector("1", Connector.Type.CCS2, 30, Connector.Status.AVAILABLE))));
        stations.add(new Station("sample-st-4", "Example Plaza", "South Example District", "2026-11-11T09:05:00Z",
                Arrays.asList(new Connector("1", Connector.Type.CCS2, 30, Connector.Status.UNAVAILABLE))));

        // Your app cannot say right now: it must never be reported as free, or as down.
        stations.add(new Station("sample-st-5", "Example Unknown Chowk", "Example Bypass Road", "2026-11-11T09:00:00Z",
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

    /** Station references inside the radius, nearest first. */
    static List<StationRef> nearby(double lat, double lon, double radiusKm, int limit) {
        List<StationRef> out = new ArrayList<StationRef>();
        List<Station> stations = all();
        for (int i = 0; i < stations.size(); i++) {
            Station station = stations.get(i);
            double[] point = coords(station.id);
            if (point == null) continue;
            double meters = meters(lat, lon, point[0], point[1]);
            if (meters <= radiusKm * 1000.0) {
                out.add(new StationRef(station.id, station.name, point[0], point[1], meters));
            }
        }
        Collections.sort(out, new Comparator<StationRef>() {
            public int compare(StationRef a, StationRef b) {
                return Double.compare(a.distanceM, b.distanceM);
            }
        });
        if (out.size() > limit) return new ArrayList<StationRef>(out.subList(0, limit));
        return out;
    }

    private static double[] coords(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return COORDS[i];
        return null;
    }

    private static double meters(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371000.0;
        double p1 = Math.toRadians(lat1), p2 = Math.toRadians(lat2);
        double dp = Math.toRadians(lat2 - lat1), dl = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dp / 2) * Math.sin(dp / 2)
                + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 2 * r * Math.asin(Math.min(1.0, Math.sqrt(a)));
    }

    /** Compare names the way a driver reads them, not byte for byte. */
    static String squash(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private SampleStations() { }
}
