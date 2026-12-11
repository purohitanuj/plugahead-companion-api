package com.plugahead.companion;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

/**
 * One connector on a station.
 *
 * <p>{@link Type} is the only type vocabulary the caller understands. A type it cannot place is
 * rejected rather than guessed, so a misspelling can never turn a DC connector into AC.
 */
public final class Connector {

    public enum Type {
        CCS2("CCS2"),
        CHADEMO("CHADEMO"),
        GBT("GBT"),
        TYPE2("TYPE2"),
        WALL("WALL"),
        IEC60309("IEC60309");

        public final String wireName;

        Type(String wireName) {
            this.wireName = wireName;
        }
    }

    public enum Status {
        /** Usable now. */
        AVAILABLE,
        /** A vehicle is charging. */
        CHARGING,
        /** Occupied, about to start. */
        PREPARING,
        /** Faulted, offline, reserved or otherwise unusable. */
        UNAVAILABLE,
        /** Your app cannot say right now. Never shown as free. */
        UNKNOWN
    }

    /** Stable provider id for this connector, when your app has one. */
    public final String id;
    /** Driver-facing label, for example "Charger A · Port 1". */
    public final String name;
    /** Port label as the driver sees it, for example "1" or "A". */
    public final String port;
    /** Optional charger or unit grouping, for stations with several physical chargers. */
    public final String charger;
    public final Type type;
    /** Rated power in kW, or a value <= 0 when your app does not publish it. */
    public final double powerKw;
    public final Status status;

    public Connector(String port, Type type, double powerKw, Status status) {
        this("", "", port, "", type, powerKw, status);
    }

    public Connector(String port, String charger, Type type, double powerKw, Status status) {
        this("", "", port, charger, type, powerKw, status);
    }

    /** The id-and-name form used by the connectors message. Same arity as the port constructor, hence a factory. */
    public static Connector identified(String id, String name, Type type, double powerKw, Status status) {
        return new Connector(id, name, "", "", type, powerKw, status);
    }

    private Connector(String id, String name, String port, String charger, Type type, double powerKw, Status status) {
        this.id = id == null ? "" : id.trim();
        this.name = name == null ? "" : name.trim();
        this.port = port == null ? "" : port.trim();
        this.charger = charger == null ? "" : charger.trim();
        this.type = type;
        this.powerKw = powerKw;
        this.status = status;
    }

    /** Parse a provider's own type spelling onto the contract vocabulary. */
    public static Type parseType(String value) throws ContractException {
        String v = value == null ? "" : value.trim().toUpperCase(Locale.ROOT).replace("_", "").replace("-", "");
        if (v.startsWith("CCS")) return Type.CCS2;
        if (v.startsWith("CHA")) return Type.CHADEMO;
        if (v.startsWith("GBT") || v.startsWith("GB/T")) return Type.GBT;
        if (v.startsWith("TYPE2") || v.startsWith("TYPE 2") || v.startsWith("T2")) return Type.TYPE2;
        if (v.startsWith("WALL")) return Type.WALL;
        if (v.startsWith("IEC")) return Type.IEC60309;
        throw new ContractException("Unsupported connector type: " + value);
    }

    /** Parse a provider's own status spelling onto the contract vocabulary. */
    public static Status parseStatus(String value) throws ContractException {
        String v = value == null ? "" : value.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        if (v.equals("AVAILABLE") || v.equals("FREE")) return Status.AVAILABLE;
        if (v.equals("CHARGING") || v.equals("OCCUPIED") || v.equals("IN_USE") || v.equals("BUSY")) return Status.CHARGING;
        if (v.equals("PREPARING")) return Status.PREPARING;
        if (v.equals("UNAVAILABLE") || v.equals("FAULTED") || v.equals("OFFLINE") || v.equals("RESERVED")) return Status.UNAVAILABLE;
        if (v.equals("UNKNOWN") || v.isEmpty()) return Status.UNKNOWN;
        throw new ContractException("Unsupported connector status: " + value);
    }

    JSONObject toJson() throws ContractException {
        if (id.length() > Contract.MAX_CONNECTOR_ID) throw new ContractException("Connector id is too long");
        if (name.length() > Contract.MAX_CONNECTOR_NAME) throw new ContractException("Connector name is too long");
        if (port.length() > Contract.MAX_PORT) throw new ContractException("Connector port is too long");
        if (charger.length() > Contract.MAX_CHARGER) throw new ContractException("Connector charger is too long");
        if (Double.isNaN(powerKw) || Double.isInfinite(powerKw)) throw new ContractException("Connector power is not a number");
        try {
            JSONObject out = new JSONObject()
                    .put("type", type.wireName)
                    .put("status", status.name());
            if (!id.isEmpty()) out.put("id", id);
            if (!name.isEmpty()) out.put("name", name);
            if (!port.isEmpty()) out.put("port", port);
            if (!charger.isEmpty()) out.put("charger", charger);
            if (powerKw > 0) out.put("powerKw", powerKw);
            return out;
        } catch (JSONException e) {
            throw new ContractException("Could not build the connector");
        }
    }
}
