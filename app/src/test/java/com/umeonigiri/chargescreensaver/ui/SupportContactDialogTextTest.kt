package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.0.0: お問い合わせを開く前の確認ダイアログの文言（[SupportContactDialogText]）。
 *
 * 選択肢が2つ（コピーして開く／コピーせずに開く）あり、本文が診断情報の中身に触れていることを確かめる。
 */
class SupportContactDialogTextTest {

    @Test
    fun `タイトルと2つの選択肢の文言`() {
        assertEquals("お問い合わせを開く", SupportContactDialogText.TITLE)
        assertTrue(SupportContactDialogText.COPY_AND_OPEN.contains("診断内容をコピー"))
        assertTrue(SupportContactDialogText.COPY_AND_OPEN.contains("開く"))
        assertEquals("コピーせずに開く", SupportContactDialogText.OPEN_WITHOUT_COPY)
    }

    @Test
    fun `本文は自動入力と診断情報の扱いを事実どおりに説明する`() {
        val body = SupportContactDialogText.BODY
        assertTrue(body.contains("外部ブラウザ"))
        assertTrue(body.contains("端末・OS とアプリ版は自動で入力"))
        assertTrue(body.contains("診断情報"))
        assertTrue(body.contains("曲名や通知の本文は含みません"))
    }

    @Test
    fun `コピー後の案内はフォームに貼り付けるよう伝える`() {
        assertEquals(
            "診断情報をコピーしました。フォームに貼り付けてください",
            SupportContactDialogText.COPIED_TOAST
        )
        assertTrue(SupportContactDialogText.COPY_FAILED_TOAST.isNotBlank())
    }
}
