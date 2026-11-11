package com.plugahead.companion;

import java.util.Collections;
import java.util.List;

/** One station and its connectors, exactly as your app reports them. */
public final class Station {

    /** Your station id. Kept by PlugAhead after the first successful match. */
    public final String id;

    /** Station name as your app shows it. Name matching is the fallback when no id is known. */
    public final String name;

    public final String address;

    /** ISO-8601 timestamp of the data behind this answer, or empty when you do not track it. */
    public final String updatedAt;

    /**
     * False when the connector list is not the whole station (for example when your app only
     * publishes station-level counts). PlugAhead then refuses to claim the station is sold out.
     */
    public final boolean complete;

    public final List<Connector> connectors;

    public Station(String id, String name, String address, String updatedAt, boolean complete, List<Connector> connectors) {
        this.id = id == null ? "" : id.trim();
        this.name = name == null ? "" : name.trim();
        this.address = address == null ? "" : address.trim();
        this.updatedAt = updatedAt == null ? "" : updatedAt.trim();
        this.complete = complete;
        this.connectors = connectors == null ? Collections.<Connector>emptyList() : connectors;
    }

    /** Convenience for a station whose connectors are complete. */
    public Station(String id, String name, String address, String updatedAt, List<Connector> connectors) {
        this(id, name, address, updatedAt, true, connectors);
    }
}
