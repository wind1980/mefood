# MeFood

App Android personale per tenere traccia di ciò che mangio: fotografo il piatto, l'AI (Gemini)
riconosce gli alimenti e stima porzioni, calorie, proteine, carboidrati, zuccheri, grassi e fibre.
Lo storico resta sul telefono e si salva con un backup su Google Drive o OneDrive.

## Scaricare l'app
Ultima versione: <https://github.com/wind1980/mefood/releases/latest/download/MeFood.apk>

Ogni modifica su `main` viene compilata da GitHub Actions e pubblicata come nuova release.

## Primo avvio
1. Apri **Impostazioni** e incolla la chiave API di Gemini (da <https://aistudio.google.com/apikey>,
   meglio un progetto dedicato a MeFood, separato da Home Assistant).
2. Tocca **Verifica la chiave e scegli il modello** (predefinito: `gemini-flash-latest`).
3. Imposta gli obiettivi giornalieri e salva.

## Come si usa
- **Fotografa** (o scegli dalla galleria, o descrivi a parole): l'analisi parte da sola.
- Correggi i grammi con − / + o scrivendoli: calorie e nutrienti si ricalcolano.
- Puoi aggiungere dettagli per l'AI ("con parmigiano", "porzione piccola") e rianalizzare.
- **Diario**: anello delle calorie, barre di fibre e macronutrienti, pasti del giorno (frecce per gli altri giorni).
- **Storico**: grafico 7 giorni / 30 giorni / 3 mesi / 1 anno e medie dei giorni registrati.

## Backup
- **Salva backup completo (.zip)**: pasti + foto. Nel selettore di Android scegli Google Drive o OneDrive.
- **Ripristina**: sostituisce i dati attuali con quelli del backup.
- **Esporta CSV**: una riga per alimento, si apre in Excel o Google Fogli.

## Versioni
- **0.1.1** – lista dei modelli più pulita: prima i Flash più recenti, esclusi quelli non adatti.
- **0.1.0** – prima versione: analisi foto con Gemini, diario giornaliero, storico con grafico,
  obiettivi, backup zip e CSV.

## Prossimi passi possibili
- Valori nutrizionali da banca dati (CREA, Open Food Facts) invece che stimati dall'AI.
- Lettura del codice a barre per i prodotti confezionati.
- Backup automatico su Google Drive.
- Altri fornitori AI (Claude) selezionabili nelle impostazioni.
