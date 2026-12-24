package io.github.djvutopdf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import io.github.djvutopdf.ui.AppTheme
import io.github.djvutopdf.ui.LanguageScreen
import io.github.djvutopdf.ui.MainScreen
import io.github.djvutopdf.ui.Overlay
import io.github.djvutopdf.ui.Pickers
import io.github.djvutopdf.ui.WindowLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/*
 * Rendert die Oberfläche in typischen Zuständen als PNG – ohne Fenster, direkt aus dem Programmcode.
 * Alle Bilder für die README haben dieselbe Größe (1680 × 1140 px). Die Dateinamen sind frei erfunden.
 *
 *     ./gradlew screenshots
 */

private const val W = 1120
private const val H = 760
private const val SCALE = 1.5f

private object NoPickers : Pickers {
    override suspend fun documents(): List<File> = emptyList()
    override suspend fun markdown(): File? = null
    override suspend fun folder(title: String, start: File?): File? = null
    override suspend fun saveText(suggestedName: String): File? = null
}

private fun shoot(target: File, dark: Boolean = false, w: Int = W, h: Int = H, content: @Composable () -> Unit) {
    val scene = ImageComposeScene((w * SCALE).toInt(), (h * SCALE).toInt(), Density(SCALE), coroutineContext = Dispatchers.Unconfined) {
        AppTheme(dark) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() } }
    }
    try {
        var t = 0L
        fun frame() = scene.render(t).also { t += 50_000_000L }
        repeat(30) { frame().close(); Thread.sleep(4) }
        target.parentFile.mkdirs()
        frame().use { target.writeBytes(it.encodeToData(EncodedImageFormat.PNG)!!.bytes) }
    } finally {
        scene.close()
    }
}

private val converter = Converter(CoroutineScope(Dispatchers.Default.limitedParallelism(1)))

private fun main(target: File, dark: Boolean = false, overlay: Overlay = Overlay.NONE, w: Int = W, h: Int = H) =
    shoot(target, dark, w, h) { MainScreen(converter, NoPickers, WindowLink(), if (dark) ThemeMode.DARK else ThemeMode.LIGHT, {}, {}, {}, startWith = overlay) }

private val names = mapOf(
    "en" to listOf("Herbarium 1912", "World atlas", "Sea charts", "Old maps of the Alps", "Botany vol. 3", "Star catalogue"),
    "de" to listOf("Herbarium 1912", "Weltatlas", "Seekarten", "Alte Alpenkarten", "Botanik Band 3", "Sternkatalog"),
    "fr" to listOf("Herbier 1912", "Atlas du monde", "Cartes marines", "Anciennes cartes des Alpes", "Botanique tome 3", "Catalogue d’étoiles"),
    "ru" to listOf("Гербарий 1912", "Атлас мира", "Морские карты", "Старые карты Альп", "Ботаника, том 3", "Звёздный каталог"),
    "zh" to listOf("植物标本 1912", "世界地图集", "海图", "阿尔卑斯山老地图", "植物学 第三卷", "星表"),
    "hi" to listOf("वनस्पति संग्रह 1912", "विश्व एटलस", "समुद्री नक्शे", "आल्प्स के पुराने नक्शे", "वनस्पति विज्ञान खंड 3", "तारा सूची"),
    "ar" to listOf("معشبة 1912", "أطلس العالم", "خرائط بحرية", "خرائط الألب القديمة", "علم النبات 3", "فهرس النجوم"),
)

