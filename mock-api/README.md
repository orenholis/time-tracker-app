# Mock CRM REST API

**Toto API je kompletně vygenerované s pomocí AI na základě originální aplikace CRM.** Originál obsahuje rozsáhlý backend, který autor nechce celý zveřejňovat a z něhož je obtížné tuto část vyříznout. Implementace API v Node.js není cílem předmětu; cílem je mobilní klient v Kotlinu. Mock umožňuje transparentně předvést a hodnotit klienta samostatně. Neimportuje žádný kód, konfiguraci ani data původního backendu.

## Spuštění a testy

Potřebujete Node.js 22.13+ s vestavěným `node:sqlite`. Není potřeba samostatný databázový server ani instalace npm závislostí.

Z kořene repozitáře:

```sh
cd mock-api
npm start
```

API poběží na `http://127.0.0.1:8080/api/`, kontrola dostupnosti je `http://127.0.0.1:8080/health`. Přihlášení: `demo@example.test` / `demo1234`. Druhý účet: `other@example.test` se stejným heslem.

Testy spusťte v adresáři `mock-api` příkazem `npm test`. Používají dočasné databáze a lokální HTTP porty; vaše demonstrační data nemění. Některé verze Node.js vypisují u SQLite `ExperimentalWarning`, který spuštění neblokuje.

| Proměnná prostředí | Výchozí hodnota |
| --- | --- |
| `HOST` | `127.0.0.1` |
| `PORT` | `8080` |
| `DATABASE_FILE` | `data/mock.sqlite` v adresáři mock API |
| `LEGACY_DATA_FILE` | `data/state.json` v adresáři mock API |
| `TZ` | `Europe/Prague` |

Při prvním spuštění vznikne SQLite databáze s ukázkovými daty. Pokud existuje původní JSON, importuje se místo ukázkové historie. Záznamy i session přežijí restart. Lokální data jsou ignorována Gitem. Pro reset zastavte server a odstraňte databázi; původní JSON případně přesuňte mimo výchozí cestu, pokud ho nechcete znovu importovat.

## Rozsah podle původního CRM

Kontrakt byl ověřen čtením `be/api/sessions.js`, `be/api/crm.js`, `be/api/crm-schemas.js`, `be/api/access.js`, `be/aexpress.js` a montáže rout v `be/server.js` dne 31. 10. 2026. CRM nebylo upravováno ani spouštěno a nebyla čtena jeho databáze. Přejaté jsou názvy cest a položek potřebné pro mobilního klienta, nikoli celý backend.

Všechny cesty níže začínají `/api`. Odpovědi jsou přímo JSON objekt/pole bez obálky, úspěch HTTP 200; odhlášení vrací JSON `null`. Chyby mají tvar `{ "error": "Popis", "code": "kod" }` a příslušný HTTP status.

| Metoda a cesta | Funkce |
| --- | --- |
| `POST /session` | `{email,password}` → `{user}` a `Set-Cookie: sid=…; Path=/api; HttpOnly; SameSite=Strict` |
| `GET /session` | `{user}`, bez session 404 |
| `DELETE /session` | Zruší session a smaže cookie; JSON `null` |
| `GET /crm/time-tracking/meta` | `projects`, `team`, `active_timer` a prázdné nepoužívané části metadata |
| `GET /crm/time-tracking/summary` | Součty dokončeného času přihlášeného uživatele za dnešek, aktuální týden a měsíc |
| `GET /crm/time-entries` | Pole vlastních záznamů, od nejnovějších; s `page` nebo `limit` stránkovaná odpověď |
| `POST /crm/time-entries/start` | Spuštění jediného časovače uživatele |
| `POST /crm/time-entries/:id/stop` | Volitelné `{ended_at}` → zastavený záznam |
| `POST /crm/time-entries` | Vytvoření ručního záznamu |
| `POST /crm/time-entries/:id` | Nahrazení zastaveného záznamu stejným formátem jako vytvoření |
| `DELETE /crm/time-entries/:id` | Odstranění vlastního záznamu → `{ok:true}` |

`GET /health` (mimo `/api`) je jednoduchá kontrola dostupnosti mock serveru. Ostatní endpointy nejsou součástí této implementace.

Přihlášení: `demo@example.test` nebo `other@example.test`, heslo `demo1234`. Každý uživatel vidí pouze své záznamy, oba mají přístup ke dvěma demonstračním projektům. Cookie klient posílá v hlavičce `Cookie: sid=…`. Bearer token se pro tyto cesty nepoužívá ani v původním CRM. Nečinná session vyprší za 30 dní; restart serveru session nezruší, protože se ukládají do SQLite. Odhlášení session z databáze odstraní.

## Těla požadavků a filtry

Spuštění časovače vyžaduje `title` (1–255 znaků), volitelně `project_id` (číslo nebo null), `note`, `started_at`, `is_billable`. Vynechaný začátek znamená aktuální čas. Druhý běžící časovač stejného uživatele vrací 400 s kódem `timer_already_running`.

Ruční záznam vyžaduje `title`, `started_at` a buď `ended_at`, nebo nezáporné celé `duration_minutes`. Podporuje stejné volitelné projektové a popisné položky. Při poskytnutí délky i konce má pro délku přednost explicitní `duration_minutes`, stejně jako v CRM. Délka vypočtená z intervalu se zaokrouhluje na minuty. Překryvy záznamů jsou povolené (aktuální kontrola překryvů v CRM je rovněž neaktivní).

