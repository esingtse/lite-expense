package com.esing.jizhang

import com.esing.jizhang.data.UpdateInfo
import com.esing.jizhang.data.UpdateManifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateManifestTest {

    @Test
    fun `相对路径按服务器地址补全`() {
        val json = """{"versionCode":44,"versionName":"1.6.6","apk":"jizhang.apk","size":123,"sha256":"ABC","notes":"更新说明"}"""
        val info = UpdateManifest.parse(json, "http://192.168.2.4:8787/")!!
        assertEquals(44, info.versionCode)
        assertEquals("1.6.6", info.versionName)
        assertEquals("http://192.168.2.4:8787/jizhang.apk", info.apkUrl)
        assertEquals(123L, info.size)
        assertEquals("abc", info.sha256)
        assertEquals("更新说明", info.notes)
    }

    @Test
    fun `绝对地址保持原样`() {
        val json = """{"versionCode":44,"versionName":"1.6.6","apk":"https://example.com/a.apk"}"""
        val info = UpdateManifest.parse(json, "http://192.168.2.4:8787")!!
        assertEquals("https://example.com/a.apk", info.apkUrl)
    }

    @Test
    fun `缺少必要字段返回空`() {
        assertNull(UpdateManifest.parse("not json", "http://a"))
        assertNull(UpdateManifest.parse("""{"versionName":"1.6.6","apk":"a.apk"}""", "http://a"))
        assertNull(UpdateManifest.parse("""{"versionCode":44,"apk":"a.apk"}""", "http://a"))
        assertNull(UpdateManifest.parse("""{"versionCode":44,"versionName":"1.6.6"}""", "http://a"))
    }

    @Test
    fun `版本号更大才算新版本`() {
        val info = UpdateInfo(44, "1.6.6", "http://a/jizhang.apk", 0, "", "")
        assertTrue(UpdateManifest.isNewer(info, 43))
        assertFalse(UpdateManifest.isNewer(info, 44))
        assertFalse(UpdateManifest.isNewer(info, 45))
    }
}
