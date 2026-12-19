package com.thuta.tts;
// In-app Nara Mini v1 TTS engine (Apache-2.0 model, see assets/nara/LICENSE + NOTICE).
// Model files download once from the official Hugging Face repo into internal storage.
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import org.json.JSONArray;
import org.json.JSONObject;
import ai.onnxruntime.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.FloatBuffer;
import java.nio.LongBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

public class NaraEngine {
    // Each voice is a FULL pack (~181 MB: encoder+decoder+voice.json) from
    // the official Hugging Face repo, verified 2026-12-19:
    // onnx/<voice>/encoder.onnx 78,268,090 B, decoder.onnx 111,686,677 B,
    // voice.json ~41-46 KB, for shoon/thazin/htet-myat/ko-banyar alike.
    public static final String MODEL_BASE_URL =
        "https://huggingface.co/YeeNyunn/nara-mini-v1/resolve/main/onnx/";
    private static final String[] FILES = {"encoder.onnx", "decoder.onnx", "voice.json"};
    private static final long[] SIZES = {78268090L, 111686677L, 40669L}; // approx, for progress

    private final Context ctx;
    private final File dir;
    private NaraFrontend frontend;
    private OrtEnvironment env;
    private OrtSession encoder, decoder;
    private Map<String,Integer> vocab;
    private double[] centers;
    private float[][] styles;
    private volatile boolean speaking = false;
    private String loadedVoice = null;
    public static final String[] VOICE_IDS = {"shoon","thazin","htet-myat","ko-banyar"};
    public String currentVoice(){
        return ctx.getSharedPreferences("thuta_tts", Context.MODE_PRIVATE)
                  .getString("voice","shoon");
    }
    public void setVoice(String id){
        ctx.getSharedPreferences("thuta_tts", Context.MODE_PRIVATE)
           .edit().putString("voice",id).apply();
    }
    private File voiceDir(String id){ return new File(dir, id); }
    private File voiceFile(String id){ return new File(voiceDir(id), "voice.json"); }
    public boolean isVoiceDownloaded(String id){
        File d = voiceDir(id);
        File enc = new File(d,"encoder.onnx"), dec = new File(d,"decoder.onnx"), v = voiceFile(id);
        return enc.exists() && enc.length() > 70000000L
            && dec.exists() && dec.length() > 100000000L
            && v.exists() && v.length() > 1000;
    }
    public boolean anyVoiceDownloaded(){
        for(String id : VOICE_IDS) if(isVoiceDownloaded(id)) return true;
        return false;
    }
    private String firstDownloadedVoice(){
        for(String id : VOICE_IDS) if(isVoiceDownloaded(id)) return id;
        return null;
    }
    public void downloadVoice(final String id){
        exec.execute(() -> {
            try {
                File d = voiceDir(id); d.mkdirs();
                long total=0; for(long x:SIZES)total+=x;
                long done=0; int lastPct=-1;
                for (int i=0;i<FILES.length;i++){
                    File out = new File(d, FILES[i]);
                    if (out.exists() && out.length() > SIZES[i]*0.9) { done += out.length(); continue; }
                    File tmp = new File(d, FILES[i]+".part");
                    HttpURLConnection c = (HttpURLConnection) new URL(
                        MODEL_BASE_URL+id+"/"+FILES[i]).openConnection();
                    c.setInstanceFollowRedirects(true);
                    c.setConnectTimeout(30000); c.setReadTimeout(60000);
                    c.setRequestProperty("User-Agent","ThutaTTS/1.0");
                    try {
                        if (c.getResponseCode()/100 != 2) throw new IOException("HTTP "+c.getResponseCode());
                        long expected = c.getContentLengthLong();
                        long got = 0;
                        try (InputStream in=c.getInputStream(); FileOutputStream fos=new FileOutputStream(tmp)){
                            byte[] buf=new byte[65536]; int r;
                            while((r=in.read(buf))>0){
                                fos.write(buf,0,r); done+=r; got+=r;
                                int pct=(int)Math.min(99,done*100/total);
                                if(listener!=null&&pct!=lastPct){lastPct=pct;listener.onProgress(pct,"downloading:"+id);}
                            }
                        }
                        if (expected>0 && got!=expected) throw new IOException("Truncated download "+FILES[i]+" "+got+"/"+expected);
                        if (got<1000) throw new IOException("Download too small "+FILES[i]);
                    } catch (Exception e) { tmp.delete(); throw e; }
                    finally { c.disconnect(); }
                    if (out.exists()) out.delete();
                    if (!tmp.renameTo(out)) throw new IOException("Cannot save "+FILES[i]);
                }
                if(id.equals(loadedVoice)){ closeSessions(); loadedVoice=null; }
                if(listener!=null)listener.onProgress(100,"done:"+id);
            } catch (Exception e){
                if(listener!=null)listener.onError(String.valueOf(e.getMessage()));
            }
        });
    }
    public void deleteVoice(final String id){
        exec.execute(() -> {
            stop();
            if(id.equals(loadedVoice)){ closeSessions(); loadedVoice=null; }
            File d = voiceDir(id);
            File[] fs = d.listFiles(); if(fs!=null)for(File f:fs)f.delete();
            d.delete();
            if(id.equals(currentVoice())){
                String next = firstDownloadedVoice();
                setVoice(next!=null ? next : "shoon");
            }
            if(listener!=null)listener.onProgress(0,"deleted:"+id);
        });
    }
    // Synthesize whole text to 16-bit PCM bytes (24kHz mono) for TTS service.
    public byte[] synthesizePcm(String text, float rate) throws Exception {
        ensureLoaded();
        ByteArrayOutputStream bos=new ByteArrayOutputStream();
        for(String piece: splitSpeech(text,200)){
            if(stopFlag) break;
            float[] samples=synthesizePiece(piece,rate);
            for(float v: samples){
                int x=(int)Math.max(-32768,Math.min(32767,Math.round(v*32767f)));
                bos.write(x&0xff); bos.write((x>>8)&0xff);
            }
            // small pause between pieces
            for(int i=0;i<2400;i++){ bos.write(0); bos.write(0); }
        }
        return bos.toByteArray();
    }
    public void requestStop(){ stopFlag=true; }
    public void clearStop(){ stopFlag=false; }
    private volatile boolean stopFlag = false;
    private volatile int speakGen = 0; // bumped by stop()/speak() so a queued speak can't revive a stopped one
    private volatile AudioTrack track;
    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    public interface Listener { void onProgress(int pct, String state); void onDone(); void onError(String msg); }
    private Listener listener;
    public void setListener(Listener l){ listener = l; }

