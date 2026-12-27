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
- Finito un canto, dopo 5 secondi parte quello dopo (si può annullare, o spegnere in «Opzioni»). Dalla notifica e dalle cuffie si passa al canto successivo o precedente.
- Con i tempi registrati il canto è scritto per intero come si canta (il ritornello torna ogni volta) e il testo scende soltanto: in modo continuo o riga per riga, a scelta in «Opzioni».
- Dentro il canto quasi tutto lo schermo è per il testo: in alto una riga sola con titolo, «Tempi», «Versioni del canto» e il menu ☰ con le scritture e la dimensione del testo (dall'80% al 200%), in basso il player. Toccando il titolo si apre la descrizione.
- «Versioni del canto» (le due frecce) apre l'elenco dei video trovati, con quello sincronizzato col testo sempre in cima. L'app ricorda solo la versione scelta dall'elenco: se non parte ne suona un'altra per quella volta, lo dice e propone di riprovare.
- Cirillico e pronuncia stanno sempre su una riga sola, uno sotto l'altro: le righe lunghe si stringono. Una scrittura da sola è molto più grande.
- Neve e decorazioni natalizie nella libreria e dentro i canti (Leopoli di notte, stella dei cantori, paglia, carta ritagliata), da scegliere o spegnere in «Opzioni».
- Ogni canto ha la sua icona, con un soggetto preso dal testo, in due serie: «Scene» (predefinita) e «Ricamo», da scegliere in «Opzioni».
- Animazioni leggere: il canto si apre dalla barra compatta in tre modi (anche tirandola con il dito), e bottoni e pagine si muovono. Si scelgono o si spengono in «Opzioni».
- Una città viva sotto la neve, disposta in modo diverso a ogni apertura: finestre che si accendono, mercatino, pista, tram, gatto, cantori, san Nicola in slitta e un cielo che segue l'ora. Si passeggia trascinandola, e ogni cosa toccata risponde (il ragno d'oro dell'albero, la rondine di «Щедрик», il vertep, il didukh…).
- La città ha le sue voci: coro di bambini, piazza in festa, auguri in ucraino con la traduzione, campane, girotondo e palle di neve. La scena cambia da sola, a ogni apertura e ogni volta che si torna ai canti; segue il volume della musica e tace mentre suona un canto, le campanelle delle case o un'altra app. L'altoparlante in alto apre tre volumi separati (rumori della città, cori e saluti, campanelle delle case) e spegne tutto; si spegne anche in «Opzioni». Crediti in [licenses/town-sounds.txt](licenses/town-sounds.txt).
- Anche le sei case in fondo ai canti sono vive: i cantori entrano di casa in casa, ogni volta in un ordine diverso, e in ognuna si fa festa e le campanelle suonano l'inizio di uno dei sei canti più conosciuti, preso dagli spartiti pubblicati.
- La stella dei cantori gira sul suo perno; toccandola si lancia e diventa la successiva di sei stelle. Le lucine dei canti si accendono a parole, a scia o come lucciole: si sceglie nel menù ☰.
- Le opzioni sono raccolte in sei voci («Testo e pronuncia», «Ascolto», «Neve e decorazioni», «Addobbi nel canto», «Animazioni», «Aggiornamenti»), ognuna con la sua piccola illustrazione.
- Gli ornamenti appesi oscillano se li si tocca. In basso, una barra sospesa con una pillola «liquida» per passare tra canti e opzioni.
- Aggiornamenti dentro l'app: all'apertura (al massimo ogni 6 ore) Koliada guarda se nelle release pubbliche di questo repository c'è una versione nuova e la propone in un cassetto che scende dall'alto con le novità, una volta per avvio, e poi in una scheda sopra i canti. Con «Aggiorna» il cassetto si comprime in una fascia in alto, che fa da barra di avanzamento mentre i canti restano utilizzabili; la X lo chiude per sempre per quella versione. Si può anche tirare giù la schermata dei canti: controlla subito e dice se c'è una versione nuova o no. Un tocco la scarica, ne controlla lo SHA-256 e la installa; in «Opzioni» ci sono le novità, il controllo a mano e l'interruttore. Per essere trovata, una release deve avere il tag `vX.Y.Z`, non essere una pre-release e contenere l'APK.
- Sincronizzazione testo/audio: ogni canto ha già i tempi di ogni parola per il suo video predefinito, ricavati dall'audio (vedi [tools/align](tools/align/README.md)). Si può sempre rifare a mano («Sincronizza», tocca ogni riga quando inizia): i tempi registrati sono salvati per canto e video e prevalgono su quelli dell'app.

I mockup di partenza sono in `mockups/index.html`.

## Screenshot
Renderizzati sul PC con Robolectric (`UiScreenshotTest`, senza emulatore): [libreria e barra](docs/screenshots/21-bar-songs.png), [pronuncia](docs/screenshots/3-player-pronunciation.png), [sincronizzazione](docs/screenshots/5-player-sync.png), [dentro il canto](docs/screenshots/13-song-notte-rich.png), [opzioni](docs/screenshots/7-settings.png), [icone Ricamo](docs/screenshots/16-icons-ricamo.png).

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
- Pronuncia: le regole sono in testa a `Songs.kt`; accenti presi dal dizionario, da riascoltare sulle registrazioni.

- Icone: [Phosphor Icons](https://phosphoricons.com) (MIT), come vector drawables `ph_*.xml`. Licenza in `licenses/phosphor-icons.txt`.

## Licenza
Koliada è software libero, distribuito con licenza [GNU GPL v3.0](LICENSE).
L'app usa [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor), anch'esso con licenza GPL-3.0.
