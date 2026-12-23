# Carbolova kuchařka
Osobní kuchařka pro Android (Android 9 a novější). České rozhraní, soukromé recepty uložené v telefonu. 
- Ruční zadání receptů, vlastní kategorie, vyhledávání a oblíbené.
- Fotografie originálu a hotového jídla, lokální OCR s možností úprav a heuristickým rozdělením na ingredience/postup.
- Režim vaření, odškrtávání ingrediencí a minutka při otevřené aplikaci.
- Záloha ZIP a obnovení (před obnovou je požadováno potvrzení nahrazení).
- Export jednotlivých receptů i celé knihy do PDF s logem.
- Kontrola GitHub Releases při spuštění a ručně v nastavení. Instalaci nové verze potvrzuje Android; APK musí mít stále stejný podpis.

## Vydávání verzí
Gradle 8.9, JDK 17, Android SDK 35. Do GitHub Actions Secrets uložte KEYSTORE_B64 (Base64 soukromého JKS) a KEYSTORE_PASSWORD. Alias: carbol. Klíč nepatří do repozitáře. Pro každou novou verzi zvyšte versionCode i versionName v app/build.gradle a spusťte workflow Android APK; vytvoří release s podepsaným APK. Novou verzi již instalovaná aplikace nabídne při dalším spuštění.
