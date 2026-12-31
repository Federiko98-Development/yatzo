package it.federicoraponi.yatzo.ui

import androidx.compose.runtime.staticCompositionLocalOf
import it.federicoraponi.yatzo.designsystem.DiceSet
import it.federicoraponi.yatzo.designsystem.GOLDEN_AVATAR
import it.federicoraponi.yatzo.designsystem.Medal
import it.federicoraponi.yatzo.designsystem.Palette
import it.federicoraponi.yatzo.designsystem.Treasure
import it.federicoraponi.yatzo.lobby.Award
import it.federicoraponi.yatzo.lobby.AwardKind
import it.federicoraponi.yatzo.rules.Category

/** Every text of the app. A missing translation does not compile. */
interface Strings {
    val back: String
    val cancel: String
    val settings: String

    val quickGame: String
    val resume: String
    fun progress(boxes: Int, total: Int): String
    fun best(total: Int): String

    val newGame: String
    val yahtzeeBonusOption: String
    val yahtzeeBonusHint: String
    val jokerOption: String
    val jokerHint: String
    val zeroYahtzeeOption: String
    val zeroYahtzeeHint: String
    val zeroYahtzeeRefused: String
    val diceHelpOption: String
    val diceHelpHint: String
    val contestOption: String
    val contestHint: String
    val contestLimit: String
    val noLimit: String
    val noRules: String
    fun contestsEach(limit: Int): String
    val whereToScore: String
    val whereToScoreThese: String
    val digitalGame: String
    val digitalAbout: String
    val propose: String
    val accept: String
    val noThanks: String
    val digitalOff: String
    val rollAgain: String
    val scoreDice: String
    fun proposes(name: String): String
    fun waitingAnswers(names: String): String
    fun isRolling(name: String): String
    fun aboutToRoll(name: String): String
    val pickDice: String
    fun pickedDie(face: Int): String
    val clearDice: String
    val worthPoints: String
    val worthNothing: String
    val onlyJokerBoxes: String

    val adminPage: String
    val lobbyClosed: String
    val guide: String
    val guideTurn: String
    val upperGuide: String
    val upperBonusGuide: String
    val specialCases: String
    val zeroTitle: String
    val zeroGuide: String
    val extraYahtzeeTitle: String
    val extraYahtzeeGuide: String
    val jokerGuide: String
    val zeroYahtzeeGuide: String
    val ruleOn: String
    val ruleOff: String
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
    fun rolled(name: String): String
    val bonusCheer: String
    val gameOver: String
    val newRecord: String
    fun record(total: Int): String

    val theme: String
    val language: String
    val system: String
    val light: String
    val dark: String
    val colors: String
    fun name(palette: Palette): String
    val vibration: String
    val showGrid: String
    val showList: String
    val shortBonus: String
    val progress: String
    fun ahead(names: String, total: Int): String
    val aheadHint: String
    val shareRanking: String
    val awards: String
    fun title(kind: AwardKind): String
    fun remark(award: Award): String
    val shareImage: String
    fun version(name: String): String
    val checkingVersion: String
    val latestVersion: String
    fun newVersion(name: String): String
    val versionUnknown: String
    val updatesItself: String
    val update: String
    fun downloading(percent: Int): String
    val updateFailed: String
    val tryAgain: String
    val closeNotice: String
    val allowInstall: String
    val goOn: String

    /** What the logo says when it is tapped too much, by number of taps. */
    val logoComplaints: Map<Int, String>
    val goldenDie: String
    val goldenFound: String
    val goldWon: String
    fun name(dice: DiceSet): String
    fun diceWon(dice: DiceSet): String
    fun name(treasure: Treasure): String
    fun treasureWon(treasure: Treasure): String
    val crystalAvatarWon: String
    val useAll: String
    val useIt: String
    val useNow: String
    val useGoldAll: String
    val useGoldDice: String
    val later: String
    val yourDice: String
    val yourDiceHint: String
    val scoreHidden: String
    val showScore: String
    val holdToPeek: String
    val roll: String
    val newTurn: String
    val rollDice: String
    val dice: String
    val backToSheet: String
    fun rollNumber(number: Int): String
    val holdHint: String
    fun die(face: Int, held: Boolean): String

    val endGame: String
    val endGameQuestion: String
    val newLobby: String
    val createLobby: String
    val joinLobby: String
    fun backToLobby(code: String): String
    val yourName: String
    val avatarTitle: String
    fun avatar(number: Int): String
    fun avatar(treasure: Treasure): String
    fun avatarName(avatar: Int) = when {
        avatar == GOLDEN_AVATAR -> goldenDie
        else -> Treasure.ofAvatar(avatar)?.let(::avatar) ?: avatar(avatar + 1)
    }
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
    val invite: String
    val showQr: String
    val hideQr: String
    val scanToJoin: String
    val shareLink: String
    fun players(count: Int): String
    val turnOrderHint: String
    val shuffle: String
    val reorderHint: String
    fun moveUp(name: String): String
    fun moveDown(name: String): String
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
    val abandonGame: String
    val abandon: String
    fun abandonQuestion(streak: Int?): String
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

    /** [left] is null without a limit. */
    fun contest(left: Int?): String
    fun contestedBy(name: String): String
    val contestPause: String
    val confirmMove: String
    val correct: String
    fun fixTitle(box: String, value: Int): String
    val fixRefused: String
    val tapToFix: String
    val showMove: String
    fun wasBefore(box: String, value: Int): String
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

    val languageTag: String
    val profile: String
    val account: String
    val accountHint: String
    val email: String
    val sendCode: String
    val createAccount: String
    val createAccountHint: String
    val noPasskeyHere: String
    val noPasskeyHint: String
    val confirmCode: String
    val code: String
    val signIn: String
    val changeEmail: String
    val accountActions: String
    val passkeyHint: String
    val addPasskey: String
    val removePasskey: String
    val removePasskeyQuestion: String
    val signOut: String
    val deleteAccount: String
    val deleteQuestion: String
    val importQuestion: String
    val importYes: String
    val importNo: String
    val history: String
    val groups: String
    val groupsAbout: String
    val groupsSignIn: String
    val createGroup: String
    val groupName: String
    val gatheringTile: String
    val gathering: String
    val playWithGroup: String
    val inviteToGroup: String
    val groupInvite: String
    val groupInviteHint: String
    val joinGroup: String
    val joinGroupHint: String
    val renameGroup: String
    val save: String
    val leaveGroup: String
    val leaveGroupQuestion: String
    val lastLeavesQuestion: String
    val removeFromGroup: String
    val membersTitle: String
    val neverTogether: String
    val groupStatsHint: String
    val records: String
    val headToHead: String
    val winsInGroup: String
    val allGames: String
    val tableGames: String
    val digitalGames: String
    val noName: String
    fun nameOrNone(name: String) = name.ifEmpty { noName }
    fun membersCount(members: Int): String
    fun rankingOf(games: Int): String
    fun gamesAndAverage(games: Int, average: Int): String
    fun wins(count: Int): String
    fun record(kind: String): String?
    fun against(name: String): String
    fun duel(games: Int, draws: Int): String
    fun invitedBy(names: List<String>): String
    fun removeFromGroupQuestion(name: String): String
    val gamesTitle: String
    val noGames: String
    val historyHint: String
    val showMore: String
    val recordTile: String
    val averageTile: String
    val winsTile: String
    val yahtzeeTile: String
    val bonusTile: String
    val soloGame: String
    val deletedPlayer: String
    val hasAbandoned: String
    val rematch: String
    val joinRematch: String
    val scanToWatch: String
    val board: String
    val useAsBoard: String
    fun codeSent(email: String): String
    fun passkeyOf(date: String): String
    fun wonOf(players: Int): String
    fun winsInARow(wins: Int): String
    fun cardOf(name: String): String
    val allPlayers: String
    val inThisGroup: String

