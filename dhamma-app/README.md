# ဓမ္မအလင်း — Dhamma Listening App (PWA)

ဒေါက်တာ နန္ဒမာလာဘိဝံသ ဆရာတော်၏ တရားတော်များ နားထောင်ရန် web app (PWA)။

- Catalogue: **၅၈၄ ပုဒ်** — မူရင်း category page ရှိ MP3 link အားလုံး (series ၁၄ ခု: ဂုဏ်တော် ၁၅၊ သဘာဝတရား ၁၂၊ ပရိတ်ကြီး ၁၇၊ ဓမ္မစကြာ ၆၊ စိတ် ၄၄၊ သုတ်အနှစ်ချုပ် ၆၂၊ အဘိဓမ္မာ ၂၈၊ ဝိပဿနာ ၆၇၊ ပဋ္ဌာန်း ၃၉၊ လောကသားတို့အတွက် ၈၂၊ မြတ်ဗုဒ္ဓနှင့် ဘဝ ၅၊ ဗုဒ္ဓသမီးတော်များ ၃၇၊ မိလိန္ဒ ၂၅၊ မထေရ်မြတ်တို့၏ အမှတ်တရ စကားများ ၁၄၅)
- Source: http://www.dhammadownload.com/Dr-Nandamalabhivamsa-mp3-myanmar-category.htm
- Audio is **streamed directly from dhammadownload.com** — no MP3 files are copied or re-hosted here.
- Note: ၁၁၃ ခေါင်းစဉ် (မြတ်ဗုဒ္ဓ၏ အဆုံးအမ / နိဗ္ဗာန် / ဘဝ / ဥပုသ်) က မူရင်း page မှာ link မပါဘဲ စာသားသက်သက်ဖြစ်လို့ မထည့်ထားပါ။
- Audio clarity: source MP3 များသည် bitrate နိမ့် (နမူနာ 32 kbps) ပြီး CORS header မပါသဖြင့် Web Audio EQ သုံးလျှင် အသံပျောက်နိုင်သည်။ ထို့ကြောင့် "အသံကြည် mode" (pitch မပြောင်းဘဲ 0.92× ဖြည်းဖြည်း + volume အပြည့်) နှင့် -၁၀/+၃၀ စက္ကန့် ကျော်ရန် ထည့်ထားသည်။
- Features: series filter chips, search, favourites, recent, resume position,
  full player + mini player, seek, next/previous, playback speed, sleep timer, auto-play next.
- Installable PWA (manifest + service worker caching the app shell only, never audio).
