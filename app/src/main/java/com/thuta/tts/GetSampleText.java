package com.thuta.tts;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
public class GetSampleText extends Activity {
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        Intent result = new Intent();
        result.putExtra(TextToSpeech.Engine.EXTRA_SAMPLE_TEXT,
            "မင်္ဂလာပါ။ ဒီနေ့ ရာသီဥတု ကောင်းပါတယ်။");
        setResult(TextToSpeech.LANG_COUNTRY_AVAILABLE, result);
        finish();
    }
}
