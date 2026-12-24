package io.github.djvutopdf.ui

import io.github.djvutopdf.AppDirs
import io.github.djvutopdf.DebugLog
import io.github.djvutopdf.Prefs
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogParent
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.openDirectoryPicker
import io.github.vinceglb.filekit.dialogs.openFilePicker
import io.github.vinceglb.filekit.dialogs.openFileSaver
import java.awt.EventQueue
import java.awt.Window
import java.io.File

/** Auswahl-Dialoge des Betriebssystems (Windows: Explorer-Dialog, Linux: Dialog des Desktops über xdg-desktop-portal). */
interface Pickers {
    suspend fun documents(): List<File>
    suspend fun markdown(): File?
    suspend fun folder(title: String, start: File?): File?
    suspend fun saveText(suggestedName: String): File?
}

class NativePickers(private val window: Window) : Pickers {
    private fun settings(title: String?) = FileKitDialogSettings(title = title, parent = FileKitDialogParent.awt(window))

    /** Zuletzt benutzter Ordner – der Dialog öffnet sich dort wieder. */
    private var lastDir: File?
        get() = Prefs.string("last_dir")?.let(::File)?.takeIf { it.isDirectory }
        set(v) = Prefs.put("last_dir", v?.path)

    private suspend fun <T> guarded(fallback: T, block: suspend () -> T): T = try { block() } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        DebugLog.error("File dialog failed", e)
        fallback
    } finally { refocus() }

    /** Unter Linux kommt der Tastaturfokus nach dem Dialog nicht von selbst zurück; Tastenkürzel blieben sonst ohne Wirkung. */
    private fun refocus() {
        if (AppDirs.isWindows) return
        EventQueue.invokeLater {
            window.toFront()
            (window.mostRecentFocusOwner ?: window).requestFocus()
        }
    }

    override suspend fun documents(): List<File> = guarded(emptyList()) {
        FileKit.openFilePicker(FileKitType.File("djvu", "djv"), FileKitMode.Multiple(), lastDir?.let(::PlatformFile), settings(tr("input_files")))
            ?.map { it.file }.orEmpty().also { list -> list.firstOrNull()?.let { lastDir = it.parentFile } }
    }

    override suspend fun markdown(): File? = guarded(null) {
        FileKit.openFilePicker(FileKitType.File("md", "markdown", "txt"), FileKitMode.Single, lastDir?.let(::PlatformFile), settings(tr("md_title")))?.file
    }

    override suspend fun folder(title: String, start: File?): File? = guarded(null) {
        FileKit.openDirectoryPicker((start?.takeIf { it.isDirectory } ?: lastDir)?.let(::PlatformFile), settings(title))?.file
    }

    override suspend fun saveText(suggestedName: String): File? = guarded(null) {
        FileKit.openFileSaver(suggestedName.removeSuffix(".txt"), defaultExtension = "txt", dialogSettings = settings(tr("logs_export")))?.file
    }

    companion object {
        fun init() = FileKit.init("djvu-to-pdf", AppDirs.config, AppDirs.temp)
    }
}
