# TOHID VOICE AI

**TOHID VOICE AI** হলো বাংলা ও ইংরেজি ভাষার জন্য তৈরি একটি ওপেন-সোর্স এআই ভয়েস জেনারেশন ও ভয়েস ক্লোনিং অ্যান্ড্রয়েড অ্যাপ (Kotlin + Jetpack Compose + Material 3 Black & Cyan Dark Theme) এবং একটি আলাদা **Python FastAPI** ইনফারেন্স সার্ভার।

---

## ১. গুরুত্বপূর্ণ তথ্য (অবশ্যই জানুন)

1. **মডেলগুলো সরাসরি সাধারণ ফোনে চলে না:** `AI4Bharat IndicF5` (বাংলা) এবং `F5-TTS` (ইংরেজি) হলো বড় নিউরাল মডেল, যেগুলো চালাতে GPU-সমৃদ্ধ কম্পিউটার বা ক্লাউড সার্ভার লাগে। তাই অ্যান্ড্রয়েড অ্যাপটি HTTPS এর মাধ্যমে আপনার **FastAPI সার্ভারে** কানেক্ট হয়।
2. **অফলাইন ডেমো মোড (Offline Demo Mode):** সার্ভার ছাড়াই অ্যাপের ডিজাইন, ওয়েভফর্ম প্লেয়ার, হিস্ট্রি ও এক্সপোর্ট পরীক্ষা করার জন্য বিল্ট-ইন **Demo Mode** আছে। ডেমো মোডে তৈরি হওয়া অডিও শুধুমাত্র একটি স্থানীয় মিউজিক্যাল টোন/চাইম — এটি কখনোই আসল এআই ভয়েস বলে দাবি করে না এবং স্পষ্টভাবে `DEMO` লেবেল দেখায়।
3. **মডেল লাইসেন্স ও বাণিজ্যিক ব্যবহার:**
   - **AI4Bharat IndicF5 (বাংলা):** MIT লাইসেন্স, তবে Hugging Face রিপোজিটরি gated — ডাউনলোড করার আগে Hugging Face পেজে গিয়ে শর্তাবলী মেনে নিতে হবে এবং `HF_TOKEN` দিতে হবে।
   - **SWivid F5-TTS (ইংরেজি):** সোর্স কোড **MIT**, কিন্তু অফিসিয়াল প্রি-ট্রেইনড ওয়েটস **CC-BY-NC-4.0 (অ-বাণিজ্যিক / Non-Commercial)** লাইসেন্সের অধীনে। বাণিজ্যিক (commercial) কাজে ব্যবহার করতে চাইলে নিজের ডেটা দিয়ে নতুন করে ট্রেনিং দিতে হবে অথবা Apache 2.0 লাইসেন্সযুক্ত মডেল (যেমন Kokoro) অ্যাডাপ্টার হিসেবে যুক্ত করতে হবে।

---

## ২. প্রজেক্টের কাঠামো

- `/` — Android Studio প্রজেক্ট (`app/`, `gradle/`, `build.gradle.kts`)
  - `Room` দিয়ে লোকাল অডিও হিস্ট্রি ও সেভড ভয়েস প্রোফাইল সংরক্ষণ
  - `DataStore` + `Android Keystore (AES-256-GCM)` দিয়ে সার্ভার URL ও API টোকেন সুরক্ষিতভাবে সংরক্ষণ
  - `Retrofit + OkHttp + Moshi` দিয়ে FastAPI কমিউনিকেশন
  - `AudioRecord` দিয়ে ১৬ kHz WAV মাইক্রোফোন রেকর্ডিং ও `MediaPlayer` দিয়ে স্পিড/সিক ওয়েভফর্ম প্লেব্যাক
- `/backend/` — আলাদা Python FastAPI ইনফারেন্স সার্ভার
  - `/api/v1/health`, `/api/v1/languages`, `/api/v1/models`, `/api/v1/voices`
  - `/api/v1/tts/generate`, `/api/v1/voices/clone`, `/api/v1/voices/{id}`, `/api/v1/audio/{id}`

---

## ৩. সহজ বাংলায় Python FastAPI সার্ভার চালু করার নিয়ম

### ধাপ ১: Python ও FFmpeg ইনস্টল করুন
কম্পিউটার বা ক্লাউড GPU সার্ভারে (Ubuntu/Windows/macOS) **Python 3.10+** এবং **ffmpeg** ইনস্টল করুন:
```bash
# Ubuntu / Debian
sudo apt update && sudo apt install -y python3.10 python3.10-venv ffmpeg
```

### ধাপ ২: ভার্চুয়াল এনভায়রনমেন্ট তৈরি ও প্যাকেজ ইনস্টল করুন
```bash
cd backend
python3 -m venv .venv
source .venv/bin/activate   # Windows হলে: .venv\Scripts\activate
pip install --upgrade pip
pip install -r requirements.txt
```

