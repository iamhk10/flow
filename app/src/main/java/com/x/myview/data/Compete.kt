package com.x.myview.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/** A person's walk, run and ride distance (km) and steps for one calendar week (Monday to Sunday). */
class WeekStats(val walkKm: Float, val runKm: Float, val rideKm: Float, val steps: Int) {
    val totalKm: Float get() = walkKm + runKm + rideKm
}

class CompeteRoom(val code: String, val name: String, val createdAt: Long)

class CompeteMember(
    val room: String,
    val id: String,
    val nick: String,
    val weekStart: Long,
    val stats: WeekStats,
    val updatedAt: Long,
)

class CompeteState(
    val myId: String = "",
    val rooms: List<CompeteRoom> = emptyList(),
    val members: List<CompeteMember> = emptyList(),
)

/**
 * Offline compete rooms. There is no server: each person shows a QR (or copies a text code) with only their nickname
 * and this week's walk, run and ride distance and steps, and the others scan or paste it. Nothing else is shared,
 * and nothing is sent anywhere by the app.
 */
object CompeteStore {
    private const val PREFS = "myview_compete"
    private const val PREFIX = "MVC1."
    private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    private val _state = MutableStateFlow(CompeteState())
    val state: StateFlow<CompeteState> = _state.asStateFlow()
    @Volatile private var loaded = false

    @Synchronized
    fun init(ctx: Context) {
        if (loaded) return
        loaded = true
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var id = p.getString("myId", null)
        if (id.isNullOrBlank()) {
            id = randomCode(10)
            p.edit().putString("myId", id).apply()
        }
        _state.value = CompeteState(id, decodeRooms(p.getString("rooms", null)), decodeMembers(p.getString("members", null)))
    }

    private fun randomCode(n: Int): String = (1..n).map { ALPHABET[Random.nextInt(ALPHABET.length)] }.joinToString("")

    private fun decodeRooms(text: String?): List<CompeteRoom> = try {
        val a = JSONArray(text ?: "[]")
        (0 until a.length()).map { a.getJSONObject(it).let { o -> CompeteRoom(o.getString("c"), o.optString("n", "Room"), o.optLong("t", 0L)) } }
    } catch (_: Exception) {
        emptyList()
    }

