package it.federicoraponi.yatzo.ui

import androidx.compose.runtime.staticCompositionLocalOf
import it.federicoraponi.yatzo.rules.Category

/** Every text of the app. A missing translation does not compile. */
interface Strings {
    val back: String
    val cancel: String
    val settings: String

    val tagline: String
    val quickGame: String
    val resume: String
    val lastGame: String
    fun progress(boxes: Int, total: Int): String
    fun best(total: Int): String

    val newGame: String
    val yahtzeeBonusOption: String
    val yahtzeeBonusHint: String
    val jokerOption: String
    val jokerHint: String
    val start: String
    val replaceWarning: String

    val total: String
    val upperSection: String
    val lowerSection: String
    val upperBonus: String
    val upperBonusReached: String
    val upperBonusLost: String
    fun upperBonusMissing(points: Int, boxes: Int): String
    val yahtzeeBonus: String
    val undo: String
    val free: String

    val anotherYahtzee: String
    val useAsJoker: String
    fun extraYahtzeeHint(face: Int?, bonus: Boolean): String
    val whichFace: String
    fun face(value: Int): String
    fun score(value: Int): String
    fun scoreZeroQuestion(box: String): String
    val jokerOtherFaces: String

    val yahtzeeCheer: String
    val bonusCheer: String
    val gameOver: String
    val newRecord: String
    fun record(total: Int): String

    val theme: String
    val language: String
    val system: String
    val light: String
    val dark: String
    val dynamicColor: String
    val dynamicColorHint: String
    val vibration: String
    val technicalTests: String
    val technicalTestsHint: String

    val solo: String
    val createLobby: String
    val joinLobby: String
    fun backToLobby(code: String): String
    val yourName: String
    val avatarTitle: String
    fun avatar(number: Int): String
    val rules: String
    val create: String
    val lobbyCode: String
    val scan: String
    val next: String
    val join: String
    val watch: String
    val gameStarted: String
    val lobbyFull: String
    fun inLobby(names: String): String
    fun lobby(code: String): String
    val scanToJoin: String
    val shareLink: String
    fun players(count: Int): String
    val turnOrderHint: String
    val shuffle: String
    fun moveUp(name: String): String
    fun remove(name: String): String
    fun removeQuestion(name: String): String
    val addPlayer: String
    val playerName: String
    val add: String
    val you: String
    val host: String
    val offline: String
    fun spectators(names: String): String
    val startGame: String
    val needPlayers: String
    fun waitingFor(name: String): String
    val leaveLobby: String
    val leaveQuestion: String
    val reconnecting: String
    fun round(number: Int): String
    val yourTurn: String
    fun turnOf(name: String): String
    fun passTo(name: String): String
    fun iAm(name: String): String
    fun seeSheet(name: String): String
    val hideSheet: String
    fun scoreFor(name: String): String
    fun standInHint(name: String): String
    val skipTurn: String
    fun skipQuestion(name: String): String
    fun scored(name: String): String
    fun corrected(name: String): String
    val extraBonus: String
    val contest: String
    fun contestedBy(name: String): String
    val contestPause: String
    val confirmMove: String
    val correct: String
    val correctTitle: String
    val allDone: String
    val reveal: String
    fun waitingReveal(name: String): String
    val ranking: String
    fun wins(names: String): String
    fun tie(names: String): String
    fun points(total: Int): String
    val contests: String
    fun contestLine(by: String, player: String): String
    val contestConfirmed: String
    val done: String

    /** Message for an error code of the server. */
    fun error(code: String): String

    fun name(category: Category): String
    fun description(category: Category): String
}

object ItalianStrings : Strings {
    override val back = "Indietro"
    override val cancel = "Annulla"
    override val settings = "Impostazioni"

    override val tagline = "Tu tiri i dadi, Yatzo tiene i punti."
    override val quickGame = "Partita veloce"
    override val resume = "Riprendi la partita"
    override val lastGame = "Vedi l'ultima partita"
    override fun progress(boxes: Int, total: Int) = "$boxes caselle su 13 · $total punti"
    override fun best(total: Int) = "Il tuo record: $total"

