# Yatzo: piano di progetto

Segnapunti per Yahtzee, per Android e web, usato soprattutto da telefono. I dadi si tirano sul tavolo; l'app tiene i punti.
Stato: **approvato** il 25 dicembre 2026. Fatte le fasi da 0 a 4; resta la 5.

## 1. Decisioni

### Scelte da te

| Tema | Decisione |
|---|---|
| Modalità | Ospite (locale, solo i miei punti) e Lobby (codice + QR) |
| Inserimento | Solo il punteggio; l'app accetta solo valori possibili per la casella |
| Regole | Ufficiali; bonus Yahtzee, Joker e "Yahtzee mai a zero" (lo zero solo se è l'ultima casella) disattivabili da chi crea la partita |
| Anti-imbroglio | Ogni punteggio appare a tutti e si può contestare |
| Segretezza | Classifica svelata solo alla fine. Vedi il tuo totale, nulla delle schede altrui |
| Dispositivi | Un telefono può segnare per più giocatori; sono ammessi spettatori |
| Disconnessioni | Posto riservato; l'host può segnare per l'assente, saltarlo o rimuoverlo |
| Account | Facoltativo. Si accede con la passkey; il codice via email serve a creare o recuperare l'account. Nessuna password |
| Extra inclusi | Storico e statistiche, rivincita, festeggiamenti, tabellone |
| Aspetto | Material 3 Expressive, sei temi di colore, più quello preso dallo sfondo su Android 12+, chiaro e scuro |
| Lingue | Italiano e inglese |
| Distribuzione | Web sul tuo server (Portainer + NPM); APK da scaricare |
| Dominio | `yatzo.federicoraponi.it`: deploy, passkey (RP ID) e link dei QR |
| Repository | `Federiko98-Development/yatzo` su GitHub, pubblico e open source |
| ID app Android | `it.federicoraponi.yatzo` (ricavato dal dominio) |

### Decise da me per far quadrare le tue risposte: correggimi

1. **Contestare senza vedere le schede.** L'ultima giocata resta visibile e contestabile finché non viene registrata la successiva. Poi sparisce.
2. **Contestazione aperta = gioco in pausa.** Chi ha segnato corregge o conferma, poi si riprende. Così non si corregge mai una giocata già superata da altre.
3. **Errori di battitura.** Con lo stesso meccanismo puoi correggere la tua ultima giocata, sempre prima della successiva. Gli altri vedono la correzione.
4. **Ultima giocata.** La classifica non compare da sola: l'host preme "Svela la classifica". Fino ad allora si può ancora contestare.
5. **Tabellone.** Durante la partita mostra QR, turno, round e ultima giocata, non la classifica. Alla fine ospita la rivelazione animata.
6. **Più giocatori su un telefono.** Si vede solo la scheda di chi è di turno, dopo una schermata "Passa il telefono a Anna".
7. **Host che segna per un assente.** Vede quali caselle sono libere, non i punteggi né il totale.
8. **Partite ospite.** Entrano nelle statistiche personali (punteggi, non vittorie). Al primo accesso l'app chiede se importarle nell'account.
9. **Limiti.** Da 2 a 10 giocatori. A partita iniziata si entra solo come spettatori.

## 2. Schermate e flussi

- **Home:** "Partita veloce" (ospite), "Crea lobby", "Entra con codice". Se c'è una partita in corso, compare "Riprendi". Accesso a storico e profilo.
- **Partita ospite:** una scheda con 13 caselle, totale e progresso verso il bonus. Salvataggio a ogni tocco, annulla libero, funziona senza rete.
- **Crea lobby:** nome, avatar e colore; opzioni bonus Yahtzee, Joker, Yahtzee mai a zero e "Dove lo segno?".
- **Sala d'attesa:** QR grande, codice, condivisione del link, elenco giocatori, "Aggiungi giocatore su questo telefono", ordine dei turni manuale o casuale.
- **Entra:** inquadri il QR con la fotocamera del telefono e si apre l'app, oppure il web se non è installata. In alternativa scrivi il codice. Lo scanner interno c'è solo su Android.
- **Partita:**
  - In alto: di chi è il turno e a che round si è.
  - Al centro: la tua scheda, sempre consultabile.
  - La scheda si vede come elenco o come griglia a due colonne, che sta in una schermata; la scelta resta. Con testi molto grandi c'è solo l'elenco.
  - Per qualche secondo, in basso: toast con l'ultima giocata e "Contesta"; si toglie trascinandolo. Dopo, la giocata si riapre toccando il suo giocatore.
- **Inserimento:** tocchi una casella e si apre un pannello con pulsanti grandi. Serie alta: sei valori possibili. Full, scale, Yahtzee: punteggio pieno o 0. Tris, Poker, Chance: griglia 5–30. Segnare 0 richiede conferma.
- **"Dove lo segno?":** inserisci i cinque dadi e vedi quanto valgono in ogni casella libera, dal valore più alto; un tocco segna. In lobby si può spegnere dalle opzioni.
- **"Come si segna":** guida con un esempio a dadi per casella e i casi particolari. Si apre dalla home, dalla sala d'attesa e dalla partita, dove dice anche quali regole sono attive.
- **Aggiornamento dell'app Android:** all'avvio cerca su GitHub una versione più recente. Un avviso nella home, che si può chiudere, la scarica e apre l'installazione di Android.
- **Pagina admin (`/admin`):** per gli account in `YATZO_ADMIN_EMAILS`. Iscritti con ultimo giorno di accesso, partite, lobby aperte, mai i punteggi in corso. Una lobby aperta si può chiudere: finisce per tutti. Agli altri l'indirizzo apre l'app. Gli admin portano una corona, assegnata dal server.
- **Avvisi:** la giocata degli altri e "Tocca a te!" appaiono in basso per circa 5 secondi e si tolgono scorrendo. La pagina non si muove; un tocco sull'avviso del turno riporta in cima.
- **Rivelazione:** dall'ultimo al primo posto, poi schede complete, grafico dell'andamento con chi era in testa a ogni round, immagine della classifica da condividere e "Rivincita". Grafico e immagine ci sono anche nello storico.
- **Storico e statistiche:** partite, media, record, percentuale Yahtzee e bonus alto, vittorie (solo lobby).
- **Profilo e impostazioni:** account, passkey, lingua, tema, colori dinamici, vibrazione, suoni, riduzione animazioni, elimina account.

### Uso di Material 3 Expressive

| Elemento | Dove |
|---|---|
| `MaterialExpressiveTheme`, motion scheme expressive | Tutta l'app |
| `ButtonGroup` e `ToggleButton` che cambiano forma | Scelta del punteggio, opzioni lobby |
| `MaterialShapes` | Avatar, festeggiamenti, rivelazione |
| Indicatori ondulati e `LoadingIndicator` | Progresso bonus 63, attese |
| `ListItem` segmentati | Caselle, giocatori, storico |
| `HorizontalFloatingToolbar` | Azioni durante la partita |

Alcuni di questi (per esempio `MaterialShapes` e `LoadingIndicator`) sono ancora marcati sperimentali: li isoliamo in un modulo `designsystem`.
Layout pensato prima per telefoni da 360 dp in su; tabellone e schermi larghi hanno un layout dedicato.

## 3. Regole di gioco

| Casella | Valori accettati |
|---|---|
| Uno … Sei (faccia *n*) | 0, n, 2n, 3n, 4n, 5n |
| Tris, Poker | 0 oppure 5–30 |
| Full | 0 o 25 |
| Scala piccola / grande | 0 o 30 / 0 o 40 |
| Yahtzee | 0 o 50 |
| Chance | 5–30 |

- **Bonus alto:** +35 se la serie alta arriva almeno a 63.
- **Yahtzee successivi:** da un solo numero l'app non può sempre capire che era uno Yahtzee. Quando la casella Yahtzee è già occupata compare "Era un altro Yahtzee", ma solo nelle caselle dove può valere e solo con le facce ammesse. Su Full e scale si chiama "Usa come Joker".
- **Bonus +100:** solo se l'opzione è attiva e la casella Yahtzee contiene 50. Con 0 niente bonus.
- **Joker attivo** (vale anche se la casella Yahtzee contiene 0):
  1. Se la casella alta di quella faccia è libera, si deve usare quella.
  2. Altrimenti una casella bassa libera: Full 25, scale 30/40, Tris/Poker/Chance con la somma.
  3. Se sono tutte occupate, 0 in una casella alta libera.
- **Joker disattivato:** lo Yahtzee extra segue i valori normali; Full e scale valgono 0.
- **Parità:** posizione a pari merito.

Le regole vivono sia in Kotlin (risposta immediata, uso offline) sia in Go (autorità nella lobby). Entrambe eseguono gli stessi casi di test JSON, così non possono divergere.

## 4. Architettura

```
Android (APK) ─┐
               ├─ HTTPS + WSS ─► NPM ─► yatzo-app (Go: web, /api, /ws) ─► PostgreSQL
Web (Wasm)  ───┘
```

Un solo container serve web, API e WebSocket: stessa origine, niente CORS, un solo host da configurare in NPM.

```
yatzo/
  app/                  Kotlin Multiplatform
    shared/             UI Compose, stato, rete, regole
    designsystem/       tema e componenti Expressive
    androidApp/         avvio Android, passkey, scanner QR
    webApp/             avvio web, passkey, PWA
  server/               Go: cmd, internal/{http,ws,game,rules,auth,store,mail}
  rules-tests/          casi di test JSON condivisi
  deploy/               compose per Portainer, .env.example
  selfhost/             compose e .env.example per chi lo ospita da sé
  .github/workflows/
```

### Versioni stabili verificate oggi

| Componente | Versione |
|---|---|
| Compose Multiplatform / Material3 | 1.13.0 / basato su 1.5.0 |
| Kotlin | 2.5.0 |
| Ktor client | 3.6.3 |
| AndroidX Credentials | 1.6.0 |
| Gin / pgx / sqlc | 1.12.0 / 5.14.1 / 1.32.0 |
| go-webauthn / coder/websocket | 0.18.2 / 1.8.17 |
| AGP / Gradle | 9.5.3 / 9.9.4, combinazione con Kotlin 2.5.0 da confermare in fase 0 |

Il tuo Java predefinito è l'11: fisseremo la build sul JDK 21, già installato.

### Tempo reale

- Il server decide tutto: turno, validità, segretezza. Salva nel database e solo dopo avvisa i telefoni.
- A ogni cambiamento il server manda a ciascun telefono **lo stato completo già filtrato**: è piccolo, e non c'è nulla da ricostruire dopo una disconnessione. Ogni azione indica il turno a cui si riferisce, così un doppio invio non segna due volte.
- I telefoni si bloccano tra un turno e l'altro, quindi **riconnettersi è la normalità**: al ritorno si riceve lo stato completo aggiornato.
- Se l'host resta scollegato per 60 secondi, il ruolo passa al giocatore collegato da più tempo.
- Una sola istanza del server; dopo un riavvio le partite riprendono dal database.

### Segretezza

I dati nascosti **non vengono mai inviati**. Il server prepara uno stato diverso per ogni destinatario: i tuoi punteggi completi, degli altri solo nome, presenza e ultima giocata. Totali e schede escono solo alla rivelazione. Lo storico delle contestazioni diventa visibile a fine partita. Test automatici controllano che nessun messaggio contenga dati altrui.

## 5. API ed eventi

| Metodo | Percorso | Scopo |
|---|---|---|
| POST | `/api/auth/code`, `/api/auth/verify` | Codice via email: registrazione, accesso, recupero |
| POST | `/api/auth/passkey/{register,login}/{begin,finish}` | Passkey |
| DELETE | `/api/auth/passkeys/{id}` | Rimuove una passkey (l'elenco è nel profilo) |
| POST | `/api/auth/logout` | Uscita |
| GET/PATCH/DELETE | `/api/me` | Profilo, eliminazione account |
| POST | `/api/lobbies` | Crea lobby |
| GET | `/api/lobbies/{code}` | Anteprima prima di entrare |
| POST | `/api/lobbies/{code}/join` | Entra come giocatore o spettatore |
| POST | `/api/lobbies/{code}/rematch` | Nuova lobby con gli stessi giocatori |
| GET | `/api/games`, `/api/games/{code}` | Storico e dettaglio; le statistiche le calcola l'app |
| POST | `/api/games/import` | Importa partite ospite |
| GET | `/api/meta`, `/healthz` | Versione minima dell'app, stato |
| GET | `/api/lobbies/{code}/qr` | Link d'invito e QR, disegnato dall'app |
| GET | `/ws/lobbies/{code}` | Canale in tempo reale |

- **Identità:** il telefono genera un token segreto e lo conserva; il server ne usa solo l'hash. Nelle richieste sta in `Authorization: Bearer`, sul WebSocket nel primo messaggio (`hello`).
- **Dal telefono:** `player.add`, `player.remove`, `leave`, `move`, `correct`, `contest`, `contest.confirm`, `ping`; solo l'host: `options.set`, `order.set`, `order.shuffle`, `start`, `skip`, `reveal`.
- **Dal server:** `snapshot` (tutto lo stato visibile a quel telefono), `error`, `pong`.
- **Turno saltato:** la casella resta da riempire; il giocatore recupera i turni persi alla fine. Se non torna, l'host può segnare per lui o rimuoverlo.
- **Contestazione:** una per persona su ogni versione della giocata, per evitare abusi. L'host può chiuderla se chi ha segnato non risponde.

## 6. Dati (PostgreSQL)

| Tabella | Contenuto |
|---|---|
| `users` | email, nome, avatar, lingua, dadi, dado d'oro e tema Oro sbloccati |
| `passkeys` | credenziale, chiave pubblica, contatore, nome |
| `sessions` | hash del token, scadenza |
| `lobbies` | una riga per lobby: codice, scadenza e stato completo in JSONB (giocatori, giocate, contestazioni) |
| `solo_games` | partite ospite importate |

- I codici via email restano solo in memoria: durano 10 minuti e c'è una sola istanza.
- Migrazioni SQL versionate, non `AutoMigrate`, per non rischiare modifiche impreviste ai dati reali.
- Le lobby mai iniziate scadono dopo 24 ore; le partite ferme vengono chiuse dopo 7 giorni.
- Dell'accesso si conserva solo l'ultimo giorno (`users.last_seen`), nessun indirizzo IP.
- Eliminando l'account si cancellano email, passkey e sessioni; nelle partite altrui resta "Giocatore eliminato".

## 7. Accesso e sicurezza

- **Registrazione:** email → codice OTP per confermarla → la passkey viene creata subito.
- **Accesso:** passkey. **Recupero:** codice via email, poi nuova passkey. Chi controlla la casella email controlla quindi l'account; a ogni recupero e nuova passkey parte un avviso via email.
- **Punteggio nascosto:** durante la partita il totale si vede solo tenendo premuto l'occhio sulla scheda.
- **Tema Oro:** trovati i dadi, compaiono anche nella home. Uno Yahtzee fatto lì (non quello che li apre la prima volta) sblocca il tema.
- **Dadi segreti e dado d'oro:** la sorpresa della home sblocca i dadi da tirare nelle partite e poi un simbolo per le lobby, salvati sul dispositivo. Al login passano al profilo se erano già sbloccati; da loggati si salvano subito sul profilo e valgono su ogni dispositivo.
- **OTP:** 6 cifre, valido 10 minuti, 5 tentativi, uso singolo, mai scritto nel database, invii limitati per email e IP. La risposta è identica se l'email esiste o no.
- **Sessioni:** cookie `HttpOnly` sul web, archivio cifrato con Android Keystore sull'app.
- **Codici lobby:** 6 caratteri senza simboli ambigui (niente 0/O, 1/I), tentativi limitati per IP.
- **WebSocket:** controllo dell'origine, autenticazione, limiti di dimensione e frequenza.
- **Android:** passkey e link del QR richiedono `/.well-known/assetlinks.json` con l'impronta della firma dell'app. La chiave di firma va conservata bene: se si perde, non si possono più aggiornare le app installate.

## 8. Deploy

- **Server:** Portainer Community su Docker, x86-64.
- **Stack `yatzo`:** `yatzo-app`, `postgres:18-alpine` e un backup ogni notte alle 03:00, copiato con rclone su Cloudflare R2 e conservato per circa un mese. Se l'ultimo riuscito ha più di 26 ore, Portainer segnala il container come non sano. L'app pubblica la porta **8020** e NPM la inoltra. Il database non pubblica porte.
- **NPM:** nuovo host `yatzo.federicoraponi.it` verso la porta 8020, certificato Let's Encrypt, HTTPS forzato, **supporto WebSocket attivo**.
- **Segreti:** variabili d'ambiente in Portainer, mai nel repository.
- **CI:** ogni push o PR esegue i test. Ogni push su `main` con test verdi va online (web e server). L'APK firmato esce nelle release GitHub quando si crea un tag `v*`.
- **Aggiornamento, push → online:**
  1. GitHub Actions compila e pubblica l'immagine su GHCR, con l'ID del commit come tag.
  2. La pipeline scrive quel tag nel compose sul branch `deploy`.
  3. La pipeline chiama il webhook di Portainer, che vede il nuovo commit, scarica l'immagine e aggiorna lo stack.
  4. La pipeline interroga `/healthz` finché risponde la versione nuova; altrimenti risulta fallita.
- **Perché il branch `deploy`:** in Portainer Community il webhook esiste solo per gli stack collegati a Git e, di base, aggiorna solo se c'è un nuovo commit. Tenerlo separato evita commit automatici su `main`. Per tornare indietro si annulla l'ultimo commit su `deploy` e si richiama il webhook.
- **Webhook:** l'URL è un segreto di GitHub, perché chi lo conosce può avviare un aggiornamento.
- **Watchtower:** escluso per questo stack con un'etichetta, così a gestire gli aggiornamenti è solo la pipeline.
- **Partite in corso:** riprendono dal database dopo il riavvio. L'immagine GHCR va resa pubblica.
- **Repository pubblico:** nessun token da configurare in Portainer. Chiave di firma e password stanno solo nei segreti di GitHub e Portainer; un controllo automatico blocca i segreti finiti nel codice.
- **Aggiornamenti APK:** fuori dal Play Store non sono automatici. L'app confronta la sua versione con `/api/meta` e propone il download; se è troppo vecchia per la lobby, lo dice chiaramente.

## 9. Rischi

| Rischio | Contromisura |
|---|---|
| Safari 27.2 non disegna le app Compose (bug 329421 di WebKit) | Corretto in fase di build da `app/webApp/webpack/skiko-no-tail-call.cjs`; da togliere quando iOS 27.2 sarà sparito |
| Kotlin/Wasm è in Beta; segnalazioni recenti di problemi su Safari iOS | Prova su iPhone reale in fase 0, prima di costruire la UI. Riserva: versione Kotlin/JS, stabile |
| Tastiera su browser mobili (il bug principale, CMP-8158, risulta risolto dalla 1.9.0) | Punteggi solo a pulsanti. Riserva: campi HTML nativi per email, OTP e nome |
| Primo caricamento web pesante: il solo motore grafico è 7,4 MB non compressi | Compressione, cache lunga, schermata di avvio immediata; misura in fase 0 |
| Passkey Android non provabili su localhost | Dominio reale attivo dalla fase 0 |

## 10. Fasi

| Fase | Contenuto | Finita quando |
|---|---|---|
| **0. Fondamenta** | Struttura, CI, deploy minimo sul dominio, prove tecniche | Su iPhone, Android web e APK funzionano testo, WebSocket e passkey di prova, dal dominio reale |
| **1. Regole e ospite** (fatta) | Regole Kotlin + Go, tema Expressive, partita ospite, IT/EN | I casi condivisi passano in entrambi i linguaggi; partita completa in modalità aereo su Android |
| **2. Lobby** (fatta) | Codice, QR, turni, avvisi, contestazioni, rivelazione, riconnessione | 4 dispositivi completano una partita con blocchi schermo e cambio host; i test di segretezza passano |
| **3. Account** (fatta) | OTP, passkey, recupero, import, eliminazione | Registrazione su Android, accesso sul web, recupero via email |
| **4. Extra** (fatta) | Storico, statistiche, rivincita, tabellone | Ogni funzione provata su Android e web |
| **5. Rifinitura** | Accessibilità, prestazioni, ripristino backup, guida | Backup ripristinato davvero; release 1.0 installata |

## 11. Idee aggiuntive

Consigliate, poco lavoro (**le includerei**):
- Schermo sempre acceso durante la partita.
- Vibrazione e suono "Tocca a te" ad app aperta.
- Web installabile sulla schermata Home e modalità ospite utilizzabile offline dopo la prima visita.
- Simboli oltre ai colori per distinguere i giocatori, testo ingrandibile, supporto TalkBack.
- Promemoria "hai ancora 3 caselle alte libere" sulla propria scheda.

Più avanti:
- Notifiche push "Tocca a te" a telefono bloccato (richiede Firebase o simili).
- Gruppi fissi di amici con classifica stagionale.
- Partite a tre colonne (Triple Yahtzee), squadre.
- Play Store e iOS. Prima andrebbe verificata la disponibilità del nome "Yatzo", vicino a "Yahtzee", marchio Hasbro.

## 12. Mi serve da te

Prima della fase 0:
1. **iPhone** disponibile per le prove?
2. ~~Host in NPM e stack in Portainer~~: fatto il 25 dicembre 2026.

Prima della fase 3: credenziali SMTP, da inserire direttamente in Portainer e non in chat.
