package com.plugahead.companion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The wire format is the contract; these checks are what a CPO's build is measured against. */
public class ContractTest {

    private static Station station() {
        return new Station("sample-st-1", "Example Charging Hub", "1 Example Road", "2026-11-11T09:12:00Z",
                Arrays.asList(
                        new Connector("1", Connector.Type.CCS2, 60, Connector.Status.AVAILABLE),
                        new Connector("2", Connector.Type.CCS2, 60, Connector.Status.CHARGING),
                        new Connector("3", Connector.Type.TYPE2, 7, Connector.Status.UNAVAILABLE)));
    }

    @Test
    public void queryByStationId() throws Exception {
        Query query = Query.parse("{\"schemaVersion\":1,\"query\":{\"stationId\":\"sample-st-1\"}}");
        assertTrue(query.hasStationId());
        assertEquals("sample-st-1", query.stationId);
        assertEquals("", query.name);
    }

    @Test
    public void queryByName() throws Exception {
        Query query = Query.parse("{\"schemaVersion\":1,\"query\":{\"name\":\" Example Charging Hub \"}}");
        assertFalse(query.hasStationId());
        assertEquals("Example Charging Hub", query.name);
    }

    @Test
    public void queryWithHint() throws Exception {
        Query query = Query.parse("{\"schemaVersion\":1,\"query\":{\"name\":\"Example Plaza\",\"addressHint\":\"Noida\"}}");
        assertEquals("Noida", query.addressHint);
    }

    @Test
    public void queryRejectsWrongSchema() {
        expect("Unsupported schemaVersion", () -> Query.parse("{\"schemaVersion\":2,\"query\":{\"name\":\"X\"}}"));
    }

    @Test
    public void queryRejectsMissingQuery() {
        expect("Missing query", () -> Query.parse("{\"schemaVersion\":1}"));
        expect("Missing request", () -> Query.parse(null));
        expect("not valid JSON", () -> Query.parse("nope"));
    }

    @Test
    public void queryRejectsEmptyLookup() {
        expect("needs stationId or name", () -> Query.parse("{\"schemaVersion\":1,\"query\":{}}"));
    }

    @Test
    public void queryRejectsOverlongFields() {
        StringBuilder name = new StringBuilder();
        for (int i = 0; i < Contract.MAX_NAME + 1; i++) name.append('a');
        expect("name is too long", () -> Query.parse("{\"schemaVersion\":1,\"query\":{\"name\":\"" + name + "\"}}"));
    }

    @Test
    public void typeVocabulary() throws Exception {
        assertEquals(Connector.Type.CCS2, Connector.parseType("ccs-2"));
        assertEquals(Connector.Type.CCS2, Connector.parseType("CCS2"));
        assertEquals(Connector.Type.CHADEMO, Connector.parseType("CHAdeMO"));
        assertEquals(Connector.Type.GBT, Connector.parseType("GB/T DC"));
        assertEquals(Connector.Type.GBT, Connector.parseType("gbt"));
        assertEquals(Connector.Type.TYPE2, Connector.parseType("Type 2"));
        assertEquals(Connector.Type.TYPE2, Connector.parseType("T2"));
        assertEquals(Connector.Type.WALL, Connector.parseType("Wall"));
        assertEquals(Connector.Type.IEC60309, Connector.parseType("IEC 60309"));
    }

    @Test
    public void typeRejectsAnythingElse() {
        expect("Unsupported connector type", () -> Connector.parseType("Type 1"));
        expect("Unsupported connector type", () -> Connector.parseType(""));
    }

    @Test
    public void statusVocabulary() throws Exception {
        assertEquals(Connector.Status.AVAILABLE, Connector.parseStatus("available"));
        assertEquals(Connector.Status.CHARGING, Connector.parseStatus("In use"));
        assertEquals(Connector.Status.CHARGING, Connector.parseStatus("occupied"));
        assertEquals(Connector.Status.PREPARING, Connector.parseStatus("Preparing"));
        assertEquals(Connector.Status.UNAVAILABLE, Connector.parseStatus("faulted"));
        assertEquals(Connector.Status.UNAVAILABLE, Connector.parseStatus("RESERVED"));
        assertEquals(Connector.Status.UNKNOWN, Connector.parseStatus("unknown"));
        assertEquals(Connector.Status.UNKNOWN, Connector.parseStatus(""));
    }

    @Test
    public void statusRejectsAnythingElse() {
        expect("Unsupported connector status", () -> Connector.parseStatus("maybe later"));
    }

