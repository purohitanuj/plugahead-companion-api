package com.plugahead.companion;

/**
 * Constants and limits of PlugAhead companion API v1.
 *
 * <p>Nothing here is negotiated at runtime: an app either declares {@link #ACTION} with
 * {@code schemaVersion = 1}, or PlugAhead ignores it and reads the provider's screens instead.
 */
public final class Contract {

    /** The intent action a provider service must declare. */
    public static final String ACTION = "com.plugahead.action.STATUS_PROVIDER";

    /** The only schema this version of the contract defines. */
    public static final int SCHEMA_VERSION = 1;

    /** Manifest meta-data key whose value must be {@link #SCHEMA_VERSION}. */
    public static final String META_SCHEMA_VERSION = "schemaVersion";

    /** The one request verb. A provider may ignore anything else. */
    public static final int MSG_QUERY = 1;

    /** Optional: station ids near a coordinate. Declare {@link #CAP_NEARBY} to receive it. */
    public static final int MSG_NEARBY = 2;

    /** Optional: connectors for one known id, without a name query. Declare {@link #CAP_CONNECTORS}. */
    public static final int MSG_CONNECTORS = 3;

    /** Manifest meta-data key listing the messages a provider implements, comma separated. */
    public static final String META_CAPABILITIES = "capabilities";

    public static final String CAP_STATION = "station";
    public static final String CAP_NEARBY = "nearby";
    public static final String CAP_CONNECTORS = "connectors";

    public static final String KEY_REQUEST = "request";
    public static final String KEY_RESPONSE = "response";
    public static final String KEY_ERROR = "error";

    /** PlugAhead gives up after this long and falls back. Do not hold the call open. */
    public static final int CALL_TIMEOUT_MS = 3000;

    /** A response larger than this is rejected by the caller. */
    public static final int MAX_RESPONSE_BYTES = 256 * 1024;

    /** At most this many connectors may be returned for one station. */
    public static final int MAX_CONNECTORS = 500;

    public static final int MAX_ID = 100;
    public static final int MAX_NAME = 200;
    public static final int MAX_ADDRESS = 300;
    public static final int MAX_PORT = 16;
    public static final int MAX_CHARGER = 80;
    public static final int MAX_CONNECTOR_ID = 100;
    public static final int MAX_CONNECTOR_NAME = 80;
    public static final int MAX_ERROR = 200;
    public static final int MAX_STATIONS = 100;
    public static final int DEFAULT_STATIONS = 50;
    public static final double MIN_RADIUS_KM = 0.5;
    public static final double MAX_RADIUS_KM = 50.0;

    /** The application that calls your service. */
    public static final String PLUGAHEAD_PACKAGE = "com.plugahead";

    private Contract() { }
}