    val medals: String
    val noMedals: String
    val shownToOthers: String
    val showMedal: String
    val medalsToWin: String
    val newMedals: String
    val seeMedals: String
    val medalsAlreadyHint: String
    fun medalsAlready(count: Int): String
    fun wonMedals(count: Int): String
    fun medalCount(count: Int): String
    fun valueOf(value: Int, goal: Int): String

    /** From 1 to 3. */
    fun level(level: Int): String
    fun name(medal: Medal): String
    fun nameAndLevel(medal: Medal, level: Int, levels: Int) = if (levels == 1) name(medal) else "${name(medal)}, ${level(level).lowercase()}"
    fun about(medal: Medal): String

    /** What a level asks for. */
    fun goal(medal: Medal, count: Int): String

    /** The same on its own, for who does not know the medal. */
    fun feat(medal: Medal, goal: Int): String

    /** At the end of the game. */
    fun wonBy(medal: Medal, name: String, goal: Int): String
    fun placeOf(position: Int, players: Int): String

    fun name(category: Category): String
    fun description(category: Category): String
}

object ItalianStrings : Strings {
    override val back = "Indietro"
    override val cancel = "Annulla"
    override val settings = "Impostazioni"

    override val quickGame = "Partita veloce"
    override val resume = "Riprendi la partita"
    override fun progress(boxes: Int, total: Int) = "$boxes caselle su 13 · $total punti"
    override fun best(total: Int) = "Il tuo record: $total"

    override val newGame = "Nuova partita"
    override val yahtzeeBonusOption = "Bonus Yahtzee"
    override val yahtzeeBonusHint = "100 punti per ogni Yahtzee dopo il primo"
    override val jokerOption = "Joker"
    override val jokerHint = "Uno Yahtzee in più può valere come Full o scala"
    override val zeroYahtzeeOption = "Yahtzee mai a zero"
    override val zeroYahtzeeHint = "La casella Yahtzee si può azzerare solo se è l'ultima rimasta"
    override val zeroYahtzeeRefused = "In questa partita puoi segnare 0 qui solo quando è l'ultima casella."
    override val diceHelpOption = "Dove lo segno?"
    override val diceHelpHint = "Chi vuole può chiedere all'app quanto valgono i suoi dadi"
    override val contestOption = "Contestazioni"
    override val contestHint = "Chi ha un dubbio può mettere in pausa il gioco e far controllare una giocata"
    override val contestLimit = "Quante a testa, in una partita"
    override val noLimit = "Infinite"
    override val noRules = "Nessuna regola in più"
    override fun contestsEach(limit: Int) = "Contestazioni: $limit"
    override val whereToScore = "Dove lo segno?"
    override val whereToScoreThese = "Dove li segni?"
    override val digitalGame = "Sfida digitale"
    override val digitalAbout = "I dadi li tira l'app, un turno alla volta e davanti a tutti. I punti si contano da soli, quindi non si contesta nulla."
    override val propose = "Proponi"
    override val accept = "Accetta"
    override val noThanks = "No, grazie"
    override val digitalOff = "La sfida digitale non è partita"
    override val rollAgain = "Tira ancora"
    override val scoreDice = "Segna"
    override fun proposes(name: String) = "$name propone una sfida digitale"
    override fun waitingAnswers(names: String) = "In attesa di $names"
    override fun isRolling(name: String) = "$name sta tirando"
    override fun aboutToRoll(name: String) = "Tocca a $name"
    override val pickDice = "Tocca i cinque dadi che hai tirato"
    override fun pickedDie(face: Int) = "Togli il $face"
    override val clearDice = "Ricomincia"
    override val worthPoints = "Tocca una casella per segnare"
    override val worthNothing = "Qui valgono zero"
    override val onlyJokerBoxes = "Hai fatto un altro Yahtzee: le regole permettono solo queste caselle."

    override val adminPage = "Pagina admin"
    override val lobbyClosed = "Questa partita è stata chiusa."
    override val guide = "Come si segna"
    override val guideTurn = "Al tuo turno tiri i dadi fino a tre volte, tenendo ogni volta quelli che vuoi. Poi segni una casella. " +
        "Ogni casella si usa una volta sola: dopo 13 turni vince chi ha più punti."
    override val upperGuide = "Sono le caselle da Uno a Sei. Contano solo i dadi con quel numero, sommati tra loro."
    override val upperBonusGuide = "Con almeno 63 punti nella serie alta ne ricevi altri 35. Ci arrivi con tre dadi uguali per ogni numero."
    override val specialCases = "Casi particolari"
    override val zeroTitle = "Quando non hai niente"
    override val zeroGuide = "Devi segnare comunque una casella libera. Se i dadi non vanno bene per quella casella, segni 0 e resta occupata."
    override val extraYahtzeeTitle = "Un altro Yahtzee"
    override val extraYahtzeeGuide = "Se nella casella Yahtzee hai già 50, ogni Yahtzee in più vale altri 100 punti, oltre a quelli della casella che segni."
    override val jokerGuide = "Con la casella Yahtzee già usata, uno Yahtzee va prima nella casella del suo numero. " +
        "Se è occupata, vai nella serie bassa: Full, Scala piccola e Scala grande valgono i punti pieni."
    override val zeroYahtzeeGuide = "Nella casella Yahtzee puoi segnare 0 solo se è l'ultima rimasta."
    override val ruleOn = "Attivo in questa partita"
    override val ruleOff = "Spento in questa partita"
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
    override fun rolled(name: String) = "$name ha fatto"
    override val bonusCheer = "Bonus!"
    override val gameOver = "Partita finita"
    override val newRecord = "Nuovo record!"
    override fun record(total: Int) = "Record da battere: $total"

    override val theme = "Tema"
    override val language = "Lingua"
    override val system = "Sistema"
    override val light = "Chiaro"
    override val dark = "Scuro"
    override val colors = "Colori"
    override fun name(palette: Palette) = when (palette) {
        Palette.Mint -> "Menta"
        Palette.Ocean -> "Oceano"
        Palette.Sunset -> "Tramonto"
        Palette.Plum -> "Prugna"
        Palette.Cherry -> "Ciliegia"
        Palette.Graphite -> "Grafite"
        Palette.Wallpaper -> "Sfondo"
        Palette.Gold -> "Oro"
        Palette.Carbon -> name(Treasure.Carbon)
    }

