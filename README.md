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

## Obiettivi, pasti e saldo
- **Ripartizione per pasto** (Impostazioni): percentuale degli obiettivi giornalieri per colazione, pranzo,
  spuntini e cena. Ogni tipo si può usare più volte al giorno: gli inserimenti dello stesso tipo si sommano.
- **Ricava dal piano alimentare**: carichi il PDF o la foto del piano, l'AI propone obiettivi, ripartizione
  e pasti liberi; si salvano solo dopo averli controllati e confermati.
- **Eccedenza / differenza**: per ogni pasto, ogni giorno e ogni periodo, in kcal e per nutriente
  (arancio = oltre l'obiettivo, verde = sotto).
- **Pasto libero**: interruttore nella scheda del pasto. Le calorie restano registrate, ma il saldo è
  calcolato al netto dei pasti liberi concessi a settimana (predefinito 2); dal terzo in poi contano.
- **Storico**: saldo del periodo, grafico del saldo cumulativo (se torna verso lo zero eccedenze e
  differenze si pareggiano), medie per nutriente e per pasto. Il giorno in corso non entra nel saldo.

## Backup
- **Salva backup completo (.zip)**: pasti + foto. Nel selettore di Android scegli Google Drive o OneDrive.
- **Ripristina**: sostituisce i dati attuali con quelli del backup.
- **Esporta CSV**: una riga per alimento, si apre in Excel o Google Fogli.

## Versioni
- **0.2.2** – Storico: totali del periodo per ogni valore (consumato, obiettivo, differenza, peso dei
  pasti liberi, saldo netto, media), totali per pasto e valori completi per ogni giorno.
- **0.2.1** – spunta "libero" su ogni pasto del Diario, pulsante di modifica, data/ora e nomi degli
  alimenti modificabili.
- **0.2.0** – scelta del pasto in inserimento con quanto resta, obiettivi per pasto, eccedenze e
  differenze ovunque, saldo cumulativo nello storico, pasto libero, analisi del piano alimentare.
- **0.1.1** – lista dei modelli più pulita: prima i Flash più recenti, esclusi quelli non adatti.
- **0.1.0** – prima versione: analisi foto con Gemini, diario giornaliero, storico con grafico,
  obiettivi, backup zip e CSV.

## Prossimi passi possibili
- Valori nutrizionali da banca dati (CREA, Open Food Facts) invece che stimati dall'AI.
- Lettura del codice a barre per i prodotti confezionati.
- Backup automatico su Google Drive.
- Altri fornitori AI (Claude) selezionabili nelle impostazioni.
