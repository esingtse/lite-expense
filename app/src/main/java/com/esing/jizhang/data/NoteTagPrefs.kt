package com.esing.jizhang.data

import android.content.Context

/** 备注快捷标签的本地偏好：记录被用户删除的标签，避免再次出现在 TOP10 中。 */
object NoteTagPrefs {
    private const val PREFS = "note_tags"

    fun hidden(context: Context, categoryId: String): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet("hidden_$categoryId", emptySet())
            ?.toSet()
            .orEmpty()

    fun hide(context: Context, categoryId: String, note: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = prefs.getStringSet("hidden_$categoryId", emptySet())
            ?.toMutableSet()
            ?: mutableSetOf()
        current += note
        prefs.edit().putStringSet("hidden_$categoryId", current).apply()
    }
}
