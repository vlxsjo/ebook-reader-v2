# Lumen Reader — Versione 2.0 (Android Native EPUB & PDF Reader)

Applicazione Android nativa sviluppata in **Kotlin** e **Jetpack Compose**, progettata con un'estetica minimalista, materica, dettagli skeuomorfici discreti (nervatura del dorso, spessore delle pagine) e superfici **glassmorphism**.

## Funzionalità Principali (Versione 2.0)

- **Lettore EPUB Integrato (Readium Kotlin 3.0.0)**:
  - Apertura immediata dei volumi EPUB dalla libreria.
  - Navigazione fluida tra le pagine (scorrimento orizzontale, tocco ai margini, pulsanti pagina precedente/successiva e indice dei capitoli).
  - Regolazione rapida della dimensione del carattere, interlinea, margini e tema direttamente durante la lettura.
  - Salvataggio automatico del `Locator` Readium e ripresa esatta dal punto in cui era stata interrotta la lettura.
- **Lettore PDF Integrato (Android `PdfRenderer`)**:
  - Rendering ad alta definizione delle pagine PDF.
  - Pinch-to-zoom fluido (100%–400%), doppio tocco per ingrandire, pan e controlli rapidi di zoom.
  - Navigazione tra le pagine con scorrimento orizzontale, pulsanti e barra di avanzamento.
  - Salvataggio automatico della pagina corrente e ripresa esatta alla riapertura.
- **Libreria Offline Persistente**:
  - Importazione singola o multipla di file EPUB e PDF copiati nella memoria privata dell'app (`filesDir`), sempre accessibili anche dopo la chiusura dell'app e il riavvio del dispositivo.
  - Aggiornamento automatico della barra e della percentuale di avanzamento su ogni copertina.
  - Pressione prolungata su un volume per visualizzare i dettagli o rimuoverlo dalla libreria.
- **Schermata Impostazioni**:
  - Selezione dei tre temi materici: **Bianco**, **Avorio caldo** e **Notte (nero con testo beige)**.
  - Personalizzazione di dimensione carattere, interlinea e margini di lettura con anteprima tipografica dal vivo.
  - Opzione per mantenere lo schermo attivo durante la lettura.
  - Ordinamento personalizzabile della libreria (letti di recente, aggiunti di recente, titolo, autore, avanzamento).
  - Sezione informativa sull'applicazione (100% offline, nessun account, nessuna pubblicità).

## Come compilare l'APK su GitHub

1. Carica tutti i file contenuti in questo archivio nel tuo repository **GitHub** (mantenendo la struttura delle cartelle, inclusa `.github/workflows/build-apk.yml`).
2. Apri la scheda **Actions** su GitHub: il workflow **Build Android APK** compilerà automaticamente il progetto con `./gradlew assembleDebug`.
3. Scarica l'artefatto **`LumenReader-debug-apk`** e installa `app-debug.apk` sul tuo dispositivo Android.