    override val newGame = "Nuova partita"
    override val yahtzeeBonusOption = "Bonus Yahtzee"
    override val yahtzeeBonusHint = "100 punti per ogni Yahtzee dopo il primo"
    override val jokerOption = "Joker"
    override val jokerHint = "Uno Yahtzee in più può valere come Full o scala"
    override val start = "Inizia"
    override val replaceWarning = "La partita in corso verrà eliminata."

    override val total = "Totale"
    override val upperSection = "Serie alta"
    override val lowerSection = "Serie bassa"
    override val upperBonus = "Bonus serie alta"
    override val upperBonusReached = "Raggiunto: +35 punti"
    override val upperBonusLost = "Non più raggiungibile"
    override fun upperBonusMissing(points: Int, boxes: Int) =
        (if (points == 1) "Manca 1 punto" else "Mancano $points punti") +
            " · " + if (boxes == 1) "1 casella libera" else "$boxes caselle libere"
    override val yahtzeeBonus = "Bonus Yahtzee"
    override val undo = "Annulla mossa"
    override val free = "libera"

    override val anotherYahtzee = "Era un altro Yahtzee"
    override val useAsJoker = "Usa come Joker"
    override fun extraYahtzeeHint(face: Int?, bonus: Boolean) =
        "Cinque dadi " + (if (face == null) "uguali" else "con il $face") + if (bonus) ": +100 punti" else ""
    override val whichFace = "Quale numero?"
    override fun face(value: Int) = "Faccia $value"
    override fun score(value: Int) = "Segna $value"
    override fun scoreZeroQuestion(box: String) = "Vuoi segnare 0 in $box? La casella resta occupata."
    override val jokerOtherFaces = "Uno Yahtzee con gli altri numeri va prima nella sua casella della serie alta."

    override val yahtzeeCheer = "Yahtzee!"
    override val bonusCheer = "Bonus!"
    override val gameOver = "Partita finita"
    override val newRecord = "Nuovo record!"
    override fun record(total: Int) = "Record da battere: $total"

    override val theme = "Tema"
    override val language = "Lingua"
    override val system = "Sistema"
    override val light = "Chiaro"
    override val dark = "Scuro"
    override val dynamicColor = "Colori dinamici"
    override val dynamicColorHint = "Presi dallo sfondo del telefono"
    override val vibration = "Vibrazione"
    override val technicalTests = "Prove tecniche"
    override val technicalTestsHint = "Connessione e passkey di prova"

