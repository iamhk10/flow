package com.x.myview.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Extra things that are added to the backup file next to the logs: the personal profile (name, nice name, date of
 * birth, height, weight, height history) and compete rooms. Old backups without them restore fine.
 * The backup file is private to the person who saves it; Flow never uploads it.
 */
object PersonalBackup {
    fun addTo(ctx: Context, root: JSONObject) {
        val p = ProfileStore.profile.value
        val heights = JSONArray().also { a -> ProfileStore.heightLog(ctx).forEach { a.put(JSONObject().put("d", it.first).put("h", it.second.toDouble())) } }
        root.put(
            "profile",
            JSONObject().put("name", p.name).put("nickname", p.nickname).put("dobDay", p.dobDay)
                .put("heightCm", p.heightCm.toDouble()).put("weightKg", p.weightKg.toDouble()).put("sex", p.sex)
                .put("heightLog", heights),
        )
        root.put("compete", CompeteStore.toJson(ctx))
    }

    /** Returns a short note about what was restored, e.g. " and your profile". */
    fun restoreFrom(ctx: Context, root: JSONObject, today: Long): String {
        var note = ""
        root.optJSONObject("profile")?.let { o ->
            val next = Profile(
                name = o.optString("name", ""), nickname = o.optString("nickname", ""), dobDay = o.optLong("dobDay", 0L),
                heightCm = o.optDouble("heightCm", 0.0).toFloat().coerceIn(0f, 280f),
                weightKg = o.optDouble("weightKg", 0.0).toFloat().coerceIn(0f, 500f),
                sex = o.optInt("sex", 0).coerceIn(0, 3),
            )
            ProfileStore.restore(ctx, next, o.optJSONArray("heightLog"), today)
            note += ", your profile"
        }
        root.optJSONObject("compete")?.let {
            CompeteStore.restore(ctx, it)
            note += " and compete rooms"
        }
        return note
    }
}
