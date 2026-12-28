package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.4.6 の回帰テスト（レビュー指摘 1: レイアウト保存処理の失敗時対応）。
 *
 * [commitLayoutEditTransaction] は「新しいレイアウトをライブラリへ保存 → 本番／疑似プランの
 * 参照先を付け替える」複数段階の保存を行う純粋関数。Robolectric・Android に依存せず、
 * ライブラリ書き込みとプラン書き込みを差し替えて失敗ケースをすべて検証する。
 *
 *  - 正常時: ライブラリ → プランの順に保存され、参照先の付け替えが完走する
 *  - ライブラリ保存が失敗: プランは書かず、状態は変化しない
 *  - プラン保存の途中で失敗: すでに書き換えたプランとライブラリを元へ戻し false
 *  - 時間帯・デフォルトの参照: 付け替え対象だけが変わり、別の保存済みレイアウトを指す
 *    時間帯など既存の参照は壊れない
 */
class LayoutEditTransactionTest {

    private fun savedDef(id: String, name: String = id) = LayoutDefinition(
        id = id,
        name = name,
        kind = LayoutEntryKind.SAVED,
        config = LayoutConfig(preset = LayoutPreset.CUSTOM, snapEnabled = true)
    )

    /** 実際の SharedPreferences の代わりに、ライブラリとプランをメモリに保持する偽の保存先。 */
    private class FakeStore(
        library: LayoutLibrary,
        plans: Map<SettingsProfile, ProfileLayoutPlan>
    ) {
        var library: LayoutLibrary = library
        val plans: MutableMap<SettingsProfile, ProfileLayoutPlan> = plans.toMutableMap()

        /** 値が入ると、その回のライブラリ書き込みを失敗させる。 */
        var failLibraryOnCall: Int? = null
        /** 値が入ると、そのプロファイルのプラン書き込みを失敗させる。 */
        var failPlanFor: SettingsProfile? = null
        /** true の間は失敗させる（既定 true）。 */
        var failPlanOnce: Boolean = true
        /** ロールバック中のプラン書き込みも失敗させるか（最悪ケースの確認用）。 */
        var failAllPlanWritesAfter: Int? = null
        /** ロールバック中のライブラリ書き込みも失敗させるか。 */
        var failRollbackLibrary: Boolean = false

        val log = ArrayList<String>()
        private var libraryCalls = 0
        private var planCalls = 0
        private var libraryCommitted = false

        fun writeLibrary(next: LayoutLibrary): Boolean {
            libraryCalls++
            log += "library"
            if (failLibraryOnCall == libraryCalls) {
                log += "library:fail"
                return false
            }
            if (libraryCommitted && failRollbackLibrary) {
                log += "library-rollback:fail"
                return false
            }
            library = next
            libraryCommitted = true
            return true
        }

        fun writePlan(profile: SettingsProfile, next: ProfileLayoutPlan): Boolean {
            planCalls++
            log += "plan:$profile"
            if (profile == failPlanFor && failPlanOnce) {
                failPlanOnce = false
                log += "plan:$profile:fail"
                return false
            }
            if (failAllPlanWritesAfter != null && planCalls > failAllPlanWritesAfter!!) {
                log += "plan:$profile:fail"
                return false
            }
            plans[profile] = next
            return true
        }

        fun run(
            afterLibrary: LayoutLibrary,
            rewrites: List<LayoutPlanRewrite>
        ): Boolean = commitLayoutEditTransaction(
            beforeLibrary = library,
            afterLibrary = afterLibrary,
            rewrites = rewrites,
            writeLibrary = ::writeLibrary,
            writePlan = ::writePlan
        )
    }

    private fun planRewrite(
        profile: SettingsProfile,
        plan: ProfileLayoutPlan,
        oldId: String,
        newId: String
    ): LayoutPlanRewrite = LayoutPlanRewrite(
        profile = profile,
        before = plan,
        after = plan.copy(
            defaultLayoutId = if (plan.defaultLayoutId == oldId) newId else plan.defaultLayoutId,
            bands = plan.bands.map { band ->
                if (band.layoutId == oldId) band.copy(layoutId = newId) else band
            }
        )
    )

