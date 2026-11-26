# Prompt per l'agente sul server: aggiornamento Atlas CMMS a v1.6.0

> Da incollare così com'è all'agente che gira sul server di produzione. Tutto ciò che serve è qui dentro:
> l'agente non ha bisogno di accedere al repository GitHub.

---

Sei su (o hai accesso a) il server di produzione di **Atlas CMMS self-hosted** di un'azienda. Il tuo compito è
aggiornare l'applicazione da **v1.5.0** a **v1.6.0**. Se l'ambiente te lo permette lo fai tu. Altrimenti
prepari istruzioni esatte, adattate a ciò che hai trovato, che una persona possa eseguire riga per riga.
Rispondi in **italiano**.

## Contesto

- Compose di produzione: di solito in **`/srv/docker/atlas`** (`docker-compose.yml` + `.env` + `nginx.conf`),
  progetto compose `atlas-cmms`. Verifica il percorso reale e non darlo per scontato.
- Container: `atlas_db` (postgres 16), `atlas-cmms-backend` (api), `atlas-cmms-frontend`, `atlas_minio`,
  `atlas_nginx`. Davanti c'è **Caddy** (TLS, `https://cmms.firmabratex.pl`), che raggiunge `atlas_nginx` sulla
  rete Docker. Caddy non si tocca.
- I dati di postgres e minio sono in **bind-mount** su `/srv/data/databases/atlas/{postgres,minio}`.
- Le versioni sono scritte **esplicitamente** nelle due righe `image:` dei servizi `api` e `frontend` del
  compose, oggi `...:self-hosted-v1.5.0`.

## Cosa cambia in v1.6.0

1. **Immagini nuove**, pubbliche su Docker Hub:
   - `dablio96/self-hosted-cmms-backend:self-hosted-v1.6.0`, digest
     `sha256:19519b07cae424c471695b9425d27f9a322cfe4d03e60206bdd5425ba23e4f8d`
   - `dablio96/self-hosted-cmms-frontend:self-hosted-v1.6.0`, digest
     `sha256:525762b2f57d8902aed8e9453646305aad3221c45f10bce48bd79f9014cd3a6e`
2. **Migrazione DB automatica** all'avvio del backend (Liquibase). È additiva: 4 changeset, la tabella
   `databasechangelog` passa da **815 a 819** righe. Crea la tabella `document_category` con 13 categorie polacche
   per ogni riga di `company_settings` e aggiunge 3 colonne nullable a `file`, più gli indici.
3. **`nginx.conf`**: nella Content-Security-Policy, la direttiva `frame-src` deve permettere `blob:`, altrimenti
   l'anteprima PDF nella pagina Pliki mostra "This content is blocked". L'unica modifica è quella:
   - prima: `frame-src 'self' https://*.intercomcdn.com ...`
   - dopo: `frame-src 'self' blob: https://*.intercomcdn.com ...`
   `nginx.conf` **non** è nell'immagine: è il file montato dalla cartella del compose.

## Regole che non si discutono

- **Mai** `docker compose down -v`, mai cancellare volumi o cartelle sotto `/srv/data`.
- **Mai** `docker compose pull` senza argomenti: l'immagine `minio/minio:RELEASE.2025-04-22T22-12-26Z` non esiste
  più su Docker Hub e il pull fallirebbe. Si pullano **solo `api` e `frontend`**.
- Non ricreare `atlas_db` né `atlas_minio`, e non cambiarne la configurazione.
- Non aprire, non stampare e non modificare il file **`.env`**: contiene segreti. Leggi le variabili solo da
  dentro i container quando serve, senza mai mostrarle.
- Non toccare Caddy, il firewall, altri progetti o altri container del server.
- Non provare scorciatoie per i permessi: niente `chmod`/`chown` su file di sistema, niente `sudo` se richiede
  una password che non hai. Se non puoi fare un passo, fermati e scrivi le istruzioni.
- Se qualcosa non corrisponde a quanto descritto qui, **fermati prima di cambiare qualsiasi cosa** e riferisci
  cosa hai trovato. Per esempio: tag diversi da v1.5.0, CSP diversa, conteggio `databasechangelog` diverso da
  815, container con altri nomi.

## Procedura

### 0. Ricognizione (solo lettura)

Raccogli e riporta:
- utente, se puoi usare `docker` (gruppo `docker` oppure `sudo` senza password), versione di `docker compose`;
- la cartella del compose e l'output di `grep -n "image:" docker-compose.yml`;
- `docker ps --format '{{.Names}}\t{{.Image}}\t{{.Status}}'`;
- spazio libero (`df -h /srv /var/lib/docker`): servono circa 2 GB per le immagini e per il dump;
- la direttiva attuale: `grep -o "frame-src[^;]*" nginx.conf`;
- conteggio delle migrazioni:
  `docker exec atlas_db sh -c 'psql -U "$POSTGRES_USER" -d atlas -Atc "select count(*) from databasechangelog"'`
  (atteso **815**);
- se esiste un backup notturno recente (cerca `atlas_backup_*` e dove viene salvato).

Se non hai accesso a Docker o ai file, passa alla sezione **"Se non puoi eseguire"**.

### 1. Backup prima di tutto

