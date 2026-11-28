# MeFood – regole di lavoro

MeFood è l'app Android personale di Edoardo per fotografare i pasti e tracciare calorie, nutrienti e fibre.
L'AI è Gemini tramite API (chiave di Edoardo, piano a pagamento), chiamata direttamente dal telefono: niente server.

Il progetto può essere modificato da più chat e da più PC. L'unico punto comune è questo repository
(`wind1980/mefood`).

## Struttura
- `app/src/main/java/it/edoardo/mefood/`
  - `data/` database Room (`Database.kt`), calcoli nutrizionali, impostazioni, backup zip/CSV
  - `ai/` client Gemini (`Gemini.kt`, REST senza librerie) e gestione foto
  - `ui/` schermate Compose (Diario, Revisione pasto, Storico, Impostazioni) e tema verde/bianco
- Workflow "Compila APK": ogni push su `main` pubblica la release `build-N`,
  link fisso `https://github.com/wind1980/mefood/releases/latest/download/MeFood.apk`.

## Regole
1. Parti sempre dall'ultimo `main` (`git pull`). Esiste una sola versione dell'app: quella su `main`.
2. Per provare se compila senza pubblicare usa un ramo temporaneo e avvia a mano il workflow;
   appena è verde unisci a `main` ed elimina il ramo.
3. `versionCode` in `app/build.gradle.kts` deve sempre crescere.
4. **Database**: prima di cambiare tabelle aumenta `version` in `data/Database.kt` e aggiungi una
   migrazione. Lo storico di Edoardo deve sopravvivere a ogni aggiornamento, per anni.
5. Qui non si può compilare (gli strumenti Android sono bloccati): la verifica è la build di GitHub Actions.
6. Alla fine: commit e push, README aggiornato con le novità. Per modifiche che non toccano l'app
   aggiungi `[skip ci]` al messaggio di commit.
7. Testo dell'app e risposte in italiano. Colori: tonalità di verde e bianco.
