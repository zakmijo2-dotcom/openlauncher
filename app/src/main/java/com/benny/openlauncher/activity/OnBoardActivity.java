package com.benny.openlauncher.activity;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.benny.openlauncher.R;
public class OnBoardActivity extends Activity {
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        if (!getSharedPreferences("app", Context.MODE_PRIVATE).getBoolean(getString(R.string.pref_key__show_intro), true)) { skipStart(); return; }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(64, 128, 64, 64);
        TextView title = new TextView(this);
        title.setText("OpenLauncher — Liquid Glass");
        title.setTextSize(28);
        TextView body = new TextView(this);
        body.setText(getString(R.string.intro2_text) + "\n\n" + getString(R.string.intro3_text) + "\n\n" + getString(R.string.intro4_text));
        body.setTextSize(16);
        body.setPadding(0, 48, 0, 48);
        Button start = new Button(this);
        start.setText("Start");
        start.setOnClickListener(v -> skipStart());
        root.addView(title); root.addView(body); root.addView(start);
        setContentView(root);
    }
    private void skipStart() {
        getSharedPreferences("app", Context.MODE_PRIVATE).edit().putBoolean(getString(R.string.pref_key__show_intro), false).apply();
        Intent intent = new Intent(this, HomeActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
        finish();
    }
}
