# The Home with a map: its news, kept apart

The texts for the version that takes the phone's new Home (branch `feature/home-map`). Which version
that is isn't decided: nothing here is wired in. When it is, the first part goes into
`.github/release-notes.md`, and the lines of each language become that version's
`changelog_<versionCode>` in `res/values*/strings_changelog.xml` (the pirate ones in `values-<language>-rXP`).

## For the release notes

## The Home, with a map
- The phone's Home now has a map behind it and a bar on top to look up a place. Pick one and tap "Take me here": it waits on the Home until the car connects, then your map app for the car (Vela Maps, OsmAnd…) opens on the route to it. With a car already connected it goes there at once. The X takes a waiting place away.
- The route starts when you start it on the car's screen, not before: the countdown that starts a route asked for in the car is held for a place that came from the phone. myCar is still no navigator: the route and the guidance are your map app's.
- At the bottom, where a thumb reaches, a round button with myCar's mark tells the state at a glance (a ring of dots: no car; an arc going round: connecting; a full ring with the mark in its colours: connected; a red ring: that start didn't make it) and a tap on it connects wirelessly. Under it the state in words, Disconnect (which asks first), and What's new, How to connect, Settings. What needs you now (a certificate to get, a step left to do, Android's question for the audio) shows as cards over the map.
- **Search nearby, if you say so.** At your first search with the map showing somewhere, the Home asks once, before anything is sent: may the area the map shows go with your words, so that places near it come higher in the list? "Search nearby" or "Only the words", and the search you pressed goes on with your answer. What goes is the middle of the map rounded to a tenth of a degree, about 10 km; the phone's exact position never does (with the map opened around you, the area that goes is your own area). Without it the search service knows nothing of where you are, and "pharmacy" finds pharmacies anywhere. Settings > General > Home > "Search near the map" changes the answer. With the map off, or showing more than a region, there is no area to send and nobody is asked.
- **The last five places.** The places you sent on their way with "Take me here" are offered under the search bar while nothing is typed, the newest first: a tap and the place is back, and nobody is asked. "Clear" empties the list. They are kept on this phone alone: myCar is out of Android's cloud backup, and these places, the one that waits for the drive and the map's own store of tiles are also left out of Android's copy to another phone. The logs say how many are kept, never which.
- **What is downloaded, from whom, and how to turn it off.** The map is on from the start. While the Home shows, the phone downloads the map from OpenFreeMap (tiles.openfreemap.org): the part you look at and, as the Home opens, the part around you if myCar already has the Location permission. OpenFreeMap, and the network that serves it, so see which part of the map that is, not the exact spot you're at. Nothing is downloaded with the Home out of sight. To turn it off: Settings > General > Home > "Map on the Home"; nothing of the map is downloaded then, and the search still works. The words of a search go to Photon's public server (photon.komoot.io, run by komoot) only when you press Search, with myCar's language and, if you chose "Search nearby", the area the map shows, rounded to about 10 km. The phone's exact position is never sent, and distances are worked out on the phone. Places come named in myCar's language where Photon has it (English, German, French) and by their own names, the ones on the signs, in the others. Neither the words, nor the places, nor the area, nor where you are go into myCar's logs.
- Settings > General > Home has the three of them: "Map on the Home", "Place search" (to point the search at a Photon server of your own) and "Search near the map".
- A new library draws the map: MapLibre Native (BSD 2-Clause), no Google services. The app grows by about 14 MB (the release APK goes from 38.0 to 51.8 MB). The map's styles are OpenFreeMap's own ("dark" and "positron"), downloaded as they are; myCar gives them its colours on the phone (streets that show, blue water, green parks).
- If the map ever took myCar down twice in a row as it started (it is drawn by native code on the phone's graphics driver), it is left off and the Home says so, with "Try again": nobody is locked out of the app by a map.
- Not tried: on a real phone, in a car, on GrapheneOS, with a map app other than Vela Maps, on a phone that can't draw the map (no Vulkan: there the Home stays as with the map off, and Settings says why).

## For "What's new", language by language

Four lines. The two that say what leaves the phone are plain in the pirate talk too; only the names of its menus change there.

### English
- The phone\'s Home has a map and a search bar: look up a place and tap \"Take me here\". It waits there until the car connects, then your map app opens on the route to it. The route starts when you start it on the car\'s screen, not before.
- At the bottom of the Home, a round button with myCar\'s mark tells the state at a glance, and a tap on it connects wirelessly. What\'s new, How to connect and Settings are under it.
- At your first search the Home asks once whether the area the map shows, rounded to about 10 km, may go with your words, so that places near it come higher in the list: \"Search nearby\" or \"Only the words\". The last five places you chose are offered under the search bar, kept on this phone alone, with \"Clear\".
- The map is downloaded from OpenFreeMap while the Home shows, so OpenFreeMap sees which part of it you look at: as the Home opens, the part around you. Settings &gt; General &gt; Home &gt; \"Map on the Home\" turns it off. The words of a search go to Photon\'s public server only when you press Search; the phone\'s exact position is never sent.

### English, pirate (`values-en-rXP`)
- The phone\'s Home has a chart and a spyglass bar: look up a port and tap \"Set course here\". It waits there until ye board the ship, then yer chart app opens on the course to it. The course starts when ye start it on the ship\'s screen, not a moment before.
- At the bottom of the Home, a round button with myCar\'s mark tells how things stand at a glance, and a tap on it boards wirelessly. Plunder, How to connect and Rigging lie under it.
- At your first search the Home asks once whether the area the map shows, rounded to about 10 km, may go with your words, so that places near it come higher in the list: \"Search nearby\" or \"Only the words\". The last five places you chose are offered under the search bar, kept on this phone alone, with \"Clear\".
- The map is downloaded from OpenFreeMap while the Home shows, so OpenFreeMap sees which part of it you look at: as the Home opens, the part around you. Rigging &gt; All hands &gt; Home &gt; \"Map on the Home\" turns it off. The words of a search go to Photon\'s public server only when you press Search; the phone\'s exact position is never sent.

### Italiano (`values-it`)
- La Home del telefono ha una mappa e una barra di ricerca: cerca un posto e tocca «Portami qui». Resta lì finché l\'auto non si collega, poi la tua app di mappe si apre sul percorso per arrivarci. Il percorso parte quando lo avvii tu sullo schermo dell\'auto, non prima.
- In fondo alla Home un tasto rotondo col segno di myCar dice lo stato a colpo d\'occhio, e un tocco collega senza fili. Sotto ci sono Novità, Come collegarsi e Impostazioni.
- Alla prima ricerca la Home chiede una volta sola se, insieme alle parole, può andare la zona che la mappa mostra, arrotondata a circa 10 km, così i posti vicini salgono nell\'elenco: «Cerca vicino» o «Solo le parole». Gli ultimi cinque posti scelti stanno sotto la barra di ricerca, tenuti solo su questo telefono, con «Cancella».
- La mappa si scarica da OpenFreeMap mentre la Home è in vista: OpenFreeMap vede così quale parte ne guardi e, all\'apertura, la zona intorno a te. Si spegne da Impostazioni &gt; Generali &gt; Home &gt; «Mappa nella Home». Le parole di una ricerca vanno al server pubblico di Photon solo quando premi Cerca; la posizione precisa del telefono non viene mai mandata.

### Italiano, piratesco (`values-it-rXP`)
- La Home del telefono ha una carta nautica e una barra da cannocchiale: cerca un approdo e tocca «Fai rotta qui». Resta lì finché non abbordi la nave, poi la tua app di mappe si apre sulla rotta per arrivarci. La rotta parte quando la avvii tu a bordo, non un attimo prima.
- In fondo alla Home un tasto rotondo col segno di myCar dice come butta a colpo d\'occhio, e un tocco abborda senza fili. Sotto ci sono Bottino, Come collegarsi e Timone.
- Alla prima ricerca la Home chiede una volta sola se, insieme alle parole, può andare la zona che la mappa mostra, arrotondata a circa 10 km, così i posti vicini salgono nell\'elenco: «Cerca vicino» o «Solo le parole». Gli ultimi cinque posti scelti stanno sotto la barra di ricerca, tenuti solo su questo telefono, con «Cancella».
- La mappa si scarica da OpenFreeMap mentre la Home è in vista: OpenFreeMap vede così quale parte ne guardi e, all\'apertura, la zona intorno a te. Si spegne da Timone &gt; In coperta &gt; Home &gt; «Mappa nella Home». Le parole di una ricerca vanno al server pubblico di Photon solo quando premi Cerca; la posizione precisa del telefono non viene mai mandata.

### Español (`values-es`)
- La pantalla de inicio del teléfono tiene un mapa y una barra de búsqueda: busca un lugar y toca «Llévame aquí». Se queda ahí hasta que el coche se conecta, y entonces tu app de mapas se abre con la ruta hasta él. La ruta empieza cuando la inicias tú en la pantalla del coche, no antes.
- Abajo, un botón redondo con el símbolo de myCar muestra el estado de un vistazo, y al tocarlo conecta sin cable. Debajo están Novedades, Cómo conectar y Ajustes.
- En tu primera búsqueda, Inicio pregunta una sola vez si, junto con las palabras, puede enviarse la zona que muestra el mapa, redondeada a unos 10 km, para que los lugares cercanos suban en la lista: «Buscar cerca» o «Solo las palabras». Los últimos cinco lugares que elegiste aparecen bajo la barra de búsqueda, guardados solo en este teléfono, con «Borrar».
- El mapa se descarga de OpenFreeMap mientras se ve Inicio: así OpenFreeMap ve qué parte miras y, al abrirse, la zona que te rodea. Se apaga en Ajustes &gt; General &gt; Inicio &gt; «Mapa en Inicio». Las palabras de una búsqueda van al servidor público de Photon solo cuando pulsas Buscar; la posición exacta del teléfono no se envía nunca.

### Español, pirata (`values-es-rXP`)
- La pantalla de inicio del teléfono tiene una carta de marear y una barra de catalejo: busca un puerto y toca «Pon rumbo aquí». Se queda ahí hasta que abordas el navío, y entonces tu app de mapas se abre con el rumbo hasta él. El rumbo empieza cuando lo inicias tú a bordo, ni un instante antes.
- Abajo, un botón redondo con el símbolo de myCar muestra cómo anda todo de un vistazo, y al tocarlo aborda sin cable. Debajo están Botín, Cómo conectar y Aparejos.
- En tu primera búsqueda, Inicio pregunta una sola vez si, junto con las palabras, puede enviarse la zona que muestra el mapa, redondeada a unos 10 km, para que los lugares cercanos suban en la lista: «Buscar cerca» o «Solo las palabras». Los últimos cinco lugares que elegiste aparecen bajo la barra de búsqueda, guardados solo en este teléfono, con «Borrar».
- El mapa se descarga de OpenFreeMap mientras se ve Inicio: así OpenFreeMap ve qué parte miras y, al abrirse, la zona que te rodea. Se apaga en Aparejos &gt; Camarote &gt; Inicio &gt; «Mapa en Inicio». Las palabras de una búsqueda van al servidor público de Photon solo cuando pulsas Buscar; la posición exacta del teléfono no se envía nunca.

### Deutsch (`values-de`)
- Die Startseite auf dem Handy hat jetzt eine Karte und eine Suchleiste: Such einen Ort und tippe auf „Bring mich hin“. Er wartet dort, bis das Auto verbunden ist, dann öffnet sich deine Karten-App mit der Route dorthin. Die Route startet erst, wenn du sie auf dem Bildschirm des Autos startest.
- Unten auf der Startseite zeigt ein runder Knopf mit dem myCar-Zeichen den Zustand auf einen Blick, und ein Tipp darauf verbindet kabellos. Darunter liegen Neuigkeiten, Verbinden und Einstellungen.
- Bei deiner ersten Suche fragt die Startseite einmal, ob mit den Wörtern auch der Kartenausschnitt mitgehen darf, auf etwa 10 km gerundet, damit Orte in der Nähe weiter oben stehen: „In der Nähe suchen“ oder „Nur die Wörter“. Die letzten fünf Orte, die du gewählt hast, stehen unter der Suchleiste, nur auf diesem Handy gespeichert, mit „Löschen“.
- Die Karte wird von OpenFreeMap geladen, solange die Startseite zu sehen ist: OpenFreeMap sieht so, welchen Ausschnitt du ansiehst, beim Öffnen den um dich herum. Ausschalten: Einstellungen &gt; Allgemein &gt; Startseite &gt; „Karte auf der Startseite“. Die Wörter einer Suche gehen nur dann an den öffentlichen Server von Photon, wenn du auf Suchen tippst; der genaue Standort des Handys wird nie gesendet.

### Deutsch, Piratensprache (`values-de-rXP`)
- Die Startseite auf dem Handy hat jetzt eine Seekarte und eine Fernrohr-Leiste: Such einen Hafen und tippe auf „Kurs hierhin“. Er wartet dort, bis du das Schiff enterst, dann öffnet sich deine Karten-App mit dem Kurs dorthin. Der Kurs startet erst, wenn du ihn an Bord startest, keinen Augenblick früher.
- Unten auf der Startseite zeigt ein runder Knopf mit dem myCar-Zeichen auf einen Blick, wie der Wind steht, und ein Tipp darauf entert kabellos. Darunter liegen Beute, Verbinden und Takelage.
- Bei deiner ersten Suche fragt die Startseite einmal, ob mit den Wörtern auch der Kartenausschnitt mitgehen darf, auf etwa 10 km gerundet, damit Orte in der Nähe weiter oben stehen: „In der Nähe suchen“ oder „Nur die Wörter“. Die letzten fünf Orte, die du gewählt hast, stehen unter der Suchleiste, nur auf diesem Handy gespeichert, mit „Löschen“.
- Die Karte wird von OpenFreeMap geladen, solange die Startseite zu sehen ist: OpenFreeMap sieht so, welchen Ausschnitt du ansiehst, beim Öffnen den um dich herum. Ausschalten: Takelage &gt; Hauptdeck &gt; Startseite &gt; „Karte auf der Startseite“. Die Wörter einer Suche gehen nur dann an den öffentlichen Server von Photon, wenn du auf Suchen tippst; der genaue Standort des Handys wird nie gesendet.

### Français (`values-fr`)
- L\'accueil du téléphone a maintenant une carte et une barre de recherche : cherchez un lieu et touchez « Emmenez-moi ici ». Il attend là jusqu\'à la connexion de la voiture, puis votre application de cartes s\'ouvre sur l\'itinéraire pour y aller. L\'itinéraire démarre quand vous le lancez sur l\'écran de la voiture, pas avant.
- En bas de l\'accueil, un bouton rond avec le symbole de myCar indique l\'état d\'un coup d\'œil, et un appui connecte sans fil. Dessous se trouvent Nouveautés, Se connecter et Paramètres.
- À votre première recherche, l\'accueil demande une seule fois si la zone affichée par la carte, arrondie à environ 10 km, peut partir avec vos mots, pour que les lieux proches remontent dans la liste : « Chercher à proximité » ou « Les mots seulement ». Les cinq derniers lieux choisis sont proposés sous la barre de recherche, conservés sur ce téléphone seulement, avec « Effacer ».
- La carte est téléchargée depuis OpenFreeMap tant que l\'accueil est affiché : OpenFreeMap voit ainsi quelle partie vous regardez et, à l\'ouverture, la zone autour de vous. Pour la désactiver : Paramètres &gt; Général &gt; Accueil &gt; « Carte sur l’Accueil ». Les mots d\'une recherche partent vers le serveur public de Photon seulement quand vous appuyez sur Rechercher ; la position exacte du téléphone n\'est jamais envoyée.

### Français, pirate (`values-fr-rXP`)
- L\'accueil du téléphone a maintenant une carte marine et une barre à longue-vue : cherchez un port et touchez « Cap sur ici ». Il attend là jusqu\'à l\'abordage du navire, puis votre application de cartes s\'ouvre sur le cap pour y aller. Le cap démarre quand vous le lancez à bord, pas un instant avant.
- En bas de l\'accueil, un bouton rond avec le symbole de myCar indique d\'un coup d\'œil d\'où vient le vent, et un appui aborde sans fil. Dessous se trouvent Butin, Se connecter et Timonerie.
- À votre première recherche, l\'accueil demande une seule fois si la zone affichée par la carte, arrondie à environ 10 km, peut partir avec vos mots, pour que les lieux proches remontent dans la liste : « Chercher à proximité » ou « Les mots seulement ». Les cinq derniers lieux choisis sont proposés sous la barre de recherche, conservés sur ce téléphone seulement, avec « Effacer ».
- La carte est téléchargée depuis OpenFreeMap tant que l\'accueil est affiché : OpenFreeMap voit ainsi quelle partie vous regardez et, à l\'ouverture, la zone autour de vous. Pour la désactiver : Timonerie &gt; Cabine &gt; Accueil &gt; « Carte sur l’Accueil ». Les mots d\'une recherche partent vers le serveur public de Photon seulement quand vous appuyez sur Rechercher ; la position exacte du téléphone n\'est jamais envoyée.

### Português (`values-pt`)
- A tela inicial do telefone agora tem um mapa e uma barra de busca: procure um lugar e toque em “Leve-me até aqui”. Ele fica ali até o carro se conectar, e então o seu app de mapas abre na rota até lá. A rota começa quando você a inicia na tela do carro, não antes.
- Na parte de baixo, um botão redondo com o símbolo do myCar mostra o estado num relance, e um toque conecta sem fio. Abaixo dele ficam Novidades, Como conectar e Configurações.
- Na sua primeira busca, a tela inicial pergunta uma única vez se a área que o mapa mostra, arredondada para cerca de 10 km, pode ir junto com as palavras, para que os lugares próximos subam na lista: “Buscar por perto” ou “Só as palavras”. Os últimos cinco lugares escolhidos aparecem sob a barra de busca, guardados só neste telefone, com “Limpar”.
- O mapa é baixado do OpenFreeMap enquanto a tela inicial está à vista: assim o OpenFreeMap vê qual parte você olha e, ao abrir, a área ao seu redor. Para desligar: Configurações &gt; Geral &gt; Tela inicial &gt; “Mapa na tela inicial”. As palavras de uma busca vão para o servidor público do Photon só quando você toca em Buscar; a posição exata do telefone nunca é enviada.

### Português, pirata (`values-pt-rXP`)
- A tela inicial do telefone agora tem uma carta náutica e uma barra de luneta: procure um porto e toque em “Rumo para cá”. Ele fica ali até você abordar o navio, e então o seu app de mapas abre no rumo até lá. O rumo começa quando você o inicia a bordo, nem um instante antes.
- Na parte de baixo, um botão redondo com o símbolo do myCar mostra num relance como sopra o vento, e um toque aborda sem fio. Abaixo dele ficam Butim, Como conectar e Leme.
- Na sua primeira busca, a tela inicial pergunta uma única vez se a área que o mapa mostra, arredondada para cerca de 10 km, pode ir junto com as palavras, para que os lugares próximos subam na lista: “Buscar por perto” ou “Só as palavras”. Os últimos cinco lugares escolhidos aparecem sob a barra de busca, guardados só neste telefone, com “Limpar”.
- O mapa é baixado do OpenFreeMap enquanto a tela inicial está à vista: assim o OpenFreeMap vê qual parte você olha e, ao abrir, a área ao seu redor. Para desligar: Leme &gt; Camarote &gt; Tela inicial &gt; “Mapa na tela inicial”. As palavras de uma busca vão para o servidor público do Photon só quando você toca em Buscar; a posição exata do telefone nunca é enviada.

### Ελληνικά (`values-el`)
- Η Αρχική του τηλεφώνου έχει πλέον χάρτη και γραμμή αναζήτησης: αναζητήστε ένα μέρος και πατήστε «Πηγαίνετέ με εδώ». Περιμένει εκεί μέχρι να συνδεθεί το αυτοκίνητο, και τότε η εφαρμογή χαρτών σας ανοίγει στη διαδρομή προς αυτό. Η διαδρομή ξεκινά όταν την ξεκινήσετε εσείς στην οθόνη του αυτοκινήτου, όχι νωρίτερα.
- Στο κάτω μέρος της Αρχικής, ένα στρογγυλό κουμπί με το σήμα του myCar δείχνει την κατάσταση με μια ματιά, και με ένα πάτημα συνδέει ασύρματα. Από κάτω βρίσκονται τα Τι νέο υπάρχει, Σύνδεση και Ρυθμίσεις.
- Στην πρώτη σας αναζήτηση η Αρχική ρωτά μία φορά αν μαζί με τις λέξεις μπορεί να σταλεί και η περιοχή που δείχνει ο χάρτης, στρογγυλεμένη στα 10 χλμ. περίπου, ώστε τα κοντινά μέρη να ανεβαίνουν στη λίστα: «Αναζήτηση κοντά» ή «Μόνο οι λέξεις». Τα πέντε τελευταία μέρη που επιλέξατε εμφανίζονται κάτω από τη γραμμή αναζήτησης, αποθηκευμένα μόνο σε αυτό το τηλέφωνο, με «Διαγραφή».
- Ο χάρτης κατεβαίνει από το OpenFreeMap όσο φαίνεται η Αρχική: έτσι το OpenFreeMap βλέπει ποιο τμήμα του κοιτάτε και, στο άνοιγμα, την περιοχή γύρω σας. Για να τον σβήσετε: Ρυθμίσεις &gt; Γενικά &gt; Αρχική &gt; «Χάρτης στην Αρχική». Οι λέξεις μιας αναζήτησης πηγαίνουν στον δημόσιο διακομιστή του Photon μόνο όταν πατήσετε Αναζήτηση· η ακριβής θέση του τηλεφώνου δεν στέλνεται ποτέ.

### Ελληνικά, πειρατικά (`values-el-rXP`)
- Η Αρχική του τηλεφώνου έχει πλέον ναυτικό χάρτη και γραμμή για το κιάλι: αναζητήστε ένα λιμάνι και πατήστε «Ρότα για εδώ». Περιμένει εκεί μέχρι να κάνετε ρεσάλτο στο καράβι, και τότε η εφαρμογή χαρτών σας ανοίγει στη ρότα προς αυτό. Η ρότα ξεκινά όταν την ξεκινήσετε εσείς πάνω στο καράβι, ούτε στιγμή νωρίτερα.
- Στο κάτω μέρος της Αρχικής, ένα στρογγυλό κουμπί με το σήμα του myCar δείχνει με μια ματιά πώς φυσάει ο άνεμος, και με ένα πάτημα κάνει ρεσάλτο ασύρματα. Από κάτω βρίσκονται τα Λάφυρα, Σύνδεση και Ξάρτια.
- Στην πρώτη σας αναζήτηση η Αρχική ρωτά μία φορά αν μαζί με τις λέξεις μπορεί να σταλεί και η περιοχή που δείχνει ο χάρτης, στρογγυλεμένη στα 10 χλμ. περίπου, ώστε τα κοντινά μέρη να ανεβαίνουν στη λίστα: «Αναζήτηση κοντά» ή «Μόνο οι λέξεις». Τα πέντε τελευταία μέρη που επιλέξατε εμφανίζονται κάτω από τη γραμμή αναζήτησης, αποθηκευμένα μόνο σε αυτό το τηλέφωνο, με «Διαγραφή».
- Ο χάρτης κατεβαίνει από το OpenFreeMap όσο φαίνεται η Αρχική: έτσι το OpenFreeMap βλέπει ποιο τμήμα του κοιτάτε και, στο άνοιγμα, την περιοχή γύρω σας. Για να τον σβήσετε: Ξάρτια &gt; Κατάστρωμα &gt; Αρχική &gt; «Χάρτης στην Αρχική». Οι λέξεις μιας αναζήτησης πηγαίνουν στον δημόσιο διακομιστή του Photon μόνο όταν πατήσετε Αναζήτηση· η ακριβής θέση του τηλεφώνου δεν στέλνεται ποτέ.

### Русский (`values-ru`)
- На главном экране телефона теперь есть карта и строка поиска: найдите место и нажмите «Отвезите меня сюда». Оно ждёт там, пока не подключится автомобиль, и тогда ваше приложение с картами откроется на маршруте к нему. Маршрут начнётся, когда вы сами запустите его на экране автомобиля, не раньше.
- Внизу главного экрана круглая кнопка со знаком myCar сразу показывает состояние, а нажатие на неё подключает без проводов. Под ней находятся «Что нового», «Подключение» и «Настройки».
- При первом поиске главный экран один раз спросит, можно ли вместе со словами отправить область, которую показывает карта, округлённую примерно до 10 км, чтобы ближайшие места были выше в списке: «Искать рядом» или «Только слова». Пять последних выбранных мест показываются под строкой поиска, хранятся только на этом телефоне, и их можно убрать кнопкой «Очистить».
- Карта загружается с OpenFreeMap, пока открыт главный экран: так OpenFreeMap видит, какую её часть вы смотрите, а при открытии и область вокруг вас. Чтобы отключить её: «Настройки &gt; Общие &gt; Главный экран &gt; Карта на главном экране». Слова поиска уходят на общедоступный сервер Photon только при нажатии «Найти»; точное местоположение телефона не отправляется никогда.

### Русский, по-пиратски (`values-ru-rXP`)
- На главном экране телефона теперь есть морская карта и строка для подзорной трубы: найдите гавань и нажмите «Курс сюда». Она ждёт там, пока вы не возьмёте корабль на абордаж, и тогда ваше приложение с картами откроется на курсе к ней. Курс начнётся, когда вы сами запустите его на борту, ни мгновением раньше.
- Внизу главного экрана круглая кнопка со знаком myCar сразу показывает, куда дует ветер, а нажатие на неё берёт на абордаж без кабеля. Под ней находятся «Добыча», «Подключение» и «Такелаж».
- При первом поиске главный экран один раз спросит, можно ли вместе со словами отправить область, которую показывает карта, округлённую примерно до 10 км, чтобы ближайшие места были выше в списке: «Искать рядом» или «Только слова». Пять последних выбранных мест показываются под строкой поиска, хранятся только на этом телефоне, и их можно убрать кнопкой «Очистить».
- Карта загружается с OpenFreeMap, пока открыт главный экран: так OpenFreeMap видит, какую её часть вы смотрите, а при открытии и область вокруг вас. Чтобы отключить её: «Такелаж &gt; Кубрик &gt; Главный экран &gt; Карта на главном экране». Слова поиска уходят на общедоступный сервер Photon только при нажатии «Найти»; точное местоположение телефона не отправляется никогда.

### 中文 (`values-zh`)
- 手机上的主页现在有地图和搜索栏：搜索一个地点，点按“带我去这里”。它会留在那里，等汽车连接后，你的地图应用会打开前往该地点的路线。路线要等你在汽车屏幕上自己开始，不会提前开始。
- 主页底部带有 myCar 标志的圆形按钮让你一眼看出状态，点按即可无线连接。它下面是“新功能”“如何连接”和“设置”。
- 第一次搜索时，主页会问一次：是否把地图显示的区域（四舍五入到约 10 公里）和字词一起发送，让附近的地点排得更靠前：“搜索附近”或“只发送字词”。你最近选择的五个地点显示在搜索栏下方，只保存在这部手机上，可以点按“清除”。
- 主页显示时，地图从 OpenFreeMap 下载：OpenFreeMap 因此能看到你在查看地图的哪一部分，打开时是你周围的区域。关闭方法：“设置 &gt; 常规 &gt; 主页 &gt; 主页上的地图”。搜索的字词只有在你点按“搜索”时才会发送到 Photon 的公共服务器；手机的精确位置永远不会发送。

### 中文，海盗腔 (`values-zh-rXP`)
- 手机上的主页现在有海图和望远镜栏：搜索一个港口，点按“向这里启航”。它会留在那里，等你登船后，你的地图应用会打开前往该港口的航线。航线要等你在船上自己开始，一刻也不会提前。
- 主页底部带有 myCar 标志的圆形按钮让你一眼看出风向如何，点按即可无线登船。它下面是“战利品”“如何连接”和“舵轮”。
- 第一次搜索时，主页会问一次：是否把地图显示的区域（四舍五入到约 10 公里）和字词一起发送，让附近的地点排得更靠前：“搜索附近”或“只发送字词”。你最近选择的五个地点显示在搜索栏下方，只保存在这部手机上，可以点按“清除”。
- 主页显示时，地图从 OpenFreeMap 下载：OpenFreeMap 因此能看到你在查看地图的哪一部分，打开时是你周围的区域。关闭方法：“舵轮 &gt; 船务 &gt; 主页 &gt; 主页上的地图”。搜索的字词只有在你点按“搜索”时才会发送到 Photon 的公共服务器；手机的精确位置永远不会发送。
