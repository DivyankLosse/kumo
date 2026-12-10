package com.ascend.app.domain.parse

import java.math.BigDecimal

sealed interface QuickAdd {
    data class Expense(val amountMinor: Long, val note: String) : QuickAdd
    data class Income(val amountMinor: Long, val note: String) : QuickAdd
    data class Water(val ml: Int) : QuickAdd
    data class FocusMinutes(val minutes: Int, val label: String) : QuickAdd
    data class Workout(val minutes: Int, val label: String) : QuickAdd
}

/** Parses one-line quick-add input. Returns null when the intent or amount is not unambiguous. */
object QuickAddParser {
    private const val ML_PER_GLASS = 250
    private val OPTIONS = setOf(RegexOption.IGNORE_CASE)

    private val VOLUME = Regex(
        """(?<![\w.])(\d+(?:\.\d+)?)\s*(?:(ml|millilit(?:er|re)s?|l|ltrs?|lit(?:er|re)s?)|(glass(?:es)?))(?![a-z])""", OPTIONS,
    )
    private val DURATION = Regex(
        """(?<![\w.])(?:(\d+(?:\.\d+)?)\s*(?:h|hr|hrs|hour|hours)(?![a-z])(?:\s*(\d+)\s*(?:m|min|mins|minute|minutes)(?![a-z]))?""" +
            """|(\d+)\s*(?:m|min|mins|minute|minutes)(?![a-z]))""", OPTIONS,
    )
    private val BARE_FOCUS = Regex("""^(?:focus|pomodoro)\s+(\d+)$|^(\d+)\s+(?:focus|pomodoro)$""", OPTIONS)
    private val CURRENCY = Regex("""(?<![a-z])(?:rupees?|rs\.?|inr)(?![a-z])|₹|/-""", OPTIONS)
    private val NUMBER = Regex("""(?<![\w.])(\d+(?:,\d+)*(?:\.\d{1,2})?)(?!\w|\.\d)""")
    private val INCOME_WORDS = Regex("""\b(?:salary|stipend|received|credited)\b|\bgot\b.*\bfrom\b""", OPTIONS)
    private val PLUS_SIGN = Regex("""(?:^|\s)\+""")

    private val WATER_FILLER = setOf("water", "drank", "drink", "had", "of", "a", "i")
    private val ACTIVITY_FILLER = setOf("for", "of", "on", "a", "the", "session")
    private val NOTE_FILLER = setOf("got", "received", "credited", "from", "for", "of", "on", "spent", "paid", "at", "to")
    private val WORKOUT_WORDS = setOf(
        "gym", "workout", "run", "running", "jog", "jogging", "walk", "walking", "yoga", "cycling",
        "swim", "swimming", "exercise", "hiit", "pushups", "cardio",
    )
    private val FOCUS_WORDS = setOf(
        "study", "studying", "focus", "coding", "code", "reading", "read", "work", "deepwork",
        "revision", "homework", "writing", "pomodoro",
    )

    fun parse(text: String): QuickAdd? {
        val input = text.trim().replace(Regex("""\s+"""), " ")
        if (input.isEmpty() || input.length > 80) return null

        parseWater(input)?.let { return it }
        if (DURATION.containsMatchIn(input) || BARE_FOCUS.matches(input)) return parseActivity(input)
        return parseMoney(input)
    }

    private fun parseWater(input: String): QuickAdd.Water? {
        val match = VOLUME.find(input) ?: return null
        val rest = words(input.removeRange(match.range)).filterNot { it.lowercase() in WATER_FILLER }
        if (rest.isNotEmpty()) return null
        val quantity = BigDecimal(match.groupValues[1])
        val ml = when {
            match.groupValues[3].isNotEmpty() -> quantity.multiply(BigDecimal(ML_PER_GLASS))
            match.groupValues[2].lowercase().startsWith("ml") || match.groupValues[2].lowercase().startsWith("milli") -> quantity
            else -> quantity.multiply(BigDecimal(1000))
        }.toInt()
        return ml.takeIf { it > 0 }?.let(QuickAdd::Water)
    }

    private fun parseActivity(input: String): QuickAdd? {
        if (input.contains('+')) return null
        BARE_FOCUS.find(input)?.let { m ->
            val minutes = (m.groupValues[1].ifEmpty { m.groupValues[2] }).toIntOrNull() ?: return null
            return minutes.takeIf { it > 0 }?.let { QuickAdd.FocusMinutes(it, "focus") }
        }
        val match = DURATION.find(input) ?: return null
        val minutes = if (match.groupValues[3].isNotEmpty()) {
            match.groupValues[3].toInt()
        } else {
            val hours = BigDecimal(match.groupValues[1])
            val extra = match.groupValues[2].ifEmpty { "0" }.toInt()
            hours.multiply(BigDecimal(60)).toInt() + extra
        }
        if (minutes <= 0) return null

        val rest = words(input.removeRange(match.range)).filterNot { it.lowercase() in ACTIVITY_FILLER }
        if (rest.isEmpty() || rest.any { word -> word.any(Char::isDigit) }) return null
        val label = rest.joinToString(" ")
        val keys = rest.map { it.lowercase() }
        return when {
            keys.any { it in WORKOUT_WORDS } -> QuickAdd.Workout(minutes, label)
            keys.any { it in FOCUS_WORDS } -> QuickAdd.FocusMinutes(minutes, label)
            else -> null
        }
    }

    private fun parseMoney(input: String): QuickAdd? {
        val hasCurrency = CURRENCY.containsMatchIn(input)
        val hasPlus = PLUS_SIGN.containsMatchIn(input)
        val stripped = input.replace(CURRENCY, " ").replace(PLUS_SIGN, " ")
        val numbers = NUMBER.findAll(stripped).toList()
        if (numbers.size != 1) return null

        val number = numbers.single()
        val amountMinor = BigDecimal(number.groupValues[1].replace(",", ""))
            .movePointRight(2).toLong()
        if (amountMinor <= 0) return null

        val isIncome = hasPlus || INCOME_WORDS.containsMatchIn(stripped)
        val noteWords = words(stripped.removeRange(number.range))
            .filterNot { it.lowercase() in NOTE_FILLER }
        if (noteWords.size > 6) return null
        if (noteWords.isEmpty() && !hasCurrency && !hasPlus) return null

        val note = noteWords.joinToString(" ")
        return if (isIncome) QuickAdd.Income(amountMinor, note) else QuickAdd.Expense(amountMinor, note)
    }

    private fun words(s: String): List<String> = s.split(' ').filter { it.isNotBlank() }
}