fun main() {
    TestSupport.init("en")
    val folder = File("/home/user/Documents/Scans")
    val readme = listOf("en", "fr", "de", "ru", "zh", "hi")
    val only = System.getenv("LANGS")?.split(',')
    val mb = 1024L * 1024
    for (code in AppLanguage.codes.filter { only == null || it in only }) {
        TestSupport.init(code)
        val dir = if (code in readme) File("docs/images/$code") else File("build/screens/$code")
        val check = File("build/screens/$code")
        val list = names[code] ?: names.getValue("en")
        shoot(File(dir, "1_language.png")) { LanguageScreen({}, {}) }
        main(File(check, "empty.png"))
        main(File(check, "narrow_empty.png"), w = 480, h = 700)

        val sizes = listOf(48 * mb + 600_000, 127 * mb, 21 * mb + 700_000, 9 * mb + 300_000, 64 * mb, 3 * mb + 400_000)
        val items = list.mapIndexed { i, n -> InputItem(File(if (i < 4) folder else File("/home/user/Documents/Books"), "$n.djvu"), sizes[i]) }
        fun done(i: Int, pages: Int, bytes: Long, damaged: List<Int> = emptyList(), missing: List<String> = emptyList()) =
            items[i].id to ItemResult(ItemStatus.DONE, output = File(items[i].file.parentFile, list[i] + ".pdf"), pages = pages, bytes = bytes, damaged = damaged, missing = missing)
        InputRepository.add(items)
        SettingsStore.update { it.copy(includeSubfolders = true) }
        main(File(dir, "2_start.png"))

        val now = System.currentTimeMillis()
        val first = done(0, 312, 57 * mb + 200_000)
        JobState.setResults(mapOf(first, items[1].id to ItemResult(ItemStatus.CONVERTING), items[2].id to ItemResult(ItemStatus.CONVERTING)) + items.drop(3).associate { it.id to ItemResult(ItemStatus.PENDING) })
        val running = Progress(
            true, Phase.RUNNING, 0.47f, now - 83_000, 83_000, 94_000, now, 6,
            linkedMapOf(items[1].id to FileProgress(171, 264, 0.65f), items[2].id to FileProgress(38, 96, 0.4f)), 1, 0
        )
        JobState.progress.value = running
        main(File(dir, "3_running.png"))
        main(File(check, "narrow_running.png"), w = 480, h = 760)
        main(File(check, "exit.png"), overlay = Overlay.EXIT)

        JobState.progress.value = Progress(false, Phase.DONE, 1f, now, 177_000, 0, now, 6, okCount = 5, failCount = 1)
        JobState.setResults(mapOf(
            done(1, 264, 139 * mb), done(2, 96, 22 * mb, damaged = listOf(17, 41, 42)), items[3].id to ItemResult(ItemStatus.FAILED, message = Txt.get("err_format")),
            done(4, 418, 71 * mb, damaged = listOf(7), missing = listOf("p0007.djvu")), done(5, 88, 4 * mb)
        ))
        main(File(dir, "4_finished.png"), dark = true)
        main(File(check, "finished_light.png"))
        main(File(check, "narrow_finished.png"), w = 480, h = 1100)
        SettingsStore.update { it.copy(outDir = File("/home/user/Documents/PDF")) }
        main(File(dir, "5_settings.png"), overlay = Overlay.SETTINGS)

        JobState.progress.value = Progress()
        JobState.clearResults()
        main(File(dir, "6_help.png"), overlay = Overlay.HELP)
        main(File(check, "help_all.png"), overlay = Overlay.HELP, h = 1700)
        main(File(check, "settings_all.png"), overlay = Overlay.SETTINGS, dark = true, h = 1300)
        for (o in listOf(Overlay.ABOUT, Overlay.LOGS, Overlay.MARKDOWN, Overlay.RESET)) main(File(check, "${o.name.lowercase()}.png"), overlay = o)
        SettingsStore.update { it.copy(outDir = null) }
        converter.access = AccessProblem(items.take(2), listOf(folder), false, false)
        main(File(check, "access.png"))
        converter.access = AccessProblem(items.take(2), listOf(File("/media/user/USB")), true, false)
        main(File(check, "access_output.png"))
        converter.access = null
        converter.askAgain = true
        main(File(check, "again.png"))
        converter.askAgain = false
        val store = File.createTempFile("job", ".log")
        JobJournal.init(store)
        JobJournal.begin(items.map { it.id })
        JobJournal.done(items[0].id, first.second)
        JobJournal.init(store)
        JobJournal.recover()
        main(File(check, "resume.png"))
        JobJournal.clear()
        store.delete()
        println("$code ok")
    }
    kotlin.system.exitProcess(0)
}
