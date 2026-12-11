package com.plugahead.companion;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * One station in a nearby answer: enough for the caller to show a choice and then ask the
 * connectors message for one id.
 */
public final class StationRef {

    /** Your station id, the value the connectors message accepts. */
    public final String id;

    /** Station name as your app shows it. */
    public final String name;

    /** Your coordinates, or NaN when you do not publish them. */
    public final double lat;
    public final double lon;

    /** Distance you computed in metres, or NaN to let the caller measure it. */
    public final double distanceM;

    public StationRef(String id, String name, double lat, double lon, double distanceM) {
        this.id = id == null ? "" : id.trim();
        this.name = name == null ? "" : name.trim();
        this.lat = lat;
        this.lon = lon;
        this.distanceM = distanceM;
    }

    JSONObject toJson() throws ContractException {
        if (id.isEmpty()) throw new ContractException("Station id is required");
        if (id.length() > Contract.MAX_ID) throw new ContractException("Station id is too long");
        if (name.isEmpty()) throw new ContractException("Station name is required");
        if (name.length() > Contract.MAX_NAME) throw new ContractException("Station name is too long");
        try {
            JSONObject out = new JSONObject().put("id", id).put("name", name);
            if (!Double.isNaN(lat) && !Double.isNaN(lon)) {
                out.put("lat", lat).put("lon", lon);
            }
            if (!Double.isNaN(distanceM) && distanceM >= 0) out.put("distanceM", distanceM);
            return out;
        } catch (JSONException e) {
            throw new ContractException("Could not build the nearby station");
        }
    }
}
