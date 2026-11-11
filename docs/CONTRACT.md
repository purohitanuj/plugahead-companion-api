# Companion API v1 — wire format

One request, one response, five status values. Nothing is negotiated at runtime, and there is no
version to agree on beyond `schemaVersion = 1`.

## Discovery

A provider app answers the contract when an installed app declares a service with:

```xml
<service android:name=".StatusService" android:exported="true">
    <intent-filter>
        <action android:name="com.plugahead.action.STATUS_PROVIDER" />
    </intent-filter>
    <meta-data android:name="schemaVersion" android:value="1" />
</service>
```

`android:name` and the implementation language do not matter. `schemaVersion` is the only
descriptor PlugAhead reads; anything else you add is ignored.

PlugAhead asks the device which installed apps declare the action, then binds **your package only**.
A station is answered by the app with that station's package name and no other, so one network
cannot answer for another.

## Binding and one call

| Step | Value |
|---|---|
| Intent action | `com.plugahead.action.STATUS_PROVIDER`, with `setPackage(your package)` |
| Request | `Message.what = 1`, `Bundle` key `"request"` = JSON string, `msg.replyTo` = caller `Messenger` |
| Reply | `Message.what = 1`, `Bundle` key `"response"` = JSON string, sent to `msg.replyTo` |
| Budget | 3000 ms for the whole call; one attempt; nothing is retried |
| Cap | 256 KB of JSON, 500 connectors |

Binding is created on demand and released after the call. Your service may be started and stopped
many times; do not keep state that must survive between calls.

## Request

```json
{ "schemaVersion": 1,
  "query": { "name": "Highway Courtyard Hub", "stationId": "10033", "addressHint": "NH-48, Ajmer Road" } }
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

## Response

### Found

```json
{ "schemaVersion": 1,
  "station": { "id": "10033",
               "name": "Highway Courtyard Hub",
               "address": "NH-48, Ajmer Road",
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
  "ambiguous": [ { "id": "20001", "name": "Twin Plaza", "address": "Sector 62, Noida" },
                 { "id": "20002", "name": "Twin Plaza", "address": "Sector 18, Noida" } ] }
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
| Response over 256 KB, or more than 500 connectors | Rejects the reply and falls back |

Nothing is retried in a loop; each station gets one bounded attempt per scan.

## Driver control

PlugAhead lists every installed app that implements the contract under **Settings → Companion
apps**. All of them are preferred by default. A driver can untick one, and PlugAhead goes back to
reading that app's screens for its stations. That is a local setting; nothing to coordinate.

## Versioning

`schemaVersion` is the only version. The contract will not change shape inside v1: new response
fields may be added, and implementations must ignore ones they do not know. A breaking change
would arrive as `schemaVersion: 2`, and PlugAhead will keep asking v1 apps for v1 while it can.