    override val vibration = "Vibrazione"
    override val showGrid = "Mostra come griglia"
    override val showList = "Mostra come elenco"
    override val shortBonus = "Bonus"
    override val progress = "Andamento"
    override fun ahead(names: String, total: Int) = "In testa: $names, $total"
    override val aheadHint = "In fila, chi era in testa a ogni round"
    override val shareRanking = "Condividi la classifica"
    override val awards = "Verdetti"
    override fun title(kind: AwardKind) = when (kind) {
        AwardKind.BeatenByQuitter -> "Contro una sedia vuota"
        AwardKind.WonByStaying -> "Vittoria per assenza"
        AwardKind.LostByBonus -> "Vittoria regalata"
        AwardKind.Collapse -> "Crollo"
        AwardKind.Comeback -> "Rimonta"
        AwardKind.WastedYahtzee -> "Yahtzee sprecato"
        AwardKind.Narrow -> "Quasi"
        AwardKind.Luck -> "Fortuna sfacciata"
        AwardKind.Zeros -> "Collezione di zeri"
        AwardKind.Distant -> "Altra categoria"
        AwardKind.MissedBonus -> "Bonus sfumato"
        AwardKind.Monologue -> "Monologo"
        AwardKind.PoorChance -> "Chance buttata"
    }
    override fun remark(award: Award): String {
        val number = award.number
        return when (award.kind) {
            AwardKind.BeatenByQuitter -> "${nameOrDeleted(award.other?.name.orEmpty())} ha abbandonato e ha comunque ${if (number == 1) "un punto" else "$number punti"} in più. Restare fino alla fine non è servito."
            AwardKind.WonByStaying -> "${nameOrDeleted(award.other?.name.orEmpty())} ha abbandonato con ${if (number == 1) "un punto" else "$number punti"} in più. Ha vinto chi non aveva di meglio da fare."
            AwardKind.LostByBonus -> if (number == 1) "Un punto in più nella parte alta e avrebbe vinto. Uno." else "$number punti in più nella parte alta e avrebbe vinto."
            AwardKind.Collapse -> "In testa per $number round. Non in quello che contava."
            AwardKind.Comeback -> "Al round ${award.round} era sotto di $number punti. Qualcuno ha festeggiato troppo presto."
            AwardKind.WastedYahtzee -> "Ha fatto Yahtzee ed è all'ultimo posto. Non era facile."
            AwardKind.Narrow -> if (number == 1) "Un punto dalla vittoria. Fa più male di cento." else "$number punti dalla vittoria. Fa più male di cento."
            AwardKind.Luck -> "$number Yahtzee in una partita. Dirà che è bravura."
            AwardKind.Zeros -> "$number caselle a zero. A un certo punto non è più sfortuna."
            AwardKind.Distant -> "A $number punti dalla vittoria. Giocava un'altra partita."
            AwardKind.MissedBonus -> if (number == 1) "Un punto in meno del necessario, 35 persi." else "$number punti in meno del necessario, 35 persi."
            AwardKind.Monologue -> "In testa dal primo round all'ultimo. Gli altri facevano numero."
            AwardKind.PoorChance -> "$number punti nella casella dove va bene tutto."
        }
    }
    override val shareImage = "Condividi l'immagine"
    override fun version(name: String) = "Versione $name"
    override val checkingVersion = "Cerco aggiornamenti…"
    override val latestVersion = "È la più recente"
    override fun newVersion(name: String) = "È uscita la $name"
    override val versionUnknown = "Non riesco a cercare aggiornamenti. Tocca per riprovare"
    override val updatesItself = "Il sito si aggiorna da solo"
    override val update = "Aggiorna"
    override fun downloading(percent: Int) = "Scarico la nuova versione… $percent%"
    override val updateFailed = "Aggiornamento non riuscito"
    override val tryAgain = "Riprova"
    override val closeNotice = "Chiudi l'avviso"
    override val allowInstall = "La prima volta Android vuole il tuo permesso: nella prossima schermata attiva l'interruttore, poi torna indietro."
    override val goOn = "Continua"

    override val logoComplaints = mapOf(
        6 to "Hai finito?",
        12 to "Premere più forte non alza il punteggio",
        18 to "Ora capisco perché perdi sempre",
        24 to "Basta. Trovati un altro dado",
        28 to "Sono tornato solo perché ci abito",
        40 to "Ti ho dato cinque dadi e tocchi ancora me",
        52 to "Gli altri stanno giocando. Senza di te",
        64 to "Tanta costanza, per questo",
        78 to "Ormai è un problema tuo",
        90 to "Altri dieci e mi arrendo",
        500 to "Hai sentito un crac?",
        750 to "Smettila, si vede dentro",
        950 to "Non reggo più",
    )
    override val goldenDie = "Dado d'oro"
    override val goldenFound = "Hai vinto. È oro, anche nelle lobby"
    override val goldWon = "Hai sbloccato il tema Oro e i dadi d'oro"
    override fun name(dice: DiceSet) = when (dice) {
        DiceSet.Classic -> "Classici"
        DiceSet.Rainbow -> "Arcobaleno"
        DiceSet.TwoTone -> "Bicolore"
        DiceSet.Night -> "Notte"
        DiceSet.Gold -> "Oro"
        DiceSet.Electric -> "Elettrici"
        else -> name(dice.treasure!!)
    }
    override fun diceWon(dice: DiceSet) = "Hai sbloccato i dadi ${name(dice)}"
    override fun name(treasure: Treasure) = when (treasure) {
        Treasure.Carbon -> "Carbonio"
        Treasure.Crystal -> "Cristallo"
        Treasure.Electric -> "Elettrico"
        Treasure.Lava -> "Lava"
        Treasure.Galaxy -> "Galassia"
    }
    override fun treasureWon(treasure: Treasure) = when (treasure) {
        Treasure.Carbon -> "Hai sbloccato il tema, i dadi e il simbolo Carbonio"
        Treasure.Crystal -> "Hai sbloccato i dadi Cristallo"
        Treasure.Electric -> "Hai sbloccato i dadi Elettrici e il loro simbolo"
        else -> "Hai sbloccato i dadi e il simbolo ${name(treasure)}"
    }
    override val crystalAvatarWon = "Si è rotto. Dentro c'era il simbolo di Cristallo"
    override val useAll = "Usa tutto"
    override val useIt = "Usalo subito"
    override val useNow = "Usali subito"
    override val useGoldAll = "Usa tema e dadi"
    override val useGoldDice = "Solo i dadi"
    override val later = "Più tardi"
    override val yourDice = "I tuoi dadi"
    override val yourDiceHint = "Li usi qui e nelle partite"
    override val scoreHidden = "Punteggio nascosto"
    override val showScore = "Mostra il punteggio"
    override val holdToPeek = "Tieni premuto l'occhio per vedere"
    override val roll = "Tira"
    override val newTurn = "Nuovo turno"
    override val rollDice = "Tira i dadi"
    override val dice = "Dadi"
    override val backToSheet = "Torna alla scheda"
    override fun rollNumber(number: Int) = "Tiro $number di 3"
    override val holdHint = "Tocca i dadi che vuoi tenere"
    override fun die(face: Int, held: Boolean) = if (held) "Dado $face, tenuto" else "Dado $face"