    @Test
    fun `正常時はライブラリのあとプランを保存し付け替えが完走する`() {
        val beforeLibrary = LayoutLibrary(listOf(savedDef("saved-a")))
        val newDef = savedDef("saved-new", "Dashboard のコピー")
        val realPlan = ProfileLayoutPlan(
            defaultLayoutId = "builtin:DASHBOARD",
            scheduleEnabled = true,
            bands = listOf(LayoutTimeBand("band-night", 1380, 360, "builtin:DASHBOARD"))
        )
        val pseudoPlan = ProfileLayoutPlan(defaultLayoutId = "builtin:DASHBOARD")
        val store = FakeStore(beforeLibrary, mapOf(
            SettingsProfile.REAL_SCREENSAVER to realPlan,
            SettingsProfile.PSEUDO_SCREENSAVER to pseudoPlan
        ))

        val ok = store.run(
            afterLibrary = beforeLibrary.add(newDef),
            rewrites = listOf(
                planRewrite(SettingsProfile.REAL_SCREENSAVER, realPlan, "builtin:DASHBOARD", newDef.id),
                planRewrite(SettingsProfile.PSEUDO_SCREENSAVER, pseudoPlan, "builtin:DASHBOARD", newDef.id)
            )
        )

        assertTrue(ok)
        assertEquals(listOf("library", "plan:REAL_SCREENSAVER", "plan:PSEUDO_SCREENSAVER"), store.log)
        assertTrue(store.library.findSaved(newDef.id) != null)
        assertEquals(newDef.id, store.plans[SettingsProfile.REAL_SCREENSAVER]!!.defaultLayoutId)
        assertEquals(newDef.id, store.plans[SettingsProfile.REAL_SCREENSAVER]!!.bands.single().layoutId)
        assertEquals(newDef.id, store.plans[SettingsProfile.PSEUDO_SCREENSAVER]!!.defaultLayoutId)
    }

    @Test
    fun `ライブラリ保存が失敗したらプランを書かずにfalseを返す`() {
        val beforeLibrary = LayoutLibrary(listOf(savedDef("saved-a")))
        val newDef = savedDef("saved-new")
        val realPlan = ProfileLayoutPlan(defaultLayoutId = "builtin:DASHBOARD")
        val store = FakeStore(beforeLibrary, mapOf(
            SettingsProfile.REAL_SCREENSAVER to realPlan,
            SettingsProfile.PSEUDO_SCREENSAVER to ProfileLayoutPlan()
        ))
        store.failLibraryOnCall = 1

        val ok = store.run(
            afterLibrary = beforeLibrary.add(newDef),
            rewrites = listOf(
                planRewrite(SettingsProfile.REAL_SCREENSAVER, realPlan, "builtin:DASHBOARD", newDef.id)
            )
        )

        assertFalse("ライブラリに保存できなかったので失敗", ok)
        assertEquals(listOf("library", "library:fail"), store.log)
        assertNull(store.library.findSaved(newDef.id))
        assertEquals("builtin:DASHBOARD", store.plans[SettingsProfile.REAL_SCREENSAVER]!!.defaultLayoutId)
    }

    @Test
    fun `プラン保存の途中で失敗したら書き換えたプランとライブラリを元へ戻しfalseを返す`() {
        val beforeLibrary = LayoutLibrary(listOf(savedDef("saved-a")))
        val newDef = savedDef("saved-new")
        val realPlan = ProfileLayoutPlan(
            defaultLayoutId = "builtin:DASHBOARD",
            scheduleEnabled = true,
            bands = listOf(LayoutTimeBand("band-night", 1380, 360, "builtin:DASHBOARD"))
        )
        val pseudoPlan = ProfileLayoutPlan(defaultLayoutId = "builtin:DASHBOARD")
        val store = FakeStore(beforeLibrary, mapOf(
            SettingsProfile.REAL_SCREENSAVER to realPlan,
            SettingsProfile.PSEUDO_SCREENSAVER to pseudoPlan
        ))
        // 本番プランは書けるが、疑似プランの書き込みで失敗する。
        store.failPlanFor = SettingsProfile.PSEUDO_SCREENSAVER

        val ok = store.run(
            afterLibrary = beforeLibrary.add(newDef),
            rewrites = listOf(
                planRewrite(SettingsProfile.REAL_SCREENSAVER, realPlan, "builtin:DASHBOARD", newDef.id),
                planRewrite(SettingsProfile.PSEUDO_SCREENSAVER, pseudoPlan, "builtin:DASHBOARD", newDef.id)
            )
        )

        assertFalse("途中失敗は成功と誤認させない", ok)
        // ロールバック: 成功していた本番プランを元へ戻し、ライブラリも元へ戻す。
        assertEquals(
            listOf(
                "library",
                "plan:REAL_SCREENSAVER",
                "plan:PSEUDO_SCREENSAVER",
                "plan:PSEUDO_SCREENSAVER:fail",
                "plan:REAL_SCREENSAVER",
                "library"
            ),
            store.log
        )
        assertNull("新しく作ったレイアウトは残さない", store.library.findSaved(newDef.id))
        assertEquals(beforeLibrary, store.library)
        assertEquals("時間帯の参照は元のプリセットのまま", realPlan, store.plans[SettingsProfile.REAL_SCREENSAVER])
        assertEquals(pseudoPlan, store.plans[SettingsProfile.PSEUDO_SCREENSAVER])
    }

