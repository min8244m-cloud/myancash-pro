package com.thuta.library;
// Java port of Nara Mini v1 frontend (Apache-2.0, see assets/nara/LICENSE + NOTICE).
// Original: https://huggingface.co/YeeNyunn/nara-mini-v1 frontend/*.py
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

public class NaraFrontend {
    private final Map<String,String> lex = new LinkedHashMap<>();
    private final List<String> lexKeys = new ArrayList<>();
    private final Set<String> minedV = new HashSet<>(), minedS = new HashSet<>();

    public NaraFrontend(InputStream lexIn, InputStream minedIn) throws IOException {
        for (String line : readLines(lexIn)) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split("\t");
            if (p.length < 2) continue;
            String k = normalize(p[0]).replace("ော်","\uE001").replace("ေါ်","\uE001");
            lex.put(k, p[1]);
        }
        lexKeys.addAll(lex.keySet());
        lexKeys.sort((a,b)->Integer.compare(b.length(), a.length()));
        for (String line : readLines(minedIn)) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split("\t");
            if (p.length < 3) continue;
            (p[0].equals("voicing") ? minedV : minedS).add(p[1]+"\u0001"+p[2]);
        }
    }

    // String.join needs API 26; minSdk is 24.
    private static String join(String sep, Iterable<String> items){
        StringBuilder sb=new StringBuilder();
        for(String it:items){ if(sb.length()>0)sb.append(sep); sb.append(it); }
        return sb.toString();
    }
    private static String join(String sep, String[] items){
        StringBuilder sb=new StringBuilder();
        for(String it:items){ if(sb.length()>0)sb.append(sep); sb.append(it); }
        return sb.toString();
    }
    private static List<String> readLines(InputStream in) throws IOException {
        List<String> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String l; while ((l = r.readLine()) != null) out.add(l);
        }
        return out;
    }

    // ---------- normalize ----------
    private static final String[][] INDEP_TO_A = {{"ဣ","အိ"},{"ဤ","အီ"},{"ဥ","အု"},{"ဦ","အူ"},{"ဧ","အေ"},{"ဩ","အော"},{"ဪ","အော်"}};
    public static String normalize(String text) {
        text = text.replace("\u200B","").replace("\uFEFF","");
        text = text.replace("့်","့်");
        text = text.replace("သြော်","ဪ").replace("သြ","ဩ");
        for (String[] p : INDEP_TO_A) text = text.replace(p[0], p[1]);
        text = text.replace("င်္","င်");
        text = Pattern.compile("([\u1000-\u1021])\u1039").matcher(text).replaceAll("$1်");
        text = text.replace("ဿ","သ်သ");
        text = text.replace("၎င်း","လည်းကောင်း");
        text = text.replace("၌","နှိုက်").replace("၍","ရွေ့").replace("၏","အိ");
        return text;
    }

    // ---------- syllable split ----------
    private static boolean isCons(char c){ return c>='\u1000' && c<='\u1021'; }
    private static boolean isIndep(char c){ return (c>='\u1023'&&c<='\u1027')||c=='ဩ'||c=='ဪ'; }
    private static final String MID = "ါာိီုူေဲံ့း်ျြွှ\uE001";
    static List<String> splitSyllables(String text){
        List<String> out=new ArrayList<>(); StringBuilder cur=new StringBuilder();
        int i=0,n=text.length();
        Pattern latin=Pattern.compile("[A-Za-z][A-Za-z']*");
        while(i<n){
            char ch=text.charAt(i);
            if(isCons(ch)||isIndep(ch)){
                boolean isFinal=i+1<n&&text.charAt(i+1)=='်';
                if(cur.length()>0&&!isFinal){out.add(cur.toString());cur.setLength(0);cur.append(ch);}
                else cur.append(ch);
                i++;
            } else if(MID.indexOf(ch)>=0){ cur.append(ch); i++; }
            else{
                if(cur.length()>0){out.add(cur.toString());cur.setLength(0);}
                Matcher m=latin.matcher(text).region(i,n);
                if(m.lookingAt()){out.add(m.group());i=m.end();continue;}
                out.add(String.valueOf(ch)); i++;
            }
        }
        if(cur.length()>0)out.add(cur.toString());
        return out;
    }

    // ---------- parse syllable ----------
    private static final Map<Character,String> ONSET=new HashMap<>();
    static{ String[][] o={{"က","k"},{"ခ","kʰ"},{"ဂ","g"},{"ဃ","g"},{"င","ŋ"},{"စ","s"},{"ဆ","sʰ"},{"ဇ","z"},{"ဈ","z"},{"ည","ɲ"},{"ဉ","ɲ"},{"ဋ","t"},{"ဌ","tʰ"},{"ဍ","d"},{"ဎ","d"},{"ဏ","n"},{"တ","t"},{"ထ","tʰ"},{"ဒ","d"},{"ဓ","d"},{"န","n"},{"ပ","p"},{"ဖ","pʰ"},{"ဗ","b"},{"ဘ","b"},{"မ","m"},{"ယ","j"},{"ရ","j"},{"လ","l"},{"ဝ","w"},{"သ","θ"},{"ဟ","h"},{"ဠ","l"},{"အ","ʔ"}};
        for(String[] p:o)ONSET.put(p[0].charAt(0),p[1]); }
    private static final Map<String,String> VELAR=new HashMap<>(), ASP=new HashMap<>(), VOICE=new HashMap<>();
    static{ VELAR.put("k","tɕ");VELAR.put("kʰ","tɕʰ");VELAR.put("g","dʑ");
        ASP.put("m","m̥");ASP.put("n","n̥");ASP.put("ɲ","ɲ̥");ASP.put("ŋ","ŋ̊");ASP.put("l","l̥");ASP.put("j","ʃ");ASP.put("w","w̥");
        String[][] v={{"k","g"},{"kʰ","g"},{"s","z"},{"sʰ","z"},{"t","d"},{"tʰ","d"},{"p","b"},{"pʰ","b"},{"tɕ","dʑ"},{"tɕʰ","dʑ"},{"θ","ð"}};
        for(String[] p:v)VOICE.put(p[0],p[1]); }
    private static final Map<String,String[]> V=new HashMap<>(), INDEP_SYL=new HashMap<>();
    static{ V.put("",new String[]{"a","ˀ"});V.put("ာ",new String[]{"a","˧"});V.put("ိ",new String[]{"i","ˀ"});
        V.put("ီ",new String[]{"i","˧"});V.put("ု",new String[]{"u","ˀ"});V.put("ူ",new String[]{"u","˧"});
        V.put("ေ",new String[]{"e","˧"});V.put("ဲ",new String[]{"ɛ","˥"});V.put("ော",new String[]{"ɔ","˥"});V.put("ို",new String[]{"o","˧"});
        INDEP_SYL.put("ဣ",new String[]{"ʔ","i","ˀ"});INDEP_SYL.put("ဤ",new String[]{"ʔ","i","˧"});
        INDEP_SYL.put("ဥ",new String[]{"ʔ","u","ˀ"});INDEP_SYL.put("ဦ",new String[]{"ʔ","u","˧"});
        INDEP_SYL.put("ဧ",new String[]{"ʔ","e","˧"});INDEP_SYL.put("ဩ",new String[]{"ʔ","ɔ","˥"});INDEP_SYL.put("ဪ",new String[]{"ʔ","ɔ","˧"}); }
    private static String finalClass(char c){
        if("ကဂ".indexOf(c)>=0)return "F_K"; if("စဇ".indexOf(c)>=0)return "F_S";
        if("တဒပဗဋဍသ".indexOf(c)>=0)return "F_T"; if("နမဏ".indexOf(c)>=0)return "F_N";
        if(c=='င')return "F_NG"; if(c=='ဉ')return "F_NY"; return null; }
    private static final Map<String,String> RHYME_CLOSED=new HashMap<>();
    static{ String[][] r={{"","F_K","ɛʔ"},{"","F_S","ɪʔ"},{"","F_T","aʔ"},{"ိ","F_T","eɪʔ"},{"ု","F_T","oʊʔ"},
        {"ွ","F_T","ʊʔ"},{"ို","F_K","aɪʔ"},{"ော","F_K","aʊʔ"},{"ွ","F_S","ɪʔ"},{"ိ","F_S","ɪʔ"},{"ု","F_S","ʊʔ"},
        {"","F_NG","ɪɴ"},{"","F_NY","ɪɴ"},{"","F_N","aɴ"},{"ာ","F_T","aʔ"},{"ာ","F_N","aɴ"},{"ေ","F_T","ɪʔ"},
        {"ု","F_K","oʊʔ"},{"ာ","F_NY","ɪɴ"},{"ိ","F_K","eɪʔ"},{"ိ","F_NG","eɪɴ"},{"ို","F_N","aɪɴ"},{"ိ","F_N","eɪɴ"},
        {"ု","F_N","oʊɴ"},{"ွ","F_N","ʊɴ"},{"ို","F_NG","aɪɴ"},{"ော","F_NG","aʊɴ"}};
        for(String[] p:r)RHYME_CLOSED.put(p[0]+"\u0001"+p[1],p[2]); }
    private static final Pattern SYL=Pattern.compile("^([\u1000-\u1021])([ျြွှ]*)([ါာိီုူေဲ]*)(?:([\u1000-\u1021])်)?(ံ?)(့?)(း?)(့?)$");

    static String parseSyllable(String s){
        String[] ind=INDEP_SYL.get(s);
        if(ind!=null)return ind[0]+"-"+ind[1]+"-"+ind[2];
        Matcher m=SYL.matcher(s);
        if(!m.matches())return null;
        char base=m.group(1).charAt(0); String meds=m.group(2), vows=m.group(3);
        String fin=m.group(4), anus=m.group(5);
        String dot=!m.group(6).isEmpty()?m.group(6):m.group(8);
        String vis=m.group(7);
        String onset=ONSET.get(base); if(onset==null)return null;
        String medial="";
        if(meds.contains("ှ"))onset=ASP.containsKey(onset)?ASP.get(onset):onset;
        if(meds.contains("ျ")||meds.contains("ြ")){
            if(VELAR.containsKey(onset))onset=VELAR.get(onset);
            else if(onset.equals("ŋ"))onset="ɲ";
            else if(onset.equals("ʃ")||onset.equals("j")){}
            else medial="j";
        }
        boolean hasW=meds.contains("ွ");
        vows=vows.replace("ါ","ာ");
        // sort vows by order in "ေိီုူာဲ" (no Arrays.sort(char[],Comparator) in Java)
        String order="ေိီုူာဲ"; char[] vc=vows.toCharArray();
        for(int a=1;a<vc.length;a++){char tmp=vc[a];int b=a-1;
            while(b>=0&&order.indexOf(vc[b])>order.indexOf(tmp)){vc[b+1]=vc[b];b--;}
            vc[b+1]=tmp;}
        String vkey=new String(vc);
        String rhyme,tone;
        if(fin!=null||!anus.isEmpty()){
            String fc=!anus.isEmpty()?"F_N":finalClass(fin.charAt(0));
            if(fin!=null&&fin.equals("ယ")){ rhyme=vkey.equals("ို")?"o":"ɛ"; tone="˧"; }
            else if(fin!=null&&(fin.equals("လ")||fin.equals("ဟ"))){
                String[] vv=V.get(vkey); if(vv==null)return null; rhyme=vv[0]; tone="˧";
            } else if(fin!=null&&fin.equals("ည")){ rhyme=vkey.equals("ေ")?"ɛ":"e"; tone="˧"; }
            else if(fc!=null){
                String wkey=(hasW&&RHYME_CLOSED.containsKey("ွ\u0001"+fc)&&vkey.isEmpty())?"ွ":vkey;
                if(wkey.equals("ွ"))hasW=false;
                rhyme=RHYME_CLOSED.get(wkey+"\u0001"+fc);
                if(rhyme==null)return null;
                if(base=='ဝ'&&vkey.isEmpty()){
                    if(rhyme.equals("aʔ"))rhyme="ʊʔ"; else if(rhyme.equals("aɴ"))rhyme="ʊɴ";
                }
                tone=rhyme.endsWith("ʔ")?null:"˧";
            } else return null;
        } else {
            String[] vv=V.get(vkey); if(vv==null)return null; rhyme=vv[0]; tone=vv[1];
        }
        if(tone!=null){
            if(!vis.isEmpty())tone="˥"; else if(!dot.isEmpty())tone="ˀ";
        }
        List<String> parts=new ArrayList<>(); parts.add(onset);
        if(hasW)medial=medial.isEmpty()?"w":medial+"w";
        if(!medial.isEmpty())parts.add(medial);
        parts.add(rhyme);
        if(tone!=null)parts.add(tone);
        return join("-",parts);
    }

    private static final Set<String> CLASSIFIERS=new HashSet<>(Arrays.asList(
        "ယောက်","ခု","ခါ","နေ့","ချက်","ချောင်း","လုံး","ဖက်","ကောင်","ရက်","မျိုး","ပတ်","ခေါက်","စု","ပါး","စီး","ဆူ","ရွက်","စောင်","လက်","ပင်","အုပ်","ထည်","ခွန်း","လှမ်း","ဝိုင်း","သျှူး","ချောင်","နာရီ","မိနစ်","လ","နှစ်","ကြိမ်","ဦး","ပုဒ်","ခန်း","တန်း"));
    private boolean titReduces(List<String> chunk,int i){
        String nxt=chunk.get(i+1);
        if(CLASSIFIERS.contains(nxt))return true;
        if(i>0){
            if(i+2<chunk.size()&&chunk.get(i+1).equals(chunk.get(i-1))&&chunk.get(i+2).equals(chunk.get(i)))return false;
            if(i>=3&&chunk.get(i-3).equals(chunk.get(i-1))&&chunk.get(i-2).equals(chunk.get(i)))return false;
            if(chunk.get(i-1).equals(nxt))return false;
        }
        return true;
    }
    private List<String> applyMined(List<String> chunk,List<String> parses){
        List<String> out=new ArrayList<>(parses);
        for(int i=0;i<chunk.size();i++){
            String p=out.get(i); if(p==null)continue;
            String syl=chunk.get(i);
            if(syl.equals("တစ်")&&i+1<chunk.size()&&titReduces(chunk,i)){out.set(i,"t-ə");continue;}
            String[] parts=p.split("-");
            if(i>0&&minedV.contains(chunk.get(i-1)+"\u0001"+syl)&&VOICE.containsKey(parts[0])){
                parts[0]=VOICE.get(parts[0]); out.set(i,join("-",parts));
            }
            if(i+1<chunk.size()&&minedS.contains(chunk.get(i+1)+"\u0001"+syl)){
                out.set(i,parts[0]+"-ə");
            }
        }
        return out;
    }

    private static final Map<String,String> PUNCT=new HashMap<>();
    static{PUNCT.put("၊",",");PUNCT.put("။",".");PUNCT.put(",",",");PUNCT.put(".",".");PUNCT.put("?","?");PUNCT.put("!","!");PUNCT.put(" "," ");}

    public String g2p(String text){
        text=normalize(text).replace("ော်","\uE001").replace("ေါ်","\uE001");
        List<String> out=new ArrayList<>();
        String midsyl="ါာိီုူေဲံ့း်ျြွှ";
        // chunk by lexicon
        List<String[]> chunks=new ArrayList<>();
        int i=0,n=text.length();
        while(i<n){
            String hit=null;
            for(String k:lexKeys){
                if(text.startsWith(k,i)){
                    int j=i+k.length();
                    if(j<n&&midsyl.indexOf(text.charAt(j))>=0)continue;
                    hit=k;break;
                }
            }
            if(hit!=null){chunks.add(new String[]{"PHON",lex.get(hit)});i+=hit.length();}
            else{chunks.add(new String[]{"RAW",text.substring(i,i+1)});i++;}
        }
        StringBuilder buf=new StringBuilder();
        for(String[] c:chunks){
            if(c[0].equals("RAW"))buf.append(c[1]);
            else{ if(buf.length()>0){flush(buf.toString(),out);buf.setLength(0);} out.add(c[1]); }
        }
        if(buf.length()>0)flush(buf.toString(),out);
        // merge spaces/punct
        List<String> merged=new ArrayList<>();
        for(int idx=0;idx<out.size();idx++){
            String tok=out.get(idx);
            if(tok.equals(" ")){
                String nxt=null;
                for(int j=idx+1;j<out.size();j++)if(!out.get(j).equals(" ")){nxt=out.get(j);break;}
                if(!merged.isEmpty()&&!Arrays.asList(",",".","?","!").contains(merged.get(merged.size()-1))
                   &&!isEn(merged.get(merged.size()-1))&&(nxt==null||!isEn(nxt)))merged.add(",");
            } else if(Arrays.asList(".","?","!",",").contains(tok)){
                if(!merged.isEmpty()&&merged.get(merged.size()-1).equals(","))merged.set(merged.size()-1,tok);
                else if(!merged.isEmpty()&&Arrays.asList(".","?","!").contains(merged.get(merged.size()-1))){
                    if(!tok.equals(merged.get(merged.size()-1)))merged.add(tok);
                } else merged.add(tok);
            } else merged.add(tok);
        }
        while(!merged.isEmpty()&&merged.get(merged.size()-1).equals(","))merged.remove(merged.size()-1);
        while(!merged.isEmpty()&&Arrays.asList(",",".","?","!").contains(merged.get(0)))merged.remove(0);
        return join(" ",merged);
    }
    private static boolean isEn(String tok){
        return !tok.contains("-")&&Pattern.compile("[A-Za-zæðθŋʒɐ-ʯᵻˈˌː]").matcher(tok).find();
    }
    private void flush(String buf,List<String> out){
        List<String> syls=splitSyllables(buf);
        List<String> runsyl=new ArrayList<>();
        for(String syl:syls){
            char c0=syl.isEmpty()?0:syl.charAt(0);
            if(isCons(c0)||isIndep(c0)||syl.contains("\uE001"))runsyl.add(syl);
            else{
                closeRun(runsyl,out);
                if(PUNCT.containsKey(syl))out.add(PUNCT.get(syl));
                else if(!syl.trim().isEmpty())out.add(syl);
                else out.add(" ");
            }
        }
        closeRun(runsyl,out);
    }
    private void closeRun(List<String> runsyl,List<String> out){
        if(runsyl.isEmpty())return;
        List<String> parses=new ArrayList<>();
        for(String s:runsyl){
            if(s.equals("\uE001"))parses.add("ʔ-ɔ-˧");
            else if(s.contains("\uE001")){
                String p=parseSyllable(s.replace("\uE001","ော"));
                parses.add(p==null?null:p.replaceAll("ɔ-˥$","ɔ-˧"));
            } else parses.add(parseSyllable(s));
        }
        for(String p:applyMined(new ArrayList<>(runsyl),parses))if(p!=null)out.add(p);
        runsyl.clear();
    }

    // ---------- char map ----------
    private static final Map<String,String> CHAR=new HashMap<>();
    private static final Map<String,String[]> RHYME_SPLIT=new HashMap<>();
    static{
        String[][] c={{"k","k"},{"g","ɡ"},{"ŋ","ŋ"},{"s","s"},{"z","z"},{"ɲ","ɲ"},{"t","t"},{"d","d"},{"n","n"},{"p","p"},{"b","b"},{"m","m"},{"j","j"},{"r","r"},{"l","l"},{"w","w"},{"θ","θ"},{"ð","ð"},{"h","h"},{"ʔ","ʔ"},{"ʃ","ʃ"},{"f","f"},{"kʰ","kʰ"},{"sʰ","sʰ"},{"tʰ","tʰ"},{"pʰ","pʰ"},{"tɕ","ʧ"},{"tɕʰ","ʧʰ"},{"dʑ","ʤ"},{"m̥","ʰm"},{"n̥","ʰn"},{"ɲ̥","ʰɲ"},{"ŋ̊","ʰŋ"},{"l̥","ʰl"},{"w̥","w"},{"a","a"},{"i","i"},{"u","u"},{"e","e"},{"ɛ","ɛ"},{"ɔ","ɔ"},{"o","o"},{"ə","ə"},{"ɴ","ɴ"},{"ʔfin","ʔ"},{"eɪ","A"},{"oʊ","O"},{"aɪ","I"},{"aʊ","W"},{"˧","→"},{"˥","↗"},{"ˀ","↓"}};
        for(String[] p:c)CHAR.put(p[0],p[1]);
        String[][] r={{"ɪɴ","i","ɴ"},{"aɴ","a","ɴ"},{"eɪɴ","A","ɴ"},{"oʊɴ","O","ɴ"},{"ʊɴ","u","ɴ"},{"aɪɴ","I","ɴ"},{"aʊɴ","W","ɴ"},
            {"ɪʔ","i","ʔ"},{"ʊʔ","u","ʔ"},{"aʔ","a","ʔ"},{"ɛʔ","ɛ","ʔ"},{"eɪʔ","A","ʔ"},{"oʊʔ","O","ʔ"},{"aɪʔ","I","ʔ"},{"aʊʔ","W","ʔ"}};
        for(String[] p:r)RHYME_SPLIT.put(p[0],new String[]{p[1],p[2]});
        for(String v:new String[]{"a","i","u","e","ɛ","ɔ","o","ə"})RHYME_SPLIT.put(v,new String[]{v});
    }
    static String sylToChars(String syl){
        String[] parts=syl.split("-");
        String tone=null;
        if(parts.length>0&&Arrays.asList("˧","˥","ˀ").contains(parts[parts.length-1]))tone=parts[parts.length-1];
        int coreLen=tone!=null?parts.length-1:parts.length;
        if(coreLen<2)return null;
        String onset=parts[0], rhyme=parts[coreLen-1];
        String[] rs=RHYME_SPLIT.get(rhyme); if(rs==null)return null;
        StringBuilder sb=new StringBuilder();
        String oc=CHAR.get(onset); if(oc==null)return null; sb.append(oc);
        for(int i=1;i<coreLen-1;i++){String mc=CHAR.get(parts[i]);if(mc==null)return null;sb.append(mc);}
        for(String x:rs)sb.append(CHAR.containsKey(x)?CHAR.get(x):x);
        if(tone!=null)sb.append(CHAR.get(tone));
        return sb.toString();
    }

    // ---------- numbers ----------
    private static final String[] DIGITS={"သုည","တစ်","နှစ်","သုံး","လေး","ငါး","ခြောက်","ခုနစ်","ရှစ်","ကိုး"};
    private static String belowLakh(int n){
        String s=String.valueOf(n); List<int[]> parts=new ArrayList<>();
        for(int i=0;i<s.length();i++){int d=s.charAt(i)-'0',place=s.length()-1-i;if(d!=0)parts.add(new int[]{d,place});}
        Map<Integer,String> places=new HashMap<>();places.put(1,"ဆယ်");places.put(2,"ရာ");places.put(3,"ထောင်");places.put(4,"သောင်း");
        Map<String,String> creaky=new HashMap<>();creaky.put("ဆယ်","ဆယ့်");creaky.put("ရာ","ရာ့");creaky.put("ထောင်","ထောင့်");
        StringBuilder words=new StringBuilder();
        for(int j=0;j<parts.size();j++){
            int d=parts.get(j)[0],place=parts.get(j)[1];
            if(place==0){words.append(DIGITS[d]);continue;}
            String unit=places.get(place);
            if(j<parts.size()-1&&creaky.containsKey(unit))unit=creaky.get(unit);
            String lead=(d==1&&place==1&&j==0)?"":DIGITS[d];
            words.append(lead).append(unit);
        }
        return words.toString();
    }
    static String numberWords(long n){
        if(n==0)return DIGITS[0];
        if(n<100000)return belowLakh((int)n);
        long lakhs=n/100000,rest=n%100000;
        return numberWords(lakhs)+"သိန်း"+(rest!=0?belowLakh((int)rest):"");
    }
    private static String my2ascii(String s){
        StringBuilder sb=new StringBuilder();
        for(char c:s.toCharArray())sb.append(c>='၀'&&c<='၉'?(char)('0'+c-'၀'):c);
        return sb.toString();
    }
    public static String verbalize(String text){
        String D="[0-9၀-၉]";
        if(!Pattern.compile(D).matcher(text).find())return text;
        // wa-run: ဝ -> ၀ inside Myanmar digit runs
        Matcher wm=Pattern.compile("(?:[၀-၉]|ဝ(?![ါ-ှ]))+").matcher(text);
        StringBuffer sb=new StringBuffer();
        while(wm.find()){
            String g=wm.group();
            boolean hasDigit=false;for(char c:g.toCharArray())if(c>='၀'&&c<='၉')hasDigit=true;
            wm.appendReplacement(sb,Matcher.quoteReplacement(hasDigit?g.replace("ဝ","၀"):g));
        }
        wm.appendTail(sb); text=sb.toString();
        Pattern num=Pattern.compile("("+D+"{1,3}(?:,"+D+"{3})+|"+D+"+)(?:\\.("+D+"+))?([kK](?![A-Za-z]))?(\\s?%)?(\\s?(?:Ks|KS|ks|MMK|mmk|Kyats?|kyats?)\\b)?");
        Matcher m=num.matcher(text); StringBuffer out=new StringBuffer();
        while(m.find()){
            String raw=my2ascii(m.group(1)).replace(",","");
            String frac=m.group(2);
            String res;
            if((raw.length()>1&&raw.charAt(0)=='0'&&frac==null)||raw.length()>10){
                StringBuilder d=new StringBuilder();
                for(char c:raw.toCharArray()){if(d.length()>0)d.append(' ');d.append(DIGITS[c-'0']);}
                res=d.toString();
            } else {
                long n=Long.parseLong(raw);
                if(m.group(3)!=null)n*=1000;
                res=numberWords(n);
                if(frac!=null){
                    StringBuilder d=new StringBuilder();
                    for(char c:my2ascii(frac).toCharArray()){if(d.length()>0)d.append(' ');d.append(DIGITS[c-'0']);}
                    res+=" ဒသမ "+d;
                }
            }
            if(m.group(4)!=null)res+=" ရာခိုင်နှုန်း";
            if(m.group(5)!=null)res+=" ကျပ်";
            m.appendReplacement(out,Matcher.quoteReplacement(" "+res+" "));
        }
        m.appendTail(out); text=out.toString();
        text=text.replaceAll("[ \\t]{2,}"," ");
        text=text.replaceAll(" (?=[!?.,။၊])","");
        return text.trim();
    }

    // ---------- names + english (simplified) ----------
    private static final Map<String,String> NAME_MAP=new HashMap<>();
    private static final Set<String> AMBIG=new HashSet<>(Arrays.asList("win","may","san","u","so","soe","ye","tin","ma"));
    static{String[][] nm={{"ma","ma→"},{"daw","dɔ→"},{"ko","ko→"},{"u","ʔu↗"},{"tin","tiɴ→"},{"shwe","ʃwe→"},{"aung","ʔaʊɴ→"},{"kyaw","ʧɔ→"},{"zaw","zɔ→"},{"hla","ʰla→"},{"htet","tʰɛʔ"},{"naing","naɪɴ→"},{"thu","θu→"},{"moe","mo↗"},{"myat","mjaʔ"},{"min","miɴ→"},{"nyunt","ɲʊɴ↓"},{"khin","kʰiɴ→"},{"mya","mja↗"},{"hnin","ʰniɴ→"},{"su","su→"},{"phyo","pʰjo↗"},{"htun","tʰʊɴ→"},{"tun","tʊɴ→"},{"oo","ʔu↗"},{"zin","ziɴ→"},{"thet","θɛʔ"},{"nay","ne→"},{"lin","liɴ→"},{"kaung","kaʊɴ→"},{"shein","ʃeɪɴ→"},{"hein","heɪɴ→"},{"myo","mjo↗"},{"thant","θaɴ↓"},{"san","saɴ↗"},{"win","wɪɴ→"},{"may","me→"},{"soe","so↗"},{"ye","jɛ↗"},{"wai","we→"},{"thida","θi→ də ɡa→"}};
        for(String[] p:nm)NAME_MAP.put(p[0],p[1]);}
    public static String replaceNames(String text){
        Pattern p=Pattern.compile("\\b[A-Z][a-z]+\\b|\\bU\\b");
        Matcher m=p.matcher(text); List<int[]> spans=new ArrayList<>(); List<String> words=new ArrayList<>();
        while(m.find()){spans.add(new int[]{m.start(),m.end()});words.add(m.group());}
        Set<Integer> keep=new HashSet<>();
        for(int i=0;i<words.size();i++){
            String w=words.get(i).toLowerCase(Locale.ROOT);
            if(!NAME_MAP.containsKey(w))continue;
            if(AMBIG.contains(w)){
                boolean prevOk=i>0&&NAME_MAP.containsKey(words.get(i-1).toLowerCase(Locale.ROOT))
                    &&text.substring(spans.get(i-1)[1],spans.get(i)[0]).trim().isEmpty();
                boolean nextOk=i+1<words.size()&&NAME_MAP.containsKey(words.get(i+1).toLowerCase(Locale.ROOT))
                    &&text.substring(spans.get(i)[1],spans.get(i+1)[0]).trim().isEmpty();
                if(!prevOk&&!nextOk)continue;
            }
            keep.add(i);
        }
        StringBuilder out=new StringBuilder(); int last=0;
        for(int i=0;i<words.size();i++)if(keep.contains(i)){
            out.append(text,last,spans.get(i)[0]).append(NAME_MAP.get(words.get(i).toLowerCase(Locale.ROOT)));
            last=spans.get(i)[1];
        }
        out.append(text.substring(last));
        return out.toString();
    }
    // Small English word->phoneme map (Kokoro vocab chars); unknown words spelled letter-ish.
    private static final Map<String,String> EN=new HashMap<>();
    static{String[][] e={{"hello","həlˈO"},{"hi","hˈI"},{"library","lˈIbɹɛɹi"},{"thuta","θjˈuːɾə"},{"book","bˈʊk"},{"read","ɹˈid"},
        {"the","ðə"},{"a","ə"},{"and","ənd"},{"to","tu"},{"of","əv"},{"in","ɪn"},{"is","ɪz"},{"you","ju"},{"i","I"},{"we","wi"},
        {"welcome","wˈɛlkəm"},{"thank","θˈæŋk"},{"thanks","θˈæŋks"},{"good","ɡˈʊd"},{"morning","mˈɔɹnɪŋ"},{"night","nˈIt"},
        {"day","dˈA"},{"love","lˈʌv"},{"life","lˈIf"},{"story","stˈɔɹi"},{"english","ˈɪŋɡlɪʃ"},{"myanmar","mjˈænmɑɹ"},
        {"korea","kəɹˈiə"},{"korean","kəɹˈiən"},{"phone","fˈOn"},{"home","hˈOm"},{"work","wˈɜɹk"},{"learn","lˈɜɹn"}};
        for(String[] p:e)EN.put(p[0],p[1]);}
    public static String englishToTokens(String text){
        if(!Pattern.compile("[A-Za-z]").matcher(text).find())return text;
        Pattern run=Pattern.compile("[A-Za-z][A-Za-z'\\-. ]*[A-Za-z]|[A-Za-z]");
        Matcher m=run.matcher(text); StringBuffer out=new StringBuffer();
        while(m.find()){
            String[] ws=m.group().trim().split("\\s+");
            List<String> ps=new ArrayList<>();
            for(String w:ws){
                String key=w.toLowerCase(Locale.ROOT).replaceAll("[^a-z]","");
                if(EN.containsKey(key))ps.add(EN.get(key));
                else if(!key.isEmpty()){
                    // crude grapheme fallback: keep letters that exist in vocab
                    StringBuilder sb=new StringBuilder();
                    for(char c:key.toCharArray())sb.append(c);
                    ps.add(sb.toString());
                }
            }
            m.appendReplacement(out,Matcher.quoteReplacement(join(" ",ps)));
        }
        m.appendTail(out);
        return out.toString().replaceAll("  +"," ").trim();
    }

    public String phonemize(String text){
        String phon=g2p(text);
        List<String> out=new ArrayList<>();
        for(String tok:phon.split(" ")){
            if(tok.isEmpty())continue;
            if(Arrays.asList(",",".","?","!").contains(tok))out.add(tok);
            else if(tok.contains("-")||RHYME_SPLIT.containsKey(tok)){
                String c=tok.contains("-")?sylToChars(tok):tok;
                if(c!=null)out.add(c);
            } else if(Pattern.compile("[A-Za-zæðθŋʒɐ-ʯᵻˈˌː]").matcher(tok).find())out.add(tok);
            else if(Pattern.compile("^[^\\W\\d]").matcher(tok).find()){
                String c=sylToChars(tok); if(c!=null)out.add(c);
            }
        }
        return join(" ",out);
    }
    /** Full pipeline like synthesize.py: verbalize -> names -> english -> phonemize */
    public String textToPhonemes(String text){
        return phonemize(englishToTokens(replaceNames(verbalize(text))));
    }
}
