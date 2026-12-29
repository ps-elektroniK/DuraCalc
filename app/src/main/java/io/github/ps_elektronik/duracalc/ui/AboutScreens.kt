package io.github.ps_elektronik.duracalc.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import io.github.ps_elektronik.duracalc.AppState
import io.github.ps_elektronik.duracalc.BuildConfig
import io.github.ps_elektronik.duracalc.R
import io.github.ps_elektronik.duracalc.Screen

private const val SOURCE = "https://github.com/ps-elektroniK/DuraCalc"

/** Hands the address to the browser; the app itself has no internet access. */
private fun openInBrowser(context: Context, address: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, address, Toast.LENGTH_LONG).show()
    }
}

@Composable
fun ColumnScope.AboutScreen(state: AppState) = Body {
    val context = LocalContext.current
    Label(stringResource(R.string.slogan), size = 20, weight = FontWeight.SemiBold)
    Note(stringResource(R.string.about_text) + "\n\n" + stringResource(R.string.version, BuildConfig.VERSION_NAME))
    Heading(stringResource(R.string.privacy))
    Note(stringResource(R.string.privacy_text))
    Heading(stringResource(R.string.work_note))
    Note(stringResource(R.string.work_note_text))
    Heading(stringResource(R.string.made_by))
    Note(stringResource(R.string.made_by_text))
    Heading(stringResource(R.string.contribute))
    Note(stringResource(R.string.contribute_text))
    ActionButton(stringResource(R.string.source_code)) { openInBrowser(context, SOURCE) }
    ActionButton(stringResource(R.string.report_issue)) { openInBrowser(context, "$SOURCE/issues") }
    Heading(stringResource(R.string.license))
    Note(stringResource(R.string.license_text))
    ActionButton(stringResource(R.string.show_license)) { state.open(Screen.LICENSE) }
    ActionButton(stringResource(R.string.components)) { state.open(Screen.COMPONENTS) }
}

/** A bundled text, split into paragraphs. */
@Composable
private fun Document(id: Int) {
    val context = LocalContext.current
    val paragraphs = remember(id) {
        context.resources.openRawResource(id).bufferedReader().use { it.readText() }
            .split(Regex("\\n\\s*\\n")).map { block -> block.lines().joinToString(" ") { it.trim() }.trim() }.filter { it.isNotEmpty() }
    }
    paragraphs.forEach { Label(it, size = 13, color = LocalPalette.current.muted) }
}

@Composable
fun ColumnScope.LicenseScreen() = Body { Document(R.raw.gpl) }

@Composable
fun ColumnScope.ComponentsScreen() = Body {
    Note(stringResource(R.string.components_text))
    Document(R.raw.apache)
}
