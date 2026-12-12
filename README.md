# Liquid Todo

App to-do in stile liquid glass con widget interattivo (Kotlin, Jetpack Compose, Glance).

## Come ottenere l'APK (GitHub)
1. Crea un repository su github.com (anche privato).
2. Carica TUTTO il contenuto di questa cartella, compresa la cartella nascosta `.github`
   (da PC: trascina i file nella pagina "uploading an existing file").
3. Vai nella scheda **Actions** → "Build APK" parte da sola (circa 5-8 minuti).
   Se non parte: Actions → Build APK → Run workflow.
4. A build finita, apri **Releases** (colonna destra del repo) e scarica `app-debug.apk`
   direttamente dal telefono, oppure scaricalo da Actions → Artifacts.
5. Installa l'APK (consenti "installa app sconosciute" per il browser).

Se la build fallisce, copia l'errore dal log (step "Build debug APK") e mandamelo.

## Uso
- Widget: tieni premuto sulla home → Widget → Liquid Todo (Mini, Piccolo, Largo, Lista, Grande).
  Alla creazione si apre la personalizzazione (tema, opacità, angoli, testo, sezioni).
  Tocca una riga del widget per spuntare. Tocca l'intestazione per aprire l'app.
- Promemoria: concedi notifiche e, se richiesto, "sveglie e promemoria" per l'orario preciso.
