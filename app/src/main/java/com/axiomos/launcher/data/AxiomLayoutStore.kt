package com.axiomos.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.layoutDataStore: DataStore<Preferences> by preferencesDataStore(name = "axiomos_layout")

/**
 * Pure Kotlin layout engine (100% unit-testable with zero Android dependencies!).
 * Manages real paginated Home Pages, persistent Folders, Dock pinning/unpinning,
 * move left/right/page, and automatic sync when apps are installed or uninstalled.
 */
object LayoutEngine {
    const val MAX_DOCK_SIZE = 4
    const val PAGE0_CAPACITY = 8  // Main Home page: 4x2 below clock + media capsule
    const val PAGE_CAPACITY = 20  // Pages 1+: full 4x5 grid

    fun capacityForPage(pageIndex: Int, gridColumns: Int): Int {
        val cols = gridColumns.coerceIn(4, 5)
        return if (pageIndex == 0) cols * 2 else cols * 5
    }

    fun pickDefaultDock(apps: List<AppEntry>): List<String> {
        val preferred = listOf("dialer", "phone", "messaging", "messages", "mms", "chrome", "browser", "camera")
        val picked = mutableListOf<AppEntry>()
        for (kw in preferred) {
            val found = apps.firstOrNull {
                !it.isBuiltInSettings && it !in picked &&
                    (it.packageName.lowercase().contains(kw) || it.label.lowercase().contains(kw))
            }
            if (found != null && picked.size < MAX_DOCK_SIZE) picked.add(found)
        }
        for (app in apps) {
            if (picked.size >= MAX_DOCK_SIZE) break
            if (app !in picked) picked.add(app)
        }
        return picked.map { it.key }.take(MAX_DOCK_SIZE)
    }

    /**
     * Reconciles a persisted layout against currently installed visible apps:
     * - Drops uninstalled or hidden app keys from dock, folders, and pages.
     * - Removes empty folders (or unwraps single-item folders on request).
     * - Removes duplicate occurrences so every app appears exactly once.
     * - Places newly installed apps into the first page with capacity, or creates new pages.
     * - Guarantees at least 1 page exists even with 0 apps.
     */
    fun reconcile(
        existing: HomeLayoutState,
        visibleApps: List<AppEntry>,
        gridColumns: Int = 4,
    ): HomeLayoutState {
        val availableKeys = visibleApps.map { it.key }.toSet()
        val placed = linkedSetOf<String>()

        // 1. Reconcile dock
        val dock = existing.dockKeys
            .filter { it in availableKeys && placed.add(it) }
            .toMutableList()
        if (dock.isEmpty() && visibleApps.isNotEmpty() && existing.pages.isEmpty()) {
            for (k in pickDefaultDock(visibleApps)) {
                if (k in availableKeys && placed.add(k)) dock.add(k)
            }
        }

        // 2. Reconcile existing pages & folders
        val pages = mutableListOf<MutableList<HomeItem>>()
        for (page in existing.pages) {
            val cleanPage = mutableListOf<HomeItem>()
            for (item in page) {
                when (item) {
                    is HomeItem.AppSlot -> {
                        if (item.appKey in availableKeys && placed.add(item.appKey)) {
                            cleanPage.add(item)
                        }
                    }
                    is HomeItem.FolderSlot -> {
                        val validKeys = item.folder.appKeys.filter { it in availableKeys && placed.add(it) }
                        if (validKeys.isNotEmpty()) {
                            cleanPage.add(HomeItem.FolderSlot(item.folder.copy(appKeys = validKeys)))
                        }
                    }
                }
            }
            if (cleanPage.isNotEmpty() || pages.isEmpty()) {
                pages.add(cleanPage)
            }
        }
        if (pages.isEmpty()) pages.add(mutableListOf())

        // 3. Place newly installed / unplaced apps across pages respecting capacity
        val unplaced = visibleApps.map { it.key }.filter { it !in placed }
        for (key in unplaced) {
            placed.add(key)
            var targetIdx = -1
            for (i in pages.indices) {
                if (pages[i].size < capacityForPage(i, gridColumns)) {
                    targetIdx = i
                    break
                }
            }
            if (targetIdx == -1) {
                pages.add(mutableListOf(HomeItem.AppSlot(key)))
            } else {
                pages[targetIdx].add(HomeItem.AppSlot(key))
            }
        }

        // Remove trailing empty pages beyond page 0
        while (pages.size > 1 && pages.last().isEmpty()) {
            pages.removeAt(pages.lastIndex)
        }

        return HomeLayoutState(
            pages = pages.map { it.toList() },
            dockKeys = dock.take(MAX_DOCK_SIZE),
        )
    }

    fun moveItem(state: HomeLayoutState, pageIndex: Int, itemIndex: Int, delta: Int): HomeLayoutState {
        val page = state.pages.getOrNull(pageIndex)?.toMutableList() ?: return state
        val newIdx = (itemIndex + delta).coerceIn(0, page.lastIndex)
        if (newIdx == itemIndex || itemIndex !in page.indices) return state
        val item = page.removeAt(itemIndex)
        page.add(newIdx, item)
        return state.copy(pages = state.pages.toMutableList().apply { set(pageIndex, page) })
    }

