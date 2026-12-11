package com.plugahead.companion;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * One nearby lookup: a coordinate, a radius and a cap.
 *
 * <p>Only providers that declare {@link Contract#CAP_NEARBY} receive this message. The request
 * carries no station name or id.
 */
public final class NearbyQuery {

    public final double lat;
    public final double lon;
    public final double radiusKm;
    public final int limit;

    private NearbyQuery(double lat, double lon, double radiusKm, int limit) {
        this.lat = lat;
        this.lon = lon;
        this.radiusKm = radiusKm;
        this.limit = limit;
    }

    /** Parse and validate the JSON request body. */
    public static NearbyQuery parse(String requestJson) throws ContractException {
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

        if (!query.has("lat") || !query.has("lon")) throw new ContractException("query needs lat and lon");
        double lat = query.optDouble("lat", Double.NaN);
        double lon = query.optDouble("lon", Double.NaN);
        if (Double.isNaN(lat) || lat < -90 || lat > 90) throw new ContractException("lat is out of range");
        if (Double.isNaN(lon) || lon < -180 || lon > 180) throw new ContractException("lon is out of range");

        double radius = query.optDouble("radiusKm", Double.NaN);
        if (Double.isNaN(radius)) throw new ContractException("query needs radiusKm");
        if (radius < Contract.MIN_RADIUS_KM || radius > Contract.MAX_RADIUS_KM) {
            throw new ContractException("radiusKm must be between "
                    + Contract.MIN_RADIUS_KM + " and " + Contract.MAX_RADIUS_KM);
        }

        int limit = query.has("limit") ? query.optInt("limit", 0) : Contract.DEFAULT_STATIONS;
        if (limit < 1 || limit > Contract.MAX_STATIONS) {
            throw new ContractException("limit must be between 1 and " + Contract.MAX_STATIONS);
        }
        return new NearbyQuery(lat, lon, radius, limit);
    }
}
