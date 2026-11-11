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

    private void dispatch(Message message) {
        if (message == null || message.what != Contract.MSG_QUERY) return;
        Bundle data = message.getData();
        String request = data == null ? null : data.getString(Contract.KEY_REQUEST);
        Log.i(TAG, "request: " + request);

        StationReply reply;
        try {
            reply = lookup(Query.parse(request));
        } catch (ContractException e) {
            reply = StationReply.error(e.getMessage());
        } catch (Exception e) {
            Log.w(TAG, "lookup failed", e);
            reply = StationReply.error("Lookup failed");
        }
        if (reply == null) reply = StationReply.error("No answer");

        String body;
        try {
            JSONObject json = reply.toJson();
            body = json.toString();
        } catch (ContractException e) {
            body = "{\"schemaVersion\":1,\"error\":\"Response could not be built\"}";
        }
        if (body.getBytes(StandardCharsets.UTF_8).length > Contract.MAX_RESPONSE_BYTES) {
            body = "{\"schemaVersion\":1,\"error\":\"Response is too large\"}";
        }
        Log.i(TAG, "response: " + body);
        send(message.replyTo, body);
    }

    private void send(Messenger replyTo, String body) {
        if (replyTo == null) {
            Log.w(TAG, "request arrived without a replyTo Messenger");
            return;
        }
        Message reply = Message.obtain(null, Contract.MSG_QUERY);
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
