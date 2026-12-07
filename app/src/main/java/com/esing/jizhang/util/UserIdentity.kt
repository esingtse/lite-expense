package com.esing.jizhang.util

import android.content.Context

/**
 * 用户绑定的手机号码，用作跨设备/重装后的身份标识。
 * 号码只保存在本机和用户自己的同步服务器，不做短信验证。
 */
object UserIdentity {
    private const val PREFS = "identity_prefs"
    private const val KEY_PHONE = "phone"
    private val PHONE_REGEX = Regex("^1[3-9]\\d{9}$")

    fun get(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PHONE, null)
            ?.takeIf { isValid(it) }

    fun set(context: Context, phone: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PHONE, normalize(phone))
            .apply()
    }

    fun normalize(input: String): String {
        val digits = input.filter { it.isDigit() }
        return if (digits.length == 13 && digits.startsWith("86")) digits.substring(2) else digits
    }

    fun isValid(input: String): Boolean = PHONE_REGEX.matches(normalize(input))

    fun masked(phone: String): String {
        val digits = normalize(phone)
        return if (digits.length == 11) digits.replaceRange(3, 7, "****") else digits
    }
}