    override val endGame = "Termina partita"
    override val endGameQuestion = "Vuoi terminare la partita? I punti segnati andranno persi."
    override val newLobby = "Crea lobby"
    override val createLobby = "Crea una lobby"
    override val joinLobby = "Entra con un codice"
    override fun backToLobby(code: String) = "Torna nella lobby $code"
    override val yourName = "Il tuo nome"
    override val avatarTitle = "Simbolo"
    override fun avatar(number: Int) = "Simbolo $number"
    override fun avatar(treasure: Treasure) = "Simbolo ${name(treasure)}"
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
    override val invite = "Invita con il codice o il QR"
    override val showQr = "Mostra il QR"
    override val hideQr = "Nascondi il QR"
    override val scanToJoin = "Inquadra per entrare"
    override val shareLink = "Condividi il link"
    override fun players(count: Int) = "Giocatori · $count"
    override val turnOrderHint = "Si gioca in quest'ordine"
    override val shuffle = "Mescola l'ordine"
    override val reorderHint = "Trascina per cambiare l'ordine dei turni"
    override fun moveUp(name: String) = "Sposta su $name"
    override fun moveDown(name: String) = "Sposta giù $name"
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
    override val abandonGame = "Abbandona partita"
    override val abandon = "Abbandona"
    override fun abandonQuestion(streak: Int?) = "Vuoi abbandonare la partita? Non potrai più rientrare e gli altri continueranno senza di te." +
        if (streak == null) "" else "\n\nPerderai anche la tua serie di $streak vittorie."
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
    override fun contest(left: Int?) = if (left == null) "Contesta" else "Contesta ($left)"
    override fun contestedBy(name: String) = "$name contesta questa giocata"
    override val contestPause = "Il gioco è in pausa finché non si chiarisce."
    override val confirmMove = "È giusta"
    override val correct = "Correggi"
    override fun fixTitle(box: String, value: Int) = "Correggi $box, $value"
    override val fixRefused = "Così non sarebbe più valida una giocata fatta dopo."
    override val tapToFix = "Tocca per correggere"
    override val showMove = "Mostra l'ultima giocata"
    override fun wasBefore(box: String, value: Int) = "Prima: $box, $value"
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
        "invalid_email" -> "Controlla l'indirizzo email."
        "wrong_code" -> "Codice sbagliato o scaduto."
        "email_failed" -> "Non siamo riusciti a inviare l'email. Riprova."
        "accounts_unavailable" -> "Gli account non sono attivi su questo server."
        "passkey_failed", "passkey_refused" -> "Passkey non riuscita. Se non hai ancora un account, crealo. Se la tua passkey è su un altro dispositivo, usa l'email."
        "passkey_not_created" -> "Sei dentro, ma la passkey non è stata creata. Puoi riprovare quando vuoi."
        "too_many_passkeys" -> "Hai già molte passkey: rimuovine una."
        "signed_out" -> "La sessione è scaduta: accedi di nuovo."
        "not_found" -> "Nessuna lobby con questo codice."
        "group_not_found" -> "Questo gruppo non c'è, o l'invito non vale più."
        "group_full" -> "Il gruppo è al completo."
        "too_many_groups" -> "Fai già parte di troppi gruppi."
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

    override val languageTag = "it"
    override val profile = "Profilo"
    override val account = "Account"
    override val accountHint = "Ritrova nome, partite e dadi sbloccati su ogni dispositivo. Accedi con l'impronta o il blocco schermo, senza password."
    override val email = "Email"
    override val sendCode = "Inviami il codice"
    override val createAccount = "Crea un account"
    override val createAccountHint = "Ti inviamo un codice per confermare che l'email è tua. Poi crei la passkey, e da lì in poi accedi solo con quella."
    override val noPasskeyHere = "Non hai la passkey qui?"
    override val noPasskeyHint = "Entra con l'email del tuo account. Poi crei una passkey anche su questo dispositivo."
    override val confirmCode = "Conferma e crea la passkey"
    override val code = "Codice di 6 cifre"
    override val signIn = "Accedi"
    override val changeEmail = "Cambia email o richiedi un altro codice"
    override val accountActions = "Passkey, uscita ed eliminazione"
    override val passkeyHint = "Con una passkey accedi con l'impronta o il blocco schermo, senza aspettare l'email."
    override val addPasskey = "Crea una passkey"
    override val removePasskey = "Rimuovi"
    override val removePasskeyQuestion = "Vuoi rimuovere questa passkey? Potrai sempre accedere con il codice via email."
    override val signOut = "Esci dall'account"
    override val deleteAccount = "Elimina l'account"
    override val deleteQuestion = "Vuoi eliminare l'account? Profilo, passkey e partite in solitaria verranno cancellati per sempre. Nelle partite degli altri resterà solo il tuo punteggio, senza nome."
    override val importQuestion = "Vuoi aggiungere al tuo account le partite già giocate su questo dispositivo?"
    override val importYes = "Aggiungi"
    override val importNo = "No, lasciale qui"
    override val history = "Storico"
    override val groups = "Gruppi"
    override val groupsAbout = "Metti insieme le persone con cui giochi di solito: la classifica, i testa a testa e i record si riempiono da soli, partita dopo partita."
    override val groupsSignIn = "Per i gruppi serve un account."
    override val createGroup = "Crea un gruppo"
    override val groupName = "Nome del gruppo"
    override val gatheringTile = "Si gioca!"
    override val gathering = "Si gioca!"
    override val playWithGroup = "Gioca con il gruppo"
    override val inviteToGroup = "Invita nel gruppo"
    override val groupInvite = "Invito a un gruppo"
    override val groupInviteHint = "Chi apre il link o inquadra il codice può entrare nel gruppo."
    override val joinGroup = "Entra nel gruppo"
    override val joinGroupHint = "Nel gruppo si vedono il tuo nome e i risultati delle partite che avete giocato insieme, anche quelle passate."
    override val renameGroup = "Cambia nome al gruppo"
    override val save = "Salva"
    override val leaveGroup = "Esci dal gruppo"
    override val leaveGroupQuestion = "Vuoi uscire dal gruppo? Le tue partite restano nel tuo storico."
    override val lastLeavesQuestion = "Nel gruppo ci sei solo tu: se esci viene eliminato."
    override val removeFromGroup = "Togli dal gruppo"
    override val membersTitle = "Chi c'è"
    override val neverTogether = "Nessuna partita con il gruppo"
    override val groupStatsHint = "Contano le partite con almeno due di voi. Vince chi fa più punti tra i membri del gruppo."
    override val records = "Record"
    override val headToHead = "Testa a testa"
    override val winsInGroup = "Vittorie"
    override val allGames = "Tutte"
    override val tableGames = "Al tavolo"
    override val digitalGames = "Digitali"
    override val noName = "Senza nome"
    override fun membersCount(members: Int) = if (members == 1) "1 persona" else "$members persone"
    override fun rankingOf(games: Int) = if (games == 1) "Classifica · 1 partita" else "Classifica · $games partite"
    override fun gamesAndAverage(games: Int, average: Int) = (if (games == 1) "1 partita" else "$games partite") + " · media $average"
    override fun wins(count: Int) = if (count == 1) "vittoria" else "vittorie"
    override fun record(kind: String) = when (kind) {
        "best" -> "Punteggio più alto"
        "worst" -> "Punteggio più basso"
        "gap" -> "Distacco più grande"
        "streak" -> "Più vittorie di fila"
        "yahtzees" -> "Più Yahtzee"
        else -> null
    }
    override fun against(name: String) = "Contro $name"
    override fun duel(games: Int, draws: Int) =
        (if (games == 1) "1 partita" else "$games partite") + if (draws > 0) " · $draws pari" else ""
    override fun invitedBy(names: List<String>) = if (names.size == 1) "Nel gruppo c'è ${names[0]}." else "Nel gruppo ci sono ${names.joinToString()}."
    override fun removeFromGroupQuestion(name: String) = "Vuoi togliere $name dal gruppo? Il vecchio link di invito smette di funzionare."
    override val gamesTitle = "Partite"
    override val noGames = "Qui troverai le partite finite."
    override val historyHint = "Le partite sono legate a questo dispositivo. Con un account le ritrovi ovunque."
    override val showMore = "Mostra altre"
    override val recordTile = "Record"
    override val averageTile = "Media"
    override val winsTile = "Vittorie in lobby"
    override val yahtzeeTile = "Partite con Yahtzee"
    override val bonusTile = "Partite con bonus alto"
    override val soloGame = "Da solo"
    override val deletedPlayer = "Giocatore eliminato"
    override val hasAbandoned = "Ha abbandonato"
    override val rematch = "Rivincita"
    override val joinRematch = "Entra nella rivincita"
    override val scanToWatch = "Inquadra per guardare"
    override val board = "Tabellone"
    override val useAsBoard = "Usa come tabellone"
    override fun codeSent(email: String) = "Abbiamo inviato un codice a $email. Vale 10 minuti."
    override fun passkeyOf(date: String) = "Passkey del $date"
    override fun wonOf(players: Int) = "Vittoria tra $players giocatori"
    override fun winsInARow(wins: Int) = "$wins vittorie di fila"
    override fun cardOf(name: String) = "Scheda di $name"
    override val allPlayers = "Tutti i giocatori"
    override val inThisGroup = "In questo gruppo"

