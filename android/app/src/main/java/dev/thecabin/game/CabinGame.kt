package dev.thecabin.game

/**
 * Pure, Android-free game state for The Cabin.
 *
 * Stage 0 (hearth): build a fire in the right order (ordering puzzle).
 * Stage 1 (radio): tune the set to a frequency deduced from the logbook (dial puzzle).
 * Stage 2 (lookout beacon): open linked shutters, then light the lamp (linkage puzzle).
 * Stage 3: ending.
 */
class CabinGame() {

    var stage: Int = STAGE_HEARTH
        private set

    private val grate = StringBuilder()
    private var damperOpen = false
    private var frequency = RADIO_START
    private val shutters = INITIAL_SHUTTERS.copyOf()
    private var moves = 0
    private var feedback = OPENING_LINE
    internal val fuelOrder get() = grate.toString()
    internal val dialPosition get() = (frequency - RADIO_MIN).toFloat() / (RADIO_MAX - RADIO_MIN)
    internal val openShutters get() = shutters.indices.fold(0) { bits, i ->
        if (shutters[i]) bits or (1 shl i) else bits
    }

    val title: String
        get() = when (stage) {
            STAGE_HEARTH -> "The Hearth"
            STAGE_RADIO -> "The Radio"
            STAGE_BEACON -> "The Lookout Beacon"
            else -> "First Light"
        }

    val narrative: String
        get() = sceneText() + "\n\n" + feedback

    val clue: String
        get() = when (stage) {
            STAGE_HEARTH -> "Carved into the mantel: “SMALL FEEDS LARGE. LET IT BREATHE BEFORE THE SPARK.”"
            STAGE_RADIO -> "Logbook, in a careful hand: “If the snow takes the phone line, call the relay on our " +
                "anniversary — dial the month, a point, then the day.” Pinned beside it, a photo of two " +
                "skaters on a frozen lake, inked on the back: “14 July.”"
            STAGE_BEACON -> "Brass plate under the levers: “Each lever swings its own shutter — and the shutters " +
                "either side of it.”"
            else -> "Tom's last words before the rotors: “Ruth always said someone would need this place one day.”"
        }

    val readout: String
        get() = when (stage) {
            STAGE_HEARTH -> "Grate: " + (if (grate.isEmpty()) "empty" else grate.map { fuelName(it) }.joinToString(" → ")) +
                "   ·   Damper: " + (if (damperOpen) "open" else "shut")
            STAGE_RADIO -> "${formatFrequency(frequency)} MHz   " + signalBars(frequency) + "   " + signalWords(frequency)
            STAGE_BEACON -> "Shutters: " + shutters.joinToString("  ") { if (it) "[open]" else "[shut]" }
            else -> "Rescued at dawn   ·   $moves moves"
        }

    val actions: List<String>
        get() = when (stage) {
            STAGE_HEARTH -> listOf(
                "Lay birch bark",
                "Lay split kindling",
                "Lay oak log",
                if (damperOpen) "Close the damper" else "Open the damper",
                "Strike a match",
                "Clear the grate",
            )
            STAGE_RADIO -> listOf(
                "Dial down 0.10",
                "Dial up 0.10",
                "Fine down 0.01",
                "Fine up 0.01",
                "Key the microphone",
            )
            STAGE_BEACON -> listOf(
                "Pull lever 1",
                "Pull lever 2",
                "Pull lever 3",
                "Pull lever 4",
                "Light the lamp",
                "Reset the linkage",
            )
            else -> listOf("Begin again")
        }

    fun act(index: Int) {
        if (index !in actions.indices) return
        moves++
        when (stage) {
            STAGE_HEARTH -> actHearth(index)
            STAGE_RADIO -> actRadio(index)
            STAGE_BEACON -> actBeacon(index)
            else -> resetAll()
        }
    }

    fun save(): String = listOf(
        SAVE_HEADER,
        "stage=$stage",
        "grate=$grate",
        "damper=${if (damperOpen) 1 else 0}",
        "freq=$frequency",
        "shutters=" + shutters.joinToString("") { if (it) "1" else "0" },
        "moves=$moves",
    ).joinToString(";")