### ধাপ ৩: বাংলা (IndicF5) ও ইংরেজি (F5-TTS) মডেল ইনস্টল করুন
```bash
# PyTorch ইনস্টল (NVIDIA GPU থাকলে CUDA ভার্সন নিন pytorch.org থেকে)
pip install torch torchaudio

# বাংলা TTS: AI4Bharat IndicF5
pip install git+https://github.com/ai4bharat/IndicF5.git

# ইংরেজি TTS: F5-TTS
pip install f5-tts
```
এরপর Hugging Face-এ লগইন করে [ai4bharat/IndicF5](https://huggingface.co/ai4bharat/IndicF5) পেজে গিয়ে **"Agree and access repository"** ক্লিক করুন এবং টার্মিনালে লগইন করুন:
```bash
pip install huggingface_hub
huggingface-cli login
```

### ধাপ ৪: `.env` কনফিগার করুন এবং সার্ভার চালান
```bash
cp .env.example .env
```
`.env` ফাইলে আপনার পছন্দমতো একটি সিক্রেট `TOHID_API_TOKEN` এবং `HF_TOKEN` লিখুন (এগুলো কখনো গিটহাব বা APK-তে দেবেন না)। এরপর সার্ভার চালু করুন:
```bash
uvicorn app.main:app --host 0.0.0.0 --port 8000
```
বাইরের নেটওয়ার্ক থেকে অ্যান্ড্রয়েড ফোনে ব্যবহারের জন্য Nginx/Caddy বা Cloudflare Tunnel দিয়ে **HTTPS** যুক্ত করে সার্ভার URL নিন (যেমন: `https://tts.yourdomain.com`)।

> **প্রিসেট ভয়েস স্যাম্পল:** প্রিসেট ভয়েসগুলোর (`indicf5_bn_ananya.wav`, `indicf5_bn_rafiq.wav`, `f5_en_aria.wav`, `f5_en_marcus.wav`) রেফারেন্স ক্লিপ `backend/preset_refs/` ফোল্ডারে রাখুন, অথবা অ্যাপের **Clone** স্ক্রিন থেকে সরাসরি আপনার নিজের কণ্ঠ রেকর্ড করে আপলোড করুন।

---

## ৪. অ্যান্ড্রয়েড অ্যাপে সার্ভার যুক্ত করার নিয়ম

1. **TOHID VOICE AI** অ্যাপটি ওপেন করে ওপরের ডানদিকে থাকা **Settings (গিয়ার আইকন)** চাপুন।
2. **Offline Demo Mode** সুইচটি বন্ধ (OFF) করুন।
3. **FastAPI Server URL** ঘরে আপনার `https://...` ঠিকানা লিখুন (অ্যান্ড্রয়েড এমুলেটরে লোকাল টেস্ট করলে `http://10.0.2.2:8000`)।
4. যদি সার্ভারে `TOHID_API_TOKEN` সেট করে থাকেন, তবে **Optional Bearer API Token** ঘরে সেটি লিখে **Save & Test** চাপুন।
5. ওপরের স্ট্যাটাস ব্যাজ সবুজ **ONLINE** দেখালে আপনি বাংলা ও ইংরেজি এআই ভয়েস তৈরি ও ভয়েস ক্লোন করতে পারবেন!

---

## ৫. Android Studio এবং Termux দিয়ে Debug APK তৈরি করার কমান্ড

### Android Studio দিয়ে:
1. **File → Open** থেকে প্রজেক্টের রুট ফোল্ডার সিলেক্ট করুন এবং Gradle Sync শেষ হওয়া পর্যন্ত অপেক্ষা করুন।
2. **Build → Build Bundle(s) / APK(s) → Build APK(s)** ক্লিক করুন, অথবা টার্মিনালে নিচের কমান্ড চালান:
```bash
./gradlew :app:assembleDebug
```
তৈরি হওয়া APK পাবেন: `app/build/outputs/apk/debug/app-debug.apk`

### Termux (Android ফোন) দিয়ে:
1. Termux-এ OpenJDK 17 ও Android SDK/Gradle সেটআপ থাকলে প্রজেক্ট ফোল্ডারে গিয়ে রান করুন:
```bash
pkg update && pkg install openjdk-17 git
chmod +x gradlew
./gradlew :app:assembleDebug
```
ইউনিট টেস্ট চালাতে:
```bash
./gradlew :app:testDebugUnitTest
```
Python ব্যাকএন্ডের টেস্ট চালাতে:
```bash
cd backend && pytest
```

---

## ৬. GitHub Actions দিয়ে অটোমেটিক APK বিল্ড করার নিয়ম

প্রজেক্টে `.github/workflows/android-ci.yml` ফাইল যুক্ত করা আছে। আপনি GitHub-এ কোড পুশ করলেই স্বয়ংক্রিয়ভাবে:
1. অ্যান্ড্রয়েড ইউনিট ও Robolectric টেস্ট চলবে
2. Debug APK (`app-debug.apk`) তৈরি হবে
3. Python FastAPI ব্যাকএন্ডের `pytest` টেস্ট চলবে

### প্রথমবার GitHub-এ পুশ করার কমান্ড:
```bash
git init
git add .
git commit -m "Initial commit: TOHID VOICE AI"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/YOUR_REPO.git
git push -u origin main
```

### GitHub থেকে তৈরি হওয়া APK ডাউনলোড করবেন যেভাবে:
1. আপনার GitHub রিপোজিটরির **Actions** ট্যাবে যান।
2. চলমান বা সম্পন্ন হওয়া **TOHID VOICE AI - Build & Test** ওয়ার্কফ্লোতে ক্লিক করুন।
3. নিচের **Artifacts** সেকশন থেকে **`tohid-voice-ai-debug-apk`** ডাউনলোড করে আনজিপ করলেই `app-debug.apk` পাবেন।

> *(ঐচ্ছিক)* রিলিজ APK/AAB বানাতে চাইলে GitHub Repository **Settings → Secrets and variables → Actions** এ `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, এবং `RELEASE_KEY_PASSWORD` যোগ করুন।

