package com.esing.jizhang.data

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telephony.SmsMessage
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import com.esing.jizhang.util.roundMoney

/** 同一笔交易的跨渠道去重窗口。 */
internal const val AUTO_DEDUPE_WINDOW_MS = 10L * 60 * 1000

/** 自动记账支持的来源渠道。 */
enum class AutoChannel(
    val label: String,
    val shortLabel: String,
    val notificationPackages: List<String>
) {
    ALIPAY("支付宝", "支付宝", listOf("com.eg.android.AlipayGphone")),
    WECHAT("微信", "微信", listOf("com.tencent.mm")),
    MEITUAN("美团", "美团", listOf("com.sankuai.meituan")),
    TAOBAO("淘宝", "淘宝", listOf("com.taobao.taobao")),
    DOUYIN("抖音", "抖音", listOf("com.ss.android.ugc.aweme")),
    KUAISHOU("快手", "快手", listOf("com.smile.gifmaker")),

    /** 招商银行 App 与掌上生活共用同一渠道。 */
    CMB("招商银行", "招行", listOf("cmb.pb", "com.cmbchina.ccd.pluto.cmbActivity")),
    BANK_SMS("银行短信", "银行短信", emptyList());

    companion object {
        fun forPackage(packageName: String?): AutoChannel? =
            entries.firstOrNull {
                packageName != null && packageName in it.notificationPackages
            }
    }
}

/** 支持关键词规则的渠道，复用自动记账的渠道定义（不含银行短信）。 */
val KEYWORD_SUPPORTED_CHANNELS = listOf(
    AutoChannel.ALIPAY,
    AutoChannel.WECHAT,
    AutoChannel.MEITUAN,
    AutoChannel.TAOBAO,
    AutoChannel.DOUYIN,
    AutoChannel.KUAISHOU,
    AutoChannel.CMB
)

/** 用户自定义的通知关键词规则，命中后按指定分类和备注入账。 */
data class AutoKeywordRule(
    val id: String,
    val keyword: String,
    val categoryId: String,
    val note: String,
    val channel: AutoChannel = AutoChannel.ALIPAY
)

/** 从支付通知或银行短信中解析出的一笔收支。 */
data class ParsedPayment(
    val type: TxType,
    val amount: Double,
    val categoryId: String,
    val note: String,
    val channel: AutoChannel
)

/**
 * 解析支付宝、微信、美团、淘宝、抖音、快手的支付成功通知。
 * 第三方 App 无法读取这些应用的账单，只能监听系统通知，解析保持保守。
 */
