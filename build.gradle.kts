import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.4.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
}

val appVersion: String by project
version = appVersion

val composeVersion = "1.13.0"
val filekitVersion = "0.17.1"
val jnaVersion = "5.19.1"
val coroutinesVersion = "1.10.2"

dependencies {
    implementation("org.jetbrains.compose.desktop:desktop-jvm:$composeVersion")
    implementation("org.jetbrains.compose.material3:material3-desktop:$composeVersion")
    implementation("org.jetbrains.compose.material:material-icons-core-desktop:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:$coroutinesVersion")
    implementation("io.github.vinceglb:filekit-dialogs-jvm:$filekitVersion")
    implementation("net.java.dev.jna:jna:$jnaVersion")

    testImplementation(kotlin("test-junit"))
    testImplementation("org.apache.pdfbox:pdfbox:2.0.37") // liest in den Tests die fertigen PDFs
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

// ---------------------------------------------------------------------------------------------
// Umwandlungsprogramm djvu2pdf (C++, Ordner native/) je Betriebssystem. Gebaut wird unter Linux, für Windows mit MinGW-w64.
// ---------------------------------------------------------------------------------------------
val hostOs = if (System.getProperty("os.name").startsWith("Windows")) "windows" else "linux"
fun coreFile(os: String) = layout.buildDirectory.file("core/$os/" + if (os == "windows") "djvu2pdf.exe" else "djvu2pdf")
listOf("windows", "linux").forEach { os ->
    tasks.register<Exec>("core-$os") {
        inputs.dir("native")
        inputs.property("version", appVersion)
        outputs.file(coreFile(os))
        commandLine("bash", "native/build-native.sh", os, layout.buildDirectory.dir("core/$os").get().asFile.path)
    }
}
fun JavaForkOptions.useCore() = systemProperty("djvutopdf.core", coreFile(hostOs).get().asFile.path)

// Programm direkt aus dem Quellcode starten: ./gradlew run
tasks.register<JavaExec>("run") {
    dependsOn("core-$hostOs")
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("io.github.djvutopdf.MainKt")
    useCore()
}

// Version aus gradle.properties ins Programm schreiben
tasks.processResources {
    val v = appVersion
    inputs.property("version", v)
    filesMatching("version.properties") { expand("version" to v) }
}

tasks.test {
    useJUnit()
    dependsOn("core-$hostOs")
    useCore()
    maxHeapSize = "1g"
    // Eigene Ordner für Einstellungen und Zwischendateien, damit Tests nichts im Benutzerordner anlegen
    systemProperty("djvutopdf.data", layout.buildDirectory.dir("test-data").get().asFile.path)
    systemProperty("java.awt.headless", "true")
    environment("LC_ALL", "C.UTF-8") // Umlaute in Dateinamen auch auf Rechnern ohne eingestellte Sprache
}

// Bildschirmfotos für die README (docs/images/<sprache>/) und Kontrollbilder in allen 11 Sprachen (build/screens/)
tasks.register<JavaExec>("screenshots") {
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("io.github.djvutopdf.ScreenshotsKt")
    dependsOn("core-$hostOs")
    useCore()
    maxHeapSize = "700m"
    systemProperty("djvutopdf.data", layout.buildDirectory.dir("screens-data").get().asFile.path)
    environment("LC_ALL", "C.UTF-8")
    systemProperty("java.awt.headless", "true")
}

// ---------------------------------------------------------------------------------------------
// Programmdateien je Betriebssystem: Jars und entpackte native Bibliotheken nach build/dist/<os>/app
// (packaging/build_packages.sh ergänzt Laufzeit und Starter und baut daraus die Pakete)
// ---------------------------------------------------------------------------------------------
/** androidx und JetBrains liefern einige Jars mit demselben Dateinamen; die von JetBrains bekommen eine Vorsilbe. */
fun distName(f: File): String =
    if (f.path.replace('\\', '/').contains(Regex("/org\\.jetbrains\\.(compose|androidx)"))) "jb-${f.name}" else f.name

tasks.jar {
    val cp = configurations.runtimeClasspath
    inputs.files(cp)
    archiveFileName = "djvu-to-pdf.jar"
    manifest { attributes("Main-Class" to "io.github.djvutopdf.MainKt") }
    doFirst {
        // Feste Reihenfolge der Bibliotheken; die Starter müssen nur diese eine Datei kennen
        manifest.attributes("Class-Path" to cp.get().filterNot { it.name.startsWith("skiko-awt-runtime-") }.map { distName(it) }.sorted().joinToString(" "))
    }
}

data class Target(val os: String, val skiko: List<String>, val jna: String)

listOf(
    Target("windows", listOf("skiko-windows-x64.dll", "icudtl.dat"), "win32-x86-64/jnidispatch.dll"),
    Target("linux", listOf("libskiko-linux-x64.so"), "linux-x86-64/libjnidispatch.so")
).forEach { t ->
    tasks.register<Sync>("dist-${t.os}") {
        val cp = configurations.runtimeClasspath.get()
        into(layout.buildDirectory.dir("dist/${t.os}/app"))
        from(tasks.jar)
        from(tasks.named("core-${t.os}")) { filePermissions { unix("755") } }
        from(cp) {
            exclude("skiko-awt-runtime-*.jar")
            eachFile { name = distName(file) }
        }
        from({ zipTree(cp.first { it.name.startsWith("skiko-awt-runtime-") }) }) { include(t.skiko) }
        from({ zipTree(cp.first { it.name.startsWith("jna-5") }) }) {
            include("com/sun/jna/${t.jna}")
            eachFile { path = name }
            includeEmptyDirs = false
        }
        duplicatesStrategy = DuplicatesStrategy.FAIL
    }
}