    override val medals = "Medaglie"
    override val noMedals = "Si vincono nelle partite in lobby con almeno un altro giocatore che ha un account."
    override val shownToOthers = "In mostra per gli altri"
    override val showMedal = "Mettila in mostra"
    override val medalsToWin = "Da vincere"
    override val newMedals = "Nuove medaglie"
    override val seeMedals = "Vedi le medaglie"
    override val medalsAlreadyHint = "Le hai vinte con le partite già giocate. Le trovi nel tuo profilo."
    override fun medalsAlready(count: Int) = if (count == 1) "Hai già una medaglia" else "Hai già $count medaglie"
    override fun wonMedals(count: Int) = "Vinte, $count"
    override fun medalCount(count: Int) = if (count == 1) "1 medaglia" else "$count medaglie"
    override fun valueOf(value: Int, goal: Int) = "$value di $goal"
    override fun level(level: Int) = when (level) {
        1 -> "Bronzo"
        2 -> "Argento"
        else -> "Oro"
    }
    override fun name(medal: Medal) = when (medal) {
        Medal.Winner -> "Vincente"
        Medal.Regular -> "Habitué"
        Medal.Streak -> "In serie"
        Medal.Yahtzee -> "Yahtzee!"
        Medal.Score -> "Punteggio alto"
        Medal.Bonus -> "Bonus di ferro"
        Medal.Nemesis -> "Nemesi"
        Medal.Group -> "Anima del gruppo"
        Medal.Comeback -> "Rimonta"
        Medal.PhotoFinish -> "Fotofinish"
        Medal.Zeros -> "Collezionista di zeri"
    }
    override fun about(medal: Medal) = when (medal) {
        Medal.Winner -> "Partite vinte in lobby"
        Medal.Regular -> "Partite giocate in lobby"
        Medal.Streak -> "Vittorie di fila"
        Medal.Yahtzee -> "Yahtzee fatti in tutto"
        Medal.Score -> "Il punteggio migliore in una partita"
        Medal.Bonus -> "Bonus alto in più partite di fila"
        Medal.Nemesis -> "Volte che hai battuto la stessa persona"
        Medal.Group -> "Partite giocate con lo stesso gruppo"
        Medal.Comeback -> "Vincere dopo essere stati ultimi a metà partita"
        Medal.PhotoFinish -> "Vincere di un solo punto"
        Medal.Zeros -> "Cinque zeri nella stessa partita"
    }
    override fun goal(medal: Medal, count: Int) = when (medal) {
        Medal.Winner -> if (count == 1) "1 vittoria" else "$count vittorie"
        Medal.Regular, Medal.Group -> "$count partite"
        Medal.Streak -> "$count vittorie di fila"
        Medal.Yahtzee -> "$count Yahtzee"
        Medal.Score -> "$count punti"
        Medal.Bonus -> "$count partite di fila"
        Medal.Nemesis -> "$count volte"
        else -> about(medal)
    }
    override fun feat(medal: Medal, goal: Int) = when (medal) {
        Medal.Regular -> "$goal partite giocate"
        Medal.Score -> "$goal punti in una partita"
        Medal.Bonus -> "Bonus alto in $goal partite di fila"
        Medal.Nemesis -> "$goal vittorie sulla stessa persona"
        Medal.Group -> "$goal partite con lo stesso gruppo"
        else -> goal(medal, goal)
    }
    override fun wonBy(medal: Medal, name: String, goal: Int) = when (medal) {
        Medal.Winner -> if (goal == 1) "La prima vittoria di $name" else "$name ha vinto $goal partite"
        Medal.Regular -> "$name ha giocato $goal partite"
        Medal.Streak -> "$name ha vinto $goal partite di fila"
        Medal.Yahtzee -> if (goal == 1) "Il primo Yahtzee di $name" else "$name ha fatto $goal Yahtzee"
        Medal.Score -> "Almeno $goal punti per $name"
        Medal.Bonus -> "Bonus alto per $name in $goal partite di fila"
        Medal.Nemesis -> "$name ha battuto $goal volte la stessa persona"
        Medal.Group -> "$name ha giocato $goal partite con il gruppo"
        Medal.Comeback -> "A metà partita $name era all'ultimo posto"
        Medal.PhotoFinish -> "$name ha vinto di un solo punto"
        Medal.Zeros -> "$name ha segnato almeno cinque zeri"
    }
    override fun placeOf(position: Int, players: Int) = "$position° su $players"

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

    override val quickGame = "Quick game"
    override val resume = "Resume game"
    override fun progress(boxes: Int, total: Int) = "$boxes of 13 boxes · $total points"
    override fun best(total: Int) = "Your best: $total"

