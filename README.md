# JefzYT
YouTube native tanpa iklan (NewPipeExtractor + Media3), tema BlurGlassesWater, login Google via cookie.

## Rilis
1. Buat keystore: `keytool -genkey -v -keystore jefz.jks -alias jefz -keyalg RSA -keysize 2048 -validity 10000`
2. `base64 -w0 jefz.jks` -> simpan sbg secret `KEYSTORE_BASE64`; isi juga `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
3. `git tag v0.1.0 && git push --tags` -> APK muncul di Releases.
4. Pasang Renovate app di repo utk auto-naik versi NewPipeExtractor.

## TODO
- Parse respons Innertube (subscriptions/history/shorts) + VerticalPager Shorts
- Playback tracking utk riwayat (lihat InnertubeClient)
- Background play (MediaSessionService), PiP