    @Test
    public void foundResponseShape() throws Exception {
        JSONObject json = StationReply.found(station()).toJson();
        assertEquals(1, json.getInt("schemaVersion"));
        JSONObject detail = json.getJSONObject("station");
        assertEquals("sample-st-1", detail.getString("id"));
        assertEquals("Example Charging Hub", detail.getString("name"));
        assertEquals("complete", detail.getString("coverage"));
        assertEquals("2026-11-11T09:12:00Z", detail.getString("updatedAt"));
        assertEquals(3, json.getJSONArray("connectors").length());
        JSONObject first = json.getJSONArray("connectors").getJSONObject(0);
        assertEquals("CCS2", first.getString("type"));
        assertEquals("AVAILABLE", first.getString("status"));
        assertEquals(60.0, first.getDouble("powerKw"), 0.001);
        assertEquals("1", first.getString("port"));
        assertFalse("AC connector must not be marked as DC", json.getJSONArray("connectors").getJSONObject(2).getString("type").startsWith("CCS"));
    }

    @Test
    public void partialCoverageIsDeclared() throws Exception {
        Station partial = new Station("1", "Half known", "", "", false,
                Arrays.asList(new Connector("1", Connector.Type.CCS2, 60, Connector.Status.UNAVAILABLE)));
        assertEquals("partial", StationReply.found(partial).toJson().getJSONObject("station").getString("coverage"));
    }

    @Test
    public void missingPowerIsOmitted() throws Exception {
        Station noPower = new Station("1", "No power", "", "", Arrays.asList(
                new Connector("1", Connector.Type.CCS2, -1, Connector.Status.AVAILABLE)));
        assertFalse(StationReply.found(noPower).toJson().getJSONArray("connectors").getJSONObject(0).has("powerKw"));
    }

    @Test
    public void foundRejectsEmptyStation() {
        expect("no connectors", () -> StationReply.found(new Station("1", "Empty", "", "", new ArrayList<Connector>())).toJson());
        expect("Station id is required", () -> StationReply.found(
                new Station("", "No id", "", "", Arrays.asList(new Connector("1", Connector.Type.CCS2, 60, Connector.Status.AVAILABLE)))).toJson());
        expect("Station name is required", () -> StationReply.found(
                new Station("1", "", "", "", Arrays.asList(new Connector("1", Connector.Type.CCS2, 60, Connector.Status.AVAILABLE)))).toJson());
    }

    @Test
    public void foundRejectsDuplicatePorts() {
        expect("Duplicate connector", () -> StationReply.found(new Station("1", "Twin", "", "", Arrays.asList(
                new Connector("1", Connector.Type.CCS2, 60, Connector.Status.AVAILABLE),
                new Connector("1", Connector.Type.CCS2, 60, Connector.Status.CHARGING)))).toJson());
    }

    @Test
    public void foundRejectsTooManyConnectors() {
        List<Connector> many = new ArrayList<Connector>();
        for (int i = 0; i < Contract.MAX_CONNECTORS + 1; i++) {
            many.add(new Connector(String.valueOf(i), Connector.Type.CCS2, 60, Connector.Status.AVAILABLE));
        }
        expect("Too many connectors", () -> StationReply.found(new Station("1", "Big", "", "", many)).toJson());
    }

    @Test
    public void notFoundShape() throws Exception {
        JSONObject json = StationReply.notFound().toJson();
        assertTrue(json.getBoolean("notFound"));
        assertEquals(1, json.getInt("schemaVersion"));
    }

    @Test
    public void ambiguousShape() throws Exception {
        JSONObject json = StationReply.ambiguous(Arrays.asList(
                new Station("sample-st-3", "Example Plaza", "North Example District", "", new ArrayList<Connector>()),
                new Station("sample-st-4", "Example Plaza", "South Example District", "", new ArrayList<Connector>()))).toJson();
        assertEquals(2, json.getJSONArray("ambiguous").length());
        assertEquals("South Example District", json.getJSONArray("ambiguous").getJSONObject(1).getString("address"));
    }

    @Test
    public void errorIsShortAndSafe() throws Exception {
        JSONObject json = StationReply.error("Service is in a maintenance window").toJson();
        assertEquals("Service is in a maintenance window", json.getString("error"));

        StringBuilder huge = new StringBuilder();
        for (int i = 0; i < 5000; i++) huge.append('x');
        JSONObject cut = StationReply.error(huge.toString()).toJson();
        assertTrue(cut.getString("error").length() <= Contract.MAX_ERROR);
    }