    private fun actHearth(index: Int) {
        when (index) {
            0, 1, 2 -> layFuel("BKL"[index])
            3 -> {
                damperOpen = !damperOpen
                feedback = if (damperOpen) {
                    "You haul the iron handle. Somewhere up the flue, a cold draught begins to breathe."
                } else {
                    "The damper clanks shut. The flue falls silent."
                }
            }
            4 -> strikeMatch()
            5 -> {
                feedback = if (grate.isEmpty()) "The grate is already bare and cold."
                else "You sweep the grate clean with numb fingers."
                grate.setLength(0)
            }
        }
    }

    private fun layFuel(fuel: Char) {
        if (grate.contains(fuel)) {
            feedback = "The ${fuelName(fuel)} is already on the grate."
            return
        }
        grate.append(fuel)
        feedback = when (fuel) {
            'B' -> "Papery birch bark curls in your palm. You tuck it onto the grate."
            'K' -> "Split kindling clatters into place, dry and resin-scented."
            else -> "The oak log lands with a heavy, satisfying thump."
        }
    }

    private fun strikeMatch() {
        val laid = grate.toString()
        feedback = when {
            laid.isEmpty() -> "The match flares and dies over an empty grate. A waste of warmth."
            laid.first() != 'B' -> "The flame licks the ${fuelName(laid.first())} and gutters out. It needs something smaller to catch first."
            laid.length < 3 -> "The bark catches, glows, and collapses into ash. There was nothing waiting above it to feed on."
            laid != "BKL" -> "The bark flares, but the oak log crushes it before the kindling can take. Small must feed large."
            !damperOpen -> "Flame blooms — then smoke rolls back into the room, choking it. The fire has nothing to breathe through."
            else -> null
        } ?: run {
            stage = STAGE_RADIO
            "Bark, then kindling, then the oak catches with a low roar. Warm light floods the cabin — and falls " +
                "across an old shortwave set on the desk, a logbook pinned beside it."
        }
        if (stage == STAGE_HEARTH) grate.setLength(0)
    }

    private fun actRadio(index: Int) {
        when (index) {
            0 -> turnDial(-10)
            1 -> turnDial(10)
            2 -> turnDial(-1)
            3 -> turnDial(1)
            4 -> feedback = if (frequency == RADIO_TARGET) {
                stage = STAGE_BEACON
                "A man's voice, sleep-rough, breaks through: “Relay — Tom. Who's on Ruth's channel?” You tell him. " +
                    "A long pause. “Helicopter's grounded till first light. Climb to the lookout and open the beacon — " +
                    "every shutter, then the lamp. Hold on.”"
            } else {
                "You press the key and speak into the hiss at ${formatFrequency(frequency)}. Only static answers."
            }
        }
    }

    private fun turnDial(delta: Int) {
        val next = (frequency + delta).coerceIn(RADIO_MIN, RADIO_MAX)
        feedback = if (next == frequency) {
            "The dial grinds against its stop."
        } else {
            frequency = next
            "The dial clicks to ${formatFrequency(frequency)}. " + signalWords(frequency).replaceFirstChar { it.uppercase() } + "."
        }
    }

    private fun actBeacon(index: Int) {
        when (index) {
            in 0..3 -> {
                for (i in index - 1..index + 1) if (i in shutters.indices) shutters[i] = !shutters[i]
                feedback = "Lever ${index + 1} groans over. Linkage rattles through the cupola as shutters swing."
            }
            4 -> feedback = if (shutters.all { it }) {
                stage = STAGE_ENDING
                "The wick takes your ember. Light pours out through four open shutters and lances across the snow."
            } else {
                val shut = shutters.count { !it }
                "The lamp would burn behind $shut closed shutter${if (shut == 1) "" else "s"}. No one would ever see it."
            }
            5 -> {
                INITIAL_SHUTTERS.copyInto(shutters)
                feedback = "You knock the linkage back to where you found it."
            }
        }
    }

    private fun resetAll() {
        stage = STAGE_HEARTH
        grate.setLength(0)
        damperOpen = false
        frequency = RADIO_START
        INITIAL_SHUTTERS.copyInto(shutters)
        moves = 0
        feedback = OPENING_LINE
    }

