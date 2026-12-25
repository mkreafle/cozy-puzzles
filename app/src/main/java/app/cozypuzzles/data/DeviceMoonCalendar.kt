package app.cozypuzzles.data

import android.icu.util.Calendar
import android.icu.util.GregorianCalendar
import android.icu.util.HebrewCalendar
import android.icu.util.TimeZone
import app.cozypuzzles.content.MoonCalendar
import java.time.LocalDate

object DeviceMoonCalendar : MoonCalendar {
    private val found = mutableMapOf<Int, LocalDate?>()

    /** Looks for 25 Kislev, which always falls in November or December. */
    override fun hanukkah(year: Int): LocalDate? = found.getOrPut(year) {
        val zone = TimeZone.getTimeZone("UTC")
        val hebrew = HebrewCalendar().apply { timeZone = zone }
        val noon = GregorianCalendar(zone).apply { clear(); set(year, Calendar.NOVEMBER, 1, 12, 0) }
        (LocalDate.of(year, 11, 1)..LocalDate.of(year, 12, 31)).let { range ->
            generateSequence(range.start) { it.plusDays(1) }.takeWhile { it <= range.endInclusive }.firstOrNull {
                hebrew.timeInMillis = noon.timeInMillis
                noon.add(Calendar.DAY_OF_MONTH, 1)
                hebrew.get(Calendar.MONTH) == HebrewCalendar.KISLEV && hebrew.get(Calendar.DAY_OF_MONTH) == 25
            }
        }
    }
}