    override val solo = "Da solo"
    override val createLobby = "Crea una lobby"
    override val joinLobby = "Entra con un codice"
    override fun backToLobby(code: String) = "Torna nella lobby $code"
    override val yourName = "Il tuo nome"
    override val avatarTitle = "Simbolo"
    override fun avatar(number: Int) = "Simbolo $number"
    override val rules = "Regole"
    override val create = "Crea"
    override val lobbyCode = "Codice della lobby"
    override val scan = "Inquadra il QR"
    override val next = "Avanti"
    override val join = "Entra"
    override val watch = "Guarda la partita"
    override val gameStarted = "La partita è già iniziata: puoi solo guardare."
    override val lobbyFull = "La lobby è al completo: puoi solo guardare."
    override fun inLobby(names: String) = "Nella lobby: $names"
    override fun lobby(code: String) = "Lobby $code"
    override val scanToJoin = "Inquadra per entrare"
    override val shareLink = "Condividi il link"
    override fun players(count: Int) = "Giocatori · $count"
    override val turnOrderHint = "Si gioca in quest'ordine"
    override val shuffle = "Mescola l'ordine"
    override fun moveUp(name: String) = "Sposta su $name"
    override fun remove(name: String) = "Rimuovi $name"
    override fun removeQuestion(name: String) = "Vuoi rimuovere $name dalla partita?"
    override val addPlayer = "Aggiungi un giocatore su questo telefono"
    override val playerName = "Nome del giocatore"
    override val add = "Aggiungi"
    override val you = "Tu"
    override val host = "Host"
    override val offline = "Non connesso"
    override fun spectators(names: String) = "Stanno guardando: $names"
    override val startGame = "Inizia la partita"
    override val needPlayers = "Servono almeno 2 giocatori"
    override fun waitingFor(name: String) = "In attesa che $name inizi la partita"
    override val leaveLobby = "Esci dalla lobby"
    override val leaveQuestion = "Vuoi uscire? Se la partita è in corso non potrai più giocare."
    override val reconnecting = "Riconnessione…"
    override fun round(number: Int) = "Round $number di 13"
    override val yourTurn = "Tocca a te!"
    override fun turnOf(name: String) = "Tocca a $name"
    override fun passTo(name: String) = "Passa il telefono a $name"
    override fun iAm(name: String) = "Sono $name"
    override fun seeSheet(name: String) = "Scheda di $name"
    override val hideSheet = "Nascondi la scheda"
    override fun scoreFor(name: String) = "Segna per $name"
    override fun standInHint(name: String) = "Scegli una casella libera di $name"
    override val skipTurn = "Salta il turno"
    override fun skipQuestion(name: String) = "Vuoi saltare il turno di $name? Lo recupererà alla fine."
    override fun scored(name: String) = "$name ha segnato"
    override fun corrected(name: String) = "$name ha corretto"
    override val extraBonus = "Un altro Yahtzee!"
    override val contest = "Contesta"
    override fun contestedBy(name: String) = "$name contesta questa giocata"
    override val contestPause = "Il gioco è in pausa finché non si chiarisce."
    override val confirmMove = "È giusta"
    override val correct = "Correggi"
    override val correctTitle = "Correggi la giocata"
    override val allDone = "Tutte le caselle sono piene!"
    override val reveal = "Svela la classifica"
    override fun waitingReveal(name: String) = "Tra poco $name svela la classifica"
    override val ranking = "Classifica"
    override fun wins(names: String) = "Vince $names!"
    override fun tie(names: String) = "Pareggio: $names"
    override fun points(total: Int) = "$total punti"
    override val contests = "Contestazioni"
    override fun contestLine(by: String, player: String) = "$by ha contestato $player"
    override val contestConfirmed = "confermata"
    override val done = "Torna alla home"

    override fun error(code: String) = when (code) {
        "not_found" -> "Nessuna lobby con questo codice."
        "not_member" -> "Non fai parte di questa lobby."
        "already_started" -> "La partita è già iniziata."
        "full" -> "La lobby è al completo."
        "invalid_name" -> "Scrivi un nome di massimo 20 caratteri."
        "contest_open" -> "Prima va chiusa la contestazione."
        "invalid_score" -> "Questo punteggio non è valido per la casella."
        "too_many_requests" -> "Troppi tentativi: aspetta un minuto."
        "network" -> "Nessuna connessione. Riprova."
        "stale" -> "La partita è andata avanti nel frattempo."
        "need_players" -> "Servono almeno 2 giocatori."
        else -> "Qualcosa è andato storto. Riprova."
    }

    override fun name(category: Category) = when (category) {
        Category.Ones -> "Uno"
        Category.Twos -> "Due"
        Category.Threes -> "Tre"
        Category.Fours -> "Quattro"
        Category.Fives -> "Cinque"
        Category.Sixes -> "Sei"
        Category.ThreeOfAKind -> "Tris"
        Category.FourOfAKind -> "Poker"
        Category.FullHouse -> "Full"
        Category.SmallStraight -> "Scala piccola"
        Category.LargeStraight -> "Scala grande"
        Category.Yahtzee -> "Yahtzee"
        Category.Chance -> "Chance"
    }

    override fun description(category: Category) = when (category) {
        Category.ThreeOfAKind -> "Tre dadi uguali: somma dei cinque dadi"
        Category.FourOfAKind -> "Quattro dadi uguali: somma dei cinque dadi"
        Category.FullHouse -> "Un tris e una coppia: 25 punti"
        Category.SmallStraight -> "Quattro numeri in fila: 30 punti"
        Category.LargeStraight -> "Cinque numeri in fila: 40 punti"
        Category.Yahtzee -> "Cinque dadi uguali: 50 punti"
        Category.Chance -> "Qualsiasi tiro: somma dei cinque dadi"
        else -> "Somma dei dadi con il ${category.face}"
    }
}

