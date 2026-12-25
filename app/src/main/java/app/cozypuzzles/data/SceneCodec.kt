package app.cozypuzzles.data

import app.cozypuzzles.engine.ArtStroke
import app.cozypuzzles.engine.Difficulty
import app.cozypuzzles.engine.Placed
import app.cozypuzzles.engine.Scene
import app.cozypuzzles.engine.SceneBook
import app.cozypuzzles.engine.SceneGame
import app.cozypuzzles.engine.SceneObject
import app.cozypuzzles.engine.Surface
import app.cozypuzzles.engine.WindowArt
import org.json.JSONArray
import org.json.JSONObject

/** Reads scenes.json, which tools/scenes/build.py writes, and saves games. */
object SceneCodec {
    fun readBook(text: String): SceneBook {
        val json = JSONObject(text)
        val objects = json.getJSONArray("objects").map { o ->
            SceneObject(
                o.getString("id"), o.getString("name"), o.getDouble("w").toFloat(), o.getDouble("h").toFloat(),
                o.getDouble("size").toFloat(), o.getInt("tint"), art(o),
            )
        }
        val scenes = json.getJSONArray("scenes").map { s ->
            val surfaces = s.getJSONArray("surfaces")
            Scene(
                s.getString("id"), s.getString("title"), strings(s, "scenery"), strings(s, "hide"), art(s),
                List(surfaces.length()) { i ->
                    surfaces.getJSONArray(i).let { a -> Surface(a.number(0), a.number(1), a.number(2), a.number(3)) }
                },
            )
        }
        val windows = json.getJSONObject("windows").let { w ->
            w.keys().asSequence().associateWith { key -> w.getJSONObject(key).let { WindowArt(it.getString("sky").toIntOrNull(), art(it)) } }
        }
        return SceneBook(objects.associateBy { it.id }, scenes, windows)
    }

    private fun art(json: JSONObject) = json.getJSONArray("art").let { a ->
        List(a.length()) { i -> a.getJSONArray(i).let { ArtStroke(it.getString(0)[0], it.getString(1), it.getString(0).drop(1).toIntOrNull()) } }
    }

    private fun strings(json: JSONObject, name: String) = json.getJSONArray(name).let { a -> List(a.length()) { a.getString(it) } }
    private fun <T> JSONArray.map(read: (JSONObject) -> T) = List(length()) { read(getJSONObject(it)) }
    private fun JSONArray.number(at: Int) = getDouble(at).toFloat()

    /** The whole arrangement is saved, so a new version of the app can't move things in a started game. */
    fun writeGame(game: SceneGame): JSONObject = JSONObject()
        .put("scene", game.sceneId)
        .put("level", game.level.name)
        .put("items", JSONArray(game.items.map {
            JSONArray(listOf(it.id, it.left.toDouble(), it.bottom.toDouble(), it.width.toDouble(), it.height.toDouble(), it.flipped))
        }))
        .put("targets", JSONArray(game.targets))
        .put("found", JSONArray(game.found.toList()))
        .put("seconds", game.seconds)
        .also { json -> game.hint?.let { json.put("hint", it) } }

    fun readGame(json: JSONObject): SceneGame {
        val itemsJson = json.getJSONArray("items")
        val items = List(itemsJson.length()) { i ->
            itemsJson.getJSONArray(i).let { Placed(it.getString(0), it.number(1), it.number(2), it.number(3), it.number(4), it.getBoolean(5)) }
        }
        fun numbers(name: String) = json.getJSONArray(name).let { a -> List(a.length()) { a.getInt(it) } }
        val targets = numbers("targets")
        val found = numbers("found").toSet()
        val hint = if (json.has("hint")) json.getInt("hint") else null
        val room = -Scene.SIZE..Scene.SIZE * 2
        require(items.all { it.left in room && it.bottom in room && it.width in 1f..Scene.SIZE && it.height in 1f..Scene.SIZE }) { "Bad place" }
        require(targets.isNotEmpty() && targets.toSet().size == targets.size && targets.all { it in items.indices }) { "Bad list" }
        require(found.all { it in targets } && (hint == null || (hint in targets && hint !in found))) { "Bad found list" }
        return SceneGame(
            json.getString("scene"), Difficulty.valueOf(json.getString("level")), items, targets, found, hint,
            json.getInt("seconds").coerceAtLeast(0),
        )
    }
}
