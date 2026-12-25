# Yatzo

Segnapunti per Yahtzee su Android e web: i dadi si tirano sul tavolo, l'app tiene i punti.
Il progetto completo è descritto in [PLAN.md](PLAN.md).

**Stato:** su <https://yatzo.federicoraponi.it> si può giocare in lobby con gli amici (codice o QR) e fare la partita veloce, da soli e anche senza rete. Mancano account, storico e rivincita.

## Struttura

| Cartella | Contenuto |
|---|---|
| `app/` | Kotlin Multiplatform e Compose: `designsystem`, `shared`, `androidApp`, `webApp` |
| `rules-tests/` | Casi di prova delle regole, eseguiti sia da Kotlin sia da Go |
| `server/` | Go con Gin e GORM: serve sito, API e WebSocket |
| `deploy/` | Stack per Portainer |

## Sviluppo

Servono JDK 21, Go 1.27, Android SDK e Docker.

```bash
# Sito
(cd app && ./gradlew :webApp:composeCompatibilityBrowserDistribution)

# Server su http://localhost:8080, senza database
(cd server && YATZO_SPIKE=true YATZO_WEB_DIR=../app/webApp/build/dist/composeWebCompatibility/productionExecutable go run ./cmd/yatzo)

# App Android collegata al server locale dall'emulatore
(cd app && ./gradlew :androidApp:installDebug -Pyatzo.baseUrl=http://10.0.2.2:8080)

# Test
(cd server && go test ./...)
(cd app && ./gradlew :shared:testAndroidHostTest)
```

## Pubblicazione

- Push su `main`: test, immagine su GHCR, commit sul branch `deploy`, webhook di Portainer.
- Tag `vX.Y.Z`: APK firmato nelle release GitHub. La chiave si crea una volta sola con `scripts/create-keystore.sh`.

Variabili dello stack: [deploy/.env.example](deploy/.env.example).

## Backup

Il servizio `backup` salva il database all'avvio e ogni notte alle 03:00, in locale e su Cloudflare R2: un file per giorno del mese (`yatzo-01.dump` … `yatzo-31.dump`), quindi circa un mese di storico.

```bash
# Backup immediato
docker exec yatzo-backup-1 backup

# Ripristino in un database nuovo, senza toccare quello in uso (esempio: giorno 25)
docker exec yatzo-backup-1 createdb yatzo_restored
docker exec yatzo-backup-1 pg_restore --exit-on-error -d yatzo_restored /backups/yatzo-25.dump
```

Dopo aver controllato i dati, si rinominano i database a app ferma.

## Licenza

[MIT](LICENSE)

Il font è Google Sans Flex, ridotto ai caratteri latini, con licenza [OFL](app/designsystem/licenses/GoogleSansFlex-OFL.txt).
