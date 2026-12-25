package app.cozypuzzles.data

import app.cozypuzzles.content.Category
import app.cozypuzzles.content.Dressing
import app.cozypuzzles.content.Holiday
import app.cozypuzzles.content.WordList
import java.time.LocalDate

/** A day that comes around every year. */
data class SpecialDate(val month: Int, val day: Int, val title: String, val message: String) {
    /** February 29 is kept on the 28th in other years. */
    fun isOn(date: LocalDate): Boolean =
        date.monthValue == month && (date.dayOfMonth == day || (month == 2 && day == 29 && !date.isLeapYear && date.dayOfMonth == 28))

    fun dress(dressing: Dressing): Dressing = dressing.copy(
        sill = if ("birthday" in title.lowercase()) listOf("present", "cake", "party-hat") else listOf("candle", "roses", "cake", "photo"),
        garland = "bunting",
    )
}

/** What someone wrote for a person they love. It is only ever stored on this device. */
data class Personal(
    val to: String,
    val from: String,
    val welcome: String,
    val dates: List<SpecialDate>,
    /** Null if the file doesn't say, which leaves the settings alone. */
    val holidays: Set<Holiday>?,
    val lists: List<WordList>,
) {
    val title: String
        get() = listOfNotNull("For $to".takeIf { to.isNotEmpty() }, "from $from".takeIf { from.isNotEmpty() })
            .joinToString(", ").replaceFirstChar { it.uppercase() }.ifEmpty { "Personal file" }

    /** The word lists travel as a pack, so they show up under Mine like any others. */
    val pack: Pack? get() = if (lists.isEmpty()) null else Pack(PACK_ID, title.take(WordRules.MAX_TITLE), lists)

    companion object {
        const val PACK_ID = "personal"
    }
}

/** Reads the plain text file described in docs/personal-file.txt. */
object PersonalReader {
    private const val MARK = "cozy puzzles personal file"
    private const val MAX_TEXT = 600
    private val SECTION = Regex("""\[\s*([^]:]+?)\s*(?::\s*([^]]*?)\s*)?]""")
    private val MONTH_NAMES =
        listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    private val LENGTHS = listOf(31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

    fun matches(text: String): Boolean = text.trimStart('\uFEFF').lineSequence().firstOrNull { it.isNotBlank() }?.lowercase()?.contains(MARK) == true

    fun read(text: String): Personal {
        var to = ""
        var from = ""
        val welcome = mutableListOf<String>()
        val dates = mutableListOf<SpecialDate>()
        var holidays: Set<Holiday>? = null
        val lists = mutableListOf<Triple<Int, String, MutableList<String>>>()
        var section = ""

        text.trimStart('\uFEFF').lines().forEachIndexed { index, raw ->
            val line = raw.trim()
            fun problem(what: String): Nothing = throw PackProblem("Line ${index + 1}: $what")
            if (line.startsWith("#")) return@forEachIndexed
            if (line.isEmpty()) {
                if (section == "welcome message" && welcome.isNotEmpty()) welcome += ""
                return@forEachIndexed
            }
            if (line.startsWith("[")) {
                val match = SECTION.matchEntire(line) ?: problem("“$line” should look like [Special dates].")
                section = match.groupValues[1].lowercase()
                when (section) {
                    "welcome message", "special dates" -> {}
                    "holidays" -> holidays = holidays.orEmpty()
                    "word list" -> {
                        val name = match.groupValues[2]
                        if (name.isEmpty() || name.length > WordRules.MAX_TITLE) problem("name the list, like [Word list: Our Favorite Places].")
                        lists += Triple(index + 1, name, mutableListOf())
                    }
                    else -> problem("“${match.groupValues[1]}” isn't a section I know.")
                }
                return@forEachIndexed
            }
            when (section) {
                "" -> {
                    val value = line.substringAfter(':', "").trim()
                    if (value.length > 40) problem("that name is too long.")
                    when (line.substringBefore(':').trim().lowercase()) {
                        "to" -> to = value
                        "from" -> from = value
                        else -> problem("expected “To:”, “From:” or a section like [Special dates].")
                    }
                }
                "welcome message" -> welcome += line
                "special dates" -> {
                    val parts = line.split('|', limit = 3).map { it.trim() }
                    val (month, day) = date(parts[0]) ?: problem("“${parts[0]}” isn't a date I can read. Try “14 June”.")
                    if (day !in 1..LENGTHS[month - 1]) problem("${MONTH_NAMES[month - 1]} doesn't have a day $day.")
                    val title = parts.getOrElse(1) { "" }
                    if (title.isEmpty()) problem("add a title after the date, like “14 June | Our anniversary”.")
                    if (title.length > 60) problem("that title is too long.")
                    dates += SpecialDate(month, day, title, parts.getOrElse(2) { "" }.also { if (it.length > MAX_TEXT) problem("that message is too long.") })
                }
                "holidays" -> for (name in line.split(',').map { it.trim() }.filter { it.isNotEmpty() }) {
                    val found = Holiday.entries.firstOrNull { plain(it.label) == plain(name) }
                        ?: problem("“$name” isn't one of the holidays: ${Holiday.entries.joinToString(", ") { it.label }}.")
                    holidays = holidays.orEmpty() + found
                }
                "word list" -> lists.last().third += line.split(',', ';')
            }
        }

        val message = welcome.joinToString("\n").trim()
        if (message.length > MAX_TEXT) throw PackProblem("The welcome message is too long. The limit is $MAX_TEXT characters.")
        val wordLists = lists.mapIndexed { i, (line, title, words) ->
            val checked = WordRules.check(words)
            checked.problems.firstOrNull()?.let { throw PackProblem("Problem in the list “$title”: $it") }
            if (checked.words.size < WordRules.MIN_WORDS) throw PackProblem("Line $line: “$title” needs at least ${WordRules.MIN_WORDS} words.")
            WordList("${Personal.PACK_ID}:list-${i + 1}", title, Category.MINE, checked.words)
        }
        if (message.isEmpty() && dates.isEmpty() && holidays == null && wordLists.isEmpty()) {
            throw PackProblem("This personal file hasn't been filled in yet.")
        }
        return Personal(to, from, message, dates, holidays, wordLists)
    }

    /** "St. Patrick’s day" and "st patricks" should both work. */
    private fun plain(name: String) = name.lowercase().filter { it in 'a'..'z' }.removeSuffix("day")

    /** Reads "14 June", "June 14th" and "14 June 2015". The year doesn't matter. */
    private fun date(text: String): Pair<Int, Int>? {
        val words = text.lowercase().split(Regex("[\\s,./-]+")).filter { it.isNotEmpty() }
        if (words.size !in 2..3 || (words.size == 3 && !Regex("\\d{4}").matches(words[2]))) return null
        val month = words.take(2).firstOrNull { it[0].isLetter() } ?: return null
        val at = MONTH_NAMES.indexOfFirst { month.length >= 3 && it.lowercase().startsWith(month) }
        if (at < 0) return null
        val day = Regex("(\\d{1,2})(st|nd|rd|th)?").matchEntire(words.take(2).first { it != month }) ?: return null
        return at + 1 to day.groupValues[1].toInt()
    }
}
