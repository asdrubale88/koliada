# Koliada 🇺🇦

App Android per aiutare gli italiani a leggere e cantare i canti ucraini delle feste
(si parte dai canti di Natale: *Добрий вечір тобі*, *Щедрик*, …).

Per ogni verso: **cirillico**, **pronuncia traslitterata in grafia italiana**, **traduzione italiana**.
Si tocca una riga per passare da una scrittura all'altra, si tocca una parola per il dettaglio.

## Stato
v0.1 di prova (Kotlin + Compose + Material 3), `minSdk 26`.
- Libreria con 2 canti: *Добрий вечір тобі* (prima strofa) e *Щедрик*.
- Player: cirillico / pronuncia / italiano, tocca una riga per ruotare la scrittura, tocca una parola per il dettaglio (con voce ucraina del telefono, se installata).
- Audio: cerca e risolve il video YouTube direttamente sul telefono con [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (niente server Piped/Invidious: quelle istanze pubbliche sono quasi tutte giù). Riproduzione in background con Media3.
- Neve e decorazioni natalizie nella libreria (Leopoli di notte, stella dei cantori, paglia, carta ritagliata), da scegliere o spegnere in «Opzioni».
- Sincronizzazione testo/audio: si registra a mano («Sincronizza», tocca ogni riga quando inizia); salvata per canto e video.

I mockup di partenza sono in `mockups/index.html`.

## Screenshot
Renderizzati sul PC con Robolectric (`UiScreenshotTest`, senza emulatore): [libreria](docs/screenshots/1-library.png), [pronuncia](docs/screenshots/3-player-pronunciation.png), [sincronizzazione](docs/screenshots/5-player-sync.png), [opzioni](docs/screenshots/7-settings.png).

## Build
```bash
./gradlew :app:assembleRelease   # app/build/outputs/apk/release/app-release.apk (firmata con la chiave debug)
./gradlew :app:testDebugUnitTest                      # test UI: PNG in app/build/screenshots
KOLIADA_LIVE=true ./gradlew :app:testDebugUnitTest   # + test con rete: ricerca YouTube e flusso audio
```

## Idee tecniche
- Kotlin + Jetpack Compose + Material 3, riuso dello scheletro (tema, bottom bar, liste, modulo `core`) di Trenitaglia.
- Testi in file JSON/LRC nell'app, una riga = `{t, cy, tr, it}` con timestamp per la sincronizzazione.
- Audio: estrazione on-device come NewPipe/SimpMusic, Media3/ExoPlayer in servizio foreground; fallback offline da fare.
- Testo sincronizzato col player, riga attiva evidenziata e scroll automatico.

## Da verificare
- Diritti dei testi (molte colyadky sono tradizionali/pubblico dominio, le traduzioni sono nostre).
- Stabilità e termini d'uso delle istanze Invidious/Piped.
- Schema di traslitterazione: la pronuncia ucraina (г = «h» aspirata, и ≈ «ɪ», ч, щ) va resa con grafia intuitiva per un italiano.

- Icone: [Phosphor Icons](https://phosphoricons.com) (MIT), come vector drawables `ph_*.xml`. Licenza in `licenses/phosphor-icons.txt`.

## Licenza
Koliada è software libero, distribuito con licenza [GNU GPL v3.0](LICENSE).
L'app usa [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor), anch'esso con licenza GPL-3.0.
