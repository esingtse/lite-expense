package com.esing.jizhang

import com.esing.jizhang.util.UserIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserIdentityTest {

    @Test
    fun `手机号会去掉空格和加 86 前缀`() {
        assertEquals("13800138000", UserIdentity.normalize("+86 138 0013 8000"))
        assertEquals("13800138000", UserIdentity.normalize("8613800138000"))
    }

    @Test
    fun `只接受 11 位大陆手机号`() {
        assertTrue(UserIdentity.isValid("13800138000"))
        assertFalse(UserIdentity.isValid("12800138000"))
        assertFalse(UserIdentity.isValid("1380013800"))
        assertFalse(UserIdentity.isValid("138001380001"))
    }

    @Test
    fun `展示时隐藏中间四位`() {
        assertEquals("138****8000", UserIdentity.masked("13800138000"))
    }
}
