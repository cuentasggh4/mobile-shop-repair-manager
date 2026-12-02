package com.example.ui.screens

import android.content.Context
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.OutlinedTextField
import com.example.R
import com.example.util.V2Prefs

/**
 * Asks for the owner's PIN before a discount that is bigger than the one already applied.
 * Does nothing when no PIN has been set in Settings.
 */
class DiscountGate(private val context: Context) {
    var pending by mutableStateOf<(() -> Unit)?>(null)

    fun require(discount: Double, previousDiscount: Double, action: () -> Unit) {
        if (discount > previousDiscount + 0.0001 && V2Prefs.hasPin(context)) {
            pending = action
        } else {
            action()
        }
    }
}

@Composable
fun rememberDiscountGate(): DiscountGate {
    val context = LocalContext.current
    val gate = remember { DiscountGate(context) }
    val action = gate.pending
    if (action != null) {
        var pin by remember { mutableStateOf("") }
        var wrong by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { gate.pending = null },
            title = { Text(stringResource(R.string.v2_pin_required)) },
            text = {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8); wrong = false },
                    label = { Text(stringResource(R.string.v2_pin_label)) },
                    singleLine = true,
                    isError = wrong,
                    supportingText = if (wrong) ({ Text(stringResource(R.string.v2_pin_wrong)) }) else null,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (V2Prefs.checkPin(context, pin)) {
                        gate.pending = null
                        action()
                    } else {
                        wrong = true
                    }
                }) { Text(stringResource(R.string.v2_pin_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { gate.pending = null }) { Text(stringResource(R.string.v2_cancel)) }
            }
        )
    }
    return gate
}
