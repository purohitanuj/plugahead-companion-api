package com.plugahead.companion;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The answer to one {@link Query}: a station, "not found", "ambiguous", or an error.
 *
 * <p>Build it with the static factories; the JSON is validated before it can reach the caller.
 */
public final class StationReply {

    public enum Kind { FOUND, NOT_FOUND, AMBIGUOUS, ERROR }

    public final Kind kind;
    private final Station station;
    private final List<Station> candidates;
    private final String reason;

    private StationReply(Kind kind, Station station, List<Station> candidates, String reason) {
        this.kind = kind;
        this.station = station;
        this.candidates = candidates;
        this.reason = reason;
    }

    public static StationReply found(Station station) {
        return new StationReply(Kind.FOUND, station, null, null);
    }

    /** No station of yours matches. PlugAhead falls back for this station only. */
    public static StationReply notFound() {
        return new StationReply(Kind.NOT_FOUND, null, null, null);
    }

    /** Several stations share the name. Answer with the candidates instead of guessing. */
    public static StationReply ambiguous(List<Station> candidates) {
        return new StationReply(Kind.AMBIGUOUS, null, candidates, null);
    }

    /** Something went wrong. PlugAhead shows this and falls back for this station only. */
    public static StationReply error(String reason) {
        return new StationReply(Kind.ERROR, null, null, reason);
    }

    /** Serialise to the wire format, validating on the way out. */
    public JSONObject toJson() throws ContractException {
        try {
            JSONObject out = new JSONObject().put("schemaVersion", Contract.SCHEMA_VERSION);
            switch (kind) {
                case NOT_FOUND:
                    return out.put("notFound", true);
                case AMBIGUOUS:
                    JSONArray list = new JSONArray();
                    if (candidates != null) {
                        for (Station candidate : candidates) {
                            list.put(new JSONObject()
                                    .put("id", check(candidate.id, Contract.MAX_ID, "Candidate id"))
                                    .put("name", check(candidate.name, Contract.MAX_NAME, "Candidate name"))
                                    .put("address", cut(candidate.address, Contract.MAX_ADDRESS)));
                        }
                    }
                    return out.put("ambiguous", list);
                case ERROR:
                    String text = reason == null || reason.trim().isEmpty() ? "Unavailable" : reason.trim();
                    return out.put("error", cut(text, Contract.MAX_ERROR));
                case FOUND:
                default:
                    return foundJson(out, station);
            }
        } catch (JSONException e) {
            throw new ContractException("Could not build the response");
        }
    }

    private static JSONObject foundJson(JSONObject out, Station station) throws ContractException, JSONException {
        if (station == null) throw new ContractException("Missing station");
        String id = check(station.id, Contract.MAX_ID, "Station id");
        String name = check(station.name, Contract.MAX_NAME, "Station name");
        if (station.connectors == null || station.connectors.isEmpty()) throw new ContractException("Station has no connectors");
        if (station.connectors.size() > Contract.MAX_CONNECTORS) throw new ContractException("Too many connectors: " + Contract.MAX_CONNECTORS + " allowed");

        Set<String> seen = new HashSet<String>();
        JSONArray connectors = new JSONArray();
        for (Connector connector : station.connectors) {
            if (connector == null) throw new ContractException("Null connector");
            // Ports must be unique per charger when you publish them, so the caller can tell
            // one connector from another across scans.
            if (!connector.port.isEmpty()) {
                String key = connector.charger + '\u0000' + connector.port;
                if (!seen.add(key)) throw new ContractException("Duplicate connector " + connector.port);
            }
            connectors.put(connector.toJson());
        }

        JSONObject detail = new JSONObject()
                .put("id", id)
                .put("name", name)
                .put("address", cut(station.address, Contract.MAX_ADDRESS));
        if (!station.updatedAt.isEmpty()) detail.put("updatedAt", cut(station.updatedAt, 40));
        detail.put("coverage", station.complete ? "complete" : "partial");
        return out.put("station", detail).put("connectors", connectors);
    }

    private static String check(String value, int max, String what) throws ContractException {
        if (value == null || value.trim().isEmpty()) throw new ContractException(what + " is required");
        if (value.length() > max) throw new ContractException(what + " is too long");
        return value;
    }

    private static String cut(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }
}
