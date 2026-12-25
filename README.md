# Yatzo

Segnapunti per Yahtzee su Android e web: i dadi si tirano sul tavolo, l'app tiene i punti.
Il progetto completo è descritto in [PLAN.md](PLAN.md).

**Stato:** fase 0, prove tecniche. Il gioco non è ancora disponibile.

## Struttura

| Cartella | Contenuto |
|---|---|
| `app/` | Kotlin Multiplatform e Compose: `designsystem`, `shared`, `androidApp`, `webApp` |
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

## Licenza

[MIT](LICENSE)