    fun moveItemToPage(
        state: HomeLayoutState,
        fromPage: Int,
        itemIndex: Int,
        toPage: Int,
        gridColumns: Int = 4,
    ): HomeLayoutState {
        if (fromPage == toPage || toPage < 0) return state
        val pages = state.pages.map { it.toMutableList() }.toMutableList()
        val src = pages.getOrNull(fromPage) ?: return state
        if (itemIndex !in src.indices) return state
        val item = src.removeAt(itemIndex)
        while (pages.size <= toPage) pages.add(mutableListOf())
        if (pages[toPage].size >= capacityForPage(toPage, gridColumns)) {
            pages.add(toPage + 1, mutableListOf(item))
        } else {
            pages[toPage].add(item)
        }
        // Compact empty intermediate pages beyond page 0
        val cleaned = pages.filterIndexed { idx, p -> idx == 0 || p.isNotEmpty() }
        return state.copy(pages = cleaned)
    }

    fun pinToDock(state: HomeLayoutState, appKey: String): HomeLayoutState {
        if (appKey in state.dockKeys) return state
        val dock = state.dockKeys.toMutableList()
        val evicted = if (dock.size >= MAX_DOCK_SIZE) dock.removeAt(dock.lastIndex) else null

        val pages = state.pages.map { page ->
            page.mapNotNull { item ->
                when (item) {
                    is HomeItem.AppSlot -> if (item.appKey == appKey) null else item
                    is HomeItem.FolderSlot -> {
                        val filtered = item.folder.appKeys.filter { it != appKey }
                        if (filtered.isEmpty()) null else HomeItem.FolderSlot(item.folder.copy(appKeys = filtered))
                    }
                }
            }.toMutableList()
        }.toMutableList()

        if (evicted != null) {
            if (pages.isEmpty()) pages.add(mutableListOf())
            pages.last().add(HomeItem.AppSlot(evicted))
        }
        dock.add(appKey)
        return state.copy(pages = pages.map { it.toList() }, dockKeys = dock)
    }

    fun unpinFromDock(state: HomeLayoutState, appKey: String, gridColumns: Int = 4): HomeLayoutState {
        if (appKey !in state.dockKeys) return state
        val dock = state.dockKeys.filter { it != appKey }
        val pages = state.pages.map { it.toMutableList() }.toMutableList()
        if (pages.isEmpty()) pages.add(mutableListOf())
        var target = pages.indexOfFirst { it.size < capacityForPage(pages.indexOf(it), gridColumns) }
        if (target == -1) {
            pages.add(mutableListOf(HomeItem.AppSlot(appKey)))
        } else {
            pages[target].add(HomeItem.AppSlot(appKey))
        }
        return state.copy(pages = pages.map { it.toList() }, dockKeys = dock)
    }

    fun createFolderFromApp(
        state: HomeLayoutState,
        pageIndex: Int,
        itemIndex: Int,
        title: String = "Folder",
    ): HomeLayoutState {
        val pages = state.pages.map { it.toMutableList() }.toMutableList()
        val page = pages.getOrNull(pageIndex) ?: return state
        val slot = page.getOrNull(itemIndex) as? HomeItem.AppSlot ?: return state
        val folder = FolderEntry(
            id = UUID.randomUUID().toString().take(8),
            title = title.ifBlank { "Folder" },
            appKeys = listOf(slot.appKey),
        )
        page[itemIndex] = HomeItem.FolderSlot(folder)
        return state.copy(pages = pages.map { it.toList() })
    }

    fun addAppToFolder(state: HomeLayoutState, appKey: String, folderId: String): HomeLayoutState {
        val pages = state.pages.map { page ->
            page.mapNotNull { item ->
                when (item) {
                    is HomeItem.AppSlot -> if (item.appKey == appKey) null else item
                    is HomeItem.FolderSlot -> {
                        if (item.folder.id == folderId) {
                            val nextKeys = if (appKey in item.folder.appKeys) item.folder.appKeys else item.folder.appKeys + appKey
                            HomeItem.FolderSlot(item.folder.copy(appKeys = nextKeys))
                        } else {
                            val filtered = item.folder.appKeys.filter { it != appKey }
                            if (filtered.isEmpty()) null else HomeItem.FolderSlot(item.folder.copy(appKeys = filtered))
                        }
                    }
                }
            }
        }
        return state.copy(pages = pages)
    }

