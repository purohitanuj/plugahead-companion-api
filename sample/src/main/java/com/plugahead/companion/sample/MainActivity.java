package com.plugahead.companion.sample;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.plugahead.companion.Connector;
import com.plugahead.companion.Station;

import java.util.List;

/** Shows the data this fake network answers with, so a test can compare it with what PlugAhead shows. */
public final class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        body.setPadding(pad, pad, pad, pad);
        body.setBackgroundColor(Color.WHITE);

        TextView title = new TextView(this);
        title.setText("Companion sample");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor("#101820"));
        body.addView(title);

        TextView note = new TextView(this);
        note.setText("This app implements the PlugAhead companion contract. PlugAhead finds the "
                + "service on the phone and asks it for these stations directly: no registration, "
                + "no server of ours, and none of these numbers come from the screen.");
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        note.setTextColor(Color.parseColor("#5A6672"));
        note.setPadding(0, dp(8), 0, dp(16));
        body.addView(note);

        List<Station> stations = SampleStations.all();
        for (Station station : stations) {
            TextView block = new TextView(this);
            block.setText(describe(station));
            block.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            block.setTextColor(Color.parseColor("#101820"));
            block.setTypeface(Typeface.MONOSPACE);
            block.setPadding(0, 0, 0, dp(14));
            body.addView(block);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        setContentView(scroll);
    }

    private static String describe(Station station) {
        StringBuilder text = new StringBuilder();
        text.append(station.name).append("  (#").append(station.id).append(")\n");
        if (!station.address.isEmpty()) text.append(station.address).append('\n');
        for (Connector connector : station.connectors) {
            text.append("  port ").append(connector.port.isEmpty() ? "-" : connector.port).append("  ")
                    .append(connector.type.wireName).append("  ");
            if (connector.powerKw > 0) text.append(connector.powerKw).append(" kW  ");
            text.append(connector.status.name()).append('\n');
        }
        return text.toString();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + .5f);
    }
}
