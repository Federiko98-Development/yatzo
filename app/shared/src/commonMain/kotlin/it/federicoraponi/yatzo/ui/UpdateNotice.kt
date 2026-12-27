package it.federicoraponi.yatzo.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.net.Updater

/** Tells that a newer version is out. Closed, it comes back only with the next one. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun UpdateNotice(version: String, updater: Updater, onClose: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val progress = updater.progress
    Surface(Modifier.fillMaxWidth().animateContentSize(), MaterialTheme.shapes.extraLargeIncreased, colors.tertiaryContainer) {
        if (progress != null) {
            Column(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp)) {
                Text(strings.downloading((progress * 100).toInt()), style = MaterialTheme.typography.titleMediumEmphasized)
                LinearWavyProgressIndicator({ progress }, Modifier.fillMaxWidth(), color = colors.tertiary)
            }
        } else {
            Row(Modifier.padding(start = 20.dp, top = 8.dp, end = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (updater.failed) strings.updateFailed else strings.newVersion(version),
                    Modifier.weight(1f).padding(end = 8.dp),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                Button(updater::install, colors = ButtonDefaults.buttonColors(colors.tertiary, colors.onTertiary)) {
                    Text(if (updater.failed) strings.tryAgain else strings.update)
                }
                IconButton(onClose) { Icon(YatzoIcons.Close, strings.closeNotice) }
            }
        }
    }
}