```bash
cd /srv/docker/atlas                      # o il percorso reale
TS=$(date +%Y%m%d_%H%M%S)
mkdir -p /srv/backups/atlas-predeploy     # oppure la cartella dei backup che hai trovato
docker exec atlas_db sh -c 'pg_dump -U "$POSTGRES_USER" -d atlas -Fc' > /srv/backups/atlas-predeploy/pre_v160_$TS.dump
docker exec -i atlas_db pg_restore -l < /srv/backups/atlas-predeploy/pre_v160_$TS.dump | head -5   # deve leggerlo
ls -lh /srv/backups/atlas-predeploy/pre_v160_$TS.dump                                             # non vuoto
cp docker-compose.yml docker-compose.yml.bak-v150
cp nginx.conf nginx.conf.bak-v150
```

Se il dump è vuoto o `pg_restore -l` fallisce, **non andare avanti**.

### 2. Righe `image:` e `nginx.conf`

```bash
sed -i 's#self-hosted-cmms-backend:self-hosted-v1.5.0#self-hosted-cmms-backend:self-hosted-v1.6.0#; s#self-hosted-cmms-frontend:self-hosted-v1.5.0#self-hosted-cmms-frontend:self-hosted-v1.6.0#' docker-compose.yml
grep -n "image:" docker-compose.yml        # api e frontend su v1.6.0, il resto invariato

grep -c "frame-src 'self' https://\*.intercomcdn.com" nginx.conf     # deve essere 1
sed -i "s#frame-src 'self' https://\*.intercomcdn.com#frame-src 'self' blob: https://*.intercomcdn.com#" nginx.conf
diff nginx.conf.bak-v150 nginx.conf        # una sola riga cambiata, solo con "blob: " aggiunto
```

Se `grep -c` non dà 1, la CSP del server è diversa da quella attesa. Fermati e mostra la riga `frame-src`.

### 3. Pull e avvio

```bash
docker compose pull api frontend
docker image inspect --format '{{index .RepoDigests 0}}' \
  dablio96/self-hosted-cmms-backend:self-hosted-v1.6.0 dablio96/self-hosted-cmms-frontend:self-hosted-v1.6.0
# i digest devono essere quelli indicati sopra

docker compose up -d --no-deps api frontend
docker compose restart nginx
```

Il backend impiega circa 1-2 minuti, di più alla prima partenza per la migrazione. Segui i log finché non è
avviato: `docker logs -f --since 5m atlas-cmms-backend`. Cerca errori Liquibase o eccezioni all'avvio.

### 4. Verifiche

```bash
docker ps --format '{{.Names}}\t{{.Image}}\t{{.Status}}'      # api/frontend v1.6.0, tutti Up
docker exec atlas_db sh -c 'psql -U "$POSTGRES_USER" -d atlas -Atc "select count(*) from databasechangelog"'   # 819
docker exec atlas_db sh -c 'psql -U "$POSTGRES_USER" -d atlas -Atc "select (select count(*) from document_category), 13*(select count(*) from company_settings)"'   # i due numeri uguali
docker exec atlas_nginx grep -o "frame-src[^;]*" /etc/nginx/conf.d/default.conf   # contiene blob:
curl -sk -o /dev/null -w '%{http_code}\n' https://cmms.firmabratex.pl/            # 200
curl -skI https://cmms.firmabratex.pl/ | grep -io "frame-src[^;]*"               # contiene blob:
```

Se `https://cmms.firmabratex.pl` non si risolve dal server (DNS interno), prova da dentro la rete Docker:
`docker run --rm --network atlas-cmms_default curlimages/curl -sI http://atlas_nginx/`. Usa il nome reale della
rete, quello che vedi con `docker network ls`.

### 5. Rollback (solo se qualcosa non va)

La v1.5.0 parte anche sul DB già migrato (verificato): basta tornare ai vecchi file.

```bash
cp docker-compose.yml.bak-v150 docker-compose.yml
cp nginx.conf.bak-v150 nginx.conf
docker compose up -d --no-deps api frontend
docker compose restart nginx
```

Il restore del dump serve **solo** se il DB fosse danneggiato. In quel caso chiedi prima conferma: va fatto a
backend fermo.

## Se non puoi eseguire

Succede, per esempio, se non hai accesso a Docker, se `sudo` chiede una password, se sei in sola lettura o se
non sei sul server. Non provare a forzare. Scrivi una procedura da copiare e incollare, adattata a quello che hai
visto:
- il percorso reale del compose;
- `sudo docker ...` oppure `docker ...`;
- `docker compose` oppure `docker-compose`;
- la cartella dei backup che esiste davvero.

La procedura segue gli stessi passi 1-5, con le stesse condizioni di stop, e dice cosa controllare dopo ogni
comando.

## Cosa riportare alla fine

- la ricognizione del passo 0;
- percorso e dimensione del dump di backup;
- il diff di `nginx.conf` e le righe `image:` prima e dopo;
- i digest delle immagini pullate;
- le ultime righe significative del log del backend (avvio e Liquibase), senza segreti;
- i risultati delle verifiche del passo 4 (819, conteggio categorie, CSP, HTTP 200);
- qualsiasi cosa diversa dall'atteso, e cosa hai deciso di non fare.

Dopo il deploy, l'utente prova l'applicazione dal browser: pagina **Pliki** (anteprima PDF, filtri, Edytuj) e
**Kategorie → Dokumenty**. Il ruolo Technician di produzione non ha il permesso di vedere i file: è normale che
non veda Pliki.
