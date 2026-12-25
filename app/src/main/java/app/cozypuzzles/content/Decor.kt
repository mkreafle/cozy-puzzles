package app.cozypuzzles.content

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.temporal.TemporalAdjusters

/** Color families. The colors themselves are in ui/Theme.kt. */
enum class Palette { SAGE, LIBRARY, MIDNIGHT, ROSE, SPRING, SUMMER, AUTUMN, WINTER, FESTIVE, PUMPKIN }

/** A color family, a view from the window, and what stands on the windowsill (see tools/scenes). */
data class Dressing(val palette: Palette, val view: String, val sill: List<String>, val garland: String? = null)

enum class ThemeChoice(val label: String, val dressing: Dressing?) {
    /** Follows the seasons, and any holidays picked in Settings. */
    SEASONS("Seasons", null),
    GARDEN("Garden", Dressing(Palette.SAGE, "garden", listOf("plant", "sitting-cat", "stack", "watering-can"))),
    LIBRARY("Old Library", Dressing(Palette.LIBRARY, "town", listOf("books-f", "candle", "open-book", "teacup", "books-e"))),
    MIDNIGHT("Midnight", Dressing(Palette.MIDNIGHT, "night", listOf("lantern", "owl", "stack", "globe"))),
    ROSE("Rose Garden", Dressing(Palette.ROSE, "roses", listOf("teapot", "cupcake", "bird", "roses"))),
    RAINY("Rainy Day", Dressing(Palette.MIDNIGHT, "rain", listOf("mug", "sleeping-cat", "stack", "umbrella"))),
    SNOWED_IN("Snowed In", Dressing(Palette.WINTER, "snow", listOf("mug", "yarn", "sitting-cat", "books-e", "candle"))),
}

enum class Season(val dressing: Dressing) {
    SPRING(Dressing(Palette.SPRING, "spring", listOf("flowers", "rabbit", "watering-can", "bird"))),
    SUMMER(Dressing(Palette.SUMMER, "summer", listOf("apple", "stack", "glasses", "butterfly", "plant"))),
    AUTUMN(Dressing(Palette.AUTUMN, "autumn", listOf("acorn", "squirrel", "books-f", "teacup", "mushroom"))),
    WINTER(Dressing(Palette.WINTER, "winter", listOf("candle", "fox", "books-e", "mug", "snowman")));

    companion object {
        fun on(date: LocalDate, southern: Boolean): Season = entries[((date.monthValue + 9) % 12 / 3 + if (southern) 2 else 0) % 4]
    }
}

/** Hanukkah comes from the Hebrew calendar built into Android. Null if the device can't say. */
interface MoonCalendar {
    /** The first full day. It begins at sunset the evening before. */
    fun hanukkah(year: Int): LocalDate?
}

