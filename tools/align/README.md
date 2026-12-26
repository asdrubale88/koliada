# Tempi delle parole ricavati dall'audio

Questi programmi trovano, nella registrazione di ogni canto, il momento in cui comincia ogni parola. Non servono all'app: servono a chi aggiunge un canto o cambia il video predefinito.

1. `emissions.py` separa la voce dagli strumenti (Demucs) e la fa ascoltare a tre modelli: l'allineatore multilingue di Meta (MMS) e due riconoscitori ucraini. Per ogni 20 ms ne esce la probabilità di ogni lettera.
2. `align.py` cerca il percorso migliore del testo dentro quelle probabilità. L'ordine delle righe (ripetizioni e ritornelli) lo trova dal suono.
3. `presets.py` prende per ogni parola il valore di mezzo fra i tre modelli, stampa i `presetMarks` per `Songs.kt` e dice dove i modelli non concordano.

```sh
pip install torch torchaudio transformers demucs numpy
python test_align.py                              # prova senza modelli
python emissions.py CARTELLA audio/<videoId>.webm  # circa 4 minuti a canto su 4 processori
python presets.py CARTELLA shchedryk
```

L'audio non va messo nel repo.

## Quanto sono precisi (24 dicembre 2026)

Parole su cui i modelli concordano entro 100 ms:

| Canto | almeno due modelli | tutti e tre |
|---|---|---|
| Щедрик | 100% | 99% |
| Небо і земля | 100% | 98% |
| Ой хто, хто Миколая любить | 100% | 96% |
| Во Вифлеємі нині новина | 100% | 96% |
| Свят Бог народився | 100% | 95% |
| Бог предвічний народився | 99% | 94% |
| Нова радість стала | 100% | 93% |
| Нічка та ясная | 100% | 90% |
| Бог ся рождає | 99% | 87% |
| В неділю рано (26 dicembre) | 97% | 78% |

L'accordo non basta a dire che il tempo è giusto, perciò c'è un secondo controllo: nei 54 punti in cui la voce riparte dopo un silenzio, i modelli segnano la parola in media 80 ms dopo l'attacco. Questo ritardo è già tolto dai tempi; quello che resta è di solito entro 100 ms.

«Добрий вечір тобі» conserva i tempi segnati a mano dall'autore dell'app: i modelli trovano le stesse righe nello stesso ordine.
