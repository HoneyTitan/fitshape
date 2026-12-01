package com.fitshape.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 应用内更新：清单解析与版本判定（纯函数）。
 * 安全要点：拒绝降级、拒绝非 https（本地测试除外）、校验 sha256 与包名。
 */
class UpdateManifestTest {

    private val good = """
    {
      "versionCode": 4,
      "versionName": "1.2",
      "apkUrl": "https://example.com/app-debug.apk",
      "sha256": "abc123",
      "sizeBytes": 21300000,
      "changelog": "新增打卡日历",
      "minSdk": 26,
      "mandatory": false
    }
    """

    @Test
    fun `parses valid manifest`() {
        val m = UpdateManifest.parse(good)
        assertNotNull(m)
        assertEquals(4, m!!.versionCode)
        assertEquals("1.2", m.versionName)
        assertEquals("abc123", m.sha256)
        assertEquals("新增打卡日历", m.changelog)
        assertFalse(m.mandatory)
    }

    @Test
    fun `rejects malformed json`() {
        assertNull(UpdateManifest.parse("{not json"))
        assertNull(UpdateManifest.parse(""))
    }

    @Test
    fun `rejects manifest missing apk url`() {
        val bad = """{"versionCode":4,"versionName":"1.2"}"""
        assertNull(UpdateManifest.parse(bad))
    }

    @Test
    fun `newer version code wins`() {
        val m = UpdateManifest.parse(good)!!
        assertTrue(UpdateManifest.isUpdateAvailable(currentCode = 3, remote = m))
        assertFalse(UpdateManifest.isUpdateAvailable(currentCode = 4, remote = m))
        assertFalse("不允许降级", UpdateManifest.isUpdateAvailable(currentCode = 5, remote = m))
    }

    @Test
    fun `insecure url is rejected except loopback`() {
        val https = UpdateManifest.parse(good)!!
        assertTrue(UpdateManifest.isUrlAcceptable(https.apkUrl))
        val http = https.copy(apkUrl = "http://example.com/a.apk")
        assertFalse("公网明文 http 不接受", UpdateManifest.isUrlAcceptable(http.apkUrl))
        val local = https.copy(apkUrl = "http://10.0.2.2:8000/a.apk")
        assertTrue("本机/模拟器回环地址允许（用于自测）", UpdateManifest.isUrlAcceptable(local.apkUrl))
    }

    @Test
    fun `sha256 comparison is case insensitive`() {
        assertTrue(UpdateManifest.shaMatches("ABC123", "abc123"))
        assertFalse(UpdateManifest.shaMatches("abc123", "abc124"))
    }

    @Test
    fun `min sdk gate blocks incompatible update`() {
        val m = UpdateManifest.parse(good)!!.copy(minSdk = 35)
        assertFalse(UpdateManifest.isCompatible(m, deviceSdk = 33))
        assertTrue(UpdateManifest.isCompatible(m, deviceSdk = 35))
    }

    @Test
    fun `human readable size`() {
        val m = UpdateManifest.parse(good)!!
        assertTrue(UpdateManifest.sizeText(m.sizeBytes).contains("MB"))
    }
}