    private fun sceneText(): String = when (stage) {
        STAGE_HEARTH -> "Snow hisses against the windows of a stranger's cabin. Your breath clouds in the dark. A " +
            "stone hearth waits, cold, beside a basket of birch bark, split kindling and one oak log."
        STAGE_RADIO -> "Firelight warms the pine walls. On the desk sits a shortwave set with a brass dial, " +
            "humming faintly, its needle trembling over a band of static."
        STAGE_BEACON -> "A ladder leads to the rooftop lookout. Wind screams through the cupola around an old " +
            "storm lamp ringed by four iron shutters, each worked by a lever at your knees."
        else -> "The beacon burns all night. At dawn the clouds tear open, and a helicopter drops out of the pink " +
            "sky, rotors throwing snow in glittering arcs. Over the radio, Tom's voice cracks: he has listened " +
            "on Ruth's channel every winter since she died. Tonight, for the first time, someone answered."
    }

    companion object {
        const val STAGE_HEARTH = 0
        const val STAGE_RADIO = 1
        const val STAGE_BEACON = 2
        const val STAGE_ENDING = 3

        private const val SAVE_HEADER = "thecabin/v1"
        private const val OPENING_LINE = "You need warmth before anything else."
        private const val RESUME_LINE = "You gather yourself and pick up where you left off."
        internal const val RADIO_MIN = 600
        internal const val RADIO_MAX = 800
        internal const val RADIO_START = 650
        internal const val RADIO_TARGET = 714
        private val INITIAL_SHUTTERS = booleanArrayOf(true, false, true, false)

        /** Rebuilds a game from [save] output; anything missing, malformed or inconsistent yields a new game. */
        fun restore(saved: String?): CabinGame = parse(saved) ?: CabinGame()

        private fun parse(saved: String?): CabinGame? {
            val parts = saved?.trim()?.split(';') ?: return null
            if (parts.firstOrNull() != SAVE_HEADER) return null
            val fields = HashMap<String, String>()
            for (part in parts.drop(1)) {
                val eq = part.indexOf('=')
                if (eq <= 0) return null
                if (fields.put(part.substring(0, eq), part.substring(eq + 1)) != null) return null
            }
            val stage = fields["stage"]?.toIntOrNull()?.takeIf { it in STAGE_HEARTH..STAGE_ENDING } ?: return null
            val grate = fields["grate"] ?: return null
            if (grate.length > 3 || grate.any { it !in "BKL" } || grate.toSet().size != grate.length) return null
            val damper = when (fields["damper"]) { "0" -> false; "1" -> true; else -> return null }
            val freq = fields["freq"]?.toIntOrNull()?.takeIf { it in RADIO_MIN..RADIO_MAX } ?: return null
            val shutterText = fields["shutters"] ?: return null
            if (shutterText.length != 4 || shutterText.any { it != '0' && it != '1' }) return null
            val moves = fields["moves"]?.toIntOrNull()?.takeIf { it >= 0 } ?: return null

            return CabinGame().apply {
                this.stage = stage
                if (stage == STAGE_HEARTH) this.grate.append(grate)
                damperOpen = damper || stage > STAGE_HEARTH
                frequency = if (stage > STAGE_RADIO) RADIO_TARGET else freq
                if (stage >= STAGE_BEACON) {
                    shutterText.forEachIndexed { i, c -> shutters[i] = c == '1' || stage == STAGE_ENDING }
                }
                this.moves = moves
                feedback = if (stage == STAGE_HEARTH && moves == 0) OPENING_LINE else RESUME_LINE
            }
        }

        private fun fuelName(c: Char) = when (c) {
            'B' -> "birch bark"
            'K' -> "kindling"
            else -> "oak log"
        }

        internal fun formatFrequency(hundredths: Int) =
            "${hundredths / 100}." + (hundredths % 100).toString().padStart(2, '0')

        private fun signalStrength(freq: Int): Int {
            val d = kotlin.math.abs(freq - RADIO_TARGET)
            return when {
                d == 0 -> 5
                d <= 3 -> 4
                d <= 10 -> 3
                d <= 30 -> 2
                d <= 60 -> 1
                else -> 0
            }
        }

        private fun signalBars(freq: Int): String {
            val s = signalStrength(freq)
            return "▮".repeat(s) + "▯".repeat(5 - s)
        }

        private fun signalWords(freq: Int) = when (signalStrength(freq)) {
            5 -> "a carrier tone, clean and steady"
            4 -> "a voice-shape just under the hiss"
            3 -> "static, with a faint rhythm inside it"
            2 -> "static, thinning slightly"
            else -> "dead white static"
        }
    }
}