enum class Holiday(
    val label: String,
    val greeting: String,
    val dressing: Dressing,
    /** On unless it is turned off. */
    val usual: Boolean,
    /** Days of decorations before the day, and days of celebration after it. */
    private val before: Long,
    private val after: Long,
    private val day: (Int, MoonCalendar) -> LocalDate?,
) {
    // Where two overlap, the first in this list wins.
    NEW_YEAR(
        "New Year", "Happy New Year!", Dressing(Palette.MIDNIGHT, "fireworks", listOf("party-hat", "clock", "cupcake", "hourglass"), "bunting"),
        true, 1, 0, { year, _ -> LocalDate.of(year, 1, 1) },
    ),
    LUNAR_NEW_YEAR(
        "Lunar New Year", "Happy Lunar New Year!", Dressing(Palette.FESTIVE, "fireworks", listOf("paper-lantern", "teapot", "teacup", "flowers", "paper-lantern")),
        false, 2, 2, { year, _ -> lunarNewYear(year) },
    ),
    VALENTINES(
        "Valentine's Day", "Happy Valentine's Day!", Dressing(Palette.ROSE, "roses", listOf("roses", "photo", "cupcake", "mug")),
        true, 3, 0, { year, _ -> LocalDate.of(year, 2, 14) },
    ),
    ST_PATRICKS(
        "St. Patrick's Day", "Happy St. Patrick's Day!", Dressing(Palette.SAGE, "garden", listOf("shamrock", "violin", "mug", "shamrock")),
        false, 2, 0, { year, _ -> LocalDate.of(year, 3, 17) },
    ),
    EASTER(
        "Easter", "Happy Easter!", Dressing(Palette.SPRING, "spring", listOf("flowers", "rabbit", "egg-basket", "bird")),
        true, 7, 1, { year, _ -> easter(year) },
    ),
    FOURTH_OF_JULY(
        "Fourth of July", "Happy Fourth of July!", Dressing(Palette.MIDNIGHT, "fireworks", listOf("pie", "lantern", "apple", "glasses"), "bunting"),
        false, 2, 0, { year, _ -> LocalDate.of(year, 7, 4) },
    ),
    HALLOWEEN(
        "Halloween", "Happy Halloween!", Dressing(Palette.PUMPKIN, "spooky", listOf("candle", "jack-o-lantern", "owl", "sitting-cat", "jack-o-lantern")),
        true, 10, 0, { year, _ -> LocalDate.of(year, 10, 31) },
    ),
    THANKSGIVING(
        "Thanksgiving", "Happy Thanksgiving!", Dressing(Palette.AUTUMN, "autumn", listOf("pumpkin", "pie", "acorn", "candle", "apple")),
        true, 4, 1, { year, _ -> LocalDate.of(year, 11, 1).with(TemporalAdjusters.dayOfWeekInMonth(4, DayOfWeek.THURSDAY)) },
    ),
    HANUKKAH(
        "Hanukkah", "Happy Hanukkah!", Dressing(Palette.WINTER, "winter", listOf("present", "menorah", "stack", "candle")),
        false, 1, 7, { year, moon -> moon.hanukkah(year) },
    ),
    CHRISTMAS(
        "Christmas", "Merry Christmas!", Dressing(Palette.FESTIVE, "snow", listOf("present", "xmas-tree", "sleeping-cat", "mug", "present"), "lights"),
        true, 20, 2, { year, _ -> LocalDate.of(year, 12, 25) },
    );

    private fun near(date: LocalDate, moon: MoonCalendar) =
        (date.year..date.year + 1).firstNotNullOfOrNull { year -> day(year, moon)?.takeIf { date in it.minusDays(before)..it.plusDays(after) } }

    fun isDecorated(date: LocalDate, moon: MoonCalendar) = near(date, moon) != null

    /** True on the day itself, and through all of Hanukkah. */
    fun isToday(date: LocalDate, moon: MoonCalendar): Boolean {
        val day = near(date, moon) ?: return false
        return date == day || (this == HANUKKAH && date > day)
    }

    companion object {
        val USUAL: Set<Holiday> = entries.filter { it.usual }.toSet()

        fun on(date: LocalDate, chosen: Set<Holiday>, moon: MoonCalendar): Holiday? =
            entries.firstOrNull { it in chosen && it.isDecorated(date, moon) }
    }
}

/**
 * The new moon that starts the Chinese year, from 2026 on. Android's own Chinese calendar is only approximate and gets
 * 2027 wrong, when the new moon is five minutes before midnight. Checked against calculated new moons in China time.
 */
private val LUNAR_NEW_YEARS = listOf(
    "02-17", "02-06", "01-26", "02-13", "02-03", "01-23", "02-11", "01-31", "02-19", "02-08", "01-28",
    "02-15", "02-04", "01-24", "02-12", "02-01", "01-22", "02-10", "01-30", "02-17", "02-06",
)

private fun lunarNewYear(year: Int): LocalDate? = LUNAR_NEW_YEARS.getOrNull(year - 2026)?.let { LocalDate.parse("$year-$it") }

/** Western Easter, by the usual Gregorian calculation. */
internal fun easter(year: Int): LocalDate {
    val a = year % 19
    val b = year / 100
    val c = year % 100
    val h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30
    val l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7
    val m = (a + 11 * h + 22 * l) / 451
    val n = h + l - 7 * m + 114
    return LocalDate.of(year, Month.of(n / 31), n % 31 + 1)
}
