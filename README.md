# CRM Time Tracker

Nativní Android projekt v Kotlinu s Jetpack Compose. Obsahuje přihlášení, obnovení uložené session a odhlášení. Po přihlášení načítá aktivní projekty z mock CRM a umožňuje uložit časový záznam s názvem a popisem práce.

Časovač se spouští přes `POST /crm/time-entries/start`. Server uloží začátek a běžící záznam do SQLite; měření tak pokračuje i po pádu aplikace, zavření aplikace nebo vypnutí telefonu. Po spuštění aplikace a při návratu do popředí se projekty a `active_timer` znovu načtou přes `GET /crm/time-tracking/meta`. Aplikace pouze dopočítává zobrazenou délku ze začátku vráceného serverem, nepotřebuje službu běžící na telefonu.

Tlačítko **Zastavit a uložit** zavolá `POST /crm/time-entries/{id}/stop`. Konec i délku určí server. API podporuje spuštění a zastavení, nikoli pauzu; pozastavení a pokračování proto nejsou součástí ovládání. Název, projekt a popis se vyplňují před spuštěním a během měření je nelze měnit. Odhlášení běžící záznam nezastavuje.

Ruční zadání umožňuje vybrat datum a zadat hodiny a minuty. Záznam se ukládá přes `POST /crm/time-entries`. Backend ukládá délku v celých minutách; krátký časovač tak může mít po zastavení délku 0 minut. Shrnutí vždy používá skutečnou odpověď serveru.

Rozpracovaný ruční formulář používá `rememberSaveable`, bez DataStore. Při neúspěšném uložení zůstanou údaje zachované. Při chybě spuštění či zastavení klient nejdříve ověří stav na serveru: obnoví existující běžící timer nebo dohledá již zastavený záznam. Aplikace automaticky obnovuje spojení; po návratu do popředí a následně každých deset sekund načte aktuální stav. Dokud není stav ověřený, akce měření jsou dočasně nedostupné. Běžné rozhraní neobsahuje ruční obnovování ani technické pokyny k synchronizaci. Historie a statistiky zatím nejsou implementované.

Časové údaje API jsou místní časy v pásmu `Europe/Prague`, bez časového offsetu. U časovače určuje začátek i konec server. U ručního záznamu se odesílá vybraný den od 00:00 a zadaná délka.

## Transparentnost použití AI

**Mock API je kompletně vygenerované s pomocí AI na základě rozhraní originální aplikace CRM.** Původní aplikace má rozsáhlý backend, který nechci celý zveřejňovat. Vyříznout z něj samostatnou funkční část je poměrně obtížné a psaní API v Node.js není cílem tohoto předmětu. Mock proto slouží pouze k vývoji, testování a hodnocení mobilního klienta bez přístupu do uzavřené firemní sítě. Obsahuje výhradně smyšlená data; produkční backend ani firemní databáze nejsou součástí repozitáře.

Android projekt a přihlašovací základ byly rovněž připravené s pomocí AI. Obrazovka měření byla následně rozpracována autorem a dokončena s pomocí AI včetně následného napojení projektů a ukládání záznamů na mock API. Dřívější rozsáhlejší implementace je odložená v místním ZIP archivu ve složce `.local-backups/`; záloha je ignorovaná Gitem a není součástí sestavované aplikace.

## Spuštění

1. Otevřete kořen projektu v kompatibilním Android Studiu (Meerkat 2024.3.1 nebo novějším). Projekt používá AGP 8.9.2, Gradle 8.11.1, Kotlin 2.1.10 a SDK 35; minimální Android je API 26.
2. Pro Gradle doporučujeme JDK 17 nebo 21. Aktuální sestavení je ověřené s JDK 17. JDK 25 není s Gradlem 8.11.1 kompatibilní. Nastavení **Gradle JDK** je oddělené od nastavení **Project SDK**. Pro první synchronizaci vypněte Gradle Offline Mode.
3. V SDK Manageru nainstalujte SDK Platform 35, Build Tools 35.0.0, Platform-Tools a Android Emulator. Cesta k SDK je v ignorovaném `local.properties`.
4. V terminálu z kořene projektu spusťte mock:

   ```sh
   cd mock-api
   npm start
   ```

