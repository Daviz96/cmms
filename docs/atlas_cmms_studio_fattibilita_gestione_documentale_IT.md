# Atlas CMMS --- Centro centralizzato di gestione documentale

## Studio di fattibilità tecnica e proposta di implementazione

**Repository:** `Daviz96/cmms`\
**Branch:** `self-hosted` (verificare il branch effettivamente attivo
prima dell'analisi)\
**Tipo di attività:** solo analisi e pianificazione\
**Stato dell'implementazione:** non autorizzata

------------------------------------------------------------------------

## 1. Ruolo e obiettivo

Agisci come un Senior Software Architect e Full-Stack Engineer
specializzato in piattaforme CMMS/EAM aziendali.

Stai lavorando sul repository self-hosted di Atlas CMMS:

`https://github.com/Daviz96/cmms`

Analizza il codice sorgente esistente e prepara uno studio completo di
fattibilità tecnica per migliorare il modulo **Files (Pliki)**.

**IMPORTANTE: questa attività è esclusivamente di analisi e
pianificazione. Non implementare nulla e non modificare alcun file.**

Voglio comprendere l'architettura attuale, le possibili soluzioni, gli
ostacoli tecnici, i rischi e l'approccio di implementazione consigliato
prima di autorizzare qualsiasi sviluppo.

L'obiettivo è trasformare il modulo Files esistente in un **Centro
centralizzato di gestione documentale** che permetta di:

1.  Consultare e individuare i documenti da un unico punto.
2.  Effettuare ricerche avanzate e combinare più filtri.
3.  Visualizzare l'entità o le entità alle quali è associato ciascun
    documento.
4.  Inserire metadati facoltativi durante il caricamento.
5.  Associare i documenti ad asset, ordini di lavoro e altre entità
    supportate già durante il caricamento.
6.  Modificare i metadati e le associazioni dopo il caricamento, ove
    tecnicamente opportuno.
7.  Navigare in modo sicuro dai documenti alle rispettive entità.

La soluzione dovrebbe riutilizzare, per quanto possibile, l'architettura
esistente per gli allegati e lo storage. Evita di duplicare i documenti
o di creare un sistema di archiviazione parallelo non necessario.

------------------------------------------------------------------------

## 2. Situazione attuale

Atlas CMMS dispone già di:

-   Allegati associabili a diverse entità.
-   Funzionalità di caricamento e download dei file.
-   Un modulo Files dedicato che mostra i documenti caricati.
-   Un elenco di documenti con paginazione.
-   Metadati dei documenti, tra cui nome, utente che ha effettuato il
    caricamento e data di creazione.
-   Un pulsante per caricare documenti direttamente dalla pagina
    centrale Files.

Attualmente, tuttavia, la pagina Files è principalmente un semplice
elenco di documenti.

Mancano filtri sufficientemente avanzati e non è chiaramente indicato a
quale asset, ordine di lavoro, segnalazione o altra entità appartenga un
documento.

Anche il processo di caricamento è limitato: l'utente può caricare un
documento, ma non può inserire comodamente ulteriori metadati né
associarlo direttamente a un asset, a un ordine di lavoro o a un'altra
entità dalla pagina centrale Files.

Questo rende sempre più difficile trovare e classificare correttamente i
documenti man mano che il loro numero aumenta.

Non presumere che tutte le entità supportino gli allegati. Verifica ogni
relazione nel codice sorgente attuale.

------------------------------------------------------------------------

# PARTE A --- RICERCA E CONSULTAZIONE CENTRALIZZATA DEI DOCUMENTI

## 3. Funzionalità desiderata: colonna con le entità associate

Valuta la possibilità di aggiungere alla tabella centrale Files una
colonna denominata **Associato a** (o un'etichetta equivalente nelle
traduzioni dell'applicazione).

La colonna deve identificare l'entità o le entità associate a ciascun
documento.

Le possibili associazioni da verificare includono:

-   Asset.
-   Ordine di lavoro (Work Order).
-   Segnalazione (Request).
-   Task.
-   Ricambio / Inventario (Part).
-   Ubicazione (Location).
-   Altre entità, se nel sistema esistono relazioni con gli allegati.

Per ogni associazione, idealmente mostrare:

-   Tipo di entità.
-   Nome o identificativo dell'entità.
-   Un collegamento cliccabile per aprire la relativa entità, purché
    l'utente corrente abbia i permessi necessari.

Se un documento è associato a più entità, valuta come visualizzare tutte
le associazioni senza rendere la tabella difficile da consultare.

Considera anche i documenti che non sono associati ad alcuna entità.

Determina se il modello attuale supporta già più associazioni e se tutte
le associazioni sono esposte tramite le API e i DTO esistenti.

## 4. Funzionalità desiderata: ricerca e filtri avanzati

Valuta l'implementazione di un pannello di filtri con i seguenti
criteri.

### 4.1 Informazioni sul documento

-   Nome del documento / nome del file.
-   Nome personalizzato visualizzato, se introdotto.
-   Tipo o categoria del documento.
-   Formato del file, se disponibile.
-   Data di caricamento.
-   Intervallo di date (dal / al).

### 4.2 Entità associata

-   Tipo di entità.
-   Asset specifico.
-   Ordine di lavoro specifico.
-   Segnalazione specifica.
-   Task specifico.
-   Ricambio specifico.
-   Ubicazione specifica.
-   Documenti privi di associazioni.

### 4.3 Utente che ha effettuato il caricamento

-   Utente che ha caricato il documento.

Verifica se questi filtri possono essere combinati tra loro.

**Esempio 1:**

Trovare tutti i documenti PDF caricati tra il 1° ottobre e il 30
novembre 2026 e associati a un determinato asset.

**Esempio 2:**

Trovare tutti i documenti associati a uno specifico Work Order,
indipendentemente dalla data di caricamento o dall'utente che li ha
caricati.

**Esempio 3:**

Trovare tutti i documenti caricati da un determinato utente che non sono
associati ad alcuna entità.

La ricerca deve funzionare correttamente insieme a paginazione e
ordinamento.

Verifica se l'architettura di ricerca esistente può supportare questi
filtri oppure se è necessaria una logica di query personalizzata.

## 5. Esperienza utente desiderata per la pagina Files

Valuta un'interfaccia pratica per la pagina Files esistente.

Prendi in considerazione:

-   Una tabella documenti con ricerca.
-   Una colonna **Associato a**.
-   Un pannello espandibile o comprimibile per i filtri avanzati.
-   Indicatori chiari dei filtri attivi.
-   Possibilità di rimuovere singoli filtri.
-   Un'azione per azzerare tutti i filtri.
-   Un messaggio utile quando non ci sono risultati.
-   Comportamento responsive.
-   Coerenza con le convenzioni grafiche già utilizzate in Atlas CMMS.
-   Navigazione chiara dal documento all'entità associata.

Evita complessità non necessarie e non ridisegnare parti
dell'applicazione che non sono coinvolte.

------------------------------------------------------------------------

# PARTE B --- CARICAMENTO DOCUMENTI CON METADATI E ASSOCIAZIONI

## 6. Processo di caricamento attuale

La pagina Files dispone già di un pulsante per caricare documenti.

Attualmente il processo è limitato: l'utente può caricare un documento,
ma non può inserire comodamente ulteriori metadati né associarlo
direttamente a un asset, a un ordine di lavoro o a un'altra entità dalla
pagina centrale Files.

Voglio valutare un'estensione di questa funzionalità.

## 7. Esperienza di caricamento desiderata

Quando l'utente clicca sul pulsante esistente **+ File**, dovrebbe poter
caricare un documento e, facoltativamente, inserire ulteriori
informazioni.

**Il file da caricare deve rimanere l'unico campo obbligatorio. Tutte le
informazioni aggiuntive devono essere facoltative.**

Valuta la possibilità di supportare i seguenti campi.

### 7.1 Informazioni sul documento

-   Nome originale del file, da preservare.
-   Nome personalizzato / titolo del documento da visualizzare nel
    sistema.
-   Tipo o categoria del documento.
-   Descrizione o note facoltative.

### 7.2 Associazione alle entità

-   Asset.
-   Ordine di lavoro (Work Order).
-   Segnalazione (Request).
-   Task.
-   Ricambio / Inventario (Part).
-   Ubicazione (Location).
-   Altre entità, se supportate dall'architettura attuale degli
    allegati.

L'utente dovrebbe poter selezionare il tipo di entità e successivamente
cercare l'entità specifica.

Verifica se un singolo documento può essere associato a più entità
durante la stessa operazione di caricamento.

Verifica inoltre se un documento già caricato possa essere
successivamente associato ad altre entità o se le sue associazioni
possano essere modificate.

### 7.3 Interfaccia di caricamento ipotizzata

Valuta un'esperienza utente che preveda:

1.  Selezione del file o area per trascinare e rilasciare il documento.
2.  Nome personalizzato facoltativo.
3.  Selezione facoltativa del tipo di entità.
4.  Ricerca e selezione facoltativa dell'entità.
5.  Categoria del documento facoltativa.
6.  Descrizione o note facoltative.
7.  Un'azione chiara per caricare e confermare.

L'interfaccia deve rimanere semplice. I metadati facoltativi non devono
rendere inutilmente complicato il caricamento ordinario.

Valuta se i campi avanzati possano essere collocati in una sezione
espandibile.

Questa descrizione non rappresenta un vincolo grafico definitivo:
proponi l'interfaccia più adatta sulla base dei componenti e degli
schemi già presenti in Atlas CMMS.

## 8. Distinzione tra nome originale e nome personalizzato

Non presumere che il nome originale del file e il nome personalizzato
del documento debbano coincidere.

Analizza l'attuale entità `File` e determina:

-   Come viene memorizzato il nome originale del file.
-   Se sia possibile introdurre in sicurezza un campo separato per il
    nome visualizzato.
-   Se il campo `name` attuale sia utilizzato da altri componenti
    frontend o backend.
-   Se l'introduzione di un nome personalizzato richieda una migrazione
    del database.
-   Se l'oggetto fisico nello storage debba mantenere il nome originale.
-   Come mantenere la compatibilità con i documenti già esistenti.

Non proporre modifiche al significato dei campi esistenti senza averne
analizzato tutti gli utilizzi.

Il comportamento desiderato è permettere all'utente di assegnare un nome
più significativo al documento senza modificare inaspettatamente il file
effettivamente archiviato o compromettere i riferimenti agli allegati
esistenti.

## 9. Processo di associazione durante il caricamento

Analizza il funzionamento del caricamento attuale e confrontalo con il
processo di associazione degli allegati eseguito dalle pagine di Asset,
Work Order o altre entità.

Determina se la pagina centrale di caricamento possa riutilizzare i
servizi e i metodi di associazione già esistenti.

In particolare, valuta:

-   Se il documento possa essere caricato prima e associato
    successivamente.
-   Se metadati e associazioni possano essere salvati in modo atomico.
-   Come gestire eventuali errori parziali.
-   Come evitare documenti orfani o associazioni incomplete.
-   Se le associazioni multiple richiedano modifiche alle API esistenti.
-   Se i permessi esistenti siano rispettati per ogni entità
    selezionata.
-   Se il backend verifichi che ogni entità selezionata appartenga
    all'azienda/tenant corrente.
-   Se i permessi dell'utente corrente consentano l'associazione
    richiesta.

## 10. Modifica dei documenti già caricati

Verifica se la funzionalità di modifica attuale possa essere estesa per
consentire agli utenti di:

-   Modificare il nome personalizzato del documento.
-   Aggiornare la descrizione.
-   Modificare la categoria.
-   Aggiungere associazioni a entità.
-   Rimuovere associazioni a entità.

Determina quali operazioni siano già supportate e quali richiedano nuove
funzionalità backend.

Valuta come le modifiche dovrebbero essere riflesse in modo coerente in:

-   Pagina centrale Files.
-   Sezione allegati dei singoli Asset.
-   Sezione allegati dei Work Order.
-   Sezione allegati delle Request.
-   Sezioni allegati delle altre entità, ove supportate.

Non presumere che ogni sezione allegati esistente debba o possa esporre
tutte le operazioni di modifica dei metadati. Verifica i permessi e i
modelli di interfaccia attuali.

## 11. Ciclo di vita documentale unificato

Prendi in considerazione il seguente flusso desiderato:

1.  Un utente carica `manuale.pdf`.
2.  Facoltativamente, assegna al documento il nome visualizzato
    `Manuale manutenzione — Pressa 01`.
3.  Facoltativamente, lo associa all'Asset `Pressa 01`.
4.  Il documento compare nell'elenco centrale Files.
5.  L'associazione è visibile nella colonna **Associato a**.
6.  Il documento può essere successivamente trovato tramite nome
    personalizzato, asset associato, data di caricamento o altri filtri.
7.  In un secondo momento, se autorizzato, l'utente può associare lo
    stesso documento anche a un Work Order.
8.  La rimozione di un'associazione non deve necessariamente comportare
    l'eliminazione del documento.

Verifica se l'architettura esistente supporti già questo comportamento o
quali modifiche sarebbero necessarie.

------------------------------------------------------------------------

# PARTE C --- ANALISI OBBLIGATORIA DEL REPOSITORY

## 12. Ispezione del repository e del codice sorgente

Prima di proporre un'implementazione, ispeziona il repository attuale e
ricostruisci l'intera architettura degli allegati.

Verifica il branch attivo e lo stato corrente del repository. Considera
autorevoli il codice effettivamente presente e la documentazione di
progetto più recente.

Presta particolare attenzione ai seguenti file e componenti. Sono punti
di partenza, non un elenco esaustivo: segui anche le dipendenze e gli
utilizzi effettivi.

### 12.1 Backend

-   `api/src/main/java/com/grash/model/File.java`
-   `api/src/main/java/com/grash/controller/FileController.java`
-   `api/src/main/java/com/grash/service/FileService.java`
-   `api/src/main/java/com/grash/repository/FileRepository.java`
-   `api/src/main/java/com/grash/mapper/FileMapper.java`
-   DTO relativi ai file.
-   `SearchCriteria`, `FilterField` e `SpecificationBuilder`.
-   Modelli e servizi di Asset, WorkOrder, Request, Task, Part e
    Location.
-   Repository, controller, mapper e metodi di associazione pertinenti.
-   Changelog del database / migrazioni Liquibase.

### 12.2 Frontend

-   `frontend/src/content/own/Files/index.tsx`
-   `frontend/src/slices/file.ts`
-   `frontend/src/models/owns/file.ts`
-   `frontend/src/content/own/components/CustomDatagrid2`
-   Componenti di filtro e implementazioni di ricerca già presenti in
    altri moduli.
-   Componenti esistenti per selezionare entità e gestire la
    navigazione.
-   Dialog di caricamento e modifica già esistenti.
-   Componenti allegati utilizzati nelle pagine delle singole entità,
    come Asset e Work Order.

### 12.3 Documentazione

Leggi e valuta la pertinenza e l'aggiornamento dei seguenti documenti:

-   `docs/MOD-004-attachment-audit-prompt.md`
-   `docs/self-hosted-audit/06-storage-attachments.md`
-   `docs/self-hosted-audit/18-mod004-attachment-audit.md`
-   Eventuali documenti di audit più recenti relativi ad allegati e
    storage.
-   Istruzioni specifiche per gli agenti del progetto, come `CLAUDE.md`,
    se presente.

Le verifiche precedenti possono essere utili, ma non presumere che
riflettano necessariamente l'implementazione più recente.

Se documentazione e codice non coincidono:

1.  Documenta la discrepanza.
2.  Determina il comportamento effettivo sulla base del codice e dei
    test attuali.
3.  Spiega l'impatto.
4.  Non modificare nulla senza segnalarlo.

------------------------------------------------------------------------

# PARTE D --- QUESTIONI TECNICHE A CUI RISPONDERE

## 13. Database e relazioni

Verifica:

1.  Come sono rappresentate attualmente le relazioni tra documenti ed
    entità?
2.  Un documento può appartenere a più entità?
3.  Le associazioni sono memorizzate tramite tabelle di collegamento
    separate?
4.  Tutte le associazioni sono accessibili tramite l'entità `File`?
5.  Esistono relazioni che non sono attualmente esposte dalle API?
6.  L'aggiunta delle informazioni sulle associazioni richiederebbe
    migrazioni del database?
7.  Il modello esistente può supportare le funzionalità richieste senza
    modifiche strutturali?
8.  Come vengono gestite le entità eliminate o archiviate quando hanno
    documenti associati?
9.  Esistono vincoli che impediscono associazioni duplicate?
10. Come possono essere rappresentati e ricercati in modo affidabile i
    documenti senza associazioni?

Fornisci un inventario di tutti i tipi di entità per i quali è
verificata la possibilità di allegare file, includendo la relazione nel
modello e la relativa tabella di collegamento o chiave esterna, ove
applicabile.

## 14. Backend e architettura di ricerca

Verifica:

1.  L'endpoint esistente `/files/search` supporta filtri avanzati?
2.  Può filtrare attraverso le relazioni tra entità?
3.  Può filtrare per intervalli di date di caricamento?
4.  Può cercare tra più tipi di entità?
5.  Può restituire in modo efficiente le informazioni sulle
    associazioni?
6.  Sono necessarie query personalizzate nel repository o join del
    database?
7.  L'architettura `SearchCriteria` esistente può essere estesa in
    sicurezza?
8.  Come devono funzionare ordinamento e paginazione quando si filtra
    attraverso relazioni multiple?
9.  I join potrebbero generare righe duplicate per lo stesso file?
10. Come devono essere calcolati correttamente i conteggi totali?
11. I dettagli delle associazioni dovrebbero essere restituiti in
    `FileShowDTO` oppure in un DTO dedicato alla ricerca/lista?
12. La pagina centrale Files dovrebbe utilizzare un endpoint di ricerca
    dedicato oppure estendere quello esistente?

Analizza inoltre le operazioni backend necessarie per:

-   Caricare un file con metadati facoltativi.
-   Creare una o più associazioni con entità.
-   Modificare i metadati.
-   Aggiungere associazioni a un documento esistente.
-   Rimuovere associazioni senza eliminare il documento.
-   Verificare la proprietà delle entità e i permessi necessari per ogni
    associazione.

## 15. Architettura frontend

Verifica:

1.  È possibile estendere la tabella Files esistente senza sostituirne
    l'architettura?
2.  È possibile riutilizzare i componenti di filtro già presenti?
3.  Come dovrebbero essere visualizzati i riferimenti alle entità?
4.  Come possono gli utenti navigare da un documento all'entità
    associata?
5.  Come dovrebbero essere visualizzate più associazioni?
6.  È possibile mantenere lo stato attuale della tabella e i meccanismi
    di paginazione?
7.  È possibile estendere il dialog di caricamento esistente senza
    compromettere il comportamento attuale?
8.  È possibile riutilizzare i componenti esistenti per la ricerca e la
    selezione delle entità?
9.  Come dovrebbero essere validati e inviati i metadati facoltativi?
10. Come dovrebbe comportarsi l'interfaccia se il caricamento riesce ma
    la creazione dell'associazione fallisce?
11. Come dovrebbero essere aggiornati la tabella e gli allegati delle
    singole entità dopo le modifiche ai metadati o alle associazioni?

## 16. Prestazioni

Valuta i possibili problemi di prestazioni quando il sistema contiene:

-   10.000 documenti.
-   50.000 documenti.
-   100.000 o più documenti.

Analizza:

-   Indici del database.
-   Prestazioni dei join.
-   Problemi di query N+1.
-   Caricamento lazy.
-   Efficienza della paginazione.
-   Query per il conteggio dei risultati.
-   Filtri attraverso relazioni many-to-many.
-   Possibili righe duplicate causate dai join.
-   Opportunità di utilizzare una query di ricerca dedicata o una
    proiezione ottimizzata.
-   Possibilità di caricare i dati delle associazioni con query separate
    in batch.
-   Necessità di indicizzare i campi relativi al nome personalizzato e
    alla descrizione.
-   Se la ricerca debba essere esatta, per prefisso o per sottostringa.

Non presumere che le prestazioni siano accettabili senza aver esaminato
la struttura effettiva delle query.

Fornisci considerazioni realistiche sulle prestazioni e spiega quali
ottimizzazioni siano necessarie da subito e quali possano essere
introdotte solo con volumi di dati maggiori.

## 17. Sicurezza e multi-tenancy

Questo aspetto è particolarmente importante.

Verifica che:

-   Gli utenti vedano esclusivamente i documenti appartenenti alla
    propria azienda.
-   Le associazioni tra entità non possano esporre dati di un'altra
    azienda.
-   I filtri non possano aggirare i permessi esistenti.
-   I permessi di visualizzazione dei documenti continuino a essere
    rispettati.
-   I collegamenti diretti alle entità non espongano record non
    accessibili.
-   I controlli di licenza e i permessi esistenti rimangano invariati.
-   Un utente non possa associare un documento a un'entità alla quale
    non è autorizzato ad accedere o che non può modificare.
-   Le modifiche ai metadati e alle associazioni rispettino i permessi
    esistenti.
-   I risultati della ricerca non rivelino nomi o identificativi di
    entità appartenenti ad altri tenant.

Identifica ogni possibile regressione di sicurezza introdotta
dall'implementazione proposta.

Non suggerire di aggirare o indebolire i meccanismi di autorizzazione
attuali per comodità.

## 18. Compatibilità

Verifica se le modifiche proposte potrebbero influire su:

-   Caricamento dei file esistente.
-   Download dei file esistente.
-   Sezioni allegati degli Asset.
-   Sezioni allegati dei Work Order.
-   Sezioni allegati delle Request.
-   Sezioni allegati di Task, Part e Location, ove supportate.
-   Funzionamento dell'applicazione mobile.
-   API e DTO già utilizzati da altri componenti.
-   Record già presenti nel database.
-   URL dei documenti e chiavi degli oggetti MinIO.
-   Permessi e controlli di licenza esistenti.

L'implementazione deve preservare la compatibilità con il sistema
attuale per quanto possibile.

------------------------------------------------------------------------

# PARTE E --- RISCHI, ALTERNATIVE E RACCOMANDAZIONI

## 19. Possibili ostacoli e rischi

Individua gli ostacoli concreti che potrebbero rendere difficile
l'implementazione.

Per ogni problema, spiega:

-   Qual è il problema.
-   Perché potrebbe verificarsi.
-   Quali file o componenti sono coinvolti.
-   Quale potrebbe essere l'impatto.
-   Come potrebbe essere mitigato.
-   Se si tratta di un problema verificato oppure di un rischio teorico.

Presta particolare attenzione a:

-   Documenti collegati a più entità.
-   Documenti senza associazioni.
-   Entità eliminate con riferimenti a documenti esistenti.
-   Record esistenti con metadati incompleti.
-   Relazioni many-to-many complesse.
-   Differenze nei permessi tra i vari tipi di entità.
-   Collezioni di documenti di grandi dimensioni.
-   Complessità delle query del database.
-   Sincronizzazione dello stato frontend.
-   Compatibilità con le funzionalità esistenti.
-   Nome originale del file rispetto al nome personalizzato del
    documento.
-   Errori parziali durante caricamento o creazione delle associazioni.
-   Associazioni duplicate.
-   Modifiche concorrenti ai metadati.
-   Coerenza tra database e storage.
-   Compatibilità con applicazione mobile e API.

Distingui i problemi confermati dai rischi teorici. Non presentare
ipotesi come difetti verificati.

## 20. Alternative di implementazione

Proponi almeno due possibili approcci.

### Opzione A --- Estensione dell'architettura esistente

Riutilizzare il modello `File`, le relazioni, l'endpoint di ricerca,
`SearchCriteria`, la tabella frontend, il flusso di caricamento e i
metodi di associazione esistenti, dove possibile.

### Opzione B --- Introduzione di un livello dedicato alla ricerca documentale

Creare una query backend o una proiezione ottimizzata specificamente per
la ricerca documentale centralizzata, mantenendo l'architettura
esistente per allegati e storage.

### Opzione C --- Altro approccio

Puoi proporre una terza soluzione se l'architettura attuale suggerisce
un approccio migliore.

Per ogni opzione, confronta:

-   Complessità di sviluppo.
-   Numero di file interessati.
-   Necessità di migrazioni del database.
-   Prestazioni.
-   Manutenibilità.
-   Compatibilità con il sistema esistente.
-   Implicazioni di sicurezza.
-   Possibilità di estensione futura.
-   Compatibilità con applicazione mobile e consumatori delle API
    esistenti.
-   Complessità della gestione di caricamento e modifica dei metadati.

Raccomanda un approccio e spiega perché.

Confronta inoltre queste strategie per il caricamento:

1.  Mantenere il processo attuale e aggiungere soltanto le funzionalità
    di ricerca.
2.  Estendere il dialog di caricamento esistente con metadati e
    associazioni facoltative.
3.  Implementare un flusso centralizzato di gestione documentale più
    completo.

Raccomanda la soluzione più manutenibile, evitando di introdurre
complessità architetturale non necessaria.

------------------------------------------------------------------------

# PARTE F --- STRUTTURA OBBLIGATORIA DEL RAPPORTO FINALE

## 21. Struttura del rapporto

Prepara un rapporto completo con le seguenti sezioni:

1.  Sintesi esecutiva.
2.  Architettura attuale e funzionalità già disponibili.
3.  Inventario completo delle associazioni documentali.
4.  Funzionalità attuali di ricerca e filtraggio.
5.  Interfaccia utente consigliata.
6.  Proposta di implementazione backend.
7.  Proposta di implementazione frontend.
8.  Impatto sul database.
9.  Analisi delle prestazioni.
10. Analisi della sicurezza e del multi-tenant.
11. Ostacoli tecnici e rischi.
12. Confronto tra le alternative di implementazione.
13. Architettura consigliata.
14. Elenco esatto dei file e componenti che probabilmente dovranno
    essere modificati.
15. Fasi di implementazione suggerite.
16. Strategia di test e verifica delle regressioni.
17. Valutazione finale di fattibilità.
18. Caricamento documenti avanzato --- implementazione attuale e
    modifiche proposte.
19. Metadati facoltativi e nome personalizzato dei documenti.
20. Associazione delle entità durante il caricamento.
21. Modifica dei metadati e delle associazioni dei documenti esistenti.
22. Modifiche necessarie alle API e al database.
23. Gestione delle transazioni e degli errori durante il caricamento.
24. Compatibilità con gli allegati esistenti.
25. Architettura unificata consigliata per la gestione documentale.

Per ogni conclusione tecnica importante, fornisci:

-   Percorso esatto del file.
-   Classe, metodo o componente interessato.
-   Numeri di riga, ove possibile.
-   Evidenze ricavate dal codice sorgente effettivo.

Distingui chiaramente tra:

-   Funzionalità già esistenti.
-   Funzionalità che richiedono modifiche.
-   Funzionalità completamente nuove.
-   Possibili miglioramenti architetturali.
-   Ostacoli tecnici confermati.
-   Rischi teorici da verificare.

Fornisci una stima realistica della complessità (**Bassa / Media /
Alta**) per ogni fase proposta.

Concludi con una raccomandazione chiara:

-   Il progetto è tecnicamente realizzabile?
-   È possibile implementare la maggior parte delle funzionalità
    estendendo l'architettura esistente?
-   Sono necessarie migrazioni del database?
-   Quali sono le aree con il rischio maggiore?
-   Quali funzionalità conviene implementare per prime?
-   Quali decisioni richiedono l'approvazione del responsabile tecnico?

------------------------------------------------------------------------

# PARTE G --- FASI DI IMPLEMENTAZIONE E TEST

## 22. Fasi di implementazione suggerite

Proponi un piano di implementazione suddiviso in fasi. Valuta la
possibilità di separare il lavoro in fasi indipendenti e verificabili,
ad esempio:

-   Fase 1: inventario delle associazioni backend e analisi delle
    funzionalità di ricerca.
-   Fase 2: tabella Files centralizzata e visualizzazione delle
    associazioni.
-   Fase 3: filtri avanzati e ricerca combinata.
-   Fase 4: dialog di caricamento avanzato e metadati facoltativi.
-   Fase 5: modifica dei metadati e delle associazioni.
-   Fase 6: verifica di prestazioni, sicurezza e regressioni.

Questi sono esempi, non fasi obbligatorie. Proponi una sequenza diversa
se l'architettura suggerisce un ordine migliore.

Per ogni fase identifica:

-   Ambito.
-   Dipendenze.
-   File e componenti probabilmente coinvolti.
-   Modifiche al database.
-   Modifiche alle API.
-   Rischi principali.
-   Criteri di accettazione.
-   Test necessari.
-   Stima della complessità.

## 23. Strategia di test e verifica delle regressioni

Proponi test che coprano almeno gli aspetti seguenti.

### Ricerca e filtri

-   Ricerca per nome del file.
-   Ricerca per nome personalizzato, se implementato.
-   Filtro per intervallo di date.
-   Filtro per utente che ha caricato il documento.
-   Filtro per tipo di entità.
-   Filtro per entità specifica.
-   Filtro per documenti senza associazioni.
-   Combinazione di più filtri.
-   Ordinamento e paginazione.
-   Conteggio corretto dei risultati senza duplicati.

### Caricamento e metadati

-   Caricamento senza metadati facoltativi.
-   Caricamento con nome personalizzato.
-   Caricamento con un'associazione a un'entità.
-   Caricamento con più associazioni, se supportato.
-   Caricamento con categoria e descrizione.
-   Verifica del nome originale e del comportamento dell'oggetto
    archiviato.
-   Verifica del comportamento quando la creazione dell'associazione
    fallisce.
-   Verifica che non vengano creati record o oggetti di storage orfani.

### Modifica e gestione delle associazioni

-   Aggiornamento dei metadati.
-   Aggiunta di un'associazione.
-   Rimozione di un'associazione senza eliminare il documento.
-   Prevenzione delle associazioni duplicate.
-   Verifica dei permessi per ogni operazione.

### Sicurezza

-   Tentativi di accesso a documenti appartenenti ad altre aziende.
-   Tentativi di associare documenti a entità di altre aziende.
-   Ricerca e filtraggio non autorizzati.
-   Modifiche non autorizzate ai metadati.
-   Modifiche non autorizzate alle associazioni.
-   Collegamenti diretti a entità non accessibili.

### Regressioni

-   Comportamento del caricamento esistente.
-   Comportamento del download esistente.
-   Sezioni allegati già presenti.
-   Consumatori mobile e API esistenti.
-   Documenti e URL già presenti nel sistema.

Non eseguire l'implementazione né modificare i test durante questa
analisi. L'obiettivo è proporre la strategia di test necessaria.

------------------------------------------------------------------------

# PARTE H --- REGOLE RIGIDE DI ESECUZIONE

## 24. Vincoli: solo analisi

-   Non modificare il codice sorgente.
-   Non creare o modificare migrazioni del database.
-   Non installare dipendenze.
-   Non modificare la configurazione.
-   Non creare commit.
-   Non effettuare push.
-   Non modificare la documentazione esistente.
-   Non implementare prototipi.
-   Non effettuare refactoring di moduli non pertinenti.
-   Non modificare l'architettura delle licenze né il significato degli
    entitlement esistenti.
-   Non riprogettare MinIO o il livello di storage esistente, a meno che
    l'analisi non dimostri un problema che lo renda necessario; in tal
    caso, presentalo esclusivamente come proposta.
-   Non modificare la configurazione Docker di produzione.
-   Non implementare moduli o funzionalità non pertinenti.

È consentito:

-   Ispezionare il repository.
-   Leggere codice sorgente e documentazione.
-   Cercare utilizzi e dipendenze.
-   Esaminare mapping del database e changelog.
-   Eseguire comandi in sola lettura.
-   Eseguire test esistenti soltanto se non modificano file tracciati,
    dati dell'utente o configurazioni e non richiedono cambiamenti di
    configurazione.
-   Analizzare il comportamento dell'implementazione esistente.

Prima di iniziare, ispeziona e riporta:

``` bash
git status --short
git branch --show-current
git log -5 --oneline --decorate
```

Non eseguire `clean`, `reset`, `checkout`, `commit` o `push`. Conserva
tutte le modifiche locali.

Se un comando o un test potrebbe modificare file, database, servizi
esterni o dati dell'utente, non eseguirlo senza autorizzazione
esplicita.

Se un aspetto non può essere verificato, dichiaralo esplicitamente come
non verificato.

**Lo scopo di questa attività è produrre una proposta di implementazione
tecnicamente accurata, non iniziare lo sviluppo.**

Attendi la mia approvazione esplicita prima di apportare qualsiasi
modifica.
