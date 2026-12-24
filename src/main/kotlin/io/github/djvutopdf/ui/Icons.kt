package io.github.djvutopdf.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Symbole der Android-App: Material Design, „markdown“ aus den GitHub Octicons. */
internal object AppIcons {
    private fun icon(name: String, path: String, size: Float = 24f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, size, size)
            .addPath(PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color.Black)).build()

    /** Pfeil zwischen „DJVU“ und „PDF“. Als Bild, weil er in manchen Windows-Schriften fehlt. */
    val Arrow by lazy { icon("arrow", "M4,11h11.2l-4.6,-4.6L12,5l7,7l-7,7l-1.4,-1.4L15.2,13H4z") }
    val Document by lazy { icon("document", "M14,2H6c-1.1,0 -1.99,0.9 -1.99,2L4,20c0,1.1 0.89,2 1.99,2H18c1.1,0 2,-0.9 2,-2V8l-6,-6zM13,9V3.5L18.5,9H13z") }
    val Convert by lazy { icon("convert", "M19,8l-4,4h3c0,3.31 -2.69,6 -6,6c-1.01,0 -1.97,-0.25 -2.8,-0.7l-1.46,1.46C8.97,19.54 10.43,20 12,20c4.42,0 8,-3.58 8,-8h3L19,8zM6,12c0,-3.31 2.69,-6 6,-6c1.01,0 1.97,0.25 2.8,0.7l1.46,-1.46C15.03,4.46 13.57,4 12,4c-4.42,0 -8,3.58 -8,8H1l4,4l4,-4H6z") }
    val Files by lazy { icon("files", "M16,1H4c-1.1,0 -2,0.9 -2,2v14h2V3h12V1zM15,5l6,6v10c0,1.1 -0.9,2 -2,2H7.99C6.89,23 6,22.1 6,21l0.01,-14c0,-1.1 0.89,-2 1.99,-2h7zM14,12h5.5L14,6.5V12z") }
    val Folder by lazy { icon("folder", "M10,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8l-2,-2z") }
    val FolderOut by lazy { icon("folderout", "M20,6h-8l-2,-2H4C2.9,4 2.01,4.9 2.01,6L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8C22,6.9 21.1,6 20,6zM20,18H4V6h5.17l2,2H20V18zM12.16,12H8v2h4.16l-1.59,1.59L11.99,17L16,13.01L11.99,9l-1.41,1.41L12.16,12z") }
    val Exit by lazy { icon("exit", "M17,7l-1.41,1.41L18.17,11H8v2h10.17l-2.58,2.58L17,17l5,-5zM4,5h8V3H4c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h8v-2H4V5z") }
    val Markdown by lazy { icon("markdown", "M14.85,3H1.15C0.52,3 0,3.52 0,4.15v7.69C0,12.48 0.52,13 1.15,13h13.69c0.64,0 1.15,-0.52 1.15,-1.15v-7.7C16,3.52 15.48,3 14.85,3zM9,11H7V8L5.5,9.92 4,8v3H2V5h2l1.5,2L7,5h2v6zM11.99,11.5L9.5,8H11V5h2v3h1.5l-2.51,3.5z", 16f) }
    val Log by lazy { icon("log", "M14,2H6c-1.1,0 -1.99,0.9 -1.99,2L4,20c0,1.1 0.89,2 1.99,2H18c1.1,0 2,-0.9 2,-2V8l-6,-6zM16,18H8v-2h8v2zM16,14H8v-2h8v2zM13,9V3.5L18.5,9H13z") }
    val Reset by lazy { icon("reset", "M12,5V1L7,6l5,5V7c3.31,0 6,2.69 6,6s-2.69,6 -6,6 -6,-2.69 -6,-6H4c0,4.42 3.58,8 8,8s8,-3.58 8,-8 -3.58,-8 -8,-8z") }
}
