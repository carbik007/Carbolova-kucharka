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

## 1.0.2
- Import veřejných receptů z HTTPS webů se schema.org Recipe (JSON-LD nebo microdata), ruční vložení textu jako náhradní možnost.
- České hlasové zadávání přes rozpoznávač telefonu (dostupnost a případná potřeba internetu závisejí na zařízení).
- Dočasný přepočet počtu porcí pro množství na začátku řádku, kalkulačka hmotnostních a objemových jednotek.
- Hodnocení, historie vaření, duplikování receptů, řazení, nastavitelná velikost písma, nákupní seznam s odškrtáváním a zálohou.
- Fotografie v PDF, titulní stránka při exportu více receptů.

## 1.0.3
- Vlastní dialog diktování s oprávněním k mikrofonu, průběžným textem, úpravou a potvrzením; standardní hlasová služba Androidu bez vynucení offline režimu. Volitelné rozpoznávání na zařízení, je-li dostupné; při chybě lze použít mikrofon klávesnice.
- Nastavení: O aplikaci s přehledem funkcí a verzí.
- Převodník podle kategorií (hmotnost, objem včetně odměrek, teplota, čas, délka), živý výsledek a prohození jednotek. Hmotnost a objem se navzájem nepřevádějí bez znalosti hustoty.

## 1.0.4
- Výrazný stav diktování: připojování, červené nahrávání s časem a měřičem zvuku, zpracování, ukončení a chyba. Tlačítka se mění podle stavu rozpoznávače.

## 1.0.5
- Krátká úvodní animace s karikaturou dědečka (2,4 s, přeskočitelná, respektuje vypnutí animací v systému).
- Při opuštění editace jsou k dispozici tři velká tlačítka: uložit a odejít, pokračovat v úpravách a opustit bez uložení. Neplatný recept zůstane otevřený.
