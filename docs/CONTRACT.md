# Companion API v1 — wire format

Three request messages, one response shape each, five status values. Nothing is negotiated at runtime
beyond `schemaVersion = 1` and the optional capability list. A provider that implements only the
station message is still a complete v1 provider.

## Discovery

A provider app answers the contract when an installed app declares a service with:

```xml
<service android:name=".StatusService" android:exported="true">
    <intent-filter>
        <action android:name="com.plugahead.action.STATUS_PROVIDER" />
    </intent-filter>
    <meta-data android:name="schemaVersion" android:value="1" />
    <meta-data android:name="capabilities" android:value="station,nearby,connectors" />
</service>
```

`android:name` and the implementation language do not matter. `schemaVersion` is required.
`capabilities` is optional: `station` is always implied, and `nearby` / `connectors` enable the two
optional messages. Without `capabilities`, PlugAhead sends only the station message.

PlugAhead asks the device which installed apps declare the action, then binds **your package only**.
A station is answered by the app with that station's package name and no other, so one network
cannot answer for another.

## Binding and one call

| Step | Value |
|---|---|
| Intent action | `com.plugahead.action.STATUS_PROVIDER`, with `setPackage(your package)` |
| Request | `Message.what` = `1`, `2` or `3`; `Bundle` key `"request"` = JSON string, `msg.replyTo` = caller `Messenger` |
| Reply | Same `what` as the request; `Bundle` key `"response"` = JSON string, sent to `msg.replyTo` |
| Budget | 3000 ms for the whole call; one attempt; nothing is retried |
| Cap | 256 KB of JSON, 500 connectors, 100 nearby stations |

Binding is created on demand and released after the call. Your service may be started and stopped
many times; do not keep state that must survive between calls.

## Request — station (`what = 1`)

```json
{ "schemaVersion": 1,
  "query": { "name": "Example Charging Hub", "stationId": "sample-st-1", "addressHint": "1 Example Road" } }
```

| Field | Required | Meaning |
|---|---|---|
| `schemaVersion` | yes | Always `1` for this contract. |
| `query` | yes | At least one of `name` and `stationId`. |
| `query.stationId` | optional | Your own id, sent after a previous successful match. |
| `query.name` | optional | The station name as PlugAhead has it saved. |
| `query.addressHint` | optional | Address text the caller holds, to choose between same-named stations. |

Name is the only field a shared trip always carries, so **a name-only query must work**. The id is
the fast path: after PlugAhead matches a station once it keeps your id and sends it from then on.

## Request — nearby (`what = 2`, optional)

Sent only when you declare `nearby` in `capabilities`.

```json
{ "schemaVersion": 1,
  "query": { "lat": 12.345678, "lon": 77.123456, "radiusKm": 5, "limit": 50 } }
```

| Field | Required | Meaning |
|---|---|---|
| `query.lat`, `query.lon` | yes | WGS-84 decimal degrees. |
| `query.radiusKm` | yes | `0.5`–`50`. |
| `query.limit` | no | Default 50, maximum 100. |

Answer: references only.

```json
{ "schemaVersion": 1,
  "stations": [
    { "id": "st-1001", "name": "Example Charging Hub", "lat": 12.348, "lon": 77.126, "distanceM": 480 }
  ],
  "coverage": "complete" }
```

| Field | Required | Meaning |
|---|---|---|
| `stations[].id` | yes | The value the connectors message takes. |
| `stations[].name` | yes | Display name. |
| `stations[].lat`, `lon` | no | Your coordinates, when known. |
| `stations[].distanceM` | no | Distance you computed, metres. |
| `coverage` | no | `complete` (default) or `partial`; partial means the radius was not fully searched. |

An empty `stations` array is valid: nothing of yours is nearby. `partial` tells the caller not to
conclude that nothing else exists.

## Request — connectors (`what = 3`, optional)

Sent only when you declare `connectors` in `capabilities`, normally after an id was learned from a
station or nearby answer.

```json
{ "schemaVersion": 1, "query": { "stationId": "st-1001" } }
```

The answer is the same found shape as the station message, so one parser reads both:

```json
{ "schemaVersion": 1,
  "station": { "id": "st-1001", "name": "Example Charging Hub", "coverage": "complete" },
  "connectors": [
    { "id": "conn-1", "name": "Charger A · Port 1", "type": "CCS2",  "powerKw": 60, "status": "AVAILABLE" },
    { "id": "conn-2", "name": "Charger A · Port 2", "type": "CCS2",  "powerKw": 60, "status": "CHARGING"  },
    { "id": "conn-3", "name": "Charger B · Port 1", "type": "TYPE2", "powerKw": 7,  "status": "UNAVAILABLE" }
  ] }
```

