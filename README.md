# JARVIS AI v2 — Android + AI sunucusu

## Bu sürümde
- Android uygulamasında JARVIS tarzı arayüz
- Türkçe konuşma tanıma ve TTS
- Gerçek AI yanıtları için sunucu bağlantısı (OpenAI Responses API)
- Backend URL ve uygulama erişim token alanları
- Deneysel arka plan mikrofon servisi: "Hey Jarvis" algılanınca bildirim gösterir
- GitHub Actions ile debug APK derleme iş akışı

## Önemli sınırlar
1. Bu kaynak paketi henüz derlenmiş APK değildir.
2. AI özelliği için backend'i HTTPS ile internete dağıtıp ortam değişkenlerini tanımlaman gerekir. API anahtarı APK'ya konmaz.
3. "Hey Jarvis" bölümü gerçek offline hotword motoru değildir. Android'in konuşma tanıma servisini sürekli tekrar başlatır; bağlantı, cihaz üreticisi, pil yönetimi ve Android sürümüne göre durabilir, gecikebilir ve pil tüketebilir. Algılayınca uygulamayı zorla öne getirmek yerine bildirim gösterir. Üretim sürümünde yerel wake-word motoru ve cihaz uyumluluk testi gerekir.
4. Mikrofon iznini ver ve dinleme servisini uygulama açıkken başlat. Android arka plan mikrofon kısıtlamaları nedeniyle sistem bunu her koşulda sürdürmeyebilir.
5. Uygulama erişim token'ı kullanıcı tarafından ayarlanır. OpenAI API anahtarını sadece sunucuda gizli ortam değişkeni olarak sakla. Anahtarı APK'ya, GitHub deposuna veya sohbet mesajına koyma.

## Backend'i çalıştırma
- `backend` klasöründe `npm install` çalıştır.
- `.env.example` dosyasını `.env` olarak kopyala ve sunucuda `OPENAI_API_KEY` ile `JARVIS_APP_TOKEN` değerlerini ayarla.
- `npm start` ile başlat.
- Sunucuyu HTTPS adresiyle dağıt. Android uygulamasındaki AI sunucu adresi alanına kök adresi (ör. https://senin-sunucun.example) yaz; erişim anahtarı alanına `JARVIS_APP_TOKEN` değerini gir.

API anahtarları gizli tutulmalıdır. OpenAI, API anahtarlarının istemci tarafı uygulamalarda açığa çıkarılmamasını ve sunucuda saklanmasını önerir: https://developers.openai.com/api/reference/overview

## APK derleme
Bu klasörü GitHub deposuna yükle. Actions sekmesinde `Build JARVIS APK` iş akışını çalıştır. Başarılı olursa `JARVIS-AI-v2-debug-APK` adlı artifact içinde APK bulunur. Bu paket henüz gerçek cihazda derlenip test edilmiş değildir; önce derleme ve telefon testi gerekir.
