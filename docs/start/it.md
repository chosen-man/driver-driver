# Driver Driver per Android

[English](en.md) · [Español](es.md) · [Português (Brasil)](pt-BR.md) · [Français](fr.md) · [Deutsch](de.md) · **Italiano** · [日本語](ja.md) · [简体中文](zh-Hans.md) · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

Trova i driver grafici per il tuo emulatore, segui gli autori su GitHub e annota quale versione funziona con ogni gioco.

**[Scarica l’ultimo APK](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.3](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.3)

> I menu della versione 0.9.3 sono in inglese. L’APK installa Driver Driver. Il file ZIP o ADPKG è quello da selezionare nell’emulatore.

## Serve un altro driver?

Se la grafica è a posto e il gioco è fluido, tieni il driver di sistema. Se mancano texture o il gioco si chiude da solo, un altro driver potrebbe aiutare. Verifica prima che l’emulatore permetta di importare driver. Turnip è per alcune GPU Qualcomm Adreno. Se hai una Mali, evita i pacchetti Adreno.

## Fai una prova con un gioco

1. Su GitHub, nella sezione **Assets**, installa il file **.apk**. L’app richiede almeno Android 8. Alcuni driver richiedono una versione più recente. Non servono il root o un account GitHub.
2. Scegli **Simple** se è il tuo primo driver o **Advanced** per confrontare le versioni. La guida ti fa usare i comandi dell’app. Puoi interromperla in qualsiasi momento con **Skip**.

<img src="../screenshots/guide/modes.png" alt="Scegli Simple o Advanced" width="640">

3. Tocca **Choose a folder**. Nel selettore di file di Android, crea una cartella chiamata **Drivers** in Documenti. Aprila e conferma con **Usa questa cartella** e **Consenti**.
4. Controlla la GPU e leggi le note dell’autore. Se hai dubbi, tieni il driver di sistema. Altrimenti scarica un solo ZIP o ADPKG senza estrarlo.

<img src="../screenshots/guide/simple-start.png" alt="Scegli la cartella dove salvare i driver" width="640">

## Prova un driver e, se serve, torna al precedente

Dopo il download, tocca **Show install steps**. In modalità avanzata apri **My drivers → Install guide**. Prendi nota del driver attuale. Nelle impostazioni grafiche del gioco all’interno dell’emulatore cerca **Driver GPU** o **Driver manager**. Importa e seleziona il file, riavvia il gioco e prova la stessa scena.

<img src="../screenshots/guide/install.png" alt="Controlla cartella e nome del file prima di aprire l’emulatore" width="640">

Se il risultato peggiora, chiudi il gioco, scegli **Sistema**, **Predefinito** o l’ultimo driver funzionante e riapri il gioco. Il driver di Android rimane invariato.

<img src="../screenshots/guide/switch-back.png" alt="Torna all’ultimo driver funzionante" width="640">

## Segui un autore

In modalità **Advanced**, completa la guida o tocca **Skip**. Vai su **Drivers → Creators → Add own** e tocca **Continue** se compare. Incolla il link al repository pubblico su GitHub o scrivi `autore/repository`, poi tocca **Add source**. Cerca i driver in **Releases**. Evita gli archivi del codice sorgente generati da GitHub.

**[Segnala un problema](https://github.com/chosen-man/driver-driver/issues/new)** · Indica GPU, versione di Android, emulatore, gioco e nome del file. Non includere codici, dati personali o file privati.
