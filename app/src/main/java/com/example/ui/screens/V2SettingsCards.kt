package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.RepairStage
import com.example.util.Labels
import com.example.util.V2Prefs

/** Per-stage WhatsApp message templates and the "ask to message the customer on every status change" switch. */
@Composable
fun WhatsAppTemplatesCard() {
    val context = LocalContext.current
    var autoPrompt by remember { mutableStateOf(V2Prefs.waAutoPrompt(context)) }
    var editing by remember { mutableStateOf<RepairStage?>(null) }
    var version by remember { mutableStateOf(0) }

    StoreCard {
        Text(
            text = stringResource(R.string.v2_wa_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.v2_wa_auto),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Switch(checked = autoPrompt, onCheckedChange = {
                autoPrompt = it
                V2Prefs.setWaAutoPrompt(context, it)
            })
        }
        Text(
            text = stringResource(R.string.v2_wa_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        // version is read so the "customised" marks refresh after saving
        val refresh = version
        RepairStage.values().forEach { stage ->
            val custom = V2Prefs.waTemplate(context, stage).isNotBlank()
            OutlinedButton(
                onClick = { editing = stage },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(Labels.stageRes(stage)) +
                        if (custom && refresh >= 0) "  ✓" else "",
                    maxLines = 1
                )
            }
        }
    }

    val stage = editing
    if (stage != null) {
        var text by remember(stage) { mutableStateOf(V2Prefs.waTemplate(context, stage)) }
        val sample = stringResource(R.string.v2_wa_sample)
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(stringResource(Labels.stageRes(stage))) },
            text = {
                androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.v2_wa_placeholders),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text(stringResource(R.string.v2_wa_blank_default)) },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = { text = sample }) { Text(stringResource(R.string.v2_wa_insert_sample)) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    V2Prefs.setWaTemplate(context, stage, text.trim())
                    version++
                    editing = null
                }) { Text(stringResource(R.string.v2_save)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    V2Prefs.setWaTemplate(context, stage, "")
                    version++
                    editing = null
                }) { Text(stringResource(R.string.v2_wa_restore)) }
            }
        )
    }
}

/** Owner PIN required to give discounts. */
@Composable
fun DiscountPinCard() {
    val context = LocalContext.current
    var hasPin by remember { mutableStateOf(V2Prefs.hasPin(context)) }
    var pin by remember { mutableStateOf("") }

    StoreCard {
        Text(
            text = stringResource(R.string.v2_pin_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(if (hasPin) R.string.v2_pin_status_on else R.string.v2_pin_status_off),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8) },
            label = { Text(stringResource(R.string.v2_pin_new)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = pin.length >= 4,
                onClick = {
                    V2Prefs.setPin(context, pin)
                    pin = ""
                    hasPin = true
                    Toast.makeText(context, context.getString(R.string.v2_pin_saved), Toast.LENGTH_SHORT).show()
                }
            ) { Text(stringResource(R.string.v2_save)) }
            if (hasPin) {
                OutlinedButton(onClick = {
                    V2Prefs.setPin(context, "")
                    hasPin = false
                    Toast.makeText(context, context.getString(R.string.v2_pin_removed), Toast.LENGTH_SHORT).show()
                }) { Text(stringResource(R.string.v2_pin_remove)) }
            }
        }
    }
}