object EnglishStrings : Strings {
    override val back = "Back"
    override val cancel = "Cancel"
    override val settings = "Settings"

    override val tagline = "You roll the dice, Yatzo keeps the score."
    override val quickGame = "Quick game"
    override val resume = "Resume game"
    override val lastGame = "See the last game"
    override fun progress(boxes: Int, total: Int) = "$boxes of 13 boxes · $total points"
    override fun best(total: Int) = "Your best: $total"

    override val newGame = "New game"
    override val yahtzeeBonusOption = "Yahtzee bonus"
    override val yahtzeeBonusHint = "100 points for each Yahtzee after the first"
    override val jokerOption = "Joker"
    override val jokerHint = "An extra Yahtzee can count as a full house or a straight"
    override val start = "Start"
    override val replaceWarning = "The game in progress will be deleted."

    override val total = "Total"
    override val upperSection = "Upper section"
    override val lowerSection = "Lower section"
    override val upperBonus = "Upper bonus"
    override val upperBonusReached = "Reached: +35 points"
    override val upperBonusLost = "Out of reach"
    override fun upperBonusMissing(points: Int, boxes: Int) =
        (if (points == 1) "1 point to go" else "$points points to go") +
            " · " + if (boxes == 1) "1 open box" else "$boxes open boxes"
    override val yahtzeeBonus = "Yahtzee bonus"
    override val undo = "Undo move"
    override val free = "open"

    override val anotherYahtzee = "It was another Yahtzee"
    override val useAsJoker = "Use as a Joker"
    override fun extraYahtzeeHint(face: Int?, bonus: Boolean) =
        "Five " + (if (face == null) "equal dice" else "dice showing $face") + if (bonus) ": +100 points" else ""
    override val whichFace = "Which number?"
    override fun face(value: Int) = "Face $value"
    override fun score(value: Int) = "Score $value"
    override fun scoreZeroQuestion(box: String) = "Score 0 in $box? The box will be used up."
    override val jokerOtherFaces = "A Yahtzee of any other number goes in its upper box first."

    override val yahtzeeCheer = "Yahtzee!"
    override val bonusCheer = "Bonus!"
    override val gameOver = "Game over"
    override val newRecord = "New record!"
    override fun record(total: Int) = "Record to beat: $total"

    override val theme = "Theme"
    override val language = "Language"
    override val system = "System"
    override val light = "Light"
    override val dark = "Dark"
    override val dynamicColor = "Dynamic colors"
    override val dynamicColorHint = "Taken from your wallpaper"
    override val vibration = "Vibration"
    override val technicalTests = "Technical tests"
    override val technicalTestsHint = "Test connection and passkeys"

