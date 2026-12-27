package com.notes.notes.ui

import com.notes.notes.core.AppLanguage
import com.notes.notes.core.NotesUiState
import com.notes.notes.core.SessionState
import com.notes.notes.data.FileHit
import com.notes.notes.data.NotesBackendService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class FileResults(
    val files: List<FileHit> = emptyList(),
    val next: String = "",
    val loading: Boolean = false,
    val error: String = "",
)

internal data class LibraryPanel(
    val searching: Boolean,
    val query: String = "",
    val active: FileResults = FileResults(),
    val trash: FileResults = FileResults(),
    val busy: Boolean = false,
    val notice: String = "",
)

// ViewModel-owned, main dispatcher only. Each query owns both groups and their page cursors.
internal class FileLibrary(
    private val scope: CoroutineScope,
    private val service: NotesBackendService,
    private val state: () -> NotesUiState,
    private val message: (Throwable) -> String,
    private val success: (String) -> Unit,
    private val locate: suspend (Long, Long, SessionState) -> Boolean,
    private val refresh: () -> Unit,
) {
    private val current = MutableStateFlow<LibraryPanel?>(null)
    val panel = current.asStateFlow()
    private var generation = 0L
    private var activeJob: Job? = null
    private var trashJob: Job? = null

    private fun cancelSearch() {
        generation++
        activeJob?.cancel()
        trashJob?.cancel()
    }

    fun reset() {
        cancelSearch()
        current.value = null
    }

    fun dismiss() {
        if (current.value?.busy != true) reset()
    }

    fun open(searching: Boolean) {
        if (state().session.isLoggedIn && current.value == null) start(searching, "")
    }

    fun search(query: String) {
        val previous = current.value ?: return
        if (previous.searching && !previous.busy && query.length <= 100 && previous.query != query) {
            start(true, query)
        }
    }

    private fun start(searching: Boolean, query: String, notice: String = "") {
        cancelSearch()
        current.value = LibraryPanel(searching, query, notice = notice)
        if (searching && query.isBlank()) return
        if (searching) load(trash = false)
        load(trash = true)
    }

    private fun setGroup(trash: Boolean, group: FileResults) {
        val p = current.value ?: return
        current.value = if (trash) p.copy(trash = group) else p.copy(active = group)
    }

    fun load(trash: Boolean) {
        val p = current.value ?: return
        val before = if (trash) p.trash else p.active
        if (before.loading || p.busy || (p.searching && p.query.isBlank())) return
        val request = generation
        val session = state().session
        setGroup(trash, before.copy(loading = true, error = ""))
        val job = scope.launch {
            try {
                if (p.searching && before.files.isEmpty()) delay(260)
                val page = service.searchFiles(session.accessToken, state().settings.language,
                    trash, p.query.trim(), before.next)
                if (request != generation || state().session != session) return@launch
                val latest = current.value ?: return@launch
                val rows = if (trash) latest.trash.files else latest.active.files
                setGroup(trash, FileResults((rows + page.items).distinctBy { it.id }, page.next))
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                if (request == generation && state().session == session) {
                    val latest = current.value ?: return@launch
                    val group = if (trash) latest.trash else latest.active
                    setGroup(trash, group.copy(loading = false, error = message(failure)))
                }
            }
        }
        if (trash) trashJob = job else activeJob = job
    }

    fun openFile(item: FileHit) = act(item, purge = false)

    fun purge(item: FileHit) = act(item, purge = true)

    private fun act(item: FileHit, purge: Boolean) {
        val p = current.value ?: return
        if (p.busy || (purge && item.parentId != null)) return
        val fromTrash = item.parentId == null
        if (item !in (if (fromTrash) p.trash else p.active).files) return
        val session = state().session
        val lang = state().settings.language
        val zh = lang == AppLanguage.ZH_CN
        val epoch = generation
        fun valid() = epoch == generation && state().session == session
        current.value = p.copy(busy = true, notice = "")
        scope.launch {
            var restored = false
            try {
                if (purge) {
                    service.purge(session.accessToken, item, lang)
                    if (!valid()) return@launch
                    val latest = current.value ?: return@launch
                    val rows = latest.trash.files.filterNot { it.id == item.id }
                    current.value = latest.copy(busy = false, trash = latest.trash.copy(files = rows))
                    if (rows.isEmpty() && latest.trash.next.isNotEmpty()) load(true)
                    success(if (zh) "已彻底删除" else "Permanently deleted")
                    return@launch
                }
                val parent = item.parentId ?: run {
                    val file = service.restore(session.accessToken, item, lang)
                    if (!valid()) return@launch
                    restored = true
                    success(if (zh) "已恢复「${file.name}」" else "Restored “${file.name}”")
                    file.parentId
                }
                val found = locate(parent, item.id, session)
                if (!valid()) return@launch
                if (found) reset() else {
                    if (restored) refresh()
                    start(p.searching, p.query, if (zh) "文件位置已变更，请重新搜索。" else "File location changed. Search again.")
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                if (!valid()) return@launch
                if (restored) refresh()
                val error = when {
                    !restored -> message(failure)
                    zh -> "文件已恢复，但定位失败。请重新搜索。"
                    else -> "File restored. Search again to locate it."
                }
                start(p.searching, p.query, error)
            }
        }
    }
}
