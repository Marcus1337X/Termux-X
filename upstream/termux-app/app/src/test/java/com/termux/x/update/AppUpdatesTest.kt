package com.termux.x.update

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppUpdatesTest {
    private val arm64 = listOf("arm64-v8a", "armeabi-v7a")

    @Test
    fun picksNewestCompatibleVerifiedApk() {
        val releases = JSONArray().put(release("termux-x-1040", asset("x86_64")))
            .put(release("termux-x-1002", asset("arm64-v8a")))
            .put(release("termux-x-1030", asset("universal")).put("draft", true))
            .put(release("termux-x-1035", asset("arm64-v8a").put("digest", JSONObject.NULL)))
            .put(release("termux-x-1025", asset("arm64-v8a"), asset("armeabi-v7a")))
            .put(release("termux-x-1023", asset("universal")))
        val picked = AppUpdates.selectRelease(releases, 1022, arm64)
        assertEquals(1025L, picked?.versionCode)
        assertEquals("Termux-X-arm64-v8a.apk", picked?.asset)
    }

    @Test
    fun rejectsSameVersionAndUnrecognizedTags() {
        val releases = JSONArray().put(release("termux-x-1023", asset("arm64-v8a")))
            .put(release("v0.119.0", asset("arm64-v8a")))
        assertNull(AppUpdates.selectRelease(releases, 1023, arm64))
    }

    @Test
    fun supportsUniversalFallback() {
        val releases = JSONArray().put(release("termux-x-1024", asset("universal")))
        assertEquals("Termux-X-universal.apk", AppUpdates.selectRelease(releases, 1023, arm64)?.asset)
    }

    private fun release(tag: String, vararg assets: JSONObject) = JSONObject()
        .put("tag_name", tag).put("assets", JSONArray(assets.toList()))

    private fun asset(abi: String) = JSONObject().put("name", "Termux-X-$abi.apk")
        .put("state", "uploaded").put("size", 123L).put("digest", "sha256:" + "a".repeat(64))
}
