package com.benny.openlauncher.activity;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.benny.openlauncher.R;
import com.benny.openlauncher.glass.GlassDrawable;
public class OnBoardActivity extends Activity {
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        if (!getSharedPreferences("app", Context.MODE_PRIVATE).getBoolean(getString(R.string.pref_key__show_intro), true)) { skipStart(); return; }
        float d = getResources().getDisplayMetrics().density;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundResource(R.drawable.liquid_wallpaper);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding((int)(28*d), (int)(32*d), (int)(28*d), (int)(28*d));
        card.setBackground(new GlassDrawable(36*d, 34, true));
        TextView title = new TextView(this);
        title.setText("OpenLauncher\nLiquid Glass");
        title.setTextSize(34); title.setTypeface(Typeface.DEFAULT_BOLD); title.setTextColor(Color.WHITE);
        TextView sub = new TextView(this);
        sub.setText("Revived by Mijo"); sub.setTextSize(15);
        sub.setTextColor(Color.argb(220,255,255,255)); sub.setPadding(0,(int)(8*d),0,(int)(20*d));
        TextView body = new TextView(this);
        body.setText(getString(R.string.intro2_text) + "\n\n" + getString(R.string.intro3_text) + "\n\n" + getString(R.string.intro4_text));
        body.setTextSize(16); body.setTextColor(Color.argb(235,255,255,255)); body.setLineSpacing(0,1.25f);
        Button start = new Button(this);
        start.setText("Start"); start.setTextSize(17); start.setTextColor(Color.WHITE);
        start.setTypeface(Typeface.DEFAULT_BOLD); start.setBackgroundResource(R.drawable.glass_button_bg); start.setAllCaps(false);
        start.setOnClickListener(v -> skipStart());
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int)(56*d));
        btnLp.topMargin = (int)(28*d);
        card.addView(title); card.addView(sub); card.addView(body); card.addView(start, btnLp);
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        cardLp.setMargins((int)(22*d),(int)(22*d),(int)(22*d),(int)(22*d));
        root.addView(card, cardLp);
        setContentView(root);
    }
    private void skipStart() {
        getSharedPreferences("app", Context.MODE_PRIVATE).edit().putBoolean(getString(R.string.pref_key__show_intro), false).apply();
        Intent intent = new Intent(this, HomeActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent); finish();
    }
}
