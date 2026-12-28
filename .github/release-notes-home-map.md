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
- **What leaves the phone, said where it happens.** The map is downloaded from OpenFreeMap while the Home shows, so OpenFreeMap sees which part of the map you look at (as the Home opens, the part around you). The words of a search go to Photon's public server, run by komoot, only when you press Search, with myCar's language; where you are is never sent, and distances are worked out on the phone. Neither the words, nor the places, nor where you are go into myCar's logs.
- Settings > General > Home: "Map on the Home" turns the map off (nothing is downloaded then, and the search still works), and "Place search" points the search at a Photon server of your own.
- A new library draws the map: MapLibre Native (BSD 2-Clause), no Google services. The app grows by about 14 MB (the release APK goes from 38.0 to 51.8 MB). The map's styles are OpenFreeMap's own ("dark" and "positron"), downloaded as they are; myCar gives them its colours on the phone (streets that show, blue water, green parks).
- If the map ever took myCar down twice in a row as it started (it is drawn by native code on the phone's graphics driver), it is left off and the Home says so, with "Try again": nobody is locked out of the app by a map.
- Not tried: on a real phone, in a car, on GrapheneOS, with a map app other than Vela Maps, on a phone that can't draw the map (no Vulkan: there the Home stays as with the map off, and Settings says why).

## For "What's new", language by language

### English
- The phone\'s Home has a map and a search bar: look up a place and tap \"Take me here\". It waits there until the car connects, then your map app opens on the route to it. The route starts when you start it on the car\'s screen, not before.
- At the bottom of the Home, a round button with myCar\'s mark tells the state at a glance, and a tap on it connects wirelessly. What\'s new, How to connect and Settings are under it.
- The map comes from OpenFreeMap, which so sees which part of it you look at. The words of a search go to Photon\'s public server only when you press Search; where you are doesn\'t. Settings &gt; General &gt; Home turns the map off, or points the search at a server of your own.

### English, pirate (`values-en-rXP`)
- The phone\'s Home has a chart and a spyglass bar: look up a port and tap \"Set course here\". It waits there until ye board the ship, then yer chart app opens on the course to it. The course starts when ye start it on the ship\'s screen, not a moment before.
- At the bottom of the Home, a round button with myCar\'s mark tells how things stand at a glance, and a tap on it boards wirelessly. Plunder, How to connect and Rigging lie under it.
- The map comes from OpenFreeMap, which so sees which part of it you look at. The words of a search go to Photon\'s public server only when you press Search; where you are doesn\'t. Rigging &gt; All hands &gt; Home turns the map off, or points the search at a server of your own.

### Italiano (`values-it`)
- La Home del telefono ha una mappa e una barra di ricerca: cerca un posto e tocca «Portami qui». Resta lì finché l\'auto non si collega, poi la tua app di mappe si apre sul percorso per arrivarci. Il percorso parte quando lo avvii tu sullo schermo dell\'auto, non prima.
- In fondo alla Home un tasto rotondo col segno di myCar dice lo stato a colpo d\'occhio, e un tocco collega senza fili. Sotto ci sono Novità, Come collegarsi e Impostazioni.
- La mappa arriva da OpenFreeMap, che così vede quale parte ne guardi. Le parole di una ricerca vanno al server pubblico di Photon solo quando premi Cerca; dove sei no. Impostazioni &gt; Generali &gt; Home spegne la mappa, o manda le ricerche a un tuo server.

### Italiano, piratesco (`values-it-rXP`)
- La Home del telefono ha una carta nautica e una barra da cannocchiale: cerca un approdo e tocca «Fai rotta qui». Resta lì finché non abbordi la nave, poi la tua app di mappe si apre sulla rotta per arrivarci. La rotta parte quando la avvii tu a bordo, non un attimo prima.
- In fondo alla Home un tasto rotondo col segno di myCar dice come butta a colpo d\'occhio, e un tocco abborda senza fili. Sotto ci sono Bottino, Come collegarsi e Timone.
- La mappa arriva da OpenFreeMap, che così vede quale parte ne guardi. Le parole di una ricerca vanno al server pubblico di Photon solo quando premi Cerca; dove sei no. Timone &gt; In coperta &gt; Home spegne la mappa, o manda le ricerche a un tuo server.

### Español (`values-es`)
- La pantalla de inicio del teléfono tiene un mapa y una barra de búsqueda: busca un lugar y toca «Llévame aquí». Se queda ahí hasta que el coche se conecta, y entonces tu app de mapas se abre con la ruta hasta él. La ruta empieza cuando la inicias tú en la pantalla del coche, no antes.
- Abajo, un botón redondo con el símbolo de myCar muestra el estado de un vistazo, y al tocarlo conecta sin cable. Debajo están Novedades, Cómo conectar y Ajustes.
- El mapa viene de OpenFreeMap, que así ve qué parte miras. Las palabras de una búsqueda van al servidor público de Photon solo cuando pulsas Buscar; dónde estás, no. Ajustes &gt; General &gt; Inicio apaga el mapa, o envía las búsquedas a un servidor tuyo.

### Español, pirata (`values-es-rXP`)
- La pantalla de inicio del teléfono tiene una carta de marear y una barra de catalejo: busca un puerto y toca «Pon rumbo aquí». Se queda ahí hasta que abordas el navío, y entonces tu app de mapas se abre con el rumbo hasta él. El rumbo empieza cuando lo inicias tú a bordo, ni un instante antes.
- Abajo, un botón redondo con el símbolo de myCar muestra cómo anda todo de un vistazo, y al tocarlo aborda sin cable. Debajo están Botín, Cómo conectar y Aparejos.
- El mapa viene de OpenFreeMap, que así ve qué parte miras. Las palabras de una búsqueda van al servidor público de Photon solo cuando pulsas Buscar; dónde estás, no. Aparejos &gt; Camarote &gt; Inicio apaga el mapa, o envía las búsquedas a un servidor tuyo.

### Deutsch (`values-de`)
- Die Startseite auf dem Handy hat jetzt eine Karte und eine Suchleiste: Such einen Ort und tippe auf „Bring mich hin“. Er wartet dort, bis das Auto verbunden ist, dann öffnet sich deine Karten-App mit der Route dorthin. Die Route startet erst, wenn du sie auf dem Bildschirm des Autos startest.
- Unten auf der Startseite zeigt ein runder Knopf mit dem myCar-Zeichen den Zustand auf einen Blick, und ein Tipp darauf verbindet kabellos. Darunter liegen Neuigkeiten, Verbinden und Einstellungen.
- Die Karte kommt von OpenFreeMap, das so sieht, welchen Ausschnitt du ansiehst. Die Wörter einer Suche gehen nur dann an den öffentlichen Server von Photon, wenn du auf Suchen tippst; dein Standort nicht. Einstellungen &gt; Allgemein &gt; Startseite schaltet die Karte aus oder schickt die Suche an deinen eigenen Server.

### Deutsch, Piratensprache (`values-de-rXP`)
- Die Startseite auf dem Handy hat jetzt eine Seekarte und eine Fernrohr-Leiste: Such einen Hafen und tippe auf „Kurs hierhin“. Er wartet dort, bis du das Schiff enterst, dann öffnet sich deine Karten-App mit dem Kurs dorthin. Der Kurs startet erst, wenn du ihn an Bord startest, keinen Augenblick früher.
- Unten auf der Startseite zeigt ein runder Knopf mit dem myCar-Zeichen auf einen Blick, wie der Wind steht, und ein Tipp darauf entert kabellos. Darunter liegen Beute, Verbinden und Takelage.
- Die Karte kommt von OpenFreeMap, das so sieht, welchen Ausschnitt du ansiehst. Die Wörter einer Suche gehen nur dann an den öffentlichen Server von Photon, wenn du auf Suchen tippst; dein Standort nicht. Takelage &gt; Hauptdeck &gt; Startseite schaltet die Karte aus oder schickt die Suche an deinen eigenen Server.

### Français (`values-fr`)
- L\'accueil du téléphone a maintenant une carte et une barre de recherche : cherchez un lieu et touchez « Emmenez-moi ici ». Il attend là jusqu\'à la connexion de la voiture, puis votre application de cartes s\'ouvre sur l\'itinéraire pour y aller. L\'itinéraire démarre quand vous le lancez sur l\'écran de la voiture, pas avant.
- En bas de l\'accueil, un bouton rond avec le symbole de myCar indique l\'état d\'un coup d\'œil, et un appui connecte sans fil. Dessous se trouvent Nouveautés, Se connecter et Paramètres.
- La carte vient d\'OpenFreeMap, qui voit ainsi quelle partie vous regardez. Les mots d\'une recherche partent vers le serveur public de Photon seulement quand vous appuyez sur Rechercher ; votre position, non. Paramètres &gt; Général &gt; Accueil désactive la carte, ou envoie les recherches à votre propre serveur.

### Français, pirate (`values-fr-rXP`)
- L\'accueil du téléphone a maintenant une carte marine et une barre à longue-vue : cherchez un port et touchez « Cap sur ici ». Il attend là jusqu\'à l\'abordage du navire, puis votre application de cartes s\'ouvre sur le cap pour y aller. Le cap démarre quand vous le lancez à bord, pas un instant avant.
- En bas de l\'accueil, un bouton rond avec le symbole de myCar indique d\'un coup d\'œil d\'où vient le vent, et un appui aborde sans fil. Dessous se trouvent Butin, Se connecter et Timonerie.
- La carte vient d\'OpenFreeMap, qui voit ainsi quelle partie vous regardez. Les mots d\'une recherche partent vers le serveur public de Photon seulement quand vous appuyez sur Rechercher ; votre position, non. Timonerie &gt; Cabine &gt; Accueil désactive la carte, ou envoie les recherches à votre propre serveur.

### Português (`values-pt`)
- A tela inicial do telefone agora tem um mapa e uma barra de busca: procure um lugar e toque em “Leve-me até aqui”. Ele fica ali até o carro se conectar, e então o seu app de mapas abre na rota até lá. A rota começa quando você a inicia na tela do carro, não antes.
- Na parte de baixo, um botão redondo com o símbolo do myCar mostra o estado num relance, e um toque conecta sem fio. Abaixo dele ficam Novidades, Como conectar e Configurações.
- O mapa vem do OpenFreeMap, que assim vê qual parte você está olhando. As palavras de uma busca vão para o servidor público do Photon só quando você toca em Buscar; onde você está, não. Configurações &gt; Geral &gt; Tela inicial desliga o mapa, ou envia as buscas a um servidor seu.

### Português, pirata (`values-pt-rXP`)
- A tela inicial do telefone agora tem uma carta náutica e uma barra de luneta: procure um porto e toque em “Rumo para cá”. Ele fica ali até você abordar o navio, e então o seu app de mapas abre no rumo até lá. O rumo começa quando você o inicia a bordo, nem um instante antes.
- Na parte de baixo, um botão redondo com o símbolo do myCar mostra num relance como sopra o vento, e um toque aborda sem fio. Abaixo dele ficam Butim, Como conectar e Leme.
- O mapa vem do OpenFreeMap, que assim vê qual parte você está olhando. As palavras de uma busca vão para o servidor público do Photon só quando você toca em Buscar; onde você está, não. Leme &gt; Camarote &gt; Tela inicial desliga o mapa, ou envia as buscas a um servidor seu.

### Ελληνικά (`values-el`)
- Η Αρχική του τηλεφώνου έχει πλέον χάρτη και γραμμή αναζήτησης: αναζητήστε ένα μέρος και πατήστε «Πηγαίνετέ με εδώ». Περιμένει εκεί μέχρι να συνδεθεί το αυτοκίνητο, και τότε η εφαρμογή χαρτών σας ανοίγει στη διαδρομή προς αυτό. Η διαδρομή ξεκινά όταν την ξεκινήσετε εσείς στην οθόνη του αυτοκινήτου, όχι νωρίτερα.
- Στο κάτω μέρος της Αρχικής, ένα στρογγυλό κουμπί με το σήμα του myCar δείχνει την κατάσταση με μια ματιά, και με ένα πάτημα συνδέει ασύρματα. Από κάτω βρίσκονται τα Τι νέο υπάρχει, Σύνδεση και Ρυθμίσεις.
- Ο χάρτης έρχεται από το OpenFreeMap, που έτσι βλέπει ποιο τμήμα του κοιτάτε. Οι λέξεις μιας αναζήτησης πηγαίνουν στον δημόσιο διακομιστή του Photon μόνο όταν πατήσετε Αναζήτηση· το πού βρίσκεστε, όχι. Στις Ρυθμίσεις &gt; Γενικά &gt; Αρχική σβήνει ο χάρτης, ή στέλνονται οι αναζητήσεις σε δικό σας διακομιστή.

### Ελληνικά, πειρατικά (`values-el-rXP`)
- Η Αρχική του τηλεφώνου έχει πλέον ναυτικό χάρτη και γραμμή για το κιάλι: αναζητήστε ένα λιμάνι και πατήστε «Ρότα για εδώ». Περιμένει εκεί μέχρι να κάνετε ρεσάλτο στο καράβι, και τότε η εφαρμογή χαρτών σας ανοίγει στη ρότα προς αυτό. Η ρότα ξεκινά όταν την ξεκινήσετε εσείς πάνω στο καράβι, ούτε στιγμή νωρίτερα.
- Στο κάτω μέρος της Αρχικής, ένα στρογγυλό κουμπί με το σήμα του myCar δείχνει με μια ματιά πώς φυσάει ο άνεμος, και με ένα πάτημα κάνει ρεσάλτο ασύρματα. Από κάτω βρίσκονται τα Λάφυρα, Σύνδεση και Ξάρτια.
- Ο χάρτης έρχεται από το OpenFreeMap, που έτσι βλέπει ποιο τμήμα του κοιτάτε. Οι λέξεις μιας αναζήτησης πηγαίνουν στον δημόσιο διακομιστή του Photon μόνο όταν πατήσετε Αναζήτηση· το πού βρίσκεστε, όχι. Στα Ξάρτια &gt; Κατάστρωμα &gt; Αρχική σβήνει ο χάρτης, ή στέλνονται οι αναζητήσεις σε δικό σας διακομιστή.

### Русский (`values-ru`)
- На главном экране телефона теперь есть карта и строка поиска: найдите место и нажмите «Отвезите меня сюда». Оно ждёт там, пока не подключится автомобиль, и тогда ваше приложение с картами откроется на маршруте к нему. Маршрут начнётся, когда вы сами запустите его на экране автомобиля, не раньше.
- Внизу главного экрана круглая кнопка со знаком myCar сразу показывает состояние, а нажатие на неё подключает без проводов. Под ней находятся «Что нового», «Подключение» и «Настройки».
- Карта загружается с OpenFreeMap, который так видит, какую её часть вы смотрите. Слова поиска уходят на общедоступный сервер Photon только при нажатии «Найти»; где вы находитесь, не передаётся. В разделе «Настройки &gt; Общие &gt; Главный экран» можно отключить карту или направить поиск на свой сервер.

### Русский, по-пиратски (`values-ru-rXP`)
- На главном экране телефона теперь есть морская карта и строка для подзорной трубы: найдите гавань и нажмите «Курс сюда». Она ждёт там, пока вы не возьмёте корабль на абордаж, и тогда ваше приложение с картами откроется на курсе к ней. Курс начнётся, когда вы сами запустите его на борту, ни мгновением раньше.
- Внизу главного экрана круглая кнопка со знаком myCar сразу показывает, куда дует ветер, а нажатие на неё берёт на абордаж без кабеля. Под ней находятся «Добыча», «Подключение» и «Такелаж».
- Карта загружается с OpenFreeMap, который так видит, какую её часть вы смотрите. Слова поиска уходят на общедоступный сервер Photon только при нажатии «Найти»; где вы находитесь, не передаётся. В разделе «Такелаж &gt; Кубрик &gt; Главный экран» можно отключить карту или направить поиск на свой сервер.

### 中文 (`values-zh`)
- 手机上的主页现在有地图和搜索栏：搜索一个地点，点按“带我去这里”。它会留在那里，等汽车连接后，你的地图应用会打开前往该地点的路线。路线要等你在汽车屏幕上自己开始，不会提前开始。
- 主页底部带有 myCar 标志的圆形按钮让你一眼看出状态，点按即可无线连接。它下面是“新功能”“如何连接”和“设置”。
- 地图来自 OpenFreeMap，它因此能看到你在查看地图的哪一部分。搜索的字词只有在你点按“搜索”时才会发送到 Photon 的公共服务器；你的位置不会发送。在“设置 &gt; 常规 &gt; 主页”可以关闭地图，或把搜索改到你自己的服务器。

### 中文，海盗腔 (`values-zh-rXP`)
- 手机上的主页现在有海图和望远镜栏：搜索一个港口，点按“向这里启航”。它会留在那里，等你登船后，你的地图应用会打开前往该港口的航线。航线要等你在船上自己开始，一刻也不会提前。
- 主页底部带有 myCar 标志的圆形按钮让你一眼看出风向如何，点按即可无线登船。它下面是“战利品”“如何连接”和“舵轮”。
- 地图来自 OpenFreeMap，它因此能看到你在查看地图的哪一部分。搜索的字词只有在你点按“搜索”时才会发送到 Photon 的公共服务器；你的位置不会发送。在“舵轮 &gt; 船务 &gt; 主页”可以关闭地图，或把搜索改到你自己的服务器。
