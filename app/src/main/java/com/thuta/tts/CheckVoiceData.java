package com.thuta.tts;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import java.util.ArrayList;
public class CheckVoiceData extends Activity {
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        Intent result = new Intent();
        ArrayList<String> available = new ArrayList<>();
        ArrayList<String> unavailable = new ArrayList<>();
        NaraEngine e = new NaraEngine(this);
        if(e.isDownloaded()){ available.add("mya-MMR"); available.add("eng-USA"); }
        else { unavailable.add("mya-MMR"); unavailable.add("eng-USA"); }
        result.putStringArrayListExtra(TextToSpeech.Engine.EXTRA_AVAILABLE_VOICES, available);
        result.putStringArrayListExtra(TextToSpeech.Engine.EXTRA_UNAVAILABLE_VOICES, unavailable);
        setResult(TextToSpeech.Engine.CHECK_VOICE_DATA_PASS, result);
        finish();
    }
}
