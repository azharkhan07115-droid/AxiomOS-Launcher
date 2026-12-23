package com.axiomos.launcher

import com.axiomos.launcher.data.AppEntry
import com.axiomos.launcher.data.HomeItem
import com.axiomos.launcher.data.HomeLayoutState
import com.axiomos.launcher.data.LayoutEngine
import com.axiomos.launcher.system.DeviceController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AxiomLayoutTest {

    private fun fakeApps(count: Int): List<AppEntry> {
        return (1..count).map { idx ->
            AppEntry(
                packageName = "com.example.app$idx",
                activityName = "MainActivity",
                label = "App $idx",
                category = "Utilities",
            )
        }
    }

    private fun allPlacedKeys(state: HomeLayoutState): List<String> {
        val out = mutableListOf<String>()
        out.addAll(state.dockKeys)
        state.pages.flatten().forEach { item ->
            when (item) {
                is HomeItem.AppSlot -> out.add(item.appKey)
                is HomeItem.FolderSlot -> out.addAll(item.folder.appKeys)
            }
        }
        return out
    }

    @Test
    fun paginatesAll65AppsWithZeroMissingOrDuplicates() {
        val apps = fakeApps(65)
        val layout = LayoutEngine.reconcile(HomeLayoutState(), apps, gridColumns = 4)

        assertEquals(4, layout.dockKeys.size)
        // 65 - 4 dock = 61 apps -> page 0 (8) + page 1 (20) + page 2 (20) + page 3 (13) = 4 pages!
        assertEquals(4, layout.pages.size)
        assertEquals(8, layout.pages[0].size)
        assertEquals(20, layout.pages[1].size)
        assertEquals(20, layout.pages[2].size)
        assertEquals(13, layout.pages[3].size)

        val placed = allPlacedKeys(layout)
        assertEquals(65, placed.size)
        assertEquals(65, placed.toSet().size)
    }

    @Test
    fun prunesUninstalledAppsAndPlacesNewOnes() {
        val initial = fakeApps(16)
        val l1 = LayoutEngine.reconcile(HomeLayoutState(), initial, gridColumns = 4)

        val modified = initial.drop(3) + fakeApps(2).map {
            it.copy(packageName = "com.new.${it.packageName}", label = "New ${it.label}")
        }
        val l2 = LayoutEngine.reconcile(l1, modified, gridColumns = 4)
        val placed = allPlacedKeys(l2).toSet()
        assertEquals(modified.map { it.key }.toSet(), placed)
    }

    @Test
    fun folderCreateAddRenameRemoveAndDissolveWork() {
        val apps = fakeApps(10)
        var layout = LayoutEngine.reconcile(HomeLayoutState(), apps, gridColumns = 4)

        val app1 = (layout.pages[0][0] as HomeItem.AppSlot).appKey
        val app2 = (layout.pages[0][1] as HomeItem.AppSlot).appKey

        layout = LayoutEngine.createFolderFromApp(layout, pageIndex = 0, itemIndex = 0, title = "Social")
        val folderSlot = layout.pages[0][0] as HomeItem.FolderSlot
        assertEquals("Social", folderSlot.folder.title)
        assertEquals(listOf(app1), folderSlot.folder.appKeys)

        layout = LayoutEngine.addAppToFolder(layout, app2, folderSlot.folder.id)
        val updatedFolder = (layout.pages[0][0] as HomeItem.FolderSlot).folder
        assertEquals(listOf(app1, app2), updatedFolder.appKeys)

        layout = LayoutEngine.renameFolder(layout, updatedFolder.id, "Chats")
        assertEquals("Chats", (layout.pages[0][0] as HomeItem.FolderSlot).folder.title)

        layout = LayoutEngine.removeAppFromFolder(layout, updatedFolder.id, app2, gridColumns = 4)
        assertEquals(listOf(app1), (layout.pages[0][0] as HomeItem.FolderSlot).folder.appKeys)

        layout = LayoutEngine.dissolveFolder(layout, updatedFolder.id)
        assertTrue(layout.pages[0].none { it is HomeItem.FolderSlot })
        assertEquals(10, allPlacedKeys(layout).toSet().size)
    }

    @Test
    fun moveItemAndDockPinningPreserveAllApps() {
        val apps = fakeApps(14)
        var layout = LayoutEngine.reconcile(HomeLayoutState(), apps, gridColumns = 4)
        val firstKey = (layout.pages[0][0] as HomeItem.AppSlot).appKey
        val secondKey = (layout.pages[0][1] as HomeItem.AppSlot).appKey

        layout = LayoutEngine.moveItem(layout, pageIndex = 0, itemIndex = 0, delta = +1)
        assertEquals(secondKey, (layout.pages[0][0] as HomeItem.AppSlot).appKey)
        assertEquals(firstKey, (layout.pages[0][1] as HomeItem.AppSlot).appKey)

        layout = LayoutEngine.pinToDock(layout, firstKey)
        assertTrue(firstKey in layout.dockKeys)
        assertEquals(4, layout.dockKeys.size)
        assertEquals(14, allPlacedKeys(layout).toSet().size)

        layout = LayoutEngine.unpinFromDock(layout, firstKey, gridColumns = 4)
        assertFalse(firstKey in layout.dockKeys)
        assertEquals(3, layout.dockKeys.size)
        assertEquals(14, allPlacedKeys(layout).toSet().size)
    }

    @Test
    fun lowRamTierThresholdDetects4GbDevices() {
        val gb4 = 4_000_000_000L
        val gb4_5 = 4_831_838_208L
        val gb8 = 8_000_000_000L
        assertTrue(DeviceController.isLowRamTier(gb4, systemLowRamFlag = false))
        assertTrue(DeviceController.isLowRamTier(gb4_5, systemLowRamFlag = false))
        assertTrue(DeviceController.isLowRamTier(gb8, systemLowRamFlag = true))
        assertFalse(DeviceController.isLowRamTier(gb8, systemLowRamFlag = false))
    }
}
