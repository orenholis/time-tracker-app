# CRM Time Tracker

Nativní Android projekt v Kotlinu s Jetpack Compose. Obsahuje přihlášení, obnovení uložené session a odhlášení. Po přihlášení se zobrazí obrazovka měření času s výběrem místního ukázkového projektu, názvem a popisem práce. Časovač lze spustit, pozastavit a dokončit; alternativně lze ručně zadat datum a délku práce. Dokončení zobrazí poslední záznam jako místní shrnutí, neukládá ho na server.

Měření zatím používá pouze stav obrazovky (`rememberSaveable` pro běžné obnovení obrazovky), bez API a DataStore. Historie záznamů a statistiky nejsou implementované. Po odhlášení se rozpracované měření odstraní.

## Transparentnost použití AI

**Mock API je kompletně vygenerované s pomocí AI na základě rozhraní originální aplikace CRM.** Původní aplikace má rozsáhlý backend, který nechci celý zveřejňovat. Vyříznout z něj samostatnou funkční část je poměrně obtížné a psaní API v Node.js není cílem tohoto předmětu. Mock proto slouží pouze k vývoji, testování a hodnocení mobilního klienta bez přístupu do uzavřené firemní sítě. Obsahuje výhradně smyšlená data; produkční backend ani firemní databáze nejsou součástí repozitáře.

Android projekt a přihlašovací základ byly rovněž připravené s pomocí AI. Obrazovka měření byla následně rozpracována autorem a dokončena s pomocí AI; její napojení na datové zdroje zatím není implementované. Dřívější rozsáhlejší implementace je odložená v místním ZIP archivu ve složce `.local-backups/`; záloha je ignorovaná Gitem a není součástí sestavované aplikace.

## Spuštění

1. Otevřete kořen projektu v kompatibilním Android Studiu (Meerkat 2024.3.1 nebo novějším). Projekt používá AGP 8.9.2, Gradle 8.11.1, Kotlin 2.1.10 a SDK 35; minimální Android je API 26.
2. Pro Gradle doporučujeme JDK 17 nebo 21. Sestavení je ověřené i s lokálním JDK 18. JDK 25 není s Gradlem 8.11.1 kompatibilní. Nastavení **Gradle JDK** je oddělené od nastavení **Project SDK**. Pro první synchronizaci vypněte Gradle Offline Mode.
3. V SDK Manageru nainstalujte SDK Platform 35, Build Tools 35.0.0, Platform-Tools a Android Emulator. Cesta k SDK je v ignorovaném `local.properties`.
4. V terminálu z kořene projektu spusťte mock:

   ```sh
   cd mock-api
   npm start
   ```

5. Proveďte Gradle Sync, vyberte konfiguraci `app`, variantu `debug` a emulátor s API 26 nebo vyšším. Spusťte aplikaci tlačítkem Run.
6. Přihlaste se jako **demo@example.test / demo1234**. Vyzkoušejte i nesprávné heslo, opětovné otevření aplikace a odhlášení.

Mock vyžaduje Node.js 22.13+ a při prvním startu automaticky vytvoří SQLite databázi. Nemá externí npm závislosti. Úplný popis backendu včetně testů a konfigurace je v [mock-api/README.md](mock-api/README.md).

## Konfigurace API

Debug sestavení používá `http://10.0.2.2:8080/api/`, tedy adresu vývojového počítače z Android emulátoru. Pro telefon přes USB lze použít `adb reverse tcp:8080 tcp:8080` a nastavit adresu `http://127.0.0.1:8080/api/`.

Adresu nastavuje Gradle vlastnost `apiBaseUrl`, která musí končit lomítkem. Pro Android Studio ji můžete uložit do uživatelského `~/.gradle/gradle.properties`:

```properties
apiBaseUrl=http://10.0.2.2:8080/api/
```

Nebo při sestavení:

```sh
./gradlew :app:assembleDebug -PapiBaseUrl=http://127.0.0.1:8080/api/
```

Release vyžaduje explicitní HTTPS adresu skutečného API. HTTP je povolené pouze pro debug. Produkční CRM nebylo touto verzí aplikace ověřeno. Balíček je `cz.trexify.timetracker`, debug má příponu `.debug`.

## Jak přihlášení funguje

```text
MainActivity → AuthScreen → AuthViewModel → AuthRepository → AuthApi
                                                     ↕
                                         SessionCookies + SessionStore
```

Heslo se neposílá do DataStore. Ukládá se jen přihlašovací cookie `sid`, oddělená podle adresy API. Její platnost při dalším spuštění ověřuje server. Zálohování dat aplikace je vypnuté a explicitní pravidla vylučují přenos uložené session.

## Preview a ověření

V `MainActivity.kt` je náhled přihlášení. V `ui/AuthScreen.kt` jsou náhledy přihlašovacího formuláře a obrazovky po přihlášení. Samostatný náhled měření je také v `ui/TrackerScreen.kt`. Po Gradle Sync vyberte **Split / Design → Build & Refresh**. Preview používá ukázkový stav, takže nevyžaduje ViewModel ani běžící API.

Z kořene projektu:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Jednotkové testy `SessionCookiesTest` ověřují omezení cookie podle hostitele, cesty a HTTPS, obnovení uložené cookie, její nahrazení a smazání serverem i ignorování expirované cookie. Backend má vlastní nezávislé testy spouštěné pomocí `npm test` v adresáři `mock-api`.

Použité verze odpovídají [kompatibilitě AGP 8.9](https://developer.android.com/build/releases/agp-8-9-0-release-notes) a [Gradlu 8.11.1](https://docs.gradle.org/8.11.1/userguide/compatibility.html). Nastavení JDK popisuje [dokumentace Androidu](https://developer.android.com/build/jdks).