    override val newGame = "New game"
    override val yahtzeeBonusOption = "Yahtzee bonus"
    override val yahtzeeBonusHint = "100 points for each Yahtzee after the first"
    override val jokerOption = "Joker"
    override val jokerHint = "An extra Yahtzee can count as a full house or a straight"
    override val zeroYahtzeeOption = "Never zero the Yahtzee"
    override val zeroYahtzeeHint = "The Yahtzee box can take a zero only when it is the last one left"
    override val zeroYahtzeeRefused = "In this game you can score 0 here only when it is the last box."
    override val diceHelpOption = "Where do I score it?"
    override val diceHelpHint = "Anyone can ask the app what their dice are worth"
    override val contestOption = "Contests"
    override val contestHint = "Anyone in doubt can pause the game and have a move checked"
    override val contestLimit = "How many each, in a game"
    override val noLimit = "No limit"
    override val noRules = "No extra rules"
    override fun contestsEach(limit: Int) = "Contests: $limit"
    override val whereToScore = "Where do I score it?"
    override val whereToScoreThese = "Where do you score them?"
    override val digitalGame = "Digital game"
    override val digitalAbout = "The app rolls the dice, one turn at a time and in front of everyone. The points count themselves, so there is nothing to contest."
    override val propose = "Propose"
    override val accept = "Accept"
    override val noThanks = "No, thanks"
    override val digitalOff = "The digital game has not started"
    override val rollAgain = "Roll again"
    override val scoreDice = "Score"
    override fun proposes(name: String) = "$name proposes a digital game"
    override fun waitingAnswers(names: String) = "Waiting for $names"
    override fun isRolling(name: String) = "$name is rolling"
    override fun aboutToRoll(name: String) = "It's $name's turn"
    override val pickDice = "Tap the five dice you rolled"
    override fun pickedDie(face: Int) = "Remove the $face"
    override val clearDice = "Start again"
    override val worthPoints = "Tap a box to score it"
    override val worthNothing = "Worth zero here"
    override val onlyJokerBoxes = "You rolled another Yahtzee: the rules allow only these boxes."

    override val adminPage = "Admin page"
    override val lobbyClosed = "This game has been closed."
    override val guide = "How to score"
    override val guideTurn = "On your turn you roll the dice up to three times, keeping the ones you like. Then you score one box. " +
        "Each box is used only once: after 13 turns the highest total wins."
    override val upperGuide = "These are the boxes from Ones to Sixes. Only the dice with that number count, added together."
    override val upperBonusGuide = "With at least 63 points in the upper section you get 35 more. Three equal dice for each number are enough."
    override val specialCases = "Special cases"
    override val zeroTitle = "When nothing fits"
    override val zeroGuide = "You still have to score a free box. If the dice do not fit it, you score 0 and the box is used."
    override val extraYahtzeeTitle = "Another Yahtzee"
    override val extraYahtzeeGuide = "If the Yahtzee box already has 50, each further Yahtzee is worth 100 more points, on top of those of the box you score."
    override val jokerGuide = "With the Yahtzee box already used, a Yahtzee goes first in the box of its number. " +
        "If that is taken, use the lower section: Full house and both straights are worth full points."
    override val zeroYahtzeeGuide = "You can score 0 in the Yahtzee box only when it is the last one left."
    override val ruleOn = "On in this game"
    override val ruleOff = "Off in this game"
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
    override fun rolled(name: String) = "$name rolled a"
    override val bonusCheer = "Bonus!"
    override val gameOver = "Game over"
    override val newRecord = "New record!"
    override fun record(total: Int) = "Record to beat: $total"

    override val theme = "Theme"
    override val language = "Language"
    override val system = "System"
    override val light = "Light"
    override val dark = "Dark"
    override val colors = "Colors"
    override fun name(palette: Palette) = when (palette) {
        Palette.Mint -> "Mint"
        Palette.Ocean -> "Ocean"
        Palette.Sunset -> "Sunset"
        Palette.Plum -> "Plum"
        Palette.Cherry -> "Cherry"
        Palette.Graphite -> "Graphite"
        Palette.Wallpaper -> "Wallpaper"
        Palette.Gold -> "Gold"
        Palette.Carbon -> name(Treasure.Carbon)
    }

    override val vibration = "Vibration"
    override val showGrid = "Show as a grid"
    override val showList = "Show as a list"
    override val shortBonus = "Bonus"
    override val progress = "How it went"
    override fun ahead(names: String, total: Int) = "Ahead: $names, $total"
    override val aheadHint = "In a row, who was ahead after each round"
    override val shareRanking = "Share the ranking"
    override val awards = "Verdicts"
    override fun title(kind: AwardKind) = when (kind) {
        AwardKind.BeatenByQuitter -> "Against an empty chair"
        AwardKind.WonByStaying -> "Win by default"
        AwardKind.LostByBonus -> "Win given away"
        AwardKind.Collapse -> "Collapse"
        AwardKind.Comeback -> "Comeback"
        AwardKind.WastedYahtzee -> "Wasted Yahtzee"
        AwardKind.Narrow -> "Almost"
        AwardKind.Luck -> "Shameless luck"
        AwardKind.Zeros -> "Zero collection"
        AwardKind.Distant -> "Another league"
        AwardKind.MissedBonus -> "Bonus missed"
        AwardKind.Monologue -> "Monologue"
        AwardKind.PoorChance -> "Wasted Chance"
    }
    override fun remark(award: Award): String {
        val number = award.number
        return when (award.kind) {
            AwardKind.BeatenByQuitter -> "${nameOrDeleted(award.other?.name.orEmpty())} abandoned the game and still has ${if (number == 1) "one more point" else "$number more points"}. Staying until the end did not help."
            AwardKind.WonByStaying -> "${nameOrDeleted(award.other?.name.orEmpty())} abandoned the game with ${if (number == 1) "one more point" else "$number more points"}. The win went to who had nothing better to do."
            AwardKind.LostByBonus -> if (number == 1) "One more point in the upper section would have won it. One." else "$number more points in the upper section would have won it."
            AwardKind.Collapse -> "Ahead for $number rounds. Not the one that counted."
            AwardKind.Comeback -> "$number points behind at round ${award.round}. Someone celebrated too soon."
            AwardKind.WastedYahtzee -> "Rolled a Yahtzee and came last. That takes some doing."
            AwardKind.Narrow -> if (number == 1) "One point from winning. It hurts more than a hundred." else "$number points from winning. It hurts more than a hundred."
            AwardKind.Luck -> "$number Yahtzees in one game. Will call it skill."
            AwardKind.Zeros -> "$number boxes at zero. At some point it stops being bad luck."
            AwardKind.Distant -> "$number points from winning. Was playing a different game."
            AwardKind.MissedBonus -> if (number == 1) "One point short, 35 lost." else "$number points short, 35 lost."
            AwardKind.Monologue -> "Ahead from the first round to the last. The others were there to make up the numbers."
            AwardKind.PoorChance -> "$number points in the box where anything goes."
        }
    }
    override val shareImage = "Share the picture"
    override fun version(name: String) = "Version $name"
    override val checkingVersion = "Looking for updates…"
    override val latestVersion = "It is the latest one"
    override fun newVersion(name: String) = "Version $name is out"
    override val versionUnknown = "Cannot look for updates. Tap to try again"
    override val updatesItself = "The site updates itself"
    override val update = "Update"
    override fun downloading(percent: Int) = "Downloading the new version… $percent%"
    override val updateFailed = "The update failed"
    override val tryAgain = "Try again"
    override val closeNotice = "Close the notice"
    override val allowInstall = "The first time Android wants your permission: turn on the switch in the next screen, then come back."
    override val goOn = "Continue"