5. Proveďte Gradle Sync, vyberte konfiguraci `app`, variantu `debug` a emulátor s API 26 nebo vyšším. Spusťte aplikaci tlačítkem Run.
6. Přihlaste se jako **demo@example.test / demo1234**. Po načtení projektů vyberte projekt, zadejte název, použijte **Spustit** a následně **Zastavit a uložit**, případně ručně zadejte čas a použijte **Uložit záznam**. Úspěch potvrdí shrnutí odpovědi serveru. Vyzkoušejte také vypnutí mocku při ukládání a opakování po jeho spuštění; formulář se při chybě nesmaže.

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
TimeTrackerApplication → AppContainer
                         ├── CrmClient (jeden HTTP klient a cookie jar)
                         ├── SessionStore
                         ├── AuthRepository
                         └── TrackingRepository

MainActivity → AppRoot → AuthScreen → AuthViewModel → AuthRepository
                      ↘ TrackingRoute → TrackingScreen → TrackingViewModel → TrackingRepository
```

Heslo se neposílá do DataStore. Ukládá se jen přihlašovací cookie `sid`, oddělená podle adresy API. Její platnost při dalším spuštění ověřuje server. Zálohování dat aplikace je vypnuté a explicitní pravidla vylučují přenos uložené session.

## Uspořádání aplikace

`AppContainer` se vytváří jednou v `TimeTrackerApplication` a sestavuje společné závislosti. Repository ani ViewModely si nevytvářejí vlastní HTTP klienty nebo další repository; závislosti dostávají v konstruktoru. `AppRoot` vytváří ViewModely pomocí jejich factories.

UI je rozdělené do `ui/auth` a `ui/tracking`. `TrackingScreen` skládá obrazovku; podsložky `manual` a `timer` obsahují ruční formulář a serverový časovač včetně jejich pomocných funkcí. Ve `shared/EntryForm.kt` jsou pouze části používané oběma formuláři: společná pole, stav rozepsaného záznamu a zahození formuláře. Hlavička a shrnutí zůstávají přímo v `TrackingScreen.kt`. Lokálně se uchovávají jen rozepsané formuláře a volba režimu. Údaje běžícího timeru se čtou přímo ze serverového záznamu; průběžně aktualizovaný čas slouží pouze k jeho vykreslení.

## Preview a ověření

V `MainActivity.kt` a `ui/auth/AuthScreen.kt` je náhled přihlášení. Náhled měření je v `ui/tracking/TrackingScreen.kt`. Po Gradle Sync vyberte **Split / Design → Build & Refresh**. Preview používá ukázkový stav, takže nevyžaduje ViewModel ani běžící API.

Z kořene projektu:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Jednotkové testy `SessionCookiesTest` ověřují omezení cookie podle hostitele, cesty a HTTPS, obnovení uložené cookie, její nahrazení a smazání serverem i ignorování expirované cookie. Testy měření ověřují formátování a obnovení délky ze serverového začátku, validaci vstupů, načítání aktivních projektů, obnovení timeru novým ViewModelem, zotavení ze ztracené odpovědi při startu i stopu a blokování souběžných požadavků. Backend má vlastní nezávislé testy spouštěné pomocí `npm test` v adresáři `mock-api`.

Integrační test klienta vyžaduje běžící mock API. Spouští přihlášení, načtení projektů, start timeru, jeho obnovení novou instancí klienta s uloženou cookie, zastavení stejného ID, uložení ručních záznamů a kontrolu odmítnutí po odhlášení. Vytvořené záznamy v závěru smaže. Používejte testovací databázi; bez vlastnosti `mockApiUrl` je tento test přeskočený:

```sh
./gradlew :app:testDebugUnitTest -PmockApiUrl=http://127.0.0.1:8080/api/
```

Použité verze odpovídají [kompatibilitě AGP 8.9](https://developer.android.com/build/releases/agp-8-9-0-release-notes) a [Gradlu 8.11.1](https://docs.gradle.org/8.11.1/userguide/compatibility.html). Nastavení JDK popisuje [dokumentace Androidu](https://developer.android.com/build/jdks).
