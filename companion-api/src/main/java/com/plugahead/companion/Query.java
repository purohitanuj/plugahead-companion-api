package com.plugahead.companion;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * One station lookup: a name, an id, or both, plus an optional address hint.
 *
 * <p>Name is the only field a shared trip always carries, so a name-only query is the normal
 * case. The id arrives once PlugAhead has matched the station before, and can be trusted.
 */
public final class Query {

    /** Provider station id, or empty when it is not known yet. */
    public final String stationId;

    /** Station name as PlugAhead has it saved. Never empty for a practical lookup. */
    public final String name;

    /** Address text the caller holds, used to choose between same-named stations. */
    public final String addressHint;

    private Query(String stationId, String name, String addressHint) {
        this.stationId = stationId;
        this.name = name;
        this.addressHint = addressHint;
    }

    /** Parse and validate the JSON request body. */
    public static Query parse(String requestJson) throws ContractException {
        if (requestJson == null || requestJson.trim().isEmpty()) throw new ContractException("Missing request");
        JSONObject request;
        try {
            request = new JSONObject(requestJson);
        } catch (JSONException e) {
            throw new ContractException("Request is not valid JSON");
        }
        int schema = request.optInt("schemaVersion", 0);
        if (schema != Contract.SCHEMA_VERSION) throw new ContractException("Unsupported schemaVersion: " + schema);
        JSONObject query = request.optJSONObject("query");
        if (query == null) throw new ContractException("Missing query object");

        String id = trim(query.optString("stationId"));
        String name = trim(query.optString("name"));
        String hint = trim(query.optString("addressHint"));
        if (id.isEmpty() && name.isEmpty()) throw new ContractException("query needs stationId or name");
        if (id.length() > Contract.MAX_ID) throw new ContractException("stationId is too long");
        if (name.length() > Contract.MAX_NAME) throw new ContractException("name is too long");
        if (hint.length() > Contract.MAX_ADDRESS) throw new ContractException("addressHint is too long");
        return new Query(id, name, hint);
    }

    public boolean hasStationId() {
        return !stationId.isEmpty();
    }

    /** A query for one known id, used by the connectors message. */
    public static Query byStationId(String stationId) {
        return new Query(stationId == null ? "" : stationId.trim(), "", "");
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