object PaymentNotificationParser {
    private val amountPatterns = listOf(
        Regex("""(?:¥|￥)\s*([0-9]+(?:\.[0-9]{1,2})?)"""),
        Regex("""([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:人民币|RMB|CNY)"""),
        Regex("""(?:人民币|RMB|CNY)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""),
        Regex("""([0-9]+(?:\.[0-9]{1,2})?)\s*元"""),
        Regex("""(?:实付|支付|付款|金额)[：:]?\s*(?:¥|￥)?\s*([0-9]+(?:\.[0-9]{1,2})?)""")
    )

    private val incomeWords = listOf("收款", "到账", "收入", "退款", "转入", "收到", "入账")
    private val expenseWords = listOf("付款", "支付", "支出", "消费", "扣款", "转出", "转账", "还款", "缴费")
    private val paymentHints = listOf("支付成功", "付款成功", "已支付", "实付", "订单支付", "支付了")
    private val verifyWords = listOf("验证码", "动态码", "校验码")
    private val bankRejectWords = listOf(
        "验证码", "动态码", "校验码", "登录", "账单已出", "可用额度",
        "积分", "优惠", "活动", "抽奖", "分期", "额度"
    )

    fun parse(channel: AutoChannel, rawText: String): ParsedPayment? {
        if (channel == AutoChannel.BANK_SMS) return null
        val text = rawText.replace('\u00A0', ' ').trim()
        if (text.isBlank()) return null
        if (verifyWords.any(text::contains)) return null
        if (channel == AutoChannel.CMB && bankRejectWords.any(text::contains)) return null
        if (!channelHint(channel, text)) return null

        val amount = amountPatterns.firstNotNullOfOrNull { pattern ->
            pattern.find(text)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
        } ?: return null
        if (amount <= 0 || amount > 1_000_000) return null

        val normalized = when (channel) {
            AutoChannel.ALIPAY -> text.replace("支付宝", "").replace("Alipay", "")
            AutoChannel.WECHAT -> text.replace("微信支付", " ").replace("微信", " ")
            AutoChannel.MEITUAN -> text.replace("美团", " ")
            AutoChannel.TAOBAO -> text.replace("淘宝", " ").replace("天猫", " ")
            AutoChannel.DOUYIN -> text.replace("抖音", " ")
            AutoChannel.KUAISHOU -> text.replace("快手", " ")
            AutoChannel.CMB -> text.replace("招商银行", " ").replace("掌上生活", " ")
            AutoChannel.BANK_SMS -> text
        }.trim()

        val income = incomeWords.any(normalized::contains)
        val expense = expenseWords.any(normalized::contains)
        val type = when {
            income && !expense -> TxType.INCOME
            expense && !income -> TxType.EXPENSE
            income && expense -> if (
                normalized.contains("退款") ||
                normalized.contains("收款") ||
                normalized.contains("到账") ||
                normalized.contains("收到") ||
                normalized.contains("转入")
            ) TxType.INCOME else TxType.EXPENSE
            else -> if (channel != AutoChannel.ALIPAY) TxType.EXPENSE else return null
        }

        return ParsedPayment(
            type = type,
            amount = roundMoney(amount),
            categoryId = guessCategory(type, text),
            note = buildNote(text),
            channel = channel
        )
    }

    private fun channelHint(channel: AutoChannel, text: String): Boolean = when (channel) {
        AutoChannel.ALIPAY -> true
        AutoChannel.WECHAT -> listOf(
            "微信支付", "支付凭证", "付款成功", "支付成功", "收款到账", "已支付", "转账到账"
        ).any(text::contains)
        AutoChannel.MEITUAN,
        AutoChannel.TAOBAO,
        AutoChannel.DOUYIN,
        AutoChannel.KUAISHOU -> paymentHints.any(text::contains)
        AutoChannel.CMB -> listOf(
            "消费", "支出", "扣款", "入账", "到账", "收款", "支付", "转账", "转出", "退款"
        ).any(text::contains)
        AutoChannel.BANK_SMS -> false
    }

    private fun buildNote(text: String): String {
        val merchant = Regex("""向(.+?)(?:付款|转账)""").find(text)?.groupValues?.getOrNull(1)
            ?: Regex("""在(.+?)(?:消费|支付)""").find(text)?.groupValues?.getOrNull(1)
        val cleaned = text
            .replace("支付宝", "")
            .replace("微信支付", "")
            .replace("微信", "")
            .replace("美团", "")
            .replace("淘宝", "")
            .replace("天猫", "")
            .replace("抖音", "")
            .replace("快手", "")
            .replace("招商银行", "")
            .replace("掌上生活", "")
            .trim()
        return (merchant?.trim()?.take(20) ?: cleaned.ifBlank { text }).take(40)
    }

    /** 按通知里的商户关键词猜默认分类，猜不到就用「其他」。 */
    private fun guessCategory(type: TxType, text: String): String {
        if (type == TxType.INCOME) {
            return when {
                text.contains("工资") -> "income-salary"
                text.contains("奖金") || text.contains("红包") -> "income-bonus"
                text.contains("理财") || text.contains("基金") -> "income-invest"
                text.contains("副业") -> "income-side"
                else -> "income-other"
            }
        }
        val rules = listOf(
            "expense-food" to listOf(
                "餐", "饭", "外卖", "美团", "饿了么", "咖啡", "奶茶", "星巴克",
                "麦当劳", "肯德基", "烧烤", "火锅"
            ),
            "expense-shopping" to listOf(
                "淘宝", "天猫", "京东", "拼多多", "抖音", "快手", "超市", "商城",
                "购物", "便利店", "旗舰店"
            ),
            "expense-transport" to listOf(
                "打车", "滴滴", "地铁", "公交", "高铁", "火车", "机票", "加油", "停车"
            ),
            "expense-telecom" to listOf("话费", "流量", "联通", "移动", "电信", "宽带"),
            "expense-home" to listOf("房租", "物业", "水费", "电费", "燃气"),
            "expense-sport" to listOf("健身", "运动", "游泳"),
            "expense-travel" to listOf("酒店", "民宿", "旅行", "景区", "机票")
        )
        rules.forEach { (id, words) ->
            if (words.any(text::contains)) return id
        }
        return "expense-other"
    }

    /** 解析通知里的标题和正文，返回可用于解析的原文。 */
    fun extractText(notification: Notification): String {
        val extras = notification.extras ?: return ""
        val parts = listOf(
            extras.getCharSequence(Notification.EXTRA_TITLE),
            extras.getCharSequence(Notification.EXTRA_TEXT),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT),
            extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)
        ).mapNotNull { it?.toString()?.trim() }.filter { it.isNotEmpty() }.distinct()
        return parts.joinToString(" ")
    }
}

/** 解析银行交易短信。只保留金额、方向和卡尾号，不保存短信全文。 */
object BankSmsParser {
    private val amountPatterns = listOf(
        Regex(
            """(?:消费|支出|收入|入账|转入|转出|付款|收款|转账)[^0-9]{0,12}(?:人民币|RMB|CNY|¥|￥)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
        ),
        Regex("""(?:人民币|RMB|CNY|¥|￥)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""),
        Regex("""([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*元"""),
        Regex(
            """(?:金额|交易金额|消费金额|支出金额|入账金额)[：:]?\s*(?:人民币|¥|￥)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
        )
    )

    private val bankHints = listOf("银行", "信用卡", "储蓄卡", "借记卡", "账户", "尾号", "卡号", "交易")
    private val rejectWords = listOf(
        "验证码", "动态码", "校验码", "登录", "激活", "账单已出",
        "最低还款", "可用额度", "积分", "优惠", "活动", "抽奖", "分期",
        "返现", "立减", "折扣", "促销", "满减"
    )
    private val incomeWords = listOf("收入", "存入", "转入", "入账", "到账", "退款", "工资", "奖金", "分红", "利息")
    private val expenseWords = listOf(
        "消费", "支出", "取现", "转出", "转账", "扣款", "付款", "支付", "还款", "缴费", "交易"
    )

    fun parse(rawText: String): ParsedPayment? {
        val text = rawText.replace('\u00A0', ' ').trim()
        if (text.isBlank()) return null
        if (rejectWords.any(text::contains)) return null
        if (!bankHints.any(text::contains)) return null

        val amount = amountPatterns.firstNotNullOfOrNull { pattern ->
            pattern.find(text)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
        } ?: return null
        if (amount <= 0 || amount > 10_000_000) return null

        val income = incomeWords.any(text::contains)
        val expense = expenseWords.any(text::contains)
        val type = when {
            income && !expense -> TxType.INCOME
            expense && !income -> TxType.EXPENSE
            income && expense -> if (
                text.contains("退款") || text.contains("入账") ||
                text.contains("收入") || text.contains("存入") || text.contains("到账")
            ) TxType.INCOME else TxType.EXPENSE
            else -> return null
        }

        val tail = Regex("""尾号\s*(\d{4})""").find(text)?.groupValues?.getOrNull(1)
        val note = if (tail != null) "银行短信 · 尾号$tail" else "银行短信"
        return ParsedPayment(
            type = type,
            amount = roundMoney(amount),
            categoryId = if (type == TxType.INCOME) "income-other" else "expense-other",
            note = note,
            channel = AutoChannel.BANK_SMS
        )
    }
}

/** 自动记账开关、渠道开关与近期去重指纹，持久化在 SharedPreferences。 */
object AutoBookkeepPrefs {
    private const val PREFS = "auto_bookkeep"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_RECENT = "recent"
    private const val KEY_SEEN = "seen_notifications"
    private const val KEY_CHANNEL_PREFIX = "channel_"
    private const val KEY_DEFAULT_CATEGORY_PREFIX = "default_category_"
    private const val KEY_KEYWORD_RULES = "keyword_rules"
    private const val KEY_KEYWORD_CHANNELS = "keyword_channels"
    private val DEFAULT_KEYWORD_CHANNELS = setOf(AutoChannel.ALIPAY, AutoChannel.CMB)
    private const val DEDUPE_WINDOW_MS = AUTO_DEDUPE_WINDOW_MS
    private const val SEEN_KEEP_MS = 7L * 24 * 60 * 60 * 1000

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun isChannelEnabled(context: Context, channel: AutoChannel): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_CHANNEL_PREFIX + channel.name, channel != AutoChannel.BANK_SMS)

    /** 用户为自动记账指定的默认分类，空字符串表示按商户关键词自动识别。 */
    fun defaultCategory(context: Context, type: TxType): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_DEFAULT_CATEGORY_PREFIX + type.name, "").orEmpty()

