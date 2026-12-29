package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.5.5: 更新後も「更新してください」が残る不具合のキャッシュ検証（[UpdateCacheReconciler]）と、
 * 更新通知の重複抑止・本文整形（[UpdateNotificationPolicy]）。
 */
class UpdateCacheReconcilerTest {

    private fun info(versionName: String, versionCode: Int? = null) = UpdateInfo(
        versionName = versionName,
        versionCode = versionCode,
        downloadUrl = "https://example.test/ChargeClock-v$versionName.apk"
    )

    @Test
    fun `キャッシュに v2_5_4 が残った状態でアプリが v2_5_4 に上がったら更新なしになり引っ込む`() {
        // 更新前に保存された「v2.5.4(195) が更新あり」のキャッシュ。アプリは v2.5.4(195) になった。
        val reconciled = UpdateCacheReconciler.reconcile(
            currentVersionName = "2.5.4",
            currentVersionCode = 195,
            result = UpdateCheckResult.UPDATE_AVAILABLE,
            info = info("2.5.4", 195)
        )
        assertEquals(UpdateCheckResult.UP_TO_DATE, reconciled.result)
        assertNull(reconciled.available)
    }

    @Test
    fun `キャッシュの更新先が現在より古くても更新なしとして破棄する`() {
        val reconciled = UpdateCacheReconciler.reconcile(
            currentVersionName = "2.5.5",
            currentVersionCode = 196,
            result = UpdateCheckResult.UPDATE_AVAILABLE,
            info = info("2.5.3", 194)
        )
        assertEquals(UpdateCheckResult.UP_TO_DATE, reconciled.result)
        assertNull(reconciled.available)
    }

    @Test
    fun `現在より新しいキャッシュはそのまま更新ありとして残す`() {
        val remote = info("2.5.5", 196)
        val reconciled = UpdateCacheReconciler.reconcile(
            currentVersionName = "2.5.4",
            currentVersionCode = 195,
            result = UpdateCheckResult.UPDATE_AVAILABLE,
            info = remote
        )
        assertEquals(UpdateCheckResult.UPDATE_AVAILABLE, reconciled.result)
        assertEquals(remote, reconciled.available)
    }

    @Test
    fun `versionCode が無いキャッシュも版名で比べて同じなら破棄する`() {
        val same = UpdateCacheReconciler.reconcile(
            currentVersionName = "2.5.4",
            currentVersionCode = 195,
            result = UpdateCheckResult.UPDATE_AVAILABLE,
            info = info("v2.5.4", null)
        )
        assertEquals(UpdateCheckResult.UP_TO_DATE, same.result)
        assertNull(same.available)

        val newer = UpdateCacheReconciler.reconcile(
            currentVersionName = "2.5.4",
            currentVersionCode = 195,
            result = UpdateCheckResult.UPDATE_AVAILABLE,
            info = info("2.5.10", null)
        )
        assertEquals(UpdateCheckResult.UPDATE_AVAILABLE, newer.result)
        assertEquals("2.5.10", newer.available?.versionName)
    }

    @Test
    fun `更新ありの結果なのに情報が無いキャッシュも最新に直す`() {
        val reconciled = UpdateCacheReconciler.reconcile(
            currentVersionName = "2.5.4",
            currentVersionCode = 195,
            result = UpdateCheckResult.UPDATE_AVAILABLE,
            info = null
        )
        assertEquals(UpdateCheckResult.UP_TO_DATE, reconciled.result)
        assertNull(reconciled.available)
    }

    @Test
    fun `失敗と最新と未確認の結果はそのまま残す`() {
        val failed = UpdateCacheReconciler.reconcile(
            "2.5.4", 195, UpdateCheckResult.FAILED, null
        )
        assertEquals(UpdateCheckResult.FAILED, failed.result)
        assertNull(failed.available)

        val upToDate = UpdateCacheReconciler.reconcile(
            "2.5.4", 195, UpdateCheckResult.UP_TO_DATE, null
        )
        assertEquals(UpdateCheckResult.UP_TO_DATE, upToDate.result)
        assertNull(upToDate.available)

        val unknown = UpdateCacheReconciler.reconcile("2.5.4", 195, null, null)
        assertNull(unknown.result)
        assertNull(unknown.available)
    }
}

class UpdateNotificationPolicyTest {

    private fun info(versionName: String, versionCode: Int?) = UpdateInfo(
        versionName = versionName,
        versionCode = versionCode,
        downloadUrl = "https://example.test/ChargeClock-v$versionName.apk"
    )

    @Test
    fun `通知チャンネルは updates で名前はアプリの更新`() {
        assertEquals("updates", UpdateNotificationPolicy.CHANNEL_ID)
        assertEquals("アプリの更新", UpdateNotificationPolicy.CHANNEL_NAME)
    }

    @Test
    fun `通知タイトルに新しい版名を入れる`() {
        assertEquals("ChargeClock Dev v2.5.6 が利用可能です", UpdateNotificationPolicy.title("2.5.6"))
    }

    @Test
    fun `まだ一度も通知していなければ通知する`() {
        assertTrue(UpdateNotificationPolicy.shouldNotify(info("2.5.5", 196), null, null))
        assertTrue(UpdateNotificationPolicy.shouldNotify(info("2.5.5", 196), null, ""))
    }

    @Test
    fun `同じ版には何度も通知しない`() {
        assertFalse(UpdateNotificationPolicy.shouldNotify(info("2.5.5", 196), 196, "2.5.5"))
    }

    @Test
    fun `古い版には通知しない`() {
        assertFalse(UpdateNotificationPolicy.shouldNotify(info("2.5.4", 195), 196, "2.5.5"))
    }

    @Test
    fun `さらに新しい版が出たら再度通知する`() {
        assertTrue(UpdateNotificationPolicy.shouldNotify(info("2.5.6", 197), 196, "2.5.5"))
        assertTrue(UpdateNotificationPolicy.shouldNotify(info("2.5.6", 197), null, "2.5.5"))
    }

    @Test
    fun `versionCode が無い更新先は版名で重複を抑止する`() {
        assertFalse(UpdateNotificationPolicy.shouldNotify(info("2.5.5", null), 196, "2.5.5"))
        assertTrue(UpdateNotificationPolicy.shouldNotify(info("2.5.6", null), 196, "2.5.5"))
        assertFalse(UpdateNotificationPolicy.shouldNotify(info("2.5.5", null), null, "2.5.5"))
        // 名前が無く versionCode だけ記録している場合も、同じなら通知しない
        assertTrue(UpdateNotificationPolicy.shouldNotify(info("2.5.5", null), 196, null))
    }

    @Test
    fun `本文は変更点の先頭の1行で空行は飛ばす`() {
        assertEquals("1行目", UpdateNotificationPolicy.body("  1行目  \n2行目"))
        assertEquals("先頭", UpdateNotificationPolicy.body("\n\n  先頭\n次"))
        assertEquals("タップして更新", UpdateNotificationPolicy.body(""))
        assertEquals("タップして更新", UpdateNotificationPolicy.body(" \n  \n"))
    }

    @Test
    fun `長すぎる本文は上限に収めて末尾を省略記号にする`() {
        val long = "あ".repeat(120)
        val body = UpdateNotificationPolicy.body(long)
        assertEquals(UpdateNotificationPolicy.BODY_MAX_CHARS, body.length)
        assertTrue(body.endsWith("…"))
    }
}
