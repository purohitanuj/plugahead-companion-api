package com.plugahead.companion.sample;

import com.plugahead.companion.NearbyQuery;
import com.plugahead.companion.NearbyReply;
import com.plugahead.companion.Query;
import com.plugahead.companion.Station;
import com.plugahead.companion.StationReply;
import com.plugahead.companion.StatusProviderService;

import java.util.ArrayList;
import java.util.List;

/**
 * The only thing a CPO has to write: answer a station query from data you already have.
 *
 * <p>Everything else — binding, the Messenger protocol, schema checks, size limits, replies —
 * is handled by {@link StatusProviderService}.
 */
public final class SampleStatusService extends StatusProviderService {

    @Override
    protected StationReply lookup(Query query) {
        // 1. An id, when the caller already knows it. Fast and unambiguous.
        if (query.hasStationId()) {
            Station station = SampleStations.byId(query.stationId);
            return station == null ? StationReply.notFound() : StationReply.found(station);
        }

        // 2. A name. This is the normal case: a shared trip carries the name, not the id.
        List<Station> matches = SampleStations.byName(query.name);
        if (matches.isEmpty()) return StationReply.notFound();
        if (matches.size() == 1) return StationReply.found(matches.get(0));

        // 3. Several stations share the name. Use the caller's hint if it identifies one.
        if (!query.addressHint.isEmpty()) {
            List<Station> hinted = new ArrayList<Station>();
            for (Station station : matches) {
                if (SampleStations.squash(station.address).contains(SampleStations.squash(query.addressHint))) {
                    hinted.add(station);
                }
            }
            if (hinted.size() == 1) return StationReply.found(hinted.get(0));
        }

        // 4. Still ambiguous: say so. Never guess, never report the wrong station.
        return StationReply.ambiguous(matches);
    }

    /** Nearby message: the sample simply filters its own invented coordinate table. */
    @Override
    protected NearbyReply nearby(NearbyQuery query) {
        return NearbyReply.stations(SampleStations.nearby(query.lat, query.lon, query.radiusKm, query.limit));
    }
}