    fun removeAppFromFolder(
        state: HomeLayoutState,
        folderId: String,
        appKey: String,
        gridColumns: Int = 4,
    ): HomeLayoutState {
        val pages = state.pages.map { it.toMutableList() }.toMutableList()
        var removed = false
        for (pIdx in pages.indices) {
            val page = pages[pIdx]
            for (iIdx in page.indices) {
                val item = page[iIdx]
                if (item is HomeItem.FolderSlot && item.folder.id == folderId) {
                    val next = item.folder.appKeys.filter { it != appKey }
                    if (next.size != item.folder.appKeys.size) {
                        removed = true
                        if (next.isEmpty()) page.removeAt(iIdx)
                        else page[iIdx] = HomeItem.FolderSlot(item.folder.copy(appKeys = next))
                        break
                    }
                }
            }
            if (removed) break
        }
        if (!removed) return state
        val targetPage = pages.indexOfFirst { it.size < capacityForPage(pages.indexOf(it), gridColumns) }
        if (targetPage == -1) pages.add(mutableListOf(HomeItem.AppSlot(appKey)))
        else pages[targetPage].add(HomeItem.AppSlot(appKey))
        return state.copy(pages = pages.map { it.toList() })
    }

    fun renameFolder(state: HomeLayoutState, folderId: String, newTitle: String): HomeLayoutState {
        val clean = newTitle.trim().ifBlank { "Folder" }.take(24)
        val pages = state.pages.map { page ->
            page.map { item ->
                if (item is HomeItem.FolderSlot && item.folder.id == folderId) {
                    HomeItem.FolderSlot(item.folder.copy(title = clean))
                } else item
            }
        }
        return state.copy(pages = pages)
    }

    fun dissolveFolder(state: HomeLayoutState, folderId: String): HomeLayoutState {
        val pages = state.pages.map { page ->
            val out = mutableListOf<HomeItem>()
            for (item in page) {
                if (item is HomeItem.FolderSlot && item.folder.id == folderId) {
                    item.folder.appKeys.forEach { out.add(HomeItem.AppSlot(it)) }
                } else {
                    out.add(item)
                }
            }
            out
        }
        return state.copy(pages = pages)
    }

    fun serialize(state: HomeLayoutState): String {
        val root = JSONObject()
        val dockArr = JSONArray()
        state.dockKeys.forEach { dockArr.put(it) }
        root.put("dock", dockArr)

        val pagesArr = JSONArray()
        for (page in state.pages) {
            val pArr = JSONArray()
            for (item in page) {
                val obj = JSONObject()
                when (item) {
                    is HomeItem.AppSlot -> {
                        obj.put("t", "app")
                        obj.put("k", item.appKey)
                    }
                    is HomeItem.FolderSlot -> {
                        obj.put("t", "folder")
                        obj.put("id", item.folder.id)
                        obj.put("name", item.folder.title)
                        val keysArr = JSONArray()
                        item.folder.appKeys.forEach { keysArr.put(it) }
                        obj.put("keys", keysArr)
                    }
                }
                pArr.put(obj)
            }
            pagesArr.put(pArr)
        }
        root.put("pages", pagesArr)
        return root.toString()
    }

    fun deserialize(raw: String?): HomeLayoutState {
        if (raw.isNullOrBlank()) return HomeLayoutState()
        return runCatching {
            val root = JSONObject(raw)
            val dock = mutableListOf<String>()
            val dArr = root.optJSONArray("dock")
            if (dArr != null) {
                for (i in 0 until dArr.length()) dock.add(dArr.getString(i))
            }
            val pages = mutableListOf<List<HomeItem>>()
            val pArr = root.optJSONArray("pages")
            if (pArr != null) {
                for (pi in 0 until pArr.length()) {
                    val itemsArr = pArr.getJSONArray(pi)
                    val list = mutableListOf<HomeItem>()
                    for (ii in 0 until itemsArr.length()) {
                        val obj = itemsArr.getJSONObject(ii)
                        when (obj.optString("t")) {
                            "app" -> list.add(HomeItem.AppSlot(obj.getString("k")))
                            "folder" -> {
                                val keysArr = obj.getJSONArray("keys")
                                val keys = (0 until keysArr.length()).map { keysArr.getString(it) }
                                list.add(
                                    HomeItem.FolderSlot(
                                        FolderEntry(
                                            id = obj.getString("id"),
                                            title = obj.optString("name", "Folder"),
                                            appKeys = keys,
                                        ),
                                    ),
                                )
                            }
                        }
                    }
                    pages.add(list)
                }
            }
            HomeLayoutState(pages = pages, dockKeys = dock)
        }.getOrDefault(HomeLayoutState())
    }
}

class AxiomLayoutStore(private val context: Context) {
    private val LAYOUT_JSON = stringPreferencesKey("home_layout_json")

    val layoutFlow: Flow<HomeLayoutState> = context.layoutDataStore.data.map { prefs ->
        LayoutEngine.deserialize(prefs[LAYOUT_JSON])
    }

    suspend fun save(state: HomeLayoutState) {
        context.layoutDataStore.edit { p ->
            p[LAYOUT_JSON] = LayoutEngine.serialize(state)
        }
    }

    suspend fun reset() {
        context.layoutDataStore.edit { p ->
            p.remove(LAYOUT_JSON)
        }
    }
}
