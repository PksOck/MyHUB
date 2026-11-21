package si.jan.apphub.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import si.jan.apphub.ui.theme.IbmPlexMonoFontFamily
import si.jan.apphub.ui.theme.LocalMyHubPalette

@Composable
fun JsonSyncDialog(
    initialSyncUrl: String,
    currentJson: String,
    isSyncing: Boolean,
    onSyncFromUrl: (String) -> Unit,
    onImportJson: (String) -> Boolean,
    onResetStarter: () -> Unit,
    onCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMyHubPalette.current
    val context = LocalContext.current
    var syncUrl by remember { mutableStateOf(initialSyncUrl) }
    var jsonText by remember { mutableStateOf(currentJson) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.ink,
        textContentColor = palette.ink,
        title = {
            Text(
                text = "JSON konfiguracija",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Sinhroniziraj seznam z URL-ja (TrueNAS / PC / Web):",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted
                )

                OutlinedTextField(
                    value = syncUrl,
                    onValueChange = { syncUrl = it },
                    label = { Text("JSON URL") },
                    placeholder = { Text("http://truenas:8080/myhub.json") },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = IbmPlexMonoFontFamily),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { onSyncFromUrl(syncUrl) },
                    enabled = !isSyncing && syncUrl.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isSyncing) "Sinhroniziram..." else "Prenesi iz URL-ja")
                }

                HorizontalDivider(color = palette.border)

                Text(
                    text = "Ročni uvoz / izvoz JSON:",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted
                )

                OutlinedTextField(
                    value = jsonText,
                    onValueChange = { jsonText = it },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = IbmPlexMonoFontFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 220.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("MyHub JSON", jsonText))
                            onCopied()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Kopiraj")
                    }
                    Button(
                        onClick = {
                            if (onImportJson(jsonText)) {
                                onDismiss()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Uvozi")
                    }
                }

                TextButton(
                    onClick = {
                        onResetStarter()
                        onDismiss()
                    }
                ) {
                    Text("Obnovi osnovno predlogo")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Zapri")
            }
        }
    )
}
