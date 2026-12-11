package com.plugahead.companion;

import android.app.Service;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;
import android.util.Log;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;

/**
 * Bind the companion contract to your app with two things: extend this class, and declare the
 * service in your manifest.
 *
 * <pre>
 * &lt;service android:name=".StatusService" android:exported="true"&gt;
 *   &lt;intent-filter&gt;&lt;action android:name="com.plugahead.action.STATUS_PROVIDER"/&gt;&lt;/intent-filter&gt;
 *   &lt;meta-data android:name="schemaVersion" android:value="1"/&gt;
 * &lt;/service&gt;
 * </pre>
 *
 * <p>All the protocol handling lives here: one request in, one reply out, schema check, size cap,
 * timeout-safe behaviour. You implement {@link #lookup(Query)} and nothing else.
 */
public abstract class StatusProviderService extends Service {

    private static final String TAG = "CompanionStatus";

    private final Handler handler = new Handler(Looper.getMainLooper(), new Handler.Callback() {
        @Override
        public boolean handleMessage(Message message) {
            dispatch(message);
            return true;
        }
    });

    private final Messenger messenger = new Messenger(handler);

    @Override
    public final IBinder onBind(Intent intent) {
        Log.i(TAG, "bound by " + (intent == null || intent.getPackage() == null ? "unknown caller" : intent.getPackage()));
        return messenger.getBinder();
    }

    /**
     * Answer one station query. Called on the main thread, so keep it quick: read your own cache
     * or the last known value rather than waiting on the network. The caller gives up after
     * {@link Contract#CALL_TIMEOUT_MS} milliseconds.
     *
     * <p>Return {@link StationReply#notFound()} when no station of yours matches, and
     * {@link StationReply#ambiguous(java.util.List)} when several do. Throw only for a genuine
     * failure; it is reported as an error and the caller falls back for that station.
     */
    protected abstract StationReply lookup(Query query) throws Exception;

    /**
     * Answer one nearby query: the station references your app knows inside the radius.
     *
     * <p>Only called when your manifest declares {@link Contract#CAP_NEARBY}. The default refuses,
     * so a provider that does not implement it keeps working unchanged.
     */
    protected NearbyReply nearby(NearbyQuery query) throws Exception {
        return NearbyReply.error("Nearby lookup is not supported");
    }

    /**
     * Answer one connector query for a known id.
     *
     * <p>Only called when your manifest declares {@link Contract#CAP_CONNECTORS}. The default
     * delegates to {@link #lookup(Query)}, so a provider that already answers an id needs no extra
     * code.
     */
    protected StationReply connectors(Query query) throws Exception {
        return lookup(query);
    }

    private void dispatch(Message message) {
        if (message == null) return;
        int what = message.what;
        if (what != Contract.MSG_QUERY && what != Contract.MSG_NEARBY && what != Contract.MSG_CONNECTORS) return;
        Bundle data = message.getData();
        String request = data == null ? null : data.getString(Contract.KEY_REQUEST);
        Log.i(TAG, "request " + what + ": " + request);

        JSONObject body;
        try {
            if (what == Contract.MSG_NEARBY) {
                body = nearby(NearbyQuery.parse(request)).toJson();
            } else if (what == Contract.MSG_CONNECTORS) {
                body = connectors(Query.parse(request)).toJson();
            } else {
                body = lookup(Query.parse(request)).toJson();
            }
        } catch (ContractException e) {
            body = errorJson(e.getMessage());
        } catch (Exception e) {
            Log.w(TAG, "lookup failed", e);
            body = errorJson("Lookup failed");
        }
        if (body == null) body = errorJson("No answer");

        String text = body.toString();
        if (text.getBytes(StandardCharsets.UTF_8).length > Contract.MAX_RESPONSE_BYTES) {
            text = errorJson("Response is too large").toString();
        }
        Log.i(TAG, "response " + what + ": " + text);
        send(message.replyTo, what, text);
    }

    private static JSONObject errorJson(String message) {
        JSONObject out = new JSONObject();
        try {
            out.put("schemaVersion", Contract.SCHEMA_VERSION);
            out.put("error", message == null || message.trim().isEmpty() ? "Unavailable" : message.trim());
        } catch (Exception ignored) { }
        return out;
    }

    private void send(Messenger replyTo, int what, String body) {
        if (replyTo == null) {
            Log.w(TAG, "request arrived without a replyTo Messenger");
            return;
        }
        Message reply = Message.obtain(null, what);
        Bundle out = new Bundle();
        out.putString(Contract.KEY_RESPONSE, body);
        reply.setData(out);
        try {
            replyTo.send(reply);
        } catch (RemoteException e) {
            Log.w(TAG, "could not reply (caller gone)", e);
        }
    }
}