    override val solo = "On your own"
    override val createLobby = "Create a lobby"
    override val joinLobby = "Join with a code"
    override fun backToLobby(code: String) = "Back to lobby $code"
    override val yourName = "Your name"
    override val avatarTitle = "Symbol"
    override fun avatar(number: Int) = "Symbol $number"
    override val rules = "Rules"
    override val create = "Create"
    override val lobbyCode = "Lobby code"
    override val scan = "Scan the QR code"
    override val next = "Next"
    override val join = "Join"
    override val watch = "Watch the game"
    override val gameStarted = "The game has already started: you can only watch."
    override val lobbyFull = "The lobby is full: you can only watch."
    override fun inLobby(names: String) = "In the lobby: $names"
    override fun lobby(code: String) = "Lobby $code"
    override val scanToJoin = "Scan to join"
    override val shareLink = "Share the link"
    override fun players(count: Int) = "Players · $count"
    override val turnOrderHint = "You play in this order"
    override val shuffle = "Shuffle the order"
    override fun moveUp(name: String) = "Move $name up"
    override fun remove(name: String) = "Remove $name"
    override fun removeQuestion(name: String) = "Remove $name from the game?"
    override val addPlayer = "Add a player on this phone"
    override val playerName = "Player name"
    override val add = "Add"
    override val you = "You"
    override val host = "Host"
    override val offline = "Offline"
    override fun spectators(names: String) = "Watching: $names"
    override val startGame = "Start the game"
    override val needPlayers = "At least 2 players are needed"
    override fun waitingFor(name: String) = "Waiting for $name to start"
    override val leaveLobby = "Leave the lobby"
    override val leaveQuestion = "Leave? If the game has started you will not be able to play any more."
    override val reconnecting = "Reconnecting…"
    override fun round(number: Int) = "Round $number of 13"
    override val yourTurn = "Your turn!"
    override fun turnOf(name: String) = "$name's turn"
    override fun passTo(name: String) = "Pass the phone to $name"
    override fun iAm(name: String) = "I am $name"
    override fun seeSheet(name: String) = "$name's sheet"
    override val hideSheet = "Hide the sheet"
    override fun scoreFor(name: String) = "Score for $name"
    override fun standInHint(name: String) = "Pick an open box of $name"
    override val skipTurn = "Skip the turn"
    override fun skipQuestion(name: String) = "Skip $name's turn? They will catch up at the end."
    override fun scored(name: String) = "$name scored"
    override fun corrected(name: String) = "$name corrected"
    override val extraBonus = "Another Yahtzee!"
    override val contest = "Contest"
    override fun contestedBy(name: String) = "$name contests this move"
    override val contestPause = "The game is paused until this is settled."
    override val confirmMove = "It is right"
    override val correct = "Correct"
    override val correctTitle = "Correct the move"
    override val allDone = "Every box is filled!"
    override val reveal = "Reveal the ranking"
    override fun waitingReveal(name: String) = "$name is about to reveal the ranking"
    override val ranking = "Ranking"
    override fun wins(names: String) = "$names wins!"
    override fun tie(names: String) = "Tie: $names"
    override fun points(total: Int) = "$total points"
    override val contests = "Contests"
    override fun contestLine(by: String, player: String) = "$by contested $player"
    override val contestConfirmed = "confirmed"
    override val done = "Back to home"

    override fun error(code: String) = when (code) {
        "not_found" -> "No lobby with this code."
        "not_member" -> "You are not in this lobby."
        "already_started" -> "The game has already started."
        "full" -> "The lobby is full."
        "invalid_name" -> "Enter a name of up to 20 characters."
        "contest_open" -> "The contest must be settled first."
        "invalid_score" -> "This score is not valid for the box."
        "too_many_requests" -> "Too many attempts: wait a minute."
        "network" -> "No connection. Try again."
        "stale" -> "The game has moved on in the meantime."
        "need_players" -> "At least 2 players are needed."
        else -> "Something went wrong. Try again."
    }

    override fun name(category: Category) = when (category) {
        Category.Ones -> "Ones"
        Category.Twos -> "Twos"
        Category.Threes -> "Threes"
        Category.Fours -> "Fours"
        Category.Fives -> "Fives"
        Category.Sixes -> "Sixes"
        Category.ThreeOfAKind -> "Three of a kind"
        Category.FourOfAKind -> "Four of a kind"
        Category.FullHouse -> "Full house"
        Category.SmallStraight -> "Small straight"
        Category.LargeStraight -> "Large straight"
        Category.Yahtzee -> "Yahtzee"
        Category.Chance -> "Chance"
    }

    override fun description(category: Category) = when (category) {
        Category.ThreeOfAKind -> "Three equal dice: sum of all five dice"
        Category.FourOfAKind -> "Four equal dice: sum of all five dice"
        Category.FullHouse -> "Three of a kind and a pair: 25 points"
        Category.SmallStraight -> "Four numbers in a row: 30 points"
        Category.LargeStraight -> "Five numbers in a row: 40 points"
        Category.Yahtzee -> "Five equal dice: 50 points"
        Category.Chance -> "Any roll: sum of all five dice"
        else -> "Sum of the dice showing ${category.face}"
    }
}

val LocalStrings = staticCompositionLocalOf<Strings> { EnglishStrings }
