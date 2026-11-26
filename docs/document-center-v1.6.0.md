# v1.6.0 — Centro documentale (Pliki)

> Branch `feature/document-center` (da `self-hosted` @ `f44ab1fb`). Studio di fattibilità e decisioni:
> `studio-fattibilita-gestione-documentale.md` (§26 = decisioni approvate il 2026-11-24).
> Stato: **immagini `self-hosted-v1.6.0` pubblicate** (2026-11-26), branch `feature/document-center` pushato, **non
> ancora mergiato** su `self-hosted` (periodo di prova in produzione). Provato in locale sulla copia del backup di
> produzione `atlas_backup_20261123_020001`.
> Non pushato, immagini non pubblicate (vedi §8).

## 1. Cosa cambia per l'utente

La pagina **Pliki** diventa il centro documentale:

- **Schede Dokumenty | Zdjęcia | Wszystkie.** Si apre su *Dokumenty*; *Zdjęcia* è una galleria. Foto profilo e
  loghi non compaiono mai.
- **Ricerca unica** su titolo, nome del file e descrizione, senza distinzione di accenti (`lozysko` trova `łożysko`).
- **Filtri:** location → categoria asset → entità (asset, location, zlecenie, zgłoszenie, konserwacja, część), con
  ricerca per sigla/nome lato server (max 20 risultati, ultimi 5 usati in cima); categoria documento, formato,
  chi ha caricato, intervallo di date, "solo senza collegamenti". Per l'amministratore: **"pliki osierocone"**.
- **Collegamenti ricavati:** cercando per asset o location compaiono anche i documenti dei loro zlecenia,
  zgłoszenia e konserwacje (interruttore, attivo di default), e degli elementi figli (sotto-asset, sotto-location).
- **Pannello laterale** al clic sulla riga: anteprima (immagini e PDF), metadati, collegamenti cliccabili, azioni
  Pobierz / Edytuj / Usuń, aggiunta e rimozione di collegamenti.
- **Upload con metadati facoltativi:** titolo/identificativo (non rinomina il file), categoria, descrizione,
  collegamenti. Precompilato con l'entità filtrata.
- **Modifica documento:** nome del file (modificabile anche dal web, decisione rivista il 2026-11-24), titolo,
  categoria, descrizione. Il rename cambia solo il nome mostrato e quello del download: l'oggetto in MinIO non si
  sposta e, se il nuovo nome non ha l'estensione giusta, il download la riaggiunge (il dialog lo segnala).
- **Categorie gestite dall'azienda:** *Kategorie → Dokumenty* (aggiungi, rinomina, descrizione, elimina), link
  "Zarządzaj kategoriami" dal filtro di Pliki.
- **Download con il nome originale**, lettere polacche comprese (prima: `<UUID>_<nome>`).
- Pagine **asset** e **location**: pulsante **"Wszystkie dokumenty"** che apre Pliki già filtrato.

## 2. Categorie documento

Tabella **`document_category`** per azienda (stesso modello delle altre categorie: `CategoryAbstract`, permesso
`CATEGORIES`), gestita in **Kategorie → Dokumenty**: aggiungere, rinominare, cambiare descrizione, eliminare.

- **Eliminazione solo se nessun documento la usa:** il pulsante è disattivato con il numero di documenti
  ("Dokumenty: N"), il server risponde 400 (non 409, che nel web è il conflitto di modifica concorrente) e la FK
  `fk_file_document_category` (NO ACTION) lo garantisce anche a livello DB. Rinominare è sempre possibile: i
  documenti seguono il nuovo nome.
- Nomi unici per azienda senza distinzione maiuscole/minuscole, max 100 caratteri nel form (255 nel DB); markup
  rimosso, `&` conservato come testo.
- Un id di categoria di un'altra azienda in upload/PATCH è trattato come inesistente (400).
- Filtro Pliki: più categorie in OR, più la voce **"Bez kategorii"**.

Voci di partenza create dalla migrazione per ogni azienda esistente, in polacco (decisione 2026-11-24: sono un
punto di partenza, quelle inutili si eliminano subito perché nessun documento le usa ancora):

