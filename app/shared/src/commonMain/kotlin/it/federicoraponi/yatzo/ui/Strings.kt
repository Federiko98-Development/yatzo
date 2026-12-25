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
    fun anotherYahtzeeHint(bonus: Boolean): String
    val whichFace: String
    fun face(value: Int): String
    fun score(value: Int): String
    fun scoreZeroQuestion(box: String): String
    fun jokerUseBox(box: String): String
    val jokerUseLower: String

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
    override fun anotherYahtzeeHint(bonus: Boolean) =
        if (bonus) "Cinque dadi uguali: +100 punti" else "Cinque dadi uguali"
    override val whichFace = "Quale numero?"
    override fun face(value: Int) = "Faccia $value"
    override fun score(value: Int) = "Segna $value"
    override fun scoreZeroQuestion(box: String) = "Vuoi segnare 0 in $box? La casella resta occupata."
    override fun jokerUseBox(box: String) = "Con il Joker questo Yahtzee va prima nella casella $box."
    override val jokerUseLower = "Con il Joker questo Yahtzee va in una casella libera della serie bassa."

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
    override fun anotherYahtzeeHint(bonus: Boolean) =
        if (bonus) "Five equal dice: +100 points" else "Five equal dice"
    override val whichFace = "Which number?"
    override fun face(value: Int) = "Face $value"
    override fun score(value: Int) = "Score $value"
    override fun scoreZeroQuestion(box: String) = "Score 0 in $box? The box will be used up."
    override fun jokerUseBox(box: String) = "With the Joker, this Yahtzee goes in the $box box first."
    override val jokerUseLower = "With the Joker, this Yahtzee goes in an open box of the lower section."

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
