package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.repository.DonorLine
import com.example.ui.ShopViewModel
import com.example.ui.StoreViewModel

private class DonorRow(val category: String, name: String = "", qty: String = "1", price: String = "") {
    var name by mutableStateOf(name)
    var qty by mutableStateOf(qty)
    var price by mutableStateOf(price)
}

/**
 * Buy-back and teardown: register a donor device (or a broken screen bought for glass replacement),
 * list the parts recovered and add them to stock with the purchase price spread over them.
 */
@Composable
fun DonorScreen(
    viewModel: ShopViewModel,
    store: StoreViewModel = viewModel()
) {
    val profile by viewModel.shopProfile.collectAsStateWithLifecycle()
    val currency = profile.currencySymbol.ifBlank { "$" }
    var device by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    val rows = remember { mutableStateListOf<DonorRow>() }

    StoreMessageEffect(store)

    val suggestions = listOf(
        stringResource(R.string.v2_donor_screen) to "Screen",
        stringResource(R.string.v2_donor_battery) to "Battery",
        stringResource(R.string.v2_donor_rear_cam) to "Camera",
        stringResource(R.string.v2_donor_front_cam) to "Camera",
        stringResource(R.string.v2_donor_charge_flex) to "Charging Port",
        stringResource(R.string.v2_donor_back_cover) to "Housing",
        stringResource(R.string.v2_donor_board) to "Other"
    )

    val purchase = parseDecimal(price) ?: 0.0
    val weights = rows.map { (parseDecimal(it.price) ?: 0.0) * (it.qty.toIntOrNull() ?: 0) }
    val totalWeight = weights.sum()
    val totalUnits = rows.sumOf { it.qty.toIntOrNull() ?: 0 }

    StoreScaffold(
        title = stringResource(R.string.v2_donor_title),
        subtitle = stringResource(R.string.v2_donor_subtitle),
        onBack = { viewModel.navigateBack() }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StoreField(
                value = device,
                onValueChange = { device = it },
                label = stringResource(R.string.v2_donor_device)
            )
            StoreField(
                value = price,
                onValueChange = { price = sanitizeDecimal(it) },
                label = stringResource(R.string.v2_donor_price, currency),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            Text(
                text = stringResource(R.string.v2_donor_parts),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestions.forEach { (label, category) ->
                    AssistChip(onClick = { rows.add(DonorRow(category, name = label)) }, label = { Text(label, maxLines = 1) })
                }
            }

            rows.forEachIndexed { index, row ->
                StoreCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            StoreField(
                                value = row.name,
                                onValueChange = { row.name = it },
                                label = stringResource(R.string.v2_donor_part_name)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StoreField(
                                    value = row.qty,
                                    onValueChange = { row.qty = it.filter { c -> c.isDigit() }.take(3) },
                                    label = stringResource(R.string.v2_donor_qty),
                                    modifier = Modifier.weight(1f),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                StoreField(
                                    value = row.price,
                                    onValueChange = { row.price = sanitizeDecimal(it) },
                                    label = stringResource(R.string.v2_donor_sale_price, currency),
                                    modifier = Modifier.weight(1f),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                                )
                            }
                            val qty = row.qty.toIntOrNull() ?: 0
                            if (qty > 0 && purchase > 0.0) {
                                val lineCost = if (totalWeight > 0.0) purchase * weights[index] / totalWeight
                                else if (totalUnits > 0) purchase * qty / totalUnits else 0.0
                                Text(
                                    text = stringResource(R.string.v2_donor_cost_each, formatMoney(currency, lineCost / qty)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { rows.removeAt(index) }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.v2_delete))
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { rows.add(DonorRow("Other")) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.v2_donor_add_part)) }

            Text(
                text = stringResource(R.string.v2_donor_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val lines = rows.map {
                        DonorLine(
                            name = it.name.trim(),
                            category = it.category,
                            quantity = it.qty.toIntOrNull() ?: 0,
                            salePrice = parseDecimal(it.price) ?: 0.0
                        )
                    }
                    store.registerDonor(device.ifBlank { "—" }, purchase, lines) {
                        rows.clear()
                        device = ""
                        price = ""
                    }
                },
                enabled = rows.any { it.name.isNotBlank() && (it.qty.toIntOrNull() ?: 0) > 0 },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.v2_donor_save)) }
            Spacer(Modifier.height(24.dp))
        }
    }
}
