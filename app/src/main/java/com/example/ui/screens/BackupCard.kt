package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.util.BackupFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Export / import of the whole shop data as a file (to move it between installs or keep a copy). */
@Composable
fun BackupCard() {
    val context = LocalContext.current
    var pendingImport by remember { mutableStateOf<android.net.Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            val r = BackupFile.export(context, uri)
            Toast.makeText(
                context,
                if (r.isSuccess) context.getString(R.string.bk_export_ok) else context.getString(R.string.bk_error, r.exceptionOrNull()?.message ?: ""),
                Toast.LENGTH_LONG
            ).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) pendingImport = uri }

    StoreCard {
        Text(
            text = stringResource(R.string.bk_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.bk_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    exportLauncher.launch("respaldo_taller_$stamp.zip")
                },
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.bk_export), maxLines = 2) }
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.bk_import), maxLines = 2) }
        }
    }

    pendingImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.bk_import_confirm_title)) },
            text = { Text(stringResource(R.string.bk_import_confirm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    val r = BackupFile.import(context, uri)
                    if (r.isSuccess) {
                        Toast.makeText(context, context.getString(R.string.bk_import_ok), Toast.LENGTH_LONG).show()
                        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
                        if (launch != null) {
                            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            context.startActivity(launch)
                        }
                        android.os.Process.killProcess(android.os.Process.myPid())
                    } else {
                        Toast.makeText(
                            context,
                            context.getString(R.string.bk_error, r.exceptionOrNull()?.message ?: ""),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }) { Text(stringResource(R.string.bk_import_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) { Text(stringResource(R.string.bk_cancel)) }
            }
        )
    }
}
