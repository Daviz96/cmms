# Atlas CMMS self-hosted — Stato del progetto & Changelog

> **Documento master di stato.** Snapshot dello stato reale (produzione) + storico delle versioni.
> Aggiornato: **2026-12-09**. Deployment live: `https://cmms.firmabratex.pl` (LAN-only dietro Caddy, TLS wildcard).
> Fork: `Daviz96/cmms`, branch **`self-hosted`** = **default branch** (dal 2026-09-17; `main` eliminato perche' congelato al punto di fork e senza commit esclusivi). Sul fork resta **solo** `self-hosted`: i 28 branch ereditati da upstream sono stati eliminati (verificati identici). GitHub Actions **disabilitate**: il workflow ereditato da upstream pubblica immagini `intelloop/*` e deploya su Koyeb/Netlify, roba non nostra. Immagini: Docker Hub `dablio96/self-hosted-cmms-*`.
> Fotografia puntuale del giorno: [project-snapshot-2026-09-07.md](project-snapshot-2026-09-07.md).

---

## 1. Stato LIVE attuale (snapshot)

| Componente | Immagine / versione | Stato |
|---|---|---|
| **Backend** (`atlas-cmms-backend`) | `dablio96/self-hosted-cmms-backend:self-hosted-v1.6.0` | ✅ live dal 2026-11-27 (centro documentale, periodo di prova) |
| **Frontend** (`atlas-cmms-frontend`) | `dablio96/self-hosted-cmms-frontend:self-hosted-v1.6.0` | ✅ live dal 2026-11-27 |
| **DB** (`atlas_db`) | `postgres:16-alpine` | ✅ dati preservati |
| **Storage** (`atlas_minio`) | `pgsty/minio:RELEASE.2026-08-04` (pinnato per digest) | ✅ dal 2026-12-08 (era `minio/minio:…2025-04-22`, CVE-2025-62506) |
| **Ingress interno** (`atlas_nginx`) | `nginx:1.27-alpine` | ✅ solo `80/tcp` interno (nessuna porta host) |
| **Reverse proxy** | `caddy:2` (`/srv/docker/proxy`) | ✅ TLS wildcard |
| **Licensing** | `LICENSING_SELF_HOSTED_MODE=true` | ✅ `SELF_HOSTED` (34 entitlement) |

**Ingress:** unico accesso = **Caddy** → `cmms.firmabratex.pl`. `/download/*` servito da Caddy (APK). Tutto il resto →
`reverse_proxy atlas_nginx:80` (rete Docker). La porta host `3000` è stata **chiusa** (2026-09-02): `192.168.101.80:3000`
non risponde più (nessun accesso HTTP grezzo che scavalca Caddy/TLS).

**Server:** stack atlas = `/srv/docker/atlas` (compose + `.env`); Caddy = `/srv/docker/proxy`. Dati in **bind-mount**:
`/srv/data/databases/atlas/{postgres,minio}` (**mai `docker compose down -v`**). Config/logo backend:
`/srv/data/applications/atlas/{config,logo}`. APK: `/srv/data/applications/caddy/download/atlas-cmms.apk`.

---

## 2. Changelog / storico versioni

Ordine cronologico. "Deploy" = attivo in produzione.

| Versione | Contenuto | Commit | Deploy |
|---|---|---|---|
| **v1.0.0** | Baseline self-hosted (MOD-001..020): licensing self-hosted mode, storage MinIO/GCP, i18n, ecc. | `a03c35db` (tag `self-hosted-v1.0.0`) | ✅ |
| **v1.0.1** | Mail invito/benvenuto: **download APK (QR + link)** + istruzioni config server; immagini inline CID | `decbc2cd` | ✅ |
| **v1.0.2** | **Bug 2** (invito che parte: frontend nostro `disableSendingEmail=false`) + **Bug 3** (ricerca WO session-safe) + log Bug 1. Backend + **primo frontend nostro**. | `635bf2c9` | ✅ |
| **v1.0.3** | **Bug 1** (`conflict_error` auto-eliminazione: `logout`→`invalidateSessionsById`). Backend. | `635bf2c9` | ✅ |
| **v1.1.0** | **Sync upstream** (32 commit `Grashjs/cmms`): rate-limiting login, PDF RTL/CJK, **flusso eliminazione account a 2 passi (conferma email)**, signed-URL caching, webhook, migrazione `Part.version`, ecc. Conflitti risolti (4). | `69a259f4`+`7920c0d3` | ✅ |
| **v1.2.0** | **Feature admin "Crea utente"** (toggle Invita⇄Crea) con **link imposta-password** (nessuna password in mail) + **fix QR/dialog "scarica app" → APK self-hosted** (non app ufficiale) | `5ea45b81`,`889ee9e0`,`f3169fef` | ✅ |
| **v1.2.1** | **Fix mail**: `accountCreatedSubject` risolto dal message source giusto (`messages*`, non `mailMessages*`) → basta errore `No message found for pl_PL`; `createUserByAdmin` `@Transactional` (niente utenti orfani) | `3953835e` | ✅ (solo backend) |
| **v1.2.2** | **Batch frontend**: i18n PL `timers` "Liczniki"→**"Timery"** (era uguale a meters); **fix WebSocket** import/export/notifiche (su CONNECT con token scaduto → refresh token + reconnect, prima falliva in silenzio "WebSocket connection not initialized") | `377fa3bd`,`973daaa3` | ✅ (2026-09-07, solo frontend) |
| **v1.3.0** | **Feature: visibilità asset per assegnazione.** Un ruolo con `view ASSETS` ma **senza `viewOther ASSETS`** vede/usa **solo** gli asset a lui assegnati (creatore, primaryUser, assignedTo, team) in **lista/albero** (lista piatta) e **picker** WO/richiesta; create WO/richiesta valida `canBeViewedBy` (403). Backend + frontend. Sviluppata su branch `feature/asset-visibility-scoping`, testata sul LAN, mergiata. | `64f91a6d`,`6ddca8f7` | ✅ (2026-09-07) |

| **v1.4.0** | **Sync upstream** (88 commit `Grashjs/cmms`, 31 ago → 16 set): Sentry, Microsoft Clarity, test nuovi, CI, PartService, invito obbligatorio per super admin, fix upload file. 2 conflitti risolti; MinIO **non** aggiornato di proposito; `sentry.send-default-pii` forzato a `false`. Migrazione DB additiva (`own_user.language`). Adattati 20 test upstream rimasti rossi dal sync precedente; **suite completa 1872/0/0** (Testcontainers inclusi). | `534242df` | ✅ (2026-09-17) — LIVE e confermata funzionante. Novita' utente: **lingua per utente**, filtri calendario, date di fine eventi, location asset dal padre, niente auto-notifiche, tecnici vedono i ricambi. Dettaglio: [upstream-sync-2026-09.md](upstream-sync-2026-09.md) §1-bis |

| **v1.5.0** | **Portale zgłoszeń: due migliorie al form.** (1) Il campo titolo ha ora **due modalità di etichetta** selezionabili dalla configurazione: classica *Tytuł zgłoszenia* oppure **Stanowisko/maszyna/inne**, più chiara su cosa scrivere. (2) Nuovo campo attivabile **Miejsce**: il segnalante **scrive** il luogo invece di sceglierlo dalla lista, per cose che in anagrafica non esistono ("Magazyn 1", "damska toaleta"); il valore va **in testa alla descrizione**, perché `Request` non ha una colonna di testo libero per un luogo. Nessuna migrazione DB. Corretto anche un difetto upstream: `show_options`/`hide_options` mancavano da tutte le traduzioni e il tooltip mostrava la chiave grezza. | `534d0566`,`56d2119d` | ⏳ `-rc2` provata sul LAN, deploy della versione piena da fare |

| **v1.6.0** | **Centro documentale (Pliki).** Schede Dokumenty/Zdjęcia/Wszystkie, ricerca senza accenti su titolo/nome/descrizione, filtri location → categoria asset → entità (ricerca lato server), **collegamenti ricavati** (i documenti di WO/zgłoszenia/konserwacje compaiono cercando per asset/location), **categorie documento gestite dall'azienda** (Kategorie → Dokumenty: aggiungi/rinomina/elimina, eliminazione bloccata se usata; 13 voci polacche di partenza: DTR, UDT, CE, BHP, CNC…), formato dall'estensione, autore, date; orfani solo per admin. Upload con **titolo/descrizione/categoria/collegamenti** (il file mantiene il nome originale, poi rinominabile anche dal web), pannello di dettaglio con anteprima, collegamenti aggiungi/rimuovi. **Download col nome originale** (lettere polacche comprese). Migrazione additiva (`document_category` + seed, `file.title/description/document_category_id` + 11 indici). Dettaglio: [document-center-v1.6.0.md](document-center-v1.6.0.md) | `82132ed1`..`9d70f458` (branch `feature/document-center`, pushato, **non mergiato**) | ✅ in produzione dal 2026-11-27 (backend = `-rc2`, frontend = `-rc3`, stesso digest), mergiata il 2026-12-09, tag `self-hosted-v1.6.0` |
| **v1.6.1** | **Sicurezza del portale e ritocchi.** IP reale del client in `nginx.conf` (il rate limit per IP era condiviso da tutti: l'ultima voce di `X-Forwarded-For` era Caddy); reCAPTCHA anche sull'upload del portale; più foto nel portale (la prima è l'immagine, le altre allegati); messaggi dell'upload tradotti; il portale non chiama più `/api/license/state`; `server_tokens off`; CSP solo Google; compose pinnato per digest. Nessuna migrazione DB. Dettaglio: [v1.6.1-sicurezza-portale.md](v1.6.1-sicurezza-portale.md) | branch `feature/document-center` (non mergiato) | ✅ installata il 2026-12-09 (suite 1918/0/0, portale, email e CSP verificati), mergiata, tag `self-hosted-v1.6.1` |
| **v1.6.2** | **Cache del browser** (solo `nginx.conf`): `index.html` e le pagine `no-cache`, bundle con hash un anno `immutable`. Dopo la v1.6.1 il browser teneva l'`index.html` vecchio (nessun `Cache-Control`) e caricava il bundle della v1.6.0. Dettaglio: [v1.6.1-sicurezza-portale.md](v1.6.1-sicurezza-portale.md) §11 | branch `feature/document-center` | ✅ installata il 2026-12-09, tag `self-hosted-v1.6.2` |

**Compose di produzione:** i tag delle immagini sono scritti **esplicitamente** nelle righe `image:`
di `api` e `frontend` (niente `ATLAS_VERSION`): due righe indipendenti, perche' le release non sono
sempre sincronizzate. Il commit che tocca quelle righe e' il registro del deploy.

**Immagini Docker Hub:** backend `v1.0.0..v1.2.1`, `v1.3.0`, `v1.4.0`, `v1.5.0`, `v1.6.0` (+ `v1.6.0-rc2`), **`v1.6.1`** (+ `-rc1`); frontend `v1.0.2`, `v1.1.0`, `v1.2.0`, `v1.2.2`, `v1.3.0`, `v1.4.0`, `v1.5.0`, `v1.6.0` (+ `v1.6.0-rc3`), **`v1.6.1`** (+ `-rc1`)
(il frontend è cambiato solo in quei punti; `v1.2.1` fu solo backend; la v1.6.2 è solo `nginx.conf`). **`latest`** (backend+frontend) → **`v1.6.1`**
(2026-12-09). Tag git: `self-hosted-v1.0.0`, `self-hosted-v1.3.0`, `self-hosted-v1.4.0`, `self-hosted-v1.5.0`, `self-hosted-v1.6.0`, `self-hosted-v1.6.1`, **`self-hosted-v1.6.2`**
(le altre = commit + tag immagine).

**Prassi di rilascio:** si pubblica una `-rcN`, la si prova sul LAN, poi la si ritagga con la versione piena e si
sposta `latest`. Versione piena e rc condividono quindi lo stesso digest: ciò che va in produzione è esattamente
l'immagine validata, non una ricompilazione. `v1.5.0` è stata provata come `-rc2` (la `-rc1` conteneva solo la
modalità etichetta del titolo, senza il campo Miejsce).

---

## 3. In coda / batch (da NON buildare finché non si accumulano più fix)

**Frontend — prossima rebuild `v1.2.x`:** *(batch vuoto — il precedente `timers`+WS è stato rilasciato in `v1.2.2` il
2026-09-07)*.
- *(aggiungere qui i prossimi ritocchi che emergono dai test)*

Quando si chiude il batch: `docker build -t dablio96/self-hosted-cmms-frontend:self-hosted-vX.Y.Z ./frontend` → push →
server swap `frontend` → `pull`+`up -d`+`restart nginx`.

---

## 4. Decisioni aperte / backlog (piani pronti, non implementati)

- **Eliminazione utenti solo agli admin** — ⚠️ **premessa del piano superata** (verifica 2026-09-07): il pericoloso
  `DELETE /auth` `permitAll` hard-delete **non esiste più** (sostituito dal flusso upstream a 2 passi
  `deleteAccountRequest`/`deleteAccountConfirm`; unico `@DeleteMapping` = `/{username}` gated `ROLE_SUPER_ADMIN`).
  Resta aperto solo il ramo di **auto-soft-delete** in `UserService.softDeleteUser` (`:655`, reversibile). Da decidere se
  blindarlo e riscrivere il piano sulla situazione attuale. Piano: [restrict-user-deletion-to-admins-plan.md](restrict-user-deletion-to-admins-plan.md).
- **Traduzione completa** del dialog "scarica app" (`MobileAppDownloadDialog`) — al momento in inglese sul sito PL.
- **Tag git** per le versioni `v1.0.1..v1.3.0` (oggi solo `v1.0.0`), per storico più pulito.
- **Asset scoping — fase 2** (follow-up di v1.3.0): validare l'asset anche nei **patch** WO/richiesta che lo cambiano;
  valutare lo scoping di PM/meter/parti collegati ad asset fuori scope. Vedi [feature-proposals/asset-visibility-scoping.md](feature-proposals/asset-visibility-scoping.md) §10.
- **Logo white-label assente nelle mail — LATENTE, non attivo** (scoperto 2026-09-17):
  da quando le immagini sono inline (CID, v1.0.1) il template usa `<img src="cid:logo">` e
  `EmailService2.resourceFile` è fisso su `classpath:/static/images/logo.png` (dentro il jar),
  quindi il ramo white-labeling del template upstream è sparito. **Oggi non ha effetto**:
  `LOGO_PATHS`, `CUSTOM_COLORS` e `BRAND_CONFIG` sono tutte **vuote** in produzione, quindi le mail
  mostrano il logo di default che mostrerebbero comunque. Il web non è interessato: il resource
  handler serve `/images/**` anche da `file:/app/static/images/` (il bind-mount `./logo`).
  Diventerebbe visibile solo attivando il white-labeling: logo personalizzato nell'interfaccia ma
  non nelle mail. Fix a quel punto: far scegliere la risorsa a `EmailService2` in base a
  `white-labeling.logo-paths`, mantenendo il CID inline.
- ✅ **Chiave MinIO ruotata (2026-09-17).** Causa: fino alla correzione di oggi ogni
  `atlas_backup_*.tar.gz` conteneva utente e secret root di MinIO in chiaro (heredoc non quotato
  in `atlas-backup.sh`, helper archiviato nel tar). Script corretto e verificato su un backup reale
  (0 credenziali nell'archivio, restore riuscito). Ricognizione IAM: nessun utente, nessun service
  account, nessuna policy custom -> rotazione diretta (strada A), `MINIO_USER` invariato.
  Verificato: MinIO accetta le nuove credenziali, backend ripartito (`Started ApiApplication`),
  backup completo riuscito con la chiave nuova. Procedura: [minio-key-rotation.md](minio-key-rotation.md).
  **Nota:** i backup precedenti al 2026-09-17 contengono la secret vecchia, ormai inutile, ma
  restano da valutare per la cancellazione.
- **Esporre il portale zgłoszeń su internet** (obiettivo aperto dal 2026-09-18): il QR code deve
  funzionare anche da rete mobile, oggi il deployment è LAN-only. Ambito deciso: **solo il portale**,
  login e API di gestione restano interni. ⚠️ Due punti da chiudere **prima** di aprire la 443:
  `ALLOWED_ORGANIZATION_ADMINS` è **vuota** (chiunque potrebbe registrarsi e creare organizzazioni)
  e reCAPTCHA non è configurato. Inoltre aprire la 443 espone **tutti** i siti di Caddy, wiki e cmms
  compresi, finché non si chiudono alla LAN con `remote_ip`.
  Guida completa: [public-portal-exposure.md](public-portal-exposure.md).
- **File untracked da decidere** (lasciati così per ora, 2026-09-07): ~~`docker-compose.prod.yml`~~ (**risolto 2026-09-17**: ora tracciato e fedele al server,
  con i tag delle immagini scritti esplicitamente) e `images/download-apk.png` (848 B, non referenziata nel frontend). Da
  aggiornare/gitignorare oppure cancellare in futuro.

---

## 5. Test funzionali eseguiti (v1.1.0 / v1.2.x / v1.3.0)
- ✅ Login, upload/download allegati (storage MinIO).
- ✅ **Ricerca Work Order** (Bug 3) — validata con seed (`dev-docs/seed_test_data.py`), `totalElements=6`, nessun NPE.
- ✅ **Eliminazione account** — nuovo flusso a 2 passi con conferma email.
- ✅ **Invito** utente via email.
- ✅ **Crea utente** (v1.2.1) — nessun errore/conflitto. **Da confermare end-to-end:** arrivo mail imposta-password + link `/account/set-password`.
- ✅ **Visibilità asset per assegnazione** (v1.3.0) — testata sul LAN con ruolo ristretto (`view ASSETS`, no `viewOther`): lista mostra solo asset assegnati (via team/primaryUser/assignedTo), dettagli/picker coerenti. **Confermata dall'owner.**

---

## 6. Come riprendere / riferimenti
- **Snapshot + storico:** questo file.
- **Bug storici (1/2/3) risolti:** [live-deployment-bugs-handoff.md](live-deployment-bugs-handoff.md).
- **Sync upstream (procedura):** [upstream-sync-plan.md](upstream-sync-plan.md).
- **Sync upstream 2026-09 (v1.4.0, eseguito):** [upstream-sync-2026-09.md](upstream-sync-2026-09.md) — conflitti, deviazioni, test, runbook.
- **Feature crea-utente (design):** [admin-invite-vs-create-user-plan.md](admin-invite-vs-create-user-plan.md).
- **Runbook deploy backend:** `dev-docs/deploy-v1.1.0-runbook.md` (riusabile bumpando la versione), `dev-docs/upgrade-to-self-hosted.md` (locali, non pushati).
- **Seed dati test:** `dev-docs/seed_test_data.py` (locale).
- **Gotcha operativi:** Caddy↔rete `atlas-cmms_default` (permanente); dopo swap immagini → **`restart nginx`**; server compose usa **bind-mount** (mai `down -v`); SSH pilotato dall'assistente non possibile (chiave con passphrase + sudo).