    override val logoComplaints = mapOf(
        6 to "Are you done?",
        12 to "Pressing harder won't raise your score",
        18 to "Now I see why you always lose",
        24 to "Enough. Find another die",
        28 to "I'm only back because I live here",
        40 to "I gave you five dice and you still poke me",
        52 to "The others are playing. Without you",
        64 to "All that dedication, for this",
        78 to "This is your problem now",
        90 to "Ten more and I give up",
        500 to "Did you hear a crack?",
        750 to "Stop it, you can see inside",
        950 to "I can't take any more",
    )
    override val goldenDie = "Golden die"
    override val goldenFound = "You win. It's gold, in lobbies too"
    override val goldWon = "You have unlocked the Gold theme and the gold dice"
    override fun name(dice: DiceSet) = when (dice) {
        DiceSet.Classic -> "Classic"
        DiceSet.Rainbow -> "Rainbow"
        DiceSet.TwoTone -> "Two-tone"
        DiceSet.Night -> "Night"
        DiceSet.Gold -> "Gold"
        else -> name(dice.treasure!!)
    }
    override fun diceWon(dice: DiceSet) = "You have unlocked the ${name(dice)} dice"
    override fun name(treasure: Treasure) = when (treasure) {
        Treasure.Carbon -> "Carbon"
        Treasure.Crystal -> "Crystal"
        Treasure.Electric -> "Electric"
        Treasure.Lava -> "Lava"
        Treasure.Galaxy -> "Galaxy"
    }
    override fun treasureWon(treasure: Treasure) = when (treasure) {
        Treasure.Carbon -> "You have unlocked the Carbon theme, dice and symbol"
        Treasure.Crystal -> "You have unlocked the Crystal dice"
        else -> "You have unlocked the ${name(treasure)} dice and symbol"
    }
    override val crystalAvatarWon = "It broke. The Crystal symbol was inside"
    override val useAll = "Use everything"
    override val useIt = "Use it now"
    override val useNow = "Use them now"
    override val useGoldAll = "Use theme and dice"
    override val useGoldDice = "Only the dice"
    override val later = "Later"
    override val yourDice = "Your dice"
    override val yourDiceHint = "You use them here and in games"
    override val scoreHidden = "Score hidden"
    override val showScore = "Show the score"
    override val holdToPeek = "Hold the eye to see it"
    override val roll = "Roll"
    override val newTurn = "New turn"
    override val rollDice = "Roll the dice"
    override val dice = "Dice"
    override val backToSheet = "Back to the sheet"
    override fun rollNumber(number: Int) = "Roll $number of 3"
    override val holdHint = "Tap the dice you want to keep"
    override fun die(face: Int, held: Boolean) = if (held) "Die $face, kept" else "Die $face"

    override val endGame = "End game"
    override val endGameQuestion = "End the game? The scores so far will be lost."
    override val newLobby = "Create lobby"
    override val createLobby = "Create a lobby"
    override val joinLobby = "Join with a code"
    override fun backToLobby(code: String) = "Back to lobby $code"
    override val yourName = "Your name"
    override val avatarTitle = "Symbol"
    override fun avatar(number: Int) = "Symbol $number"
    override fun avatar(treasure: Treasure) = "${name(treasure)} symbol"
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
    override val invite = "Invite with the code or QR"
    override val showQr = "Show the QR code"
    override val hideQr = "Hide the QR code"
    override val scanToJoin = "Scan to join"
    override val shareLink = "Share the link"
    override fun players(count: Int) = "Players · $count"
    override val turnOrderHint = "You play in this order"
    override val shuffle = "Shuffle the order"
    override val reorderHint = "Drag to change the turn order"
    override fun moveUp(name: String) = "Move $name up"
    override fun moveDown(name: String) = "Move $name down"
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
    override val abandonGame = "Abandon the game"
    override val abandon = "Abandon"
    override fun abandonQuestion(streak: Int?) = "Abandon the game? You will not be able to come back, and the others will go on without you." +
        if (streak == null) "" else "\n\nYou will also lose your streak of $streak wins."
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
    override fun contest(left: Int?) = if (left == null) "Contest" else "Contest ($left)"
    override fun contestedBy(name: String) = "$name contests this move"
    override val contestPause = "The game is paused until this is settled."
    override val confirmMove = "It is right"
    override val correct = "Correct"
    override fun fixTitle(box: String, value: Int) = "Correct $box, $value"
    override val fixRefused = "This would make a later move invalid."
    override val tapToFix = "Tap to correct"
    override val showMove = "Show the last move"
    override fun wasBefore(box: String, value: Int) = "Before: $box, $value"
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
        "invalid_email" -> "Check the email address."
        "wrong_code" -> "Wrong or expired code."
        "email_failed" -> "We could not send the email. Try again."
        "accounts_unavailable" -> "Accounts are off on this server."
        "passkey_failed", "passkey_refused" -> "The passkey did not work. If you have no account yet, create one. If your passkey is on another device, use your email."
        "passkey_not_created" -> "You are signed in, but the passkey was not created. You can try again whenever you like."
        "too_many_passkeys" -> "You already have many passkeys: remove one."
        "signed_out" -> "Your session has expired: sign in again."
        "not_found" -> "No lobby with this code."
        "group_not_found" -> "This group does not exist, or the invite is no longer valid."
        "group_full" -> "The group is full."
        "too_many_groups" -> "You are already in too many groups."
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