    fun defaultCategories(context: Context): Map<TxType, String> =
        TxType.entries.associateWith { defaultCategory(context, it) }

    fun setDefaultCategory(context: Context, type: TxType, categoryId: String) {
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (categoryId.isBlank()) {
            editor.remove(KEY_DEFAULT_CATEGORY_PREFIX + type.name)
        } else {
            editor.putString(KEY_DEFAULT_CATEGORY_PREFIX + type.name, categoryId)
        }
        editor.apply()
    }

    /** 用户选择参与关键词记账的通知渠道，独立于自动记账的识别来源。 */
    fun keywordChannels(context: Context): Set<AutoChannel> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_KEYWORD_CHANNELS)) return DEFAULT_KEYWORD_CHANNELS
        val stored = prefs.getString(KEY_KEYWORD_CHANNELS, "").orEmpty()
        return stored.split(',')
            .mapNotNull { name -> runCatching { AutoChannel.valueOf(name) }.getOrNull() }
            .filter { it in KEYWORD_SUPPORTED_CHANNELS }
            .toSet()
    }

    fun setKeywordChannels(context: Context, channels: Set<AutoChannel>) {
        val value = channels
            .filter { it in KEYWORD_SUPPORTED_CHANNELS }
            .joinToString(",") { it.name }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_KEYWORD_CHANNELS, value).apply()
    }

    /** 读取用户自定义的通知关键词规则，按保存顺序返回。 */
    fun keywordRules(context: Context): List<AutoKeywordRule> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_KEYWORD_RULES, "[]").orEmpty()
        return runCatching {
            val array = JSONArray(raw)
            val result = mutableListOf<AutoKeywordRule>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val keyword = obj.optString("keyword").trim()
                val categoryId = obj.optString("categoryId")
                if (keyword.isBlank() || categoryId.isBlank()) continue
                // 旧规则没有 channel 字段，回退到支付宝
                val channel = runCatching { AutoChannel.valueOf(obj.optString("channel")) }
                    .getOrNull()
                    ?.takeIf { it in KEYWORD_SUPPORTED_CHANNELS }
                    ?: AutoChannel.ALIPAY
                result += AutoKeywordRule(
                    id = obj.optString("id").ifBlank { "kw-" + i },
                    keyword = keyword,
                    categoryId = categoryId,
                    note = obj.optString("note"),
                    channel = channel
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    fun setKeywordRules(context: Context, rules: List<AutoKeywordRule>) {
        val array = JSONArray()
        rules.forEach { rule ->
            array.put(JSONObject().apply {
                put("id", rule.id)
                put("keyword", rule.keyword)
                put("categoryId", rule.categoryId)
                put("note", rule.note)
                put("channel", rule.channel.name)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_KEYWORD_RULES, array.toString()).apply()
    }

    fun resetDedupe(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_RECENT)
            .remove(KEY_SEEN)
            .apply()
    }

    fun setChannelEnabled(context: Context, channel: AutoChannel, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_CHANNEL_PREFIX + channel.name, enabled).apply()
    }

    fun enabledChannels(context: Context): Set<AutoChannel> =
        AutoChannel.entries.filter { isChannelEnabled(context, it) }.toSet()

    /**
     * 同一笔交易可能同时产生 App 通知和银行短信，因此同时用「来源指纹」和
     * 「金额指纹」去重；任一指纹在 10 分钟内出现过就跳过。
     */
    @Synchronized
    fun shouldSkip(context: Context, fingerprints: List<String>): Boolean {
        val keys = fingerprints.distinct().filter { it.isNotBlank() }
        if (keys.isEmpty()) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val recent = runCatching { JSONArray(prefs.getString(KEY_RECENT, "[]")) }.getOrDefault(JSONArray())
        val kept = JSONArray()
        var duplicate = false
        for (i in 0 until recent.length()) {
            val item = recent.optJSONObject(i) ?: continue
            val ts = item.optLong("ts")
            if (now - ts > 24 * 60 * 60 * 1000L) continue
            if (keys.contains(item.optString("fp")) && now - ts <= DEDUPE_WINDOW_MS) {
                duplicate = true
            }
            kept.put(item)
        }
        if (!duplicate) {
            keys.forEach { key ->
                kept.put(JSONObject().put("fp", key).put("ts", now))
            }
        }
        prefs.edit().putString(KEY_RECENT, kept.toString()).apply()
        return duplicate
    }

    /**
     * 同一个通知可能长期留在通知栏，每次打开 App 都会扫描到它。
     * 用通知 key + 文本指纹记住已处理过的通知，避免隔一段时间又记一遍。
     */
    @Synchronized
    fun markNotificationIfNew(context: Context, fingerprint: String): Boolean {
        if (fingerprint.isBlank()) return true
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val stored = runCatching { JSONArray(prefs.getString(KEY_SEEN, "[]")) }
            .getOrDefault(JSONArray())
        val kept = JSONArray()
        var seen = false
        for (i in 0 until stored.length()) {
            val item = stored.optJSONObject(i) ?: continue
            val ts = item.optLong("ts")
            if (now - ts > SEEN_KEEP_MS) continue
            if (item.optString("fp") == fingerprint) seen = true
            kept.put(item)
        }
        if (!seen) {
            kept.put(JSONObject().put("fp", fingerprint).put("ts", now))
        }
        prefs.edit().putString(KEY_SEEN, kept.toString()).apply()
        return !seen
    }
}

/** App 在前台时立即收到自动记账事件，不必等下次打开页面。 */
object AutoBookkeepBus {
    private val _events = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val events: kotlinx.coroutines.flow.SharedFlow<Unit> = _events.asSharedFlow()

    fun notifyChanged() {
        _events.tryEmit(Unit)
    }
}

/** 自动记账写入的待合并记录，App 打开时再并入 ledger.json。 */
class AutoPendingStore(context: Context) {
    private val file = File(context.filesDir, "auto_pending.json")

    @Synchronized
    fun pending(): List<LedgerRecord> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            val result = mutableListOf<LedgerRecord>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val date = runCatching { LocalDate.parse(obj.getString("date")) }.getOrNull() ?: continue
                result += LedgerRecord(
                    id = obj.getString("id"),
                    type = if (obj.optString("type") == TxType.INCOME.name) TxType.INCOME else TxType.EXPENSE,
                    amount = obj.optDouble("amount", 0.0),
                    categoryId = obj.optString("categoryId"),
                    note = obj.optString("note"),
                    date = date,
                    createdAt = obj.optLong("createdAt", 0L)
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun append(record: LedgerRecord) {
        val current = pending().toMutableList()
        current += record
        save(current)
    }

    @Synchronized
    fun clear() {
        runCatching { file.delete() }
    }

    @Synchronized
    fun save(records: List<LedgerRecord>) {
        val array = JSONArray()
        records.forEach { record ->
            array.put(JSONObject().apply {
                put("id", record.id)
                put("type", record.type.name)
                put("amount", record.amount)
                put("categoryId", record.categoryId)
                put("note", record.note)
                put("date", record.date.toString())
                put("createdAt", record.createdAt)
            })
        }
        runCatching { file.writeText(array.toString()) }
    }
}

/** 配置的默认分类优先；分类被删除或类型不符时回退到关键词识别结果。 */
internal fun resolveAutoCategory(
    configuredId: String?,
    type: TxType,
    fallbackId: String,
    categories: List<Category>
): String {
    if (configuredId.isNullOrBlank()) return fallbackId
    val configured = categories.firstOrNull { it.id == configuredId && it.type == type }
    return configured?.id ?: fallbackId
}

/** 按保存顺序取第一条命中通知原文的关键词规则；渠道不符、分类已删除或关键词为空时跳过。 */
internal fun matchKeywordRule(
    text: String,
    rules: List<AutoKeywordRule>,
    categories: List<Category>,
    channel: AutoChannel = AutoChannel.ALIPAY
): AutoKeywordRule? {
    if (text.isBlank()) return null
    val lower = text.lowercase()
    return rules.firstOrNull { rule ->
        rule.channel == channel &&
            rule.keyword.isNotBlank() &&
            lower.contains(rule.keyword.lowercase()) &&
            categories.any { it.id == rule.categoryId }
    }
}

private fun dedupeKeys(payment: ParsedPayment): List<String> {
    val note = payment.note.lowercase().replace(Regex("\\s+"), "").take(20)
    return listOf(
        "src|${payment.channel.name}|${payment.type.name}|${payment.amount}|$note",
        "amt|${payment.type.name}|${payment.amount}"
    )
}

private fun queuePayment(
    context: Context,
    payment: ParsedPayment,
    timestamp: Long = System.currentTimeMillis(),
    rawText: String? = null
): ParsedPayment? {
    val ledger = LedgerStorage(context).load()
    // 关键词规则只对用户选中的关键词记账渠道生效，命中后覆盖默认分类和解析出的备注
    val keywordRule = if (payment.channel in AutoBookkeepPrefs.keywordChannels(context)) {
        matchKeywordRule(
            rawText.orEmpty(),
            AutoBookkeepPrefs.keywordRules(context),
            ledger.categories,
            payment.channel
        )
    } else {
        null
    }
    val effective = if (keywordRule != null) {
        val category = ledger.categories.first { it.id == keywordRule.categoryId }
        payment.copy(
            type = category.type,
            categoryId = category.id,
            note = keywordRule.note.ifBlank { payment.note }
        )
    } else {
        payment
    }
    if (AutoBookkeepPrefs.shouldSkip(context, dedupeKeys(effective))) return null
    val note = when {
        effective.channel == AutoChannel.BANK_SMS -> effective.note
        keywordRule != null && keywordRule.note.isNotBlank() -> keywordRule.note.take(40)
        else -> "${effective.channel.shortLabel} · ${effective.note}".take(40)
    }
    val date = Instant.ofEpochMilli(timestamp)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
    val categoryId = keywordRule?.categoryId ?: resolveAutoCategory(
        AutoBookkeepPrefs.defaultCategory(context, effective.type),
        effective.type,
        effective.categoryId,
        ledger.categories
    )
    val record = LedgerRecord(
        id = "auto-" + UUID.randomUUID().toString().take(12),
        type = effective.type,
        amount = effective.amount,
        categoryId = categoryId,
        note = note,
        date = date,
        createdAt = timestamp
    )
    AutoPendingStore(context).append(record)
    AutoBookkeepBus.notifyChanged()
    val categoryName = ledger.categories
        .firstOrNull { it.id == categoryId }?.name ?: "未分类"
    AutoBookkeepNotifier.show(context, effective, categoryName)
    Log.d("AutoBookkeep", "queued ${effective.channel.name} ${effective.type.name} ${effective.amount}")
    return effective
}

/** 补扫通知栏时用于判断「是否已经记过这一笔」的线索。 */
internal data class RecordedHint(val type: TxType, val amount: Double, val createdAt: Long)

/**
 * 同一笔交易在不同渠道的时间戳可能相差几分钟，只有同类型、同金额且
 * 在去重窗口内才视为重复；超出窗口的同额消费仍会正常入账。
 */
internal fun isDuplicateTransaction(
    type: TxType,
    amount: Double,
    timestamp: Long,
    hints: List<RecordedHint>
): Boolean = hints.any {
    it.type == type &&
        it.amount == amount &&
        kotlin.math.abs(it.createdAt - timestamp) <= AUTO_DEDUPE_WINDOW_MS
}

/**
 * 监听支付宝、微信、美团、淘宝、抖音、快手的通知，把支付类通知转成待入账记录。
 * 需要用户在系统「通知使用权」里手动授予本应用权限。
 */
class AutoBookkeepService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val context = applicationContext ?: return
        sbn?.let { processNotification(context, it, null) }
    }

    private fun processNotification(
        context: Context,
        sbn: StatusBarNotification,
        recordedHints: MutableList<RecordedHint>?
    ): Boolean {
        val notification = sbn.notification
        val channel = AutoChannel.forPackage(sbn.packageName) ?: return false
        if (sbn.isOngoing) return false
        if (!AutoBookkeepPrefs.isEnabled(context)) return false
        if (!AutoBookkeepPrefs.isChannelEnabled(context, channel)) return false

        val raw = PaymentNotificationParser.extractText(notification)
        val payment = PaymentNotificationParser.parse(channel, raw) ?: run {
            Log.d("AutoBookkeep", "parse failed ${sbn.packageName}: ${raw.take(60)}")
            return false
        }
        val fingerprint = "${sbn.key}:${sbn.postTime}:${raw.hashCode()}"
        if (!AutoBookkeepPrefs.markNotificationIfNew(context, fingerprint)) {
            Log.d("AutoBookkeep", "notification already seen ${sbn.packageName} ${payment.amount}")
            return false
        }

        val timestamp = sbn.postTime
        if (recordedHints != null) {
            if (isDuplicateTransaction(payment.type, payment.amount, timestamp, recordedHints)) {
                Log.d("AutoBookkeep", "already recorded nearby ${payment.type} ${payment.amount}")
                return false
            }
            val recorded = queuePayment(context, payment, timestamp, raw)
            if (recorded != null) {
                recordedHints += RecordedHint(recorded.type, recorded.amount, timestamp)
                return true
            }
            return false
        }
        val recorded = queuePayment(context, payment, timestamp, raw)
        Log.d(
            "AutoBookkeep",
            "queue ${payment.channel.name} ${payment.type} ${payment.amount} -> ${recorded != null}"
        )
        return recorded != null
    }

    companion object {
        /**
         * 扫描当前通知栏里仍然存在的通知并补记；用于服务曾被系统解绑、
         * 或用户刚支付完就打开 App 的场景。已消失的通知无法回溯。
         */
        fun scanActiveNotifications(): Int {
            val service = instance ?: return 0
            val context = service.applicationContext ?: return 0
            if (!AutoBookkeepPrefs.isEnabled(context)) return 0
            val active = runCatching { service.activeNotifications?.toList().orEmpty() }
                .getOrDefault(emptyList())

            val recordedHints = mutableListOf<RecordedHint>()
            fun remember(record: LedgerRecord) {
                recordedHints += RecordedHint(record.type, record.amount, record.createdAt)
            }
            LedgerStorage(context).load().records.forEach(::remember)
            AutoPendingStore(context).pending().forEach(::remember)

            var queued = 0
            active.forEach { sbn ->
                if (service.processNotification(context, sbn, recordedHints)) queued++
            }
            Log.d("AutoBookkeep", "scan active=${active.size} queued=$queued")
            return queued
        }

        /** 监听服务是否仍与系统保持连接；被解绑时为 false。 */
        fun isConnected(): Boolean = instance != null

        /** 用户是否已在系统里授予通知使用权。 */
        fun hasNotificationAccess(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)

        /** 请求系统重新绑定通知监听。应用更新、开机或被 ROM 解绑后需要主动调用。 */
        fun requestRebind(context: Context) {
            if (!hasNotificationAccess(context)) return
            runCatching {
                requestRebind(ComponentName(context, AutoBookkeepService::class.java))
            }
        }

        @Volatile
        private var instance: AutoBookkeepService? = null
    }

    override fun onListenerConnected() {
        instance = this
        applicationContext?.let { AutoBookkeepKeepAliveService.dismissRepairNotice(it) }
        // 刚连上时补扫一次通知栏，覆盖服务被解绑期间到达的通知
        Handler(Looper.getMainLooper()).postDelayed(
            { scanActiveNotifications() },
            800L
        )
    }

    override fun onListenerDisconnected() {
        instance = null
        // 系统解绑后主动请求重连，减少后台漏记
        runCatching {
            requestRebind(ComponentName(this, AutoBookkeepService::class.java))
        }
    }
}

/**
 * 解析银行交易短信。需要用户在「我的 → 自动记账」里开启银行短信并授予短信权限。
 */
class BankSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!AutoBookkeepPrefs.isEnabled(context)) return
        if (!AutoBookkeepPrefs.isChannelEnabled(context, AutoChannel.BANK_SMS)) return
        val messages: Array<SmsMessage> = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return
        val body = messages.joinToString("") { it.messageBody ?: "" }
        val payment = BankSmsParser.parse(body) ?: return
        queuePayment(context, payment)
    }
}
