# Koliada 🇺🇦

App Android per aiutare gli italiani a leggere e cantare i canti ucraini delle feste
(si parte dai canti di Natale: *Добрий вечір тобі*, *Щедрик*, …).

Per ogni verso: **cirillico**, **pronuncia traslitterata in grafia italiana**, **traduzione italiana**.
Si tocca una riga per passare da una scrittura all'altra, si tocca una parola per il dettaglio.

## Stato
Solo mockup: apri `mockups/index.html` nel browser.

## Idee tecniche
- Kotlin + Jetpack Compose + Material 3, riuso dello scheletro (tema, bottom bar, liste, modulo `core`) di Trenitaglia.
- Testi in file JSON/LRC nell'app, una riga = `{t, cy, tr, it}` con timestamp per la sincronizzazione.
- Audio: stream da YouTube tramite istanze Piped/Invidious (come SimpMusic e simili) con Media3/ExoPlayer in servizio foreground; fallback offline.
- Testo sincronizzato col player, riga attiva evidenziata e scroll automatico.

## Da verificare
- Diritti dei testi (molte colyadky sono tradizionali/pubblico dominio, le traduzioni sono nostre).
- Stabilità e termini d'uso delle istanze Invidious/Piped.
- Schema di traslitterazione: la pronuncia ucraina (г = «h» aspirata, и ≈ «ɪ», ч, щ) va resa con grafia intuitiva per un italiano.
