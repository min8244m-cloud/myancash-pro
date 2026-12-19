package com.thuta.tts;
import android.media.AudioFormat;
import android.speech.tts.SynthesisCallback;
import android.speech.tts.SynthesisRequest;
import android.speech.tts.TextToSpeech;
import android.speech.tts.TextToSpeechService;
import java.util.Locale;

public class ThutaTtsService extends TextToSpeechService {
    private NaraEngine engine;
    private String[] language = {"mya","MMR",""};
    @Override public void onCreate(){ super.onCreate(); engine = new NaraEngine(this); }
    @Override public void onDestroy(){ if(engine!=null)engine.shutdown(); super.onDestroy(); }
    private boolean supported(String lang){
        return lang!=null && (lang.equalsIgnoreCase("mya")||lang.equalsIgnoreCase("my")
            ||lang.equalsIgnoreCase("bur")||lang.equalsIgnoreCase("eng")||lang.equalsIgnoreCase("en"));
    }
    @Override protected int onIsLanguageAvailable(String lang,String country,String variant){
        if(supported(lang)) return TextToSpeech.LANG_COUNTRY_AVAILABLE;
        return TextToSpeech.LANG_NOT_SUPPORTED;
    }
    @Override protected String[] onGetLanguage(){ return language; }
    @Override protected int onLoadLanguage(String lang,String country,String variant){
        if(!supported(lang)) return TextToSpeech.LANG_NOT_SUPPORTED;
        language = new String[]{lang, country==null?"":country, variant==null?"":variant};
        return TextToSpeech.LANG_COUNTRY_AVAILABLE;
    }
    @Override protected void onStop(){ if(engine!=null)engine.requestStop(); }
    @Override protected void onSynthesizeText(SynthesisRequest request, SynthesisCallback callback){
        String text = request.getCharSequenceText()!=null
            ? request.getCharSequenceText().toString() : request.getText();
        float rate = Math.max(0.5f, Math.min(2.0f, request.getSpeechRate()/100f));
        callback.start(24000, AudioFormat.ENCODING_PCM_16BIT, 1);
        try{
            if(text==null||text.trim().isEmpty()||engine==null||!engine.isDownloaded()){
                callback.done(); return;
            }
            engine.clearStop();
            byte[] pcm = engine.synthesizePcm(text, rate);
            int max = callback.getMaxBufferSize();
            if(max<=0) max = 8192;
            for(int off=0; off<pcm.length; off+=max){
                int n = Math.min(max, pcm.length-off);
                if(callback.audioAvailable(pcm, off, n)!=TextToSpeech.SUCCESS) break;
            }
        }catch(Exception e){
            // Never crash the system TTS host; finish quietly.
        }
        callback.done();
    }
}
