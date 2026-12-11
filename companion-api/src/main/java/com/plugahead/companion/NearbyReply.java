package com.plugahead.companion;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collections;
import java.util.List;

/**
 * The answer to a {@link NearbyQuery}: station references, or an error.
 *
 * <p>An empty list is a valid answer. {@code complete: false} means your app could not search the
 * whole radius (its own cap, a bounding box, or partial data), and the caller must not conclude
 * that nothing else exists nearby.
 */
public final class NearbyReply {

    public enum Kind { FOUND, ERROR }

    public final Kind kind;
    private final List<StationRef> stations;
    private final boolean complete;
    private final String reason;

    private NearbyReply(Kind kind, List<StationRef> stations, boolean complete, String reason) {
        this.kind = kind;
        this.stations = stations;
        this.complete = complete;
        this.reason = reason;
    }

    public static NearbyReply stations(List<StationRef> stations) {
        return stations(stations, true);
    }

    public static NearbyReply stations(List<StationRef> stations, boolean complete) {
        return new NearbyReply(Kind.FOUND, stations, complete, null);
    }

    /** Nearby lookup is not available right now. The caller falls back per station. */
    public static NearbyReply error(String reason) {
        return new NearbyReply(Kind.ERROR, null, false, reason);
    }

    public JSONObject toJson() throws ContractException {
        try {
            JSONObject out = new JSONObject().put("schemaVersion", Contract.SCHEMA_VERSION);
            if (kind == Kind.ERROR) {
                String text = reason == null || reason.trim().isEmpty() ? "Unavailable" : reason.trim();
                return out.put("error", cut(text, Contract.MAX_ERROR));
            }
            List<StationRef> list = stations == null ? Collections.<StationRef>emptyList() : stations;
            if (list.size() > Contract.MAX_STATIONS) {
                throw new ContractException("Too many stations: " + Contract.MAX_STATIONS + " allowed");
            }
            JSONArray array = new JSONArray();
            for (StationRef station : list) {
                if (station == null) throw new ContractException("Null station");
                array.put(station.toJson());
            }
            out.put("stations", array);
            out.put("coverage", complete ? "complete" : "partial");
            return out;
        } catch (JSONException e) {
            throw new ContractException("Could not build the nearby response");
        }
    }

    private static String cut(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