    private fun decodeMembers(text: String?): List<CompeteMember> = try {
        val a = JSONArray(text ?: "[]")
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            CompeteMember(
                o.getString("r"), o.getString("i"), o.optString("n", "Player"), o.optLong("w", 0L),
                WeekStats(o.optDouble("a", 0.0).toFloat(), o.optDouble("b", 0.0).toFloat(), o.optDouble("c", 0.0).toFloat(), o.optInt("s", 0)),
                o.optLong("t", 0L),
            )
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun save(ctx: Context, s: CompeteState) {
        val rooms = JSONArray().also { a -> s.rooms.forEach { a.put(JSONObject().put("c", it.code).put("n", it.name).put("t", it.createdAt)) } }
        val members = JSONArray().also { a ->
            s.members.forEach {
                a.put(
                    JSONObject().put("r", it.room).put("i", it.id).put("n", it.nick).put("w", it.weekStart)
                        .put("a", it.stats.walkKm.toDouble()).put("b", it.stats.runKm.toDouble()).put("c", it.stats.rideKm.toDouble())
                        .put("s", it.stats.steps).put("t", it.updatedAt),
                )
            }
        }
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("rooms", rooms.toString()).putString("members", members.toString()).apply()
        _state.value = s
    }

    @Synchronized
    fun createRoom(ctx: Context, name: String): String {
        init(ctx)
        val s = _state.value
        var code = randomCode(6)
        while (s.rooms.any { it.code == code }) code = randomCode(6)
        save(ctx, CompeteState(s.myId, s.rooms + CompeteRoom(code, name.trim().ifBlank { "My room" }.take(30), System.currentTimeMillis()), s.members))
        return code
    }

    @Synchronized
    fun joinByCode(ctx: Context, code: String, name: String): String? {
        init(ctx)
        val c = code.trim().uppercase().filter { it in ALPHABET }
        if (c.length != 6) return null
        val s = _state.value
        if (s.rooms.any { it.code == c }) return c
        save(ctx, CompeteState(s.myId, s.rooms + CompeteRoom(c, name.trim().ifBlank { "Room $c" }.take(30), System.currentTimeMillis()), s.members))
        return c
    }

    @Synchronized
    fun deleteRoom(ctx: Context, code: String) {
        init(ctx)
        val s = _state.value
        save(ctx, CompeteState(s.myId, s.rooms.filter { it.code != code }, s.members.filter { it.room != code }))
    }

    @Synchronized
    fun removeMember(ctx: Context, room: String, id: String) {
        init(ctx)
        val s = _state.value
        save(ctx, CompeteState(s.myId, s.rooms, s.members.filterNot { it.room == room && it.id == id }))
    }

    /** The text a person shares (and shows as a QR): room, nickname and this week's numbers. */
    fun shareCode(ctx: Context, room: CompeteRoom, nick: String, weekStart: Long, st: WeekStats): String {
        init(ctx)
        val o = JSONObject()
            .put("r", room.code).put("rn", room.name).put("i", _state.value.myId).put("n", nick.take(20)).put("w", weekStart)
            .put("a", round1(st.walkKm)).put("b", round1(st.runKm)).put("c", round1(st.rideKm)).put("s", st.steps)
            .put("t", System.currentTimeMillis())
        return PREFIX + Base64.encodeToString(o.toString().toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun round1(v: Float): Double = Math.round(v * 10.0) / 10.0

    /** Adds the room (if new) and the sender to the board. Returns the room code, or null if the text is not a Flow code. */
    @Synchronized
    fun importCode(ctx: Context, raw: String): String? {
        init(ctx)
        val text = raw.trim()
        val start = text.indexOf(PREFIX)
        if (start < 0) return null
        val body = text.substring(start + PREFIX.length).takeWhile { !it.isWhitespace() }
        return try {
            val o = JSONObject(String(Base64.decode(body, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING), Charsets.UTF_8))
            val room = o.getString("r").uppercase()
            val id = o.getString("i")
            if (room.length != 6 || id.isBlank()) return null
            var s = _state.value
            if (s.rooms.none { it.code == room }) {
                s = CompeteState(s.myId, s.rooms + CompeteRoom(room, o.optString("rn", "Room $room").take(30), System.currentTimeMillis()), s.members)
            }
            if (id != s.myId) {
                val t = o.optLong("t", System.currentTimeMillis())
                val old = s.members.firstOrNull { it.room == room && it.id == id }
                // Ignore an older code from the same person; keep the newest numbers.
                if (old == null || t >= old.updatedAt) {
                    val m = CompeteMember(
                        room, id, o.optString("n", "Player").take(20), o.optLong("w", 0L),
                        WeekStats(
                            o.optDouble("a", 0.0).toFloat().coerceIn(0f, 5000f), o.optDouble("b", 0.0).toFloat().coerceIn(0f, 5000f),
                            o.optDouble("c", 0.0).toFloat().coerceIn(0f, 5000f), o.optInt("s", 0).coerceIn(0, 5_000_000),
                        ),
                        t,
                    )
                    s = CompeteState(s.myId, s.rooms, s.members.filterNot { it.room == room && it.id == id } + m)
                }
            }
            save(ctx, s)
            room
        } catch (_: Exception) {
            null
        }
    }

    // ---- backup ----
    fun toJson(ctx: Context): JSONObject {
        init(ctx)
        val prefs = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return JSONObject().put("myId", _state.value.myId).put("rooms", JSONArray(prefs.getString("rooms", "[]")))
            .put("members", JSONArray(prefs.getString("members", "[]")))
    }

    @Synchronized
    fun restore(ctx: Context, o: JSONObject) {
        init(ctx)
        val id = o.optString("myId", "").ifBlank { _state.value.myId }
        val rooms = decodeRooms(o.optJSONArray("rooms")?.toString())
        val members = decodeMembers(o.optJSONArray("members")?.toString())
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("myId", id).apply()
        save(ctx, CompeteState(id, rooms, members))
    }
}