| PL | Esempi |
|---|---|
| DTR / instrukcja obsługi | DTR HOMAG, manuale Jungheinrich |
| Dokumentacja techniczna / schematy | schemi elettrici e pneumatici, esplosi ricambi |
| Deklaracja zgodności CE / certyfikat | dichiarazioni CE di macchine e manipolatori |
| Dozór techniczny (UDT) | decisioni e protocolli UDT di muletti, serbatoi, gru |
| Protokół przeglądu / pomiarów | misure elettriche, termografia, revisioni periodiche |
| Raport serwisowy | rapporto del tecnico esterno |
| Gwarancja / umowa serwisowa | garanzie, contratti di assistenza |
| Faktura / oferta / zamówienie | fatture, offerte, ordini, WZ |
| Program CNC / kopia zapasowa | programmi woodWOP (`.mpr`), backup parametri, backup config switch |
| Konfiguracja IT / licencja | configurazioni server/rete, licenze software |
| BHP / instrukcja stanowiskowa | istruzioni di postazione, valutazione rischi |
| Karta charakterystyki | colle hot-melt, oli, lubrificanti, vernici |
| Inne | — |

Un'azienda creata dopo la migrazione parte senza categorie documento (come le altre categorie di Atlas).

Formati (`FileFormat`, ricavati dall'estensione del **path**, mai da `name` o `type`): PDF, Word, Excel/CSV,
immagini, CAD (`dwg`, `dxf`, `step`…), **CNC** (`mpr`, `mprx`, `nc`, `cnc`, `iso`, `tap`, `pgm`, `xcs`, `bpp`),
archivi, testo/configurazione, altro.

## 3. Regole di visibilità

Base identica a `/files/search`: stessa azienda, permesso view `FILES`, solo i propri file senza view-other `FILES`.
In più:

- **D3-bis:** un file `hidden=true` compare se è collegato a uno zgłoszenie o a uno zlecenie (allegati del portale,
  che restano nascosti anche dopo l'approvazione). Foto profilo (`own_user.image_id`) e loghi (`company.logo_id`)
  sono sempre esclusi.
- **D5:** un collegamento a un'entità che l'utente non può vedere appare come chip con il solo tipo, senza nome e
  senza link.
- **Filtro entità:** l'entità viene caricata dal repository (controllo tenant `@PostLoad`) e serve
  `canBeViewedBy`, altrimenti 403.
- **Orfani:** solo `RoleCode.ADMIN`. File `hidden=true`, **nessun riferimento** fra le 25 FK verso `file`,
  più vecchi di **24 ore**: il portale carica i file prima di creare la richiesta, il margine evita di cancellare un
  allegato durante l'invio. L'eliminazione riusa `DELETE /files/{id}` (cancella anche binario e miniatura, MOD-004B).
- **Collegare/scollegare:** servono edit sul file (`File.canBeEditedBy`) **e** edit sull'entità (`canBeEditedBy`
  dell'entità, D9). Solo i collegamenti di tipo "allegato" si gestiscono da Pliki; immagine principale, firma,
  allegati di task e commenti sono in sola lettura.

## 4. API (tutte additive)

| Metodo | Path | Note |
|---|---|---|
| POST | `/files/library/search` | `FileLibrarySearchDTO` tipizzato (nessun percorso di campo arbitrario). `pageSize` max 100 |
| GET | `/files/{id}/associations` | collegamenti del file |
| POST | `/files/{id}/associations` | `{entityType, entityId}`; idempotente (nessun duplicato) |
| DELETE | `/files/{id}/associations/{entityType}/{entityId}` | 404 se il collegamento non esiste |
| POST | `/files/upload` | nuovi parametri **facoltativi** `title`, `description`, `categoryId`, `links=ENTITY_TYPE:id` (ripetibile) |
| PATCH | `/files/{id}` | `name` obbligatorio e non vuoto; facoltativi `title`, `description` (`null` = invariato, `""` = cancella) e `categoryId` (assente = invariato, `null` = toglie, numero = imposta) |
| GET | `/document-categories` | categorie dell'azienda (view `CATEGORIES` **o** view `FILES`, servono ai filtri di Pliki) |
| GET | `/document-categories/usage` | `[{categoryId, count}]`, solo le categorie usate |
| POST / PATCH / DELETE | `/document-categories[/{id}]` | come le altre categorie (`CATEGORIES`); DELETE 400 se usata |

`FileShowDTO` ha in più `downloadUrl`, `title`, `description`, `category` (`{id, name}`), `extension`, `format`. Il mobile non usa
nulla di nuovo e continua a funzionare (anche il suo rename di `name`, deciso il 2026-11-24).

**Upload con collegamenti (atomico):** validazione completa (licenza, rate limit, permessi, entità) **prima** di
toccare MinIO; poi storage; poi DB nella transazione; in caso di rollback gli oggetti caricati vengono cancellati da
MinIO (`TransactionSynchronization`, best effort con log).

**Download (D10):** `response-content-disposition` del signed URL =
`attachment; filename="<ASCII>"; filename*=UTF-8''<nome codificato>` per i non-immagini (**MOD-004B invariato**:
restano scaricati, mai mostrati inline); immagini `inline; filename*=…` per l'anteprima più un `downloadUrl`
`attachment`. Se un rename da mobile ha tolto l'estensione, viene riaggiunta quella del path. La cache dei signed
URL ha ora nella chiave anche il nome del file, quindi un rename non serve più il nome vecchio.
Anteprima PDF nel pannello: il frontend scarica i byte dallo stesso origin e li mostra da un blob forzato a
`application/pdf`, quindi nessun HTML/SVG viene mai interpretato inline.

## 5. Database

Changelog `2026_11_24_00000000001_file_document_center.xml`, 4 changeset additivi con rollback:

- tabella `document_category` (+ indice su `company_settings_id`, sequenza `document_category_seq` incremento 50,
  FK verso `company_settings` con `ON DELETE CASCADE` come le altre categorie);
- seed delle 13 voci polacche per ogni `company_settings` (id da `nextval`, quindi mai riassegnati da Hibernate);
- `file.title varchar(255)`, `file.description text`, `file.document_category_id bigint` (FK NO ACTION + indice),
  tutti nullable;
- indici `file(company_id, created_at)`, `work_order_files(files_id)`, `work_order_files(work_order_id)`,
  `request_files(files_id)`, `request_files(request_id)`, `preventive_maintenance_files(files_id)`,
  `work_order(asset_id)`, `work_order(location_id)`, `request(asset_id)`, `request(location_id)`.

Nessun backfill: in produzione nessun file è stato rinominato (Fase 0), quindi `name` è già il nome originale.
Le query native hanno tutte il predicato `company_id` esplicito (le proiezioni non passano da `@PostLoad`).

**Rollback applicativo:** il backend v1.5.0 parte sul DB migrato (`ddl-auto: validate` ignora colonne in più).
Verificato in locale, vedi §7.

## 6. File principali

Backend: `FileLibraryService`, `FileLibraryRepository` (SQL nativo), `ContentDispositionUtils`, entità
`DocumentCategory` con `DocumentCategoryController`/`Service`/`Repository`, enum `FileFormat`/`FileEntityType`,
DTO in `dto/filelibrary/`, modifiche a `File`, `FileService`
(upload con metadati, PATCH), `FileController`, `FileMapper`, `MinioService`/`StorageService`/`CacheService`,
`PdfReportUtils` (immagini rinominate riconosciute dal path, R3).

Frontend: `content/own/Files/*` (pagina, filtri, pannello, dialog upload/modifica, selettore entità e categoria,
chip), scheda `Categories/Document` + `CategoriesLayout` (conteggio documenti, eliminazione bloccata),
`slices/file.ts`, `models/owns/file.ts`, `utils/urlPaths.ts` (`getFileLibraryUrl`), pulsante in
`Assets/Show/AssetFiles.tsx` e `Locations/LocationDetails.tsx`, traduzioni `pl` / `en` / `it`.

## 7. Verifica

**Test automatici (Maven in container `maven:3.9.9-eclipse-temurin-17`, Testcontainers con socket Docker):**

| Test | Esito |
|---|---|
| `FileLibraryIntegrationTest` (Postgres reale, schema Liquibase): schede, regola hidden/avatar, filtro asset con figli e derivati, location con sotto-location, solo tipo, testo senza accenti + escape di `%`/`_`, formati (CNC, PDF+Excel), solo propri file, orfani admin/24h/403, collegamenti etichettati/idempotenti/rimovibili, permessi di collegamento e mascheramento; **categorie**: filtro per id + "bez kategorii", categoria usata non eliminabile (400) ma rinominabile, FK che blocca la cancellazione diretta, nomi unici case-insensitive con `&` conservato, categoria di un'altra azienda invisibile | 14/14 |
| `FileLibraryServiceTest` (permessi, page size, dedup link, escape/regex) | 6/6 |
| `FileDocumentCenterServiceTest` (PATCH null/""/categoria di altra azienda, rename con trim e path invariato, nome vuoto 400, `categoryId` assente/null/valore distinti da Jackson, upload con link e categoria validati prima dello storage, upload invariato senza metadati) | 10/10 |
| `ContentDispositionUtilsTest`, `FileFormatTest` (nome UTF-8, fallback ASCII, estensione riaggiunta, header injection) | 7/7 |
| `MinioServiceTest` (MOD-004B adattato: non-immagini sempre `attachment`, immagini `inline`, download immagini `attachment`) | 4/4 |
| `FileServiceTest`, `WorkOrderServiceTest` (report PDF) | verdi |
| **Suite completa** (`mvn test`, 2026-11-24, `-rc2`) | **1910 run / 0 failures / 0 errors / 0 skipped** (baseline 1872 + 38 nuovi) |

**Frontend:** `tsc --noEmit` pulito, Prettier applicato ai file toccati, ESLint senza errori.

**Runtime sulla copia del backup di produzione** (stack locale `atlas-fase0`). La `-rc1` (categorie a enum, nome
non modificabile dal web) è stata sostituita dalla **`-rc2`**: il DB locale è stato riportato allo snapshot
pre-migrazione e migrato da capo, perché il changelog non ancora rilasciato è stato riscritto.

- Liquibase **815 → 819** changeset, 26 righe di seed (13 categorie × 2 `company_settings`), avvio regolare.
- Collaudo API end-to-end `-rc2`: **49/49** verifiche. Oltre a quelle della `-rc1`: 13 categorie polacche presenti,
  `usage` vuoto e poi `[{categoryId, count: 1}]`; DELETE di categoria usata → 400, rename di categoria usata visibile
  sul documento, duplicato case-insensitive → 406, creazione ed eliminazione di una categoria libera, id inesistente
  → 404 (categoria) / 400 (PATCH file); filtro "bez kategorii"; rename del file con trim e download col nuovo nome
  (`Instrukcja%20%C5%BCurawia%20v2.pdf`); nome vuoto → 400; `categoryId: null` toglie la categoria; tecnico senza
  view `FILES`: le categorie documento seguono il permesso `CATEGORIES`.
- Collaudo `-rc1`: **33/33** verifiche, fra cui: *Wszystkie* = 7 file (6 visibili + PDF nascosto collegato a
  WO 502), avatar e 5 orfani esclusi; *Dokumenty* = 3 PDF; *Zdjęcia* = 4 immagini (comprese le jpg salvate come
  `OTHER`); asset 152 → 2 foto ricavate dal WO 358 (0 senza derivati); asset 162 → *karta pracy*; orfani admin =
  file 102/252/302/303/304 (P-1), tecnico 403; upload con titolo/categoria/collegamento e ricerca senza accenti;
  download via nginx `/storage` con `filename*=UTF-8''Instrukcja%20obs%C5%82ugi%20%C5%BCurawia%20%C5%81%C3%93D%C5%B9.pdf`
  e byte intatti; rename senza estensione → download `…rozszerzenia.pdf` col nome nuovo; PATCH solo nome conserva i
  metadati; collegamenti aggiungi/idempotente/rimuovi; tecnico non può collegare file altrui (403); `/files/search`
  (mobile) invariato; autocomplete asset con cascata `location.id in (…)` e autocomplete WO funzionanti;
  eliminazione rimuove anche il binario (404 dopo).
- **Rollback:** backend `v1.5.0` riavviato sul DB migrato (anche quello della `-rc2`, con `document_category`) →
  parte e `/files/search` risponde 200. Poi ripristinata la `-rc2`.
- Per autenticarsi senza conoscere le password reali è stata impostata temporaneamente una password di prova su
  due utenti **della copia locale**, ripristinando poi l'hash originale (verificato: la password di prova non
  funziona più). La produzione non è stata toccata.

**Non verificato dall'agente:** l'interfaccia web nel browser (nessun browser pilotabile in questa sessione:
il bundle servito contiene il nuovo codice, ma i flussi UI vanno provati a mano su `http://localhost:3100`);
app mobile (nessuna modifica, contratto API invariato).

Note emerse:

- un jpg salvato come `type=OTHER` (es. file 352) viene servito come `attachment` anche nell'anteprima, come già
  prima (MOD-004B decide da `type`): l'`<img>` lo mostra comunque, il pulsante "Otwórz" lo scarica;
- il ruolo **Technician** di produzione non ha il permesso di vedere `FILES`: Pliki gli risponde 403 come prima.

## 8. Rilascio

Dopo la `-rc2`, la **`-rc3`** (solo frontend) ha corretto il pannello di dettaglio: pulsanti che vanno a capo
allineati e distanziati, riga dei collegamenti compatta (il testo "Collega" usciva dal pulsante), anteprima PDF
adattata alla larghezza (`#view=FitH`). Verificata con screenshot in Chromium a 1280 px sulla copia locale.

Immagini pubblicate su Docker Hub il 2026-11-26, **ritaggate senza ricompilare** (stessa prassi della v1.5.0: in
produzione va il digest provato):

| Immagine | Tag | Stesso digest di | Sorgenti |
|---|---|---|---|
| `dablio96/self-hosted-cmms-backend` | `self-hosted-v1.6.0` | `-rc2` (`sha256:19519b07…`) | `api/` invariata da `e2bfa103` a `9d70f458` |
| `dablio96/self-hosted-cmms-frontend` | `self-hosted-v1.6.0` | `-rc3` (`sha256:525762b2…`) | `9d70f458` |

`latest` resta su `v1.5.0` finché il branch non viene mergiato: il compose di produzione usa tag espliciti, quindi
`latest` non serve al deploy. Le righe `image:` di `docker-compose.prod.yml` sono già su `self-hosted-v1.6.0`.
Al merge: merge su `self-hosted`, tag git `self-hosted-v1.6.0`, `latest` → `v1.6.0`.

Deploy: la migrazione parte da sola all'avvio del backend (Liquibase 815 → 819 changeset); dopo lo swap
`restart nginx` come sempre. Rollback: righe `image:` di nuovo su `self-hosted-v1.5.0` (la v1.5.0 parte sul DB
migrato, verificato). Prompt per l'agente sul server: [deploy-v1.6.0-server-agent-prompt.md](deploy-v1.6.0-server-agent-prompt.md).

**Da non dimenticare nel deploy: `nginx.conf`.** L'anteprima PDF del pannello carica il file in un iframe `blob:`.
La CSP del proxy aveva `frame-src 'self' …` senza `blob:`, quindi Chrome mostrava "This content is blocked".
Ora `frame-src 'self' blob: …`, verificato in Chromium: con la CSP vecchia c'è la violazione `frame-src blob`, con
quella nuova il visualizzatore PDF si apre. `nginx.conf` **non** è nell'immagine: è montato dalla cartella di
deploy, quindi va copiato sul server prima del `restart nginx`.