`station.name` and `station.coverage` are optional here; PlugAhead keeps the name it already has.
`connectors[].id` is the connector identity and `connectors[].name` is the driver-facing label.
`port` and `charger` remain accepted for providers that already send them.

## Response — station (`what = 1`)

### Found

```json
{ "schemaVersion": 1,
  "station": { "id": "sample-st-1",
               "name": "Example Charging Hub",
               "address": "1 Example Road",
               "updatedAt": "2026-11-11T09:12:00Z",
               "coverage": "complete" },
  "connectors": [
    { "port": "1", "type": "CCS2",  "powerKw": 60, "status": "AVAILABLE" },
    { "port": "2", "type": "CCS2",  "powerKw": 60, "status": "CHARGING"  },
    { "port": "3", "type": "TYPE2", "powerKw": 7,  "status": "UNAVAILABLE" }
  ] }
```

| Field | Required | Meaning |
|---|---|---|
| `station.id` | yes | Your station id, 100 characters at most. |
| `station.name` | yes | Station name, 200 characters at most. |
| `station.address` | no | Address, 300 characters at most. |
| `station.updatedAt` | no | ISO-8601 timestamp of the data behind this answer. |
| `station.coverage` | no | `complete` (default) or `partial`. See below. |
| `connectors[]` | yes | At least one, at most 500. |
| `connectors[].id` | no | Stable connector id; the identity in the connectors message. |
| `connectors[].name` | no | Driver-facing label, for example “Charger A · Port 1”. |
| `connectors[].port` | no | Port label as the driver sees it (`1`, `A`). Unique within a `charger`. |
| `connectors[].charger` | no | Grouping when one station has several physical chargers. |
| `connectors[].type` | yes | One of `CCS2`, `CHADEMO`, `GBT`, `TYPE2`, `WALL`, `IEC60309`. |
| `connectors[].powerKw` | no | Rated power. Omit if you do not publish it. |
| `connectors[].status` | yes | One of the five values below. |

### Not found

```json
{ "schemaVersion": 1, "notFound": true }
```

### Ambiguous

```json
{ "schemaVersion": 1,
  "ambiguous": [ { "id": "sample-st-3", "name": "Example Plaza", "address": "North Example District" },
                 { "id": "sample-st-4", "name": "Example Plaza", "address": "South Example District" } ] }
```

### Error

```json
{ "schemaVersion": 1, "error": "Service is in a maintenance window" }
```

The reason is shown to the driver in short form and should stay under 200 characters.

## Status vocabulary

| Value | Meaning | Counts as free? |
|---|---|---|
| `AVAILABLE` | Usable now, no vehicle charging. | yes |
| `CHARGING` | A vehicle is charging. | no |
| `PREPARING` | Occupied, about to start. | no |
| `UNAVAILABLE` | Faulted, offline, reserved or otherwise unusable. | no |
| `UNKNOWN` | Your app cannot say right now. | no, and never shown as down either |

Only DC connectors contribute to a "free connectors" answer. AC connectors are reported separately
and never override the DC result.

## Coverage

`coverage: complete` means the connector list is the whole station. If your app knows only
station-level counts, or only some of the connectors, send `coverage: partial`; PlugAhead then
refuses to claim the station is sold out, because absence of evidence is not evidence.

## Failure handling

| Situation | What PlugAhead does |
|---|---|
| Service absent, app not installed, schema mismatch, timeout, exception | Falls back to the screen route for that station and carries on |
| `notFound` | Falls back to the screen route for that station |
| `ambiguous` | Uses the address hint if it identifies one; otherwise falls back |
| Malformed JSON, unsupported connector type, duplicate ports | Rejects the reply and falls back |
| Response over 256 KB, more than 500 connectors, more than 100 nearby stations | Rejects the reply and falls back |
| No `capabilities`, or `nearby`/`connectors` not declared | Only the station message is ever sent |
| Nearby answer doubtful (several close stations) | The id is ignored and the name path is used |

Nothing is retried in a loop; each station gets one bounded attempt per scan.

## Driver control

PlugAhead lists every installed app that implements the contract under **Settings → Companion
apps**. All of them are preferred by default. A driver can untick one, and PlugAhead goes back to
reading that app's screens for its stations. That is a local setting; nothing to coordinate.

## Versioning

`schemaVersion` is the only version. New optional messages are declared through `capabilities`, not a
new schema: a provider without the declaration is treated exactly as before. New response fields may
also be added inside v1, and implementations must ignore ones they do not know. A breaking change
would arrive as `schemaVersion: 2`, and PlugAhead will keep asking v1 apps for v1 while it can.
