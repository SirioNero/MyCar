# myCar: proposte e cose in sospeso

Aggiornato il 31/12/2026 dal coordinatore delle sessioni (sessione `session_01SncfSpQ8quppMNAiHrhbAf`).
Serve a chi riprende il lavoro: qui c'è quello che è stato proposto e non è ancora deciso o fatto.
Le regole restano quelle di `CLAUDE.md`. Decide l'utente: niente di questo si fa senza il suo sì.

## Dove siamo (31/12/2026, 17:40 ora di Roma)

- Uscita l'ultima: la **v0.8.6-alpha** (30/12, sperimentale). «Latest» su GitHub è ancora la **v0.8.3-beta**.
- In preparazione: la **0.8.7-alpha**, sul ramo `release/v0.8.7-alpha` (agente H, sessione
  `session_01SncfSoWVJPLwskPFy5bX1N`). Dentro: «Permessi senza computer» (da Android 14), le notifiche leggibili durante l'audio, Roger
  senza chip accanto all'orologio, «Tocco di myCar» in Impostazioni > Connessione, Spotify con un account gratuito
  (#49), il numero di serie dell'autoradio tolto dal log, le Novità sull'auto con le sole righe della versione.
  Si pubblica come pre-release quando l'utente dice sì. Il resoconto dell'agente è in `CLAUDE.md` di quel ramo.
- La `v0.8.7-alpha` pubblicata alle 17:05 UTC è rimasta senza APK: il Release non è partito, perché il commit del tag
  aveva «[skip ci]» (la regola è nella «Procedura» di `CLAUDE.md`). Esce come `v0.8.7-alpha2`; la release vuota la
  toglie il coordinatore col sì dell'utente. Nell'app l'aggiornamento salta le release senza APK.
- `main` è indietro (734eac80): la linea delle sperimentali, dalla 0.8.4 alla 0.8.7, non è ancora unita.
  Le versioni nuove partono dall'ultimo ramo `release/*`.

## Da decidere con l'utente

1. **«Mostra sopra altre app» al posto di «Tocco di myCar».** Serve ad aprire lo schermo di myCar sopra il blocco
   senza Accessibilità. L'agente H l'ha visto solo nei sorgenti (Android 16 di AOSP, Android 17 di GrapheneOS), non in
   CI. Basta: vale la regola `BAL_ALLOW_SAW_PERMISSION` quando è il servizio di myCar ad aprire la sua schermata.
   Però da Android 15, per un'app installata da un file, è un'impostazione con restrizioni come Accessibilità: serve lo
   stesso «Consenti impostazioni con restrizioni». Il vantaggio è un permesso più leggero, che non vede lo schermo (su
   #50 un utente ha trovato Accessibilità «a bit scary»). Tocca `LockedAudioAsk.mayOpenOverLock`, `KeptYes.inEffect`,
   una riga in Impostazioni > Connessione, il manifest e lo scatto `locked-audio`. Circa mezza giornata di agente.
   Proposta per dopo la 0.8.7, dopo la prova dell'utente.
2. **Una notifica che scende da sola durante «Permessi senza computer»**, sopra la finestra del Debug wireless. Il
   supervisore UX la dava come facoltativa. Serve un servizio in primo piano nuovo, perché Android congela un'app ferma
   dopo circa 10 secondi. Per una versione dopo.
3. **La versione stabile: decisa.** La stabile è pronta, si pubblica dopo la prova dell'utente: la `v0.8.7-beta`
   esce dallo stesso commit della `v0.8.7-alpha2` (stesso versionCode, tag nuovo), senza «Set as a pre-release». Note
   e Novità valgono anche per chi viene dalla `v0.8.3-beta`; provata come build normale col nome 0.8.7-beta sopra la
   `v0.8.3-beta` (Release check 53003074156, Android 17 e 16) e con lo scatto `update-channel` (53003077207).
   L'unione della linea sperimentale in `main` resta dell'utente.
4. **Il predefinito di «Ricorda la mia scelta».** Ancora aperto. Con i due permessi dati e «Tocco di myCar» acceso,
   «Durante il viaggio» non fa più domande e il segno rosso va via dopo ogni viaggio: da riguardare con l'utente.
5. **La voce in italiano dell'assistente.** I fatti verificati: tra i modelli di myCar solo Parakeet multilingue
   trascrive l'italiano (640 MB sul disco, circa 800-950 MB di memoria; si carica dopo 2 minuti di guida se c'è
   memoria, si scarica 5 minuti dopo l'ultimo comando). Le proposte: Whisper small (circa 450 MB), un messaggio
   «sto caricando», le voci italiane per la sintesi. Consiglio del coordinatore: deciderla dopo la prova della Home.
6. **Impostazioni nuove per l'audio e per l'immagine** (agente G, 30/12), solo se le risposte degli utenti portano lì:
   il livello dell'audio verso l'auto (100 %, −3 dB, −6 dB) per #63; l'immagine a 1280x720 e 30 fps per #55.
7. **myGlass, la porta per la ricerca.** Le sue proposte stanno nelle note di myGlass (`.claude/note/per-mycar.md`)
   e si decidono nel lavoro di myGlass. In più: il ramo `ci/try-mycar-door-languages` di myGlass, da tenere o togliere.

## Per dopo, senza fretta

- Il punto 20 del supervisore UX sulla 0.8.7: il sottotitolo del gruppo Connessione; una riga sul segno di Android
  «debug wireless collegato»; i telefoni Xiaomi.
- «Permessi senza computer» su Android 12 e 13: non va. Su Android 13, nell'emulatore della CI, myCar si accoppia ma
  la sua ricerca non vede la connessione del Debug wireless («0 seen, 0 resolves failed», corsa 52991865883), anche se
  adbd scrive di averla registrata: l'ipotesi della risoluzione occupata non era quella. Quindi nella 0.8.7 il percorso
  c'è solo da Android 14; prima la schermata lo dice in cima e dà i comandi per il computer (vedi «Senza computer» in
  `CLAUDE.md`). Da cercare, se serve: in Android 17 adbd fa registrare la connessione a system_server con NsdManager
  (`AdbdServicesManager`), su Android 13 la registra da sé.
- Una sesta riga nelle Novità per Spotify (#49): l'agente H la offre, non è stata aggiunta.
- Il nome del Wi-Fi dell'auto (SSID) nel log: la release lo scrive in chiaro («<- InfoResponse: ssid="…"», in
  `wireless/WirelessLink.kt`), mentre BSSID e password sono già fuori. Il nome di un adattatore con un suffisso suo può
  indicare quell'auto, e gli SSID finiscono anche nelle mappe delle reti. Proposta dell'agente H: nella release scrivere
  solo se c'è e se è quello atteso (lo stesso di prima, o quello che il telefono vede), il nome solo nella build di
  prova.

## Da provare su un telefono vero

- La 0.8.7: «Permessi senza computer» non è provato su un telefono vero né su GrapheneOS. L'emulatore ha
  `ro.adb.secure=0`, quindi lì adbd forse non controlla la chiave al collegamento.
- La Home con la mappa (dalla 0.8.5): provata solo negli emulatori.
- L'immagine che riparte dopo lo schermo dell'auto (0.8.6, #61): solo i test sulla JVM.

## In attesa di risposte

- GitHub: #55 (VW Caravelle, schermo grigio), #61 (Golf VIII, nero dopo una sosta) e #63 (Tata Harrier, crepitii)
  hanno la risposta del 30/12 e aspettano chi ha aperto la issue. Anche le altre issue aperte hanno una risposta del
  30/12.
- Forum (https://discuss.grapheneos.org/d/43158): al n. 102 il guidatore della Civic 2025 proverà a fare un log.

## Da pubblicare

- Con la 0.8.7-alpha, dopo il sì dell'utente: le risposte su #49 e #50 (le bozze sono sotto, da rileggere col
  resoconto finale dell'agente H), con «_Reviewed by SirioNero_» sopra il piè di pagina.
- Vela: la richiesta per i livelli della mappa sull'auto (il testo è sotto). La pubblica l'utente sul GitHub di Vela,
  se non l'ha già fatto.

## Pulizie proposte (le decide l'utente)

- La pre-release vuota v0.8.3-alpha (0 scaricamenti): toglierla.
- La protezione del ramo `main` (l'avviso di GitHub «Your main branch isn't protected»).
- Archiviare le sessioni vecchie degli agenti.

## Note per chi coordina

- I messaggi agli agenti occupati: il 31/12 cinque messaggi con priorità «next» o «later» non erano persi, sono arrivati
  all'agente H con quasi sei ore di ritardo (mandati fra le 11:55 e le 14:40 UTC, letti alle 17:30), anche se lo
  strumento rispondeva «delivered». Con «now» sono arrivati in pochi minuti. Per le cose che contano: «now», e una riga
  di conferma.
- Gli allegati delle issue (i log) dalle sessioni cloud danno 403: li scarica l'utente e li allega in chat. I log degli
  utenti non entrano nel repository né nei log di Actions.

## Le bozze

### #49, Spotify con un account gratuito (bozza dell'agente H, 31/12)

> Thanks for the log, and for checking that the Spotify app wasn't running: the log agrees, nothing played anywhere
> else.
>
> What it shows: Spotify's page takes the Play but never creates its player. There's no audio on the page at all, no
> error from a player, and no "Listening on…".
>
> One thing stands out. myCar's page tells Spotify it's a computer's browser in its user agent, but its client hints
> (the other place a page reads what browser it's in) still said a phone: "mobile", "Android". So Spotify may have
> treated the page as a phone's, and there a free account may not play in the page. Vanadium's "Desktop site" says a
> computer in both, and it plays.
>
> In 0.8.7-alpha the car's page says a computer in both (Spotify's sign-in on the phone stays as it is). It's our best
> guess, not a sure fix: we haven't been able to try a free account. When 0.8.7-alpha is out, could you try it? If
> Play still doesn't play, the log of that drive would show the next step (Settings > Help and tools > Live logs >
> "Save as file").

### #50, il segno rosso e le notifiche (bozza dell'agente H, 31/12)

> Thanks for trying both, and for saying exactly what bothered you.
>
> What you saw is Android's own: it shows the red sign of a shared screen for as long as an app captures the phone's
> sound, and on Android 17 any sign next to the clock also hides every other notification's icon from the status bar.
> No app can remove or change that sign, myCar included. We looked through Android's code for a setting, or for a
> command a computer could run, and there isn't one.
>
> What changes in 0.8.7-alpha:
> - **"myCar touch, in Accessibility" is now in Settings > Connection on the phone**, with a line on what it's for.
>   Turn it on and give the permission that stops Android's question (PROJECT_MEDIA, given once). Then every drive
>   gets Android's yes over the lock screen with no tap, so myCar keeps the yes only around the drive (10 minutes after
>   it, for a dropped Wi-Fi), and the red sign goes away with it. "Remember my choice" now says when turning it on
>   would do that.
> - **The two permissions, given once, without a computer** (from Android 14): Settings > Connection > "Permissions
>   without a computer".
>   - First myCar explains what each command does and what the risks are.
>   - Then you turn on Android's Wireless debugging, open "Pair device with pairing code" and type its six digits in
>     myCar's notification.
>   - myCar runs only those two commands, on the phone itself, and shows what Android answered.
>   - Then it tells you to forget myCar under "Paired devices" and to turn Wireless debugging off.
>   - "Take them back" undoes both the same way.
> - **Notifications keep their text during the car's audio** with the second permission (WRITE_SECURE_SETTINGS).
>   Until now that didn't work: myCar switched Android's protection off a moment too late, and Android hid the text
>   anyway.
> - **The drive's notification no longer asks to be shown next to the clock.** That chip hid the other icons too.
>   It's now an ordinary ongoing notification, with the Roger icon.
>
> The red sign itself still shows while the sound goes through myCar.
>
> [link to the 0.8.7-alpha release]

### Vela: i livelli della mappa sull'auto (testo pronto, lo pubblica l'utente)

Titolo: **Car screen: show the phone's map layers (Satellite, Terrain, Transit lines, Bike share)**

What you want:

> The map on the car screen should show the layers that are on in the phone's Layers panel, the way it already follows
> the map look and Traffic.
>
> Today Satellite, Terrain, Transit lines and Bike share stay on the phone. With one of them on, the car map comes up
> without it, and Traffic is the only layer the car's Settings can switch.
>
> The request is one thing: the car map starts with the layers that are on on the phone. ROADMAP.md already lists "The
> car's layers follow the phone's switches while connected (#749)". This is a different thing: which layers the car
> map reads at all.
>
> Google Maps added a satellite view switch to its Android Auto settings in 2018.
>
> Seen on myCar's car screen (myCar is a fork of Gearslip; I am its developer). The car map and its Settings screen
> are Vela's own, so the host should not matter.
>
> If you would rather take a pull request for this, say so and I will send one.

Why it matters:

> I set up my map on the phone, with the layers I want. When the phone connects to the car, the map on the dashboard
> comes up without them, and nothing on the car screen brings them back. The car screen is the one I look at while
> driving, so the choice is lost exactly where I need it.

Keyless reality check:

> No new data. These are layers the phone map already draws, from the sources it already uses. No account, key or
> server is needed.

Il modulo si apre da https://github.com/PimpinPumpkin/Vela/issues/new?template=feature_request.yml