    @Test
    fun `時間帯やデフォルトが別の保存済みレイアウトを指す場合は触らず壊さない`() {
        val beforeLibrary = LayoutLibrary(listOf(savedDef("saved-a"), savedDef("saved-b")))
        val newDef = savedDef("saved-new")
        val realPlan = ProfileLayoutPlan(
            defaultLayoutId = "saved-a",
            scheduleEnabled = true,
            bands = listOf(
                LayoutTimeBand("band-1", 0, 360, "builtin:DASHBOARD"),
                LayoutTimeBand("band-2", 360, 720, "saved-b"),
                LayoutTimeBand("band-3", 720, 1080, "builtin:DASHBOARD")
            )
        )
        val store = FakeStore(beforeLibrary, mapOf(
            SettingsProfile.REAL_SCREENSAVER to realPlan,
            SettingsProfile.PSEUDO_SCREENSAVER to realPlan
        ))

        val ok = store.run(
            afterLibrary = beforeLibrary.add(newDef),
            rewrites = listOf(
                planRewrite(SettingsProfile.REAL_SCREENSAVER, realPlan, "builtin:DASHBOARD", newDef.id),
                planRewrite(SettingsProfile.PSEUDO_SCREENSAVER, realPlan, "builtin:DASHBOARD", newDef.id)
            )
        )

        assertTrue(ok)
        val updated = store.plans[SettingsProfile.REAL_SCREENSAVER]!!
        assertEquals("別の保存済みレイアウトを指すデフォルトは変えない", "saved-a", updated.defaultLayoutId)
        assertEquals(
            listOf(newDef.id, "saved-b", newDef.id),
            updated.bands.map { it.layoutId }
        )
        // どの参照先もライブラリに存在する（壊れていない）。
        val libraryAfter = store.library
        assertTrue(libraryAfter.find(updated.defaultLayoutId) != null)
        assertTrue(updated.bands.all { libraryAfter.find(it.layoutId) != null })
    }

    @Test
    fun `変わらないプランは書き込まずロールバックも最小限にする`() {
        val beforeLibrary = LayoutLibrary(listOf(savedDef("saved-a")))
        val newDef = savedDef("saved-new")
        val unrelated = ProfileLayoutPlan(defaultLayoutId = "saved-a")
        val store = FakeStore(beforeLibrary, mapOf(
            SettingsProfile.REAL_SCREENSAVER to unrelated,
            SettingsProfile.PSEUDO_SCREENSAVER to unrelated
        ))

        val ok = store.run(
            afterLibrary = beforeLibrary.add(newDef),
            rewrites = listOf(
                planRewrite(SettingsProfile.REAL_SCREENSAVER, unrelated, "builtin:DASHBOARD", newDef.id)
            )
        )
        assertTrue(ok)
        assertEquals(listOf("library"), store.log)
        assertEquals("saved-a", store.plans[SettingsProfile.REAL_SCREENSAVER]!!.defaultLayoutId)
    }

    @Test
    fun `ロールバックの書き込みも失敗してもライブラリの復旧は続けfalseを返す`() {
        val beforeLibrary = LayoutLibrary(listOf(savedDef("saved-a")))
        val newDef = savedDef("saved-new")
        val realPlan = ProfileLayoutPlan(defaultLayoutId = "builtin:DASHBOARD")
        val pseudoPlan = ProfileLayoutPlan(defaultLayoutId = "builtin:DASHBOARD")
        val store = FakeStore(beforeLibrary, mapOf(
            SettingsProfile.REAL_SCREENSAVER to realPlan,
            SettingsProfile.PSEUDO_SCREENSAVER to pseudoPlan
        ))
        // 1回目のプラン書き込みは成功、2回目で失敗、その後のロールバック書き込みも失敗する最悪ケース。
        store.failPlanFor = SettingsProfile.PSEUDO_SCREENSAVER
        store.failAllPlanWritesAfter = 1

        val ok = store.run(
            afterLibrary = beforeLibrary.add(newDef),
            rewrites = listOf(
                planRewrite(SettingsProfile.REAL_SCREENSAVER, realPlan, "builtin:DASHBOARD", newDef.id),
                planRewrite(SettingsProfile.PSEUDO_SCREENSAVER, pseudoPlan, "builtin:DASHBOARD", newDef.id)
            )
        )

        assertFalse(ok)
        // それでもライブラリへの復旧書き込みは試み、新しいレイアウトは残さない。
        assertEquals("library", store.log.last())
        assertEquals(beforeLibrary, store.library)
    }
}
