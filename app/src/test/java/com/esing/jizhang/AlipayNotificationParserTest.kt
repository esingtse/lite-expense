package com.esing.jizhang

import com.esing.jizhang.data.AutoChannel
import com.esing.jizhang.data.BankSmsParser
import com.esing.jizhang.data.PaymentNotificationParser
import com.esing.jizhang.data.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentNotificationParserTest {

    private fun parse(channel: AutoChannel, text: String) =
        PaymentNotificationParser.parse(channel, text)

    @Test
    fun `支付宝付款通知解析为支出`() {
        val payment = parse(AutoChannel.ALIPAY, "支付宝 你已成功付款12.50元")
        assertEquals(TxType.EXPENSE, payment?.type)
        assertEquals(12.50, payment?.amount ?: 0.0, 0.001)
    }

    @Test
    fun `支付宝到账通知解析为收入`() {
        val payment = parse(AutoChannel.ALIPAY, "支付宝到账 100.00元")
        assertEquals(TxType.INCOME, payment?.type)
        assertEquals(100.00, payment?.amount ?: 0.0, 0.001)
    }

    @Test
    fun `支付宝退款到账按收入处理`() {
        val payment = parse(AutoChannel.ALIPAY, "退款到账 ¥8.80，请注意查收")
        assertEquals(TxType.INCOME, payment?.type)
        assertEquals(8.80, payment?.amount ?: 0.0, 0.001)
    }

    @Test
    fun `支付宝支出文案可以带空格`() {
        val payment = parse(AutoChannel.ALIPAY, "你有一笔 20 元的支出")
        assertEquals(TxType.EXPENSE, payment?.type)
        assertEquals(20.0, payment?.amount ?: 0.0, 0.001)
    }

    @Test
    fun `支付宝拼多多免密支付通知解析为支出`() {
        val payment = parse(
            AutoChannel.ALIPAY,
            "交易提醒 你在拼多多平台商户有一笔20.40元的免密/自动扣款支付，点击领取3个支付宝积分。"
        )
        assertEquals(TxType.EXPENSE, payment?.type)
        assertEquals(20.40, payment?.amount ?: 0.0, 0.001)
        assertEquals("expense-shopping", payment?.categoryId)
    }

    @Test
    fun `招商银行消费通知解析为支出`() {
        val payment = parse(
            AutoChannel.CMB,
            "您尾号1234的信用卡于12月08日10:43在拼多多消费人民币20.40元"
        )
        assertEquals(TxType.EXPENSE, payment?.type)
        assertEquals(20.40, payment?.amount ?: 0.0, 0.001)
        assertEquals("expense-shopping", payment?.categoryId)
    }

    @Test
    fun `招商银行入账通知解析为收入`() {
        val payment = parse(
            AutoChannel.CMB,
            "您尾号1234的账户入账人民币100.00元，余额1000.00元"
        )
        assertEquals(TxType.INCOME, payment?.type)
        assertEquals(100.0, payment?.amount ?: 0.0, 0.001)
    }

    @Test
    fun `招商银行额度和优惠通知不记账`() {
        assertNull(parse(AutoChannel.CMB, "您尾号1234的信用卡可用额度50000元"))
        assertNull(parse(AutoChannel.CMB, "招商银行信用卡消费满100减20优惠活动"))
    }

    @Test
    fun `招商银行人民币后缀的消费通知`() {
        val payment = parse(
            AutoChannel.CMB,
            "招商银行 信用卡通知：您尾号5756的招行信用卡消费20.00人民币。"
        )
        assertEquals(TxType.EXPENSE, payment?.type)
        assertEquals(20.00, payment?.amount ?: 0.0, 0.001)
    }

    @Test
    fun `招商银行退款通知解析为收入`() {
        val payment = parse(
            AutoChannel.CMB,
            "招商银行 信用卡通知：您尾号5756的招行信用卡发生退款，金额15.90人民币。"
        )
        assertEquals(TxType.INCOME, payment?.type)
        assertEquals(15.90, payment?.amount ?: 0.0, 0.001)
    }

    @Test
    fun `支付宝拼多多15块9免密支付`() {
        val payment = parse(
            AutoChannel.ALIPAY,
            "交易提醒 你在拼多多平台商户有一笔15.90元的免密/自动扣款支付，点击领取2个支付宝积分。"
        )
        assertEquals(TxType.EXPENSE, payment?.type)
        assertEquals(15.90, payment?.amount ?: 0.0, 0.001)
    }

    @Test
    fun `支付宝普通支出提醒`() {
        val payment = parse(
            AutoChannel.ALIPAY,
            "交易提醒 你有一笔20.00元的支出，点击领3元电费红包。"
        )
        assertEquals(TxType.EXPENSE, payment?.type)
        assertEquals(20.00, payment?.amount ?: 0.0, 0.001)
    }

    @Test
    fun `支付宝没有金额或方向时不记账`() {
        assertNull(parse(AutoChannel.ALIPAY, "欢迎使用支付宝"))
        assertNull(parse(AutoChannel.ALIPAY, "你已成功付款"))
        assertNull(parse(AutoChannel.ALIPAY, "12.50元"))
    }

    @Test
    fun `按商户关键词猜测分类`() {
        val payment = parse(AutoChannel.ALIPAY, "向美团外卖付款25元")
        assertEquals("expense-food", payment?.categoryId)
        assertTrue(payment?.note?.contains("美团外卖") == true)
    }

    @Test
    fun `支付宝转账按方向区分`() {
        assertEquals(TxType.EXPENSE, parse(AutoChannel.ALIPAY, "向张三转账 50元")?.type)
        assertEquals(TxType.INCOME, parse(AutoChannel.ALIPAY, "转账到账 50元")?.type)
        assertEquals(TxType.INCOME, parse(AutoChannel.ALIPAY, "收到一笔转账 50元")?.type)
    }

    @Test
    fun `微信支付通知解析`() {
        val expense = parse(AutoChannel.WECHAT, "微信支付 你已支付成功 ¥35.50")
        assertEquals(TxType.EXPENSE, expense?.type)
        assertEquals(35.50, expense?.amount ?: 0.0, 0.001)

        val income = parse(AutoChannel.WECHAT, "微信支付 收款到账 100.00元")
        assertEquals(TxType.INCOME, income?.type)
        assertEquals(100.00, income?.amount ?: 0.0, 0.001)
    }

    @Test
    fun `微信普通聊天里的金额不记账`() {
        assertNull(parse(AutoChannel.WECHAT, "张三: 我转你100元"))
        assertNull(parse(AutoChannel.WECHAT, "晚上吃饭花了80元"))
    }

    @Test
    fun `美图和淘宝支付通知解析`() {
        val meituan = parse(AutoChannel.MEITUAN, "美团外卖 订单支付成功 实付45.80元")
        assertEquals(TxType.EXPENSE, meituan?.type)
        assertEquals(45.80, meituan?.amount ?: 0.0, 0.001)
        assertEquals("expense-food", meituan?.categoryId)

        val taobao = parse(AutoChannel.TAOBAO, "淘宝 付款成功 实付129元")
        assertEquals(TxType.EXPENSE, taobao?.type)
        assertEquals(129.0, taobao?.amount ?: 0.0, 0.001)
        assertEquals("expense-shopping", taobao?.categoryId)
    }

    @Test
    fun `验证码短信不记账`() {
        assertNull(parse(AutoChannel.ALIPAY, "验证码123456，您正在支付100元"))
    }

    @Test
    fun `银行消费短信解析`() {
        val payment = BankSmsParser.parse(
            "【招商银行】您尾号1234的储蓄卡消费人民币100.00元，余额5000.00元"
        )
        assertEquals(TxType.EXPENSE, payment?.type)
        assertEquals(100.00, payment?.amount ?: 0.0, 0.001)
        assertEquals(AutoChannel.BANK_SMS, payment?.channel)
        assertTrue(payment?.note?.contains("尾号1234") == true)
    }

    @Test
    fun `银行入账短信解析为收入`() {
        val payment = BankSmsParser.parse(
            "【工商银行】您尾号5678的账户收入人民币5000.00元"
        )
        assertEquals(TxType.INCOME, payment?.type)
        assertEquals(5000.00, payment?.amount ?: 0.0, 0.001)
    }

    @Test
    fun `银行账单和验证短信不记账`() {
        assertNull(BankSmsParser.parse("【银行】您的信用卡账单已出，最低还款100元"))
        assertNull(BankSmsParser.parse("【银行】验证码123456，请勿泄露"))
        assertNull(BankSmsParser.parse("【银行】您的可用额度为50000元"))
    }
}