    public NaraEngine(Context ctx){
        this.ctx = ctx.getApplicationContext();
        dir = new File(ctx.getFilesDir(), "nara");
    }
    // True when at least one full voice pack is installed.
    public boolean isDownloaded(){ return anyVoiceDownloaded(); }
    public long downloadedBytes(String id){
        long s=0; File d=voiceDir(id);
        for (String f:FILES){ File x=new File(d,f); if(x.exists())s+=x.length(); }
        return s;
    }
    public void download(){ downloadVoice("shoon"); }

    private synchronized void ensureLoaded() throws Exception {
        if (frontend == null) {
            frontend = new NaraFrontend(
                ctx.getAssets().open("nara/lexicon_exceptions.tsv"),
                ctx.getAssets().open("nara/mined_rules.tsv"));
        }
        String voice = currentVoice();
        if (!isVoiceDownloaded(voice)) voice = firstDownloadedVoice();
        if (voice == null) throw new IllegalStateException("No voice pack downloaded");
        if (encoder != null && decoder != null && voice.equals(loadedVoice)) return;
        // Voice changed (or first load): each voice uses its OWN
        // encoder/decoder/voice.json full pack.
        closeSessions();
        loadVoiceMeta(voiceFile(voice));
        if (env == null) env = OrtEnvironment.getEnvironment();
        OrtSession enc=null, dec=null;
        try (OrtSession.SessionOptions opt = new OrtSession.SessionOptions()) {
            opt.setIntraOpNumThreads(4); opt.setInterOpNumThreads(1);
            enc = env.createSession(new File(voiceDir(voice),"encoder.onnx").getAbsolutePath(), opt);
            dec = env.createSession(new File(voiceDir(voice),"decoder.onnx").getAbsolutePath(), opt);
        } catch (Exception e) {
            try{ if(enc!=null)enc.close(); }catch(Exception ignored){}
            try{ if(dec!=null)dec.close(); }catch(Exception ignored){}
            loadedVoice = null;
            throw e;
        }
        encoder = enc; decoder = dec; loadedVoice = voice;
    }
    private void loadVoiceMeta(File vf) throws Exception {
        byte[] metaBytes;
        try (InputStream in=new FileInputStream(vf);
             ByteArrayOutputStream bos=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192]; int r;
            while((r=in.read(buf))>0)bos.write(buf,0,r);
            metaBytes=bos.toByteArray();
        }
        JSONObject meta = new JSONObject(new String(metaBytes, StandardCharsets.UTF_8));
        vocab = new HashMap<>();
        JSONObject v = meta.getJSONObject("vocab");
        Iterator<String> keys = v.keys();
        while (keys.hasNext()){ String k=keys.next(); vocab.put(k, v.getInt(k)); }
        JSONArray cen = meta.getJSONArray("centers"); centers = new double[cen.length()];
        for(int i=0;i<cen.length();i++)centers[i]=cen.getDouble(i);
        JSONArray sty = meta.getJSONArray("styles"); styles = new float[sty.length()][];
        for(int i=0;i<sty.length();i++){ JSONArray row=sty.getJSONArray(i); styles[i]=new float[row.length()];
            for(int j=0;j<row.length();j++)styles[i][j]=(float)row.getDouble(j); }
    }
    private synchronized void closeSessions(){
        try{ if(encoder!=null)encoder.close(); }catch(Exception ignored){}
        try{ if(decoder!=null)decoder.close(); }catch(Exception ignored){}
        encoder=null; decoder=null;
    }

    static List<String> splitSpeech(String text, int limit){
        List<String> units=new ArrayList<>();
        for(String sentence: text.split("(?<=[။!?…\\n])\\s*")){
            for(String clause: sentence.split("(?<=၊)\\s*")){
                while(clause.length()>limit){
                    int cut=clause.lastIndexOf(' ',limit);
                    if(cut<=0)cut=limit;
                    units.add(clause.substring(0,cut));
                    clause=clause.substring(cut).trim();
                }
                if(!clause.trim().isEmpty())units.add(clause.trim());
            }
        }
        List<String> pieces=new ArrayList<>(); String cur="";
        for(String u:units){
            if(!cur.isEmpty()&&cur.length()+1+u.length()>limit){pieces.add(cur);cur=u;}
            else cur=(cur+" "+u).trim();
        }
        if(!cur.isEmpty())pieces.add(cur);
        return pieces;
    }

    private float[] synthesizePiece(String piece, float speed) throws Exception {
        String chars = frontend.textToPhonemes(piece);
        List<Long> tokens=new ArrayList<>();
        for(int i=0;i<chars.length();){
            int cp=chars.codePointAt(i); String ch=new String(Character.toChars(cp));
            Integer id=vocab.get(ch); if(id!=null)tokens.add(id.longValue());
            i+=Character.charCount(cp);
        }
        if(tokens.isEmpty())return new float[0];
        if(tokens.size()>508)tokens=tokens.subList(0,508);
        int index=0; double best=1e18;
        int nStyles=Math.min(centers.length,styles.length);
        if(nStyles==0)throw new IllegalStateException("voice.json has no styles");
        for(int i=0;i<nStyles;i++){double d=Math.abs(centers[i]-tokens.size());if(d<best){best=d;index=i;}}
        float[] style=styles[index];
        long[] tok=new long[tokens.size()+2];
        for(int i=0;i<tokens.size();i++)tok[i+1]=tokens.get(i);
        try (OnnxTensor tokT=OnnxTensor.createTensor(env,LongBuffer.wrap(tok),new long[]{1,tok.length});
             OnnxTensor styT=OnnxTensor.createTensor(env,FloatBuffer.wrap(style),new long[]{1,style.length})) {
            Map<String,OnnxTensor> inputs=new HashMap<>();
            inputs.put("tokens",tokT); inputs.put("style",styT);
            try (OrtSession.Result res=encoder.run(inputs, new HashSet<>(Arrays.asList("durations","prosody","text")))) {
                OnnxTensor durT=(OnnxTensor)res.get("durations").get();
                OnnxTensor proT=(OnnxTensor)res.get("prosody").get();
                OnnxTensor txtT=(OnnxTensor)res.get("text").get();
                long[] durShape=durT.getInfo().getShape(); // [1,T]
                int T=(int)durShape[durShape.length-1];
                long[] durations=new long[T];
                LongBuffer db=durT.getLongBuffer();
                long sum=0;
                for(int i=0;i<T;i++){ long d=Math.max(0,db.get(i));
                    if(speed>0&&speed!=1f)d=Math.max(1,Math.round(d/speed));
                    durations[i]=d; sum+=d; }
                if(sum<1||sum>40000)throw new IllegalStateException("Invalid duration");
                long[] proShape=proT.getInfo().getShape();
                long[] txtShape=txtT.getInfo().getShape();
                if(proShape.length!=3||txtShape.length!=3
                        ||proShape[2]!=T||txtShape[2]!=T)
                    throw new IllegalStateException("Encoder shape mismatch");
                float[] prosody=repeatTime(proT,durations);
                float[] textEnc=repeatTime(txtT,durations);
                // prosody and text may have different channel counts; use each tensor's own.
                try (OnnxTensor proIn=OnnxTensor.createTensor(env,FloatBuffer.wrap(prosody),new long[]{1,proShape[1],sum});
                     OnnxTensor txtIn=OnnxTensor.createTensor(env,FloatBuffer.wrap(textEnc),new long[]{1,txtShape[1],sum});
                     OnnxTensor sty2=OnnxTensor.createTensor(env,FloatBuffer.wrap(style),new long[]{1,style.length})) {
                    Map<String,OnnxTensor> din=new HashMap<>();
                    din.put("prosody",proIn); din.put("text",txtIn); din.put("style",sty2);
                    try (OrtSession.Result dres=decoder.run(din)) {
                        OnnxTensor out=(OnnxTensor)dres.get(0);
                        FloatBuffer fb=out.getFloatBuffer();
                        fb.rewind();
                        float[] samples=new float[fb.remaining()];
                        fb.get(samples);
                        for(int i=0;i<samples.length;i++)
                            samples[i]=Math.max(-1f,Math.min(1f,samples[i]));
                        return samples;
                    }
                }
            }
        }
    }
    // tensor [1,C,T] -> [1,C,sum(durations)] repeating each time step
    private static float[] repeatTime(OnnxTensor t,long[] durations) throws OrtException {
        long[] shape=t.getInfo().getShape();
        int C=(int)shape[1], T=(int)shape[2];
        FloatBuffer fb=t.getFloatBuffer();
        fb.rewind();
        float[] src=new float[C*T]; fb.get(src);
        long sum=0; for(long d:durations)sum+=d;
        float[] out=new float[(int)(C*sum)];
        for(int c=0;c<C;c++){
            int pos=0;
            for(int i=0;i<T;i++){
                float val=src[c*T+i];
                for(long k=0;k<durations[i];k++)out[(int)(c*sum)+pos++]=val;
            }
        }
        return out;
    }

    public void speak(String text,float rate,float pitch){
        final int gen=++speakGen;
        stopFlag=false;
        exec.execute(() -> {
            try{
                ensureLoaded();
                speaking=true;
                boolean first=true;
                for(String piece: splitSpeech(text,200)){
                    if(stopFlag||gen!=speakGen)break;
                    float[] samples=synthesizePiece(piece,rate);
                    if(samples.length==0)continue;
                    if(!first){ try{Thread.sleep(200);}catch(InterruptedException ignored){} }
                    first=false;
                    if(stopFlag||gen!=speakGen)break;
                    play(samples,pitch,gen);
                }
            }catch(Exception e){
                if(listener!=null&&gen==speakGen)listener.onError(String.valueOf(e.getMessage()));
            }finally{
                speaking=false;
                if(listener!=null&&!stopFlag&&gen==speakGen)listener.onDone();
            }
        });
    }
    private void play(float[] samples,float pitch,int gen){
        int sr=24000;
        int minBuf=AudioTrack.getMinBufferSize(sr,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_FLOAT);
        if(minBuf<=0)minBuf=sr*4;
        // MODE_STREAM with chunked writes: MODE_STATIC needs the whole
        // piece in one buffer, which fails for long pieces.
        AudioTrack t=new AudioTrack.Builder()
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(new AudioFormat.Builder().setSampleRate(sr)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .setEncoding(AudioFormat.ENCODING_PCM_FLOAT).build())
            .setBufferSizeInBytes(Math.max(minBuf,sr*4))
            .setTransferMode(AudioTrack.MODE_STREAM).build();
        track=t;
        try{
            if(t.getState()!=AudioTrack.STATE_INITIALIZED)
                throw new IllegalStateException("AudioTrack not initialized");
            if(pitch>0&&pitch!=1f){
                try{ t.setPlaybackParams(t.getPlaybackParams().setPitch(pitch)); }catch(Exception ignored){}
            }
            t.play();
            int off=0;
            while(off<samples.length&&!stopFlag&&gen==speakGen){
                int n=Math.min(8192,samples.length-off);
                // Non-blocking + poll: a blocking write can hang forever if stop() pauses the track.
                int w=t.write(samples,off,n,AudioTrack.WRITE_NON_BLOCKING);
                if(w<0)throw new IllegalStateException("AudioTrack write error "+w);
                off+=w;
                if(w<n){ try{Thread.sleep(20);}catch(InterruptedException ignored){} }
            }
            // Wait for the tail to actually play out before the next piece/done.
            double effPitch=(pitch>0)?pitch:1.0;
            long deadline=System.currentTimeMillis()+(long)(samples.length*1000L/sr/effPitch)+3000;
            while(!stopFlag&&gen==speakGen
                    &&t.getPlaybackHeadPosition()<samples.length
                    &&System.currentTimeMillis()<deadline){
                try{Thread.sleep(50);}catch(InterruptedException ignored){}
            }
        }finally{
            try{t.stop();}catch(Exception ignored){}
            try{t.release();}catch(Exception ignored){}
            if(track==t)track=null;
        }
    }
    public void stop(){
        speakGen++;
        stopFlag=true;
        AudioTrack t=track;
        if(t!=null){try{t.pause();t.flush();}catch(Exception ignored){}}
    }
    public void shutdown(){
        stop();
        exec.shutdownNow();
        closeSessions();
    }
    public boolean isSpeaking(){return speaking;}
}