    override val languageTag = "en"
    override val profile = "Profile"
    override val account = "Account"
    override val accountHint = "Find your name, games and unlocked dice on every device. Sign in with your fingerprint or screen lock, no password."
    override val email = "Email"
    override val sendCode = "Send me a code"
    override val createAccount = "Create an account"
    override val createAccountHint = "We send you a code to confirm that the email is yours. Then you create a passkey, and from then on you sign in with that alone."
    override val noPasskeyHere = "No passkey on this device?"
    override val noPasskeyHint = "Use the email of your account. Then you create a passkey on this device too."
    override val confirmCode = "Confirm and create the passkey"
    override val code = "6-digit code"
    override val signIn = "Sign in"
    override val changeEmail = "Change email or ask for another code"
    override val accountActions = "Passkeys, sign out and deletion"
    override val passkeyHint = "With a passkey you sign in with your fingerprint or screen lock, without waiting for the email."
    override val addPasskey = "Create a passkey"
    override val removePasskey = "Remove"
    override val removePasskeyQuestion = "Remove this passkey? You can always sign in with a code by email."
    override val signOut = "Sign out"
    override val deleteAccount = "Delete account"
    override val deleteQuestion = "Delete your account? Your profile, passkeys and solo games will be gone for good. Other people's games will keep your score, without your name."
    override val importQuestion = "Add the games already played on this device to your account?"
    override val importYes = "Add"
    override val importNo = "No, leave them here"
    override val history = "History"
    override val groups = "Groups"
    override val groupsAbout = "Bring together the people you usually play with: the ranking, the head-to-heads and the records fill up by themselves, game after game."
    override val groupsSignIn = "Groups need an account."
    override val createGroup = "Create a group"
    override val groupName = "Name of the group"
    override val gatheringTile = "Game on!"
    override val gathering = "Game on!"
    override val playWithGroup = "Play with the group"
    override val inviteToGroup = "Invite to the group"
    override val groupInvite = "Invite to a group"
    override val groupInviteHint = "Anyone who opens the link or scans the code can join the group."
    override val joinGroup = "Join the group"
    override val joinGroupHint = "The group sees your name and the results of the games you played together, past ones included."
    override val renameGroup = "Rename the group"
    override val save = "Save"
    override val leaveGroup = "Leave the group"
    override val leaveGroupQuestion = "Leave the group? Your games stay in your history."
    override val lastLeavesQuestion = "You are the only one in the group: if you leave, it is deleted."
    override val removeFromGroup = "Remove from the group"
    override val membersTitle = "Who is here"
    override val neverTogether = "No games with the group"
    override val groupStatsHint = "Games with at least two of you count. The win goes to the best score among the members of the group."
    override val records = "Records"
    override val headToHead = "Head to head"
    override val winsInGroup = "Wins"
    override val allGames = "All"
    override val tableGames = "Table"
    override val digitalGames = "Digital"
    override val noName = "No name"
    override fun membersCount(members: Int) = if (members == 1) "1 person" else "$members people"
    override fun rankingOf(games: Int) = if (games == 1) "Ranking · 1 game" else "Ranking · $games games"
    override fun gamesAndAverage(games: Int, average: Int) = (if (games == 1) "1 game" else "$games games") + " · average $average"
    override fun wins(count: Int) = if (count == 1) "win" else "wins"
    override fun record(kind: String) = when (kind) {
        "best" -> "Highest score"
        "worst" -> "Lowest score"
        "gap" -> "Widest gap"
        "streak" -> "Most wins in a row"
        "yahtzees" -> "Most Yahtzees"
        else -> null
    }
    override fun against(name: String) = "Against $name"
    override fun duel(games: Int, draws: Int) =
        (if (games == 1) "1 game" else "$games games") + if (draws > 0) " · $draws tied" else ""
    override fun invitedBy(names: List<String>) = if (names.size == 1) "${names[0]} is in the group." else "In the group: ${names.joinToString()}."
    override fun removeFromGroupQuestion(name: String) = "Remove $name from the group? The old invite link stops working."
    override val gamesTitle = "Games"
    override val noGames = "Finished games will appear here."
    override val historyHint = "These games belong to this device. With an account you find them everywhere."
    override val showMore = "Show more"
    override val recordTile = "Best"
    override val averageTile = "Average"
    override val winsTile = "Lobby wins"
    override val yahtzeeTile = "Games with a Yahtzee"
    override val bonusTile = "Games with the upper bonus"
    override val soloGame = "Solo"
    override val deletedPlayer = "Deleted player"
    override val hasAbandoned = "Abandoned the game"
    override val rematch = "Rematch"
    override val joinRematch = "Join the rematch"
    override val scanToWatch = "Scan to watch"
    override val board = "Scoreboard"
    override val useAsBoard = "Use as a scoreboard"
    override fun codeSent(email: String) = "We sent a code to $email. It works for 10 minutes."
    override fun passkeyOf(date: String) = "Passkey from $date"
    override fun wonOf(players: Int) = "Won among $players players"
    override fun winsInARow(wins: Int) = "$wins wins in a row"
    override fun cardOf(name: String) = "$name's card"
    override val allPlayers = "All players"
    override val inThisGroup = "In this group"

    override val medals = "Medals"
    override val noMedals = "You win them in lobby games with at least one other player who has an account."
    override val shownToOthers = "Shown to the others"
    override val showMedal = "Show this one"
    override val medalsToWin = "Still to win"
    override val newMedals = "New medals"
    override val seeMedals = "See the medals"
    override val medalsAlreadyHint = "You won them with the games you have already played. They are in your profile."
    override fun medalsAlready(count: Int) = if (count == 1) "You already have a medal" else "You already have $count medals"
    override fun wonMedals(count: Int) = "Won, $count"
    override fun medalCount(count: Int) = if (count == 1) "1 medal" else "$count medals"
    override fun valueOf(value: Int, goal: Int) = "$value of $goal"
    override fun level(level: Int) = when (level) {
        1 -> "Bronze"
        2 -> "Silver"
        else -> "Gold"
    }
    override fun name(medal: Medal) = when (medal) {
        Medal.Winner -> "Winner"
        Medal.Regular -> "Regular"
        Medal.Streak -> "On a streak"
        Medal.Yahtzee -> "Yahtzee!"
        Medal.Score -> "High score"
        Medal.Bonus -> "Iron bonus"
        Medal.Nemesis -> "Nemesis"
        Medal.Group -> "Soul of the group"
        Medal.Comeback -> "Comeback"
        Medal.PhotoFinish -> "Photo finish"
        Medal.Zeros -> "Zero collector"
    }
    override fun about(medal: Medal) = when (medal) {
        Medal.Winner -> "Lobby games won"
        Medal.Regular -> "Lobby games played"
        Medal.Streak -> "Wins in a row"
        Medal.Yahtzee -> "Yahtzees rolled in all games"
        Medal.Score -> "The best score in one game"
        Medal.Bonus -> "Upper bonus in several games in a row"
        Medal.Nemesis -> "Times you have beaten the same person"
        Medal.Group -> "Games played with the same group"
        Medal.Comeback -> "Win after being last halfway through"
        Medal.PhotoFinish -> "Win by a single point"
        Medal.Zeros -> "Five zeros in the same game"
    }
    override fun goal(medal: Medal, count: Int) = when (medal) {
        Medal.Winner -> if (count == 1) "1 win" else "$count wins"
        Medal.Regular, Medal.Group -> "$count games"
        Medal.Streak -> "$count wins in a row"
        Medal.Yahtzee -> if (count == 1) "1 Yahtzee" else "$count Yahtzees"
        Medal.Score -> "$count points"
        Medal.Bonus -> "$count games in a row"
        Medal.Nemesis -> "$count times"
        else -> about(medal)
    }
    override fun feat(medal: Medal, goal: Int) = when (medal) {
        Medal.Regular -> "$goal games played"
        Medal.Score -> "$goal points in one game"
        Medal.Bonus -> "Upper bonus in $goal games in a row"
        Medal.Nemesis -> "$goal wins over the same person"
        Medal.Group -> "$goal games with the same group"
        else -> goal(medal, goal)
    }
    override fun wonBy(medal: Medal, name: String, goal: Int) = when (medal) {
        Medal.Winner -> if (goal == 1) "The first win for $name" else "$name has won $goal games"
        Medal.Regular -> "$name has played $goal games"
        Medal.Streak -> "$name has won $goal games in a row"
        Medal.Yahtzee -> if (goal == 1) "The first Yahtzee for $name" else "$name has rolled $goal Yahtzees"
        Medal.Score -> "$name scored at least $goal points"
        Medal.Bonus -> "Upper bonus for $name in $goal games in a row"
        Medal.Nemesis -> "$name has beaten the same person $goal times"
        Medal.Group -> "$name has played $goal games with the group"
        Medal.Comeback -> "$name was last halfway through"
        Medal.PhotoFinish -> "$name won by a single point"
        Medal.Zeros -> "$name scored at least five zeros"
    }
    override fun placeOf(position: Int, players: Int) = "Place $position of $players"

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
