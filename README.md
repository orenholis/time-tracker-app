# CRM Time Tracker

Nativní Android aplikace v Kotlinu a Jetpack Compose pro evidenci pracovního času. Obsahuje přihlášení s obnovením relace, měření času, historii a statistiky. Přepínání obrazovek zajišťuje Navigation Compose. Pro vývoj a hodnocení používá přiložené mock REST API.

## Transparentnost použití AI

**Mock API je kompletně vygenerované s pomocí AI na základě rozhraní originální aplikace CRM.** Původní aplikace má rozsáhlý backend, který nechci celý zveřejňovat. Vyříznout z něj samostatnou funkční část je poměrně obtížné a psaní API v Node.js není cílem tohoto předmětu. Mock proto slouží pouze k vývoji, testování a hodnocení mobilního klienta bez přístupu do uzavřené firemní sítě. Obsahuje výhradně smyšlená data; produkční backend ani firemní databáze nejsou součástí repozitáře.

## Spuštění

1. Otevřete projekt v Android Studiu (Rabbit 2 2026.2.2 nebo novějším).
2. Nastavte **Gradle JDK 17** a nainstalujte SDK Platform 37.2 a Build Tools 37.0.0. Aplikace cílí na Android 17 (API 37), minimální Android je API 26; projekt používá Gradle 9.6.0 a AGP 9.5.3 s vestavěným Kotlinem a Compose compilerem 2.4.21.
3. S Node.js 22.13+ spusťte mock API:

   ```sh
   cd mock-api
   npm start
   ```

4. Proveďte Gradle Sync a spusťte variantu `debug` na emulátoru. Přihlaste se jako **demo@example.test / demo1234**.

Na Androidu 17 a novějším povolte aplikaci přístup k místní síti pro připojení k lokálnímu mock API.

Mock automaticky vytvoří SQLite databázi ve složce `mock-api/data/`, kterou Git ignoruje. Podrobnosti jsou v [mock-api/README.md](mock-api/README.md).

## Použití a konfigurace

- **Měření:** výběr projektu, spuštění a zastavení časovače nebo ruční zadání data, délky a popisu práce. Časovač běží na serveru i po zavření aplikace nebo vypnutí telefonu; po návratu se obnoví. Nepodporuje pauzu a odhlášení ho nezastaví.
- **Historie:** seznam záznamů s projektem, datem, délkou a poznámkou, rozbalovací filtry data a projektu a tlačítko pro načtení další stránky.
- **Statistiky:** součty za dnešek, aktuální týden od pondělí a měsíc ze všech projektů. Graf po dnech a projektová tabulka mají vlastní filtry období a projektu. Počítají se pouze dokončené záznamy, délka se eviduje v celých minutách.

Debug používá `http://10.0.2.2:8080/api/` pro spojení emulátoru s počítačem. Jinou adresu nastavte při sestavení:

```sh
./gradlew :app:assembleDebug -PapiBaseUrl=http://127.0.0.1:8080/api/
```

Adresa musí končit lomítkem. Release vyžaduje HTTPS. Pro telefon přes USB použijte adresu výše spolu s `adb reverse tcp:8080 tcp:8080`.

## Náhledy a testy

Náhledy jsou u jednotlivých obrazovek, náhled celé aplikace v `ui/MainScreen.kt`. V Android Studiu zvolte **Split / Design → Build & Refresh**; API není pro náhled potřeba.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Integrační test proti běžícímu mocku zapnete přidáním `-PmockApiUrl=http://127.0.0.1:8080/api/`. Použijte testovací databázi. Testy backendu spustíte příkazem `npm test` ve složce `mock-api`.