```json
{
  "project_id": 1,
  "title": "Implementace formuláře",
  "note": "Ukázkový záznam",
  "started_at": "2026-10-31T09:00",
  "duration_minutes": 60
}
```

Zápis používá místní datum/čas CRM `YYYY-MM-DDTHH:mm[:ss]` bez offsetu (výchozí pásmo `Europe/Prague`). Mock vrací tento místní čas; skutečné CRM může serializovat databázové časy jako ISO UTC. Kotlin parser podporuje obě varianty. Neexistující místní časy při přechodu na letní čas mock odmítá.

Historie podporuje `from` a `to` jako `YYYY-MM-DD` včetně obou krajních dnů, `project_id` jako číslo nebo `without-project` a `is_billable=true/false`. Bez období je výchozí aktuální měsíc. `user_id` nedává testovacímu uživateli přístup k cizím záznamům. Záznamy se vybírají podle data začátku. Běžící timer má `ended_at:null`, `duration_minutes:0`, `is_running:true`; stav se získává z `active_timer` v metadata nezávisle na filtru historie.

### Stránkování historie (rozšíření pouze v mock API)

`GET /api/crm/time-entries?from=2026-11-01&to=2026-11-30&page=1&limit=20`

Přítomnost `page` nebo `limit` zapne stránkování. `page` začíná na 1 (výchozí 1), `limit` je počet položek na stránce (výchozí 20, nejvýše 100). Oba parametry musí být kladná celá čísla; neplatné nebo opakované hodnoty vracejí HTTP 400 s kódem `invalid_pagination`.

```json
{
  "items": [],
  "page": 1,
  "limit": 20,
  "total": 0,
  "total_pages": 0,
  "has_next": false
}
```

`items` obsahuje záznamy ve stejném formátu jako původní pole. `total` počítá pouze vlastní záznamy odpovídající filtrům, `total_pages` je počet stránek a `has_next` říká, zda existuje další stránka. Záznamy se řadí podle začátku sestupně, při shodě podle ID sestupně. Prázdný výsledek nebo stránka za koncem vrací prázdné `items` a `has_next: false`. Při změně filtrů začněte opět od stránky 1. Při současném přidávání či mazání záznamů se obsah stránek může posunout.

Bez `page` a `limit` zůstává odpovědí celé pole bez obálky, takže stávající statistiky a klient fungují beze změny. Původní CRM toto stránkování nepodporuje; při použití stránkované odpovědi je potřeba v mobilním klientovi samostatný návratový typ místo `List<TimeEntry>`.

## Statistiky a hranice kompatibility

`GET /api/crm/time-tracking/summary` vrací hotové součty v minutách bez stahování jednotlivých záznamů:

```json
{
  "date": "2026-12-01",
  "timezone": "Europe/Prague",
  "day_minutes": 50,
  "week_minutes": 60,
  "month_minutes": 50
}
```

Endpoint vyžaduje session a zahrnuje pouze vlastní dokončené záznamy ze všech projektů. Nepřijímá filtry; případné query parametry ignoruje. Aktuální datum určuje server v pásmu `Europe/Prague`. Týden začíná v pondělí, měsíc prvním dnem; oba součty končí dnešním dnem včetně. Rozhoduje datum začátku záznamu, stejně jako u historie. Dny v budoucnosti a běžící timer se nepočítají. Prázdný výsledek vrací nulové součty. Agregace probíhá přímo v SQLite a zahrnuje předchozí měsíc nebo rok, pokud tam začíná týden.

Jde o rozšíření mock API, které původní CRM neposkytuje. Graf a projektová tabulka nadále používají `GET /crm/time-entries` s vlastními filtry. Existující `/crm/time-tracking/report` je v CRM administrátorský finanční report a v mocku není implementován.

Jde o kompatibilní podmnožinu pro tento klient, nikoliv úplnou repliku CRM. Aktivity, úkoly, kalendář, GitLab, sazby, administrátorská oprávnění, změna hesla a ochrana produkčního přihlášení nejsou simulovány. Nepodporované položky při zápisu jsou odmítnuty. Metadata projektů jsou zjednodušená; doplňující pole původního CRM nejsou pro klienta potřeba. Validace mocku navíc odmítá některé nesmyslné datumové hodnoty. Chybové kódy mimo používané případy nemusí být totožné s CRM.

Server používá standardní knihovnu Node.js včetně `node:sqlite` (Node.js 22.13+). SQLite databáze `data/mock.sqlite` obsahuje tabulky `users`, `projects`, `time_entries` a `sessions`, cizí klíče, index historie a unikátní index pro jediný běžící timer uživatele. Schéma verzuje `PRAGMA user_version`; jeho vytvoření, seed a případný import starého `data/state.json` probíhají v jedné transakci. Původní JSON zůstává zachovaný a po inicializaci se už neimportuje. Chybný import skončí chybou a vrácením transakce. Jednotlivé změny záznamů jsou atomické SQL zápisy s parametry. Heslo je nadále pouze pevná demonstrační hodnota pro oba testovací účty. Server je určený pro jediný lokální proces. Nejde o produkční službu; veřejný hosting není součástí projektu.


Technická dokumentace použitého vestavěného databázového klienta: [Node.js SQLite](https://nodejs.org/download/release/latest-jod/docs/api/sqlite.html).
