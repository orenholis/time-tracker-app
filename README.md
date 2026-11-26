# CRM Time Tracker

Nativní Android aplikace v Kotlinu a Jetpack Compose pro evidenci pracovního času. Obsahuje přihlášení, načítání projektů, serverový časovač a ruční zadávání záznamů. Spuštěné měření pokračuje i po zavření aplikace nebo vypnutí telefonu a po návratu se obnoví ze serveru. Historie a statistiky zatím nejsou implementované.

## Transparentnost použití AI

**Mock API je kompletně vygenerované s pomocí AI na základě rozhraní originální aplikace CRM.** Původní aplikace má rozsáhlý backend, který nechci celý zveřejňovat. Vyříznout z něj samostatnou funkční část je poměrně obtížné a psaní API v Node.js není cílem tohoto předmětu. Mock proto slouží pouze k vývoji, testování a hodnocení mobilního klienta bez přístupu do uzavřené firemní sítě. Obsahuje výhradně smyšlená data; produkční backend ani firemní databáze nejsou součástí repozitáře.

## Spuštění

1. Otevřete projekt v Android Studiu (Meerkat 2024.3.1 nebo novějším).
2. Nastavte **Gradle JDK 17** a nainstalujte SDK Platform 35 a Build Tools 35.0.0. Minimální Android je API 26; projekt používá Gradle 8.11.1 a AGP 8.9.2.
3. S Node.js 22.13+ spusťte mock API:

   ```sh
   cd mock-api
   npm start
   ```

4. Proveďte Gradle Sync a spusťte variantu `debug` na emulátoru. Přihlaste se jako **demo@example.test / demo1234**.

Mock automaticky vytvoří SQLite databázi ve složce `mock-api/data/`, kterou Git ignoruje. Podrobnosti jsou v [mock-api/README.md](mock-api/README.md).

## Použití a konfigurace

Vyberte projekt, vyplňte název a použijte **Spustit → Zastavit a uložit**, případně ručně zadejte datum a délku práce. Časovač nepodporuje pauzu a odhlášení ho nezastaví. Délku server eviduje v celých minutách.

Debug používá `http://10.0.2.2:8080/api/` pro spojení emulátoru s počítačem. Jinou adresu nastavte při sestavení:

```sh
./gradlew :app:assembleDebug -PapiBaseUrl=http://127.0.0.1:8080/api/
```

Adresa musí končit lomítkem. Release vyžaduje HTTPS. Pro telefon přes USB použijte adresu výše spolu s `adb reverse tcp:8080 tcp:8080`.

## Náhledy a testy

Náhled celé aplikace je v `ui/MainScreen.kt`. V Android Studiu zvolte **Split / Design → Build & Refresh**; API není pro náhled potřeba.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Integrační test proti běžícímu mocku zapnete přidáním `-PmockApiUrl=http://127.0.0.1:8080/api/`. Použijte testovací databázi. Testy backendu spustíte příkazem `npm test` ve složce `mock-api`.
