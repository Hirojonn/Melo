package com.hiro.melomelo

import android.content.Context
import org.json.JSONObject

/**
 * Persists the [Engagement] signals SmartQueue ranks by: plays, skips and
 * last-played time per recording. Bounded (oldest-rested entries are pruned)
 * so the JSON stays small no matter how much music passes through.
 */
internal object EngagementStore {
    private const val PREFS = "melo_engagement"
    private const val KEY = "entries"
    private const val MAX_ENTRIES = 1_500

    @Synchronized
    fun load(context: Context): Map<String, Engagement> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            val result = mutableMapOf<String, Engagement>()
            while (keys.hasNext()) {
                val key = keys.next()
                val entry = obj.optJSONObject(key) ?: continue
                result[key] = Engagement(
                    plays = entry.optInt("plays"),
                    skips = entry.optInt("skips"),
                    lastPlayedAtMs = entry.optLong("last"),
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    @Synchronized
    fun save(context: Context, entries: Map<String, Engagement>) {
        val trimmed = if (entries.size > MAX_ENTRIES) {
            entries.entries
                .sortedByDescending { it.value.lastPlayedAtMs }
                .take(MAX_ENTRIES)
                .associate { it.key to it.value }
        } else {
            entries
        }
        val obj = JSONObject()
        trimmed.forEach { (key, engagement) ->
            obj.put(
                key,
                JSONObject()
                    .put("plays", engagement.plays)
                    .put("skips", engagement.skips)
                    .put("last", engagement.lastPlayedAtMs),
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, obj.toString()).apply()
    }
}
