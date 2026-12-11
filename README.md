# PlugAhead companion API

Read-only station availability, handed from your charging app to [PlugAhead](https://plugahead.com)
on the same phone. No registration, no allowlist, no integration call, no account with us.

Your app declares a bound service. PlugAhead finds it on the device and asks it for the status of
your stations. If you never ship it, or a driver turns your app off in PlugAhead's settings,
PlugAhead simply reads your screens the way it does today.

```
PlugAhead ──query installed apps for the action──► device
          ◄── your app, schemaVersion 1 ──
PlugAhead ──bind + one JSON request──► your app
          ◄── one JSON response: station, connectors, statuses ──
```

Two optional messages add nearby discovery (`what = 2`) and an id-only connector read (`what = 3`).
They are declared in `capabilities`; a provider without it is unchanged.

## Two-minute integration

**1. Add the service to your manifest.** This block is the entire registration.

```xml
<service android:name=".StatusService" android:exported="true">
    <intent-filter>
        <action android:name="com.plugahead.action.STATUS_PROVIDER" />
    </intent-filter>
    <meta-data android:name="schemaVersion" android:value="1" />
    <!-- optional; omit for station-only -->
    <meta-data android:name="capabilities" android:value="station,nearby,connectors" />
</service>
```

**2. Extend `StatusProviderService`** and answer one method with data you already hold.

```java
public final class StatusService extends StatusProviderService {
    @Override protected StationReply lookup(Query query) {
        Station station = query.hasStationId()
                ? myStations.byId(query.stationId)     // fast path, once PlugAhead knows the id
                : myStations.byName(query.name);       // normal path: a shared trip carries the name
        if (station == null) return StationReply.notFound();
        return StationReply.found(station);
    }
}
```

The library handles binding, the Messenger protocol, schema checks, length limits, the response cap
and the reply. There is no AIDL, no SDK key, and nothing to configure at runtime.

**3. Ship your normal release.** PlugAhead picks the service up on the next scan. There is no
certification step and nothing for us to approve.

## Contract

Full detail in [docs/CONTRACT.md](docs/CONTRACT.md). The short version:

| Item | Value |
|---|---|
| Action | `com.plugahead.action.STATUS_PROVIDER` |
| Binding | Bound service over `Messenger`; `Message.what` = `1` station, `2` nearby, `3` connectors |
| Request | `Bundle` key `"request"` holds the JSON; `msg.replyTo` carries the reply `Messenger` |
| Reply | `Bundle` key `"response"` holds the JSON |
| Per-call budget | 3000 ms, one attempt, no retries |
| Limits | 256 KB response, 500 connectors, 100 nearby stations |
| Capabilities | optional `station,nearby,connectors`; absent means station-only |
| Statuses | `AVAILABLE`, `CHARGING`, `PREPARING`, `UNAVAILABLE`, `UNKNOWN` |
| Types | `CCS2`, `CHADEMO`, `GBT`, `TYPE2`, `WALL`, `IEC60309` |
| Direction | Read-only. No charging, reserving, booking or payment verbs exist. |

## What the driver gets

- One free-connector answer per station, taken from your data instead of your screens.
- Nothing is invented. A connector you mark `UNKNOWN` is shown as unknown — never as free, never
  as down. If you declare `coverage: partial`, PlugAhead will not claim the station is sold out.
- A name that matches several of your stations comes back as `ambiguous`, and the driver is told
  rather than shown a guess.

## Repository layout

```
companion-api/   the library: Contract, Query, NearbyQuery, NearbyReply, StationRef,
                 Connector, Station, StationReply, StatusProviderService
sample/          a fake network that answers correctly, with the same code you would write
docs/CONTRACT.md the wire format, field by field
```

## Build and test

```
./gradlew :companion-api:test        # contract checks, no phone needed
./gradlew :sample:assembleDebug
adb install -r sample/build/outputs/apk/debug/sample-debug.apk
```

Then in PlugAhead: **Settings → Companion apps** lists *Companion sample · schema 1*. That list is
sorted from the phone alone; nothing was registered anywhere. Import a trip naming one of the
sample stations with package `com.plugahead.companion.sample` and scan it.

The sample was verified end to end against PlugAhead 0.18.33 on a physical device: discovery, three
stations fetched, `DC: 1 Free, 1 Charging`, `DC: 1 Free` (a Wall AC connector correctly kept out of
the DC answer), and `UNKNOWN` reported as unknown.

## Security choices on your side

You decide who may call, in your own manifest, without involving us:

| Setting | What it means |
|---|---|
| `android:exported="true"` | Any app may ask. The answer is availability only, and read-only. |
| Caller check | Compare the calling uid's packages against `com.plugahead` and refuse the rest. |
| Signature permission | Strictest: only an app signed with a certificate you pin. |

Most networks start with an exported service, because the data is availability only.

## Licence

Apache-2.0. Use it, fork it, ship it inside your app; no attribution required beyond the licence
text. PlugAhead is an independent app and is not affiliated with, endorsed by or responsible for any
charging network.