    @Test
    public void errorFallsBackToSomething() throws Exception {
        assertEquals("Unavailable", StationReply.error("  ").toJson().getString("error"));
    }

    @Test
    public void responseStaysUnderTheCap() throws Exception {
        JSONObject json = StationReply.found(station()).toJson();
        assertTrue(json.toString().getBytes("UTF-8").length < Contract.MAX_RESPONSE_BYTES);
    }

    @Test
    public void nearbyQueryParses() throws Exception {
        NearbyQuery query = NearbyQuery.parse("{\"schemaVersion\":1,\"query\":{"
                + "\"lat\":12.9,\"lon\":77.5,\"radiusKm\":5,\"limit\":10}}");
        assertEquals(12.9, query.lat, 0.000001);
        assertEquals(77.5, query.lon, 0.000001);
        assertEquals(5.0, query.radiusKm, 0.000001);
        assertEquals(10, query.limit);
    }

    @Test
    public void nearbyQueryDefaultsLimit() throws Exception {
        NearbyQuery query = NearbyQuery.parse("{\"schemaVersion\":1,\"query\":{\"lat\":0,\"lon\":0,\"radiusKm\":1}}");
        assertEquals(Contract.DEFAULT_STATIONS, query.limit);
    }

    @Test
    public void nearbyQueryRejectsBadInput() {
        expect("lat and lon", () -> NearbyQuery.parse("{\"schemaVersion\":1,\"query\":{\"radiusKm\":5}}"));
        expect("lat is out of range", () -> NearbyQuery.parse("{\"schemaVersion\":1,\"query\":{\"lat\":91,\"lon\":0,\"radiusKm\":5}}"));
        expect("radiusKm must be between", () -> NearbyQuery.parse("{\"schemaVersion\":1,\"query\":{\"lat\":0,\"lon\":0,\"radiusKm\":500}}"));
        expect("limit must be between", () -> NearbyQuery.parse("{\"schemaVersion\":1,\"query\":{\"lat\":0,\"lon\":0,\"radiusKm\":5,\"limit\":0}}"));
    }

    @Test
    public void nearbyReplyShape() throws Exception {
        JSONObject json = NearbyReply.stations(Arrays.asList(
                new StationRef("sample-st-1", "Example Charging Hub", 12.9, 77.5, 120),
                new StationRef("sample-st-2", "Example Highway Hub", 12.95, 77.55, 900))).toJson();
        assertEquals(1, json.getInt("schemaVersion"));
        assertEquals("complete", json.getString("coverage"));
        assertEquals(2, json.getJSONArray("stations").length());
        JSONObject first = json.getJSONArray("stations").getJSONObject(0);
        assertEquals("sample-st-1", first.getString("id"));
        assertEquals(120.0, first.getDouble("distanceM"), 0.001);
    }

    @Test
    public void nearbyPartialAndEmptyAreValid() throws Exception {
        JSONObject partial = NearbyReply.stations(new ArrayList<StationRef>(), false).toJson();
        assertEquals("partial", partial.getString("coverage"));
        assertEquals(0, partial.getJSONArray("stations").length());
    }

    @Test
    public void nearbyReplyRejectsBadStation() {
        expect("Station id is required", () -> NearbyReply.stations(Arrays.asList(
                new StationRef("", "No id", Double.NaN, Double.NaN, Double.NaN))).toJson());
    }

    @Test
    public void connectorsMessageShape() throws Exception {
        Station detail = new Station("sample-st-1", "Example Charging Hub", "", "2026-11-11T09:12:00Z",
                Arrays.asList(Connector.identified("c-1", "Charger A · Port 1", Connector.Type.CCS2, 60,
                        Connector.Status.AVAILABLE)));
        JSONObject json = StationReply.found(detail).toJson();
        JSONObject first = json.getJSONArray("connectors").getJSONObject(0);
        assertEquals("c-1", first.getString("id"));
        assertEquals("Charger A · Port 1", first.getString("name"));
        assertEquals("CCS2", first.getString("type"));
        assertEquals("AVAILABLE", first.getString("status"));
    }

    private interface Action {
        void run() throws Exception;
    }

    private static void expect(String message, Action action) {
        try {
            action.run();
            fail("Expected a ContractException containing: " + message);
        } catch (ContractException e) {
            assertTrue("Expected \"" + message + "\" but was \"" + e.getMessage() + "\"",
                    e.getMessage().contains(message));
        } catch (Exception e) {
            fail("Expected a ContractException, not " + e);
        }
    }
}
