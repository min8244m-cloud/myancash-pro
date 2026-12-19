package com.thuta.tts;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public class MainActivity extends Activity {
    private NaraEngine engine;
    private SharedPreferences prefs;
    private boolean my; // true = Burmese (default)
    private LinearLayout root;
    private ProgressBar progress;
    private TextView status;
    private EditText testBox;
    private SeekBar rateBar, pitchBar;
    private TextView rateLabel, pitchLabel;

    private String t(String burmese, String english){ return my ? burmese : english; }
    private int dp(int v){ return (int)(v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        prefs = getSharedPreferences("thuta_tts", MODE_PRIVATE);
        my = !"en".equals(prefs.getString("ui_lang","my"));
        engine = new NaraEngine(this);
        engine.setListener(new NaraEngine.Listener(){
            public void onProgress(int pct, String state){
                runOnUiThread(() -> {
                    if(progress!=null){ progress.setVisibility(View.VISIBLE); progress.setProgress(pct); }
                    if(status!=null) status.setText(pct>=100
                        ? t("ပြီးပါပြီ ✅","Done ✅")
                        : t("Download လုပ်နေပါတယ်… ","Downloading… ") + pct + "%");
                    if(pct>=100 || pct==0) buildUi();
                });
            }
            public void onDone(){ runOnUiThread(() -> {
                if(status!=null) status.setText(t("ဖတ်ပြီးပါပြီ","Finished speaking")); }); }
            public void onError(String msg){ runOnUiThread(() -> {
                if(status!=null) status.setText(t("အမှား: ","Error: ") + msg); }); }
        });
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0B2E25"));
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(32));
        scroll.addView(root);
        setContentView(scroll);
        buildUi();
    }

    private GradientDrawable cardBg(String color, int radius){
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor(color));
        g.setCornerRadius(dp(radius));
        return g;
    }
    private TextView text(String s, int size, String color, boolean bold){
        TextView v = new TextView(this);
        v.setText(s); v.setTextSize(size); v.setTextColor(Color.parseColor(color));
        if(bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setLineSpacing(0, 1.35f);
        return v;
    }
    private Button button(String s, String bg, String fg){
        Button btn = new Button(this);
        btn.setText(s); btn.setTextSize(15);
        btn.setTextColor(Color.parseColor(fg));
        btn.setBackground(cardBg(bg, 14));
        btn.setAllCaps(false);
        btn.setPadding(dp(14), dp(10), dp(14), dp(10));
        return btn;
    }
    private LinearLayout card(){
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(cardBg("#123C30", 20));
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(8), 0, dp(8));
        c.setLayoutParams(lp);
        return c;
    }
    private void addSpace(int h){
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(h)));
        root.addView(v);
    }

    private void buildUi(){
        root.removeAllViews();
        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("🎙️ Thuta TTS", 28, "#F5C451", true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,
            LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(title);
        Button langBtn = button(my ? "English" : "မြန်မာ", "#F5C451", "#0B2E25");
        langBtn.setOnClickListener(v -> {
            my = !my;
            prefs.edit().putString("ui_lang", my ? "my" : "en").apply();
            buildUi();
        });
        header.addView(langBtn);
        root.addView(header);
        root.addView(text(t("မြန်မာစာကို အသံနဲ့ ဖတ်ပြတဲ့ offline TTS engine",
                            "Offline Burmese text-to-speech engine"), 15, "#CFE8DC", false));
        addSpace(10);

        // Guide card
        LinearLayout guide = card();
        guide.addView(text(t("စတင်သုံးနည်း","How to start"), 18, "#F5C451", true));
        guide.addView(text(t(
            "၁။ Shoon အသံကို download လုပ်ပါ (181 MB၊ internet တစ်ခါပဲ လိုပါတယ်)\n" +
            "၂။ အောက်က ခလုတ်နဲ့ Android TTS settings ဖွင့်ပြီး engine အဖြစ် \"Thuta TTS\" ကို ရွေးပါ\n" +
            "၃။ ဘာသာစကား မြန်မာ (Burmese) ရွေးပါ — Select to Speak နဲ့ မြန်မာစာ ဖတ်ပြပါမယ်",
            "1. Download the Shoon voice (181 MB, internet once)\n" +
            "2. Open Android TTS settings below and choose \"Thuta TTS\" as the engine\n" +
            "3. Language: Burmese — Select to Speak will read Burmese text offline"),
            15, "#FFFFFF", false));
        root.addView(guide);

        // Voices card
        LinearLayout voices = card();
        voices.addView(text(t("အသံများ","Voices"), 18, "#F5C451", true));
        String[][] defs = {
            {"shoon","Shoon · ရှွန်း", t("အမျိုးသမီးအသံ · Full pack 181 MB","Female · Full pack 181 MB")},
            {"thazin","Thazin · သဇင်", t("အမျိုးသမီးအသံ · Light 46 KB","Female · Light 46 KB")},
            {"htet-myat","Htet Myat · ထက်မြတ်", t("အမျိုးသားအသံ · Light 46 KB","Male · Light 46 KB")},
            {"ko-banyar","Ko Banyar · ကိုပညာ", t("အမျိုးသားအသံ · Light 46 KB","Male · Light 46 KB")},
        };
        boolean baseReady = engine.isDownloaded();
        String current = engine.currentVoice();
        for(String[] d : defs){
            String id = d[0];
            boolean installed = engine.isVoiceDownloaded(id);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackground(cardBg("#0E332A", 14));
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.setMargins(0, dp(6), 0, dp(6));
            row.setLayoutParams(rlp);
            String badge = installed
                ? (id.equals(current) ? t(" · သုံးနေပါတယ် ✅"," · In use ✅")
                                      : t(" · ထည့်ပြီးပါပြီ"," · Installed"))
                : "";
            row.addView(text(d[1] + badge, 17, "#FFFFFF", true));
            row.addView(text(d[2], 13, "#9FC9B8", false));
            LinearLayout btns = new LinearLayout(this);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            btns.setPadding(0, dp(8), 0, 0);
            if(!installed){
                boolean light = !"shoon".equals(id);
                Button dl = button(
                    light && !baseReady ? t("Shoon အရင် download လုပ်ပါ","Download Shoon first")
                    : light ? t("Download (46 KB)","Download (46 KB)")
                            : t("Download (181 MB)","Download (181 MB)"),
                    "#F5C451", "#0B2E25");
                dl.setEnabled(!light || baseReady);
                dl.setOnClickListener(v -> {
                    if(status!=null) status.setText(t("Download စတင်နေပါတယ်…","Starting download…"));
                    if(light) engine.downloadLightVoice(id); else engine.download();
                });
                btns.addView(dl);
            } else {
                if(!id.equals(current)){
                    Button use = button(t("ဒီအသံ သုံးမယ်","Use this voice"), "#F5C451", "#0B2E25");
                    use.setOnClickListener(v -> { engine.setVoice(id); buildUi(); });
                    btns.addView(use);
                }
                if(!"shoon".equals(id)){
                    Button del = button(t("ဖျက်မယ်","Delete"), "#1E4A3C", "#FFD9D9");
                    del.setOnClickListener(v -> engine.deleteLightVoice(id));
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    dlp.setMargins(dp(10),0,0,0); del.setLayoutParams(dlp);
                    btns.addView(del);
                }
            }
            row.addView(btns);
            voices.addView(row);
        }
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100); progress.setVisibility(View.GONE);
        voices.addView(progress);
        status = text(baseReady
            ? t("Shoon အသံ အဆင်သင့်ဖြစ်ပါပြီ ✅","Shoon voice is ready ✅")
            : t("Shoon အသံ download မလုပ်ရသေးပါ","Shoon voice not downloaded yet"),
            14, "#CFE8DC", false);
        voices.addView(status);
        root.addView(voices);

        // Test card
        LinearLayout test = card();
        test.addView(text(t("အသံ စမ်းဖတ်ရန်","Test speak"), 18, "#F5C451", true));
        testBox = new EditText(this);
        testBox.setText(t("မင်္ဂလာပါ။ ဒီနေ့ ရာသီဥတု ကောင်းပါတယ်။",
                          "မင်္ဂလာပါ။ ဒီနေ့ ရာသီဥတု ကောင်းပါတယ်။"));
        testBox.setTextColor(Color.WHITE);
        testBox.setHintTextColor(Color.parseColor("#9FC9B8"));
        testBox.setBackground(cardBg("#0E332A", 12));
        testBox.setPadding(dp(14), dp(12), dp(14), dp(12));
        testBox.setMinLines(2);
        test.addView(testBox);
        rateLabel = text("", 14, "#CFE8DC", false);
        rateBar = new SeekBar(this); rateBar.setMax(100);
        rateBar.setProgress(prefs.getInt("rate", 50));
        pitchLabel = text("", 14, "#CFE8DC", false);
        pitchBar = new SeekBar(this); pitchBar.setMax(100);
        pitchBar.setProgress(prefs.getInt("pitch", 50));
        SeekBar.OnSeekBarChangeListener listener = new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){ updateLabels(); }
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){
                prefs.edit().putInt("rate", rateBar.getProgress())
                            .putInt("pitch", pitchBar.getProgress()).apply();
            }
        };
        rateBar.setOnSeekBarChangeListener(listener);
        pitchBar.setOnSeekBarChangeListener(listener);
        test.addView(rateLabel); test.addView(rateBar);
        test.addView(pitchLabel); test.addView(pitchBar);
        updateLabels();
        LinearLayout testBtns = new LinearLayout(this);
        testBtns.setOrientation(LinearLayout.HORIZONTAL);
        Button speak = button(t("▶ ဖတ်ပြပါ","▶ Speak"), "#F5C451", "#0B2E25");
        speak.setOnClickListener(v -> {
            if(!engine.isDownloaded()){
                Toast.makeText(this, t("Shoon အသံ အရင် download လုပ်ပါ",
                                       "Download the Shoon voice first"), Toast.LENGTH_LONG).show();
                return;
            }
            engine.speak(testBox.getText().toString(), rateValue(), pitchValue());
        });
        Button stop = button(t("■ ရပ်မယ်","■ Stop"), "#1E4A3C", "#FFFFFF");
        stop.setOnClickListener(v -> engine.stop());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.setMargins(dp(10),0,0,0); stop.setLayoutParams(slp);
        testBtns.addView(speak); testBtns.addView(stop);
        test.addView(testBtns);
        root.addView(test);

        // Settings + about
        Button settings = button(t("Android TTS Settings ဖွင့်ရန်","Open Android TTS Settings"),
                                 "#F5C451", "#0B2E25");
        settings.setOnClickListener(v -> {
            try{ startActivity(new Intent("com.android.settings.TTS_SETTINGS")); }
            catch(Exception e){
                try{ startActivity(new Intent(Settings.ACTION_SETTINGS)); }
                catch(Exception ignored){}
            }
        });
        root.addView(settings);
        addSpace(14);
        root.addView(text(t(
            "အကြောင်း: Thuta TTS သည် Nara Mini v1 အသံ model (Apache-2.0) ကို သုံးထားပါတယ်။ " +
            "Light voice တွေက Shoon engine ပေါ်မှာ အလုပ်လုပ်လို့ အရည်အသွေး အနည်းငယ် လျော့နိုင်ပါတယ်။",
            "About: Thuta TTS uses the Nara Mini v1 voice model (Apache-2.0). " +
            "Light voices run on the Shoon engine, so quality may be slightly lower."),
            13, "#9FC9B8", false));
    }
    private float rateValue(){ return 0.5f + rateBar.getProgress()/100f; }
    private float pitchValue(){ return 0.5f + pitchBar.getProgress()/100f; }
    private void updateLabels(){
        if(rateLabel!=null) rateLabel.setText(
            t("အမြန်နှုန်း: ","Speed: ") + String.format("%.2fx", rateValue()));
        if(pitchLabel!=null) pitchLabel.setText(
            t("အသံအနိမ့်အမြင့်: ","Pitch: ") + String.format("%.2fx", pitchValue()));
    }
    @Override protected void onDestroy(){
        if(engine!=null) engine.shutdown();
        super.onDestroy();
    }
}
