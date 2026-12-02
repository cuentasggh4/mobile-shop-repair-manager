package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.entity.IphonePriceEntity
import com.example.ui.IphoneQuoterViewModel
import com.example.ui.ShopViewModel
import com.example.ui.iphonePrice
import com.example.ui.theme.ShopTheme
import com.example.util.ScreenTariff

/** iPhone screen quoter driven by an editable price table (Incell / OLED / Original per model). */
@Composable
fun IphoneQuoterScreen(
    viewModel: ShopViewModel,
    quoter: IphoneQuoterViewModel = viewModel()
) {
    val results by quoter.results.collectAsStateWithLifecycle()
    val query by quoter.query.collectAsStateWithLifecycle()
    val discount by quoter.discount.collectAsStateWithLifecycle()
    val customer by quoter.customer.collectAsStateWithLifecycle()
    val lines by quoter.lines.collectAsStateWithLifecycle()
    val shopProfile by viewModel.shopProfile.collectAsStateWithLifecycle()
    val currency = shopProfile.currencySymbol.ifBlank { "$" }
    val context = LocalContext.current

    var editing by remember { mutableStateOf<IphonePriceEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    val allRows by quoter.prices.collectAsStateWithLifecycle()
    // Prices are recalculated from the table, so edits and discount changes always apply to the open quote.
    val priced = lines.mapNotNull { line ->
        val row = allRows.firstOrNull { it.id == line.rowId } ?: return@mapNotNull null
        val base = when (line.quality) {
            "incell" -> row.incell
            "oled" -> row.oled
            else -> row.original
        } ?: return@mapNotNull null
        line to iphonePrice(base, row.discountable && line.quality != "original", discount)
    }
    val total = priced.sumOf { it.second }

    val csvPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text.isNullOrBlank()) {
                android.widget.Toast.makeText(context, context.getString(R.string.v2_csv_unreadable), android.widget.Toast.LENGTH_SHORT).show()
            } else {
                quoter.importCsv(text) { count ->
                    android.widget.Toast.makeText(
                        context,
                        context.getString(R.string.iq_csv_done, count),
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    StoreScaffold(
        title = stringResource(R.string.iq_title),
        subtitle = stringResource(R.string.iq_subtitle),
        onBack = { viewModel.navigateBack() },
        actions = {
            IconButton(onClick = {
                android.widget.Toast.makeText(context, context.getString(R.string.iq_csv_hint), android.widget.Toast.LENGTH_LONG).show()
                csvPicker.launch(arrayOf("text/*", "application/vnd.ms-excel", "application/csv", "*/*"))
            }) {
                Icon(
                    Icons.Default.UploadFile,
                    contentDescription = stringResource(R.string.iq_csv_import),
                    tint = ShopTheme.colors.topBarContent
                )
            }
            IconButton(onClick = { adding = true }) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = stringResource(R.string.iq_add_model),
                    tint = ShopTheme.colors.topBarContent
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // --- Quote ---
                item {
                    StoreCard {
                        Text(
                            text = stringResource(R.string.iq_quote_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        StoreField(
                            value = customer,
                            onValueChange = { quoter.customer.value = it },
                            label = stringResource(R.string.q_customer)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.iq_discount_title),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ScreenTariff.DISCOUNTS) { pct ->
                                FilterChip(
                                    selected = discount == pct,
                                    onClick = { quoter.discount.value = pct },
                                    label = {
                                        Text(
                                            when (pct) {
                                                0 -> stringResource(R.string.q_no_discount)
                                                else -> "$pct%"
                                            }
                                        )
                                    }
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.iq_discount_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        if (priced.isEmpty()) {
                            Text(
                                text = stringResource(R.string.iq_quote_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            priced.forEach { (line, linePrice) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(line.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    Text(formatMoney(currency, linePrice), fontWeight = FontWeight.SemiBold)
                                    IconButton(onClick = { quoter.removeLine(line.key) }) {
                                        Icon(Icons.Default.Close, contentDescription = null)
                                    }
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(stringResource(R.string.q_total), fontWeight = FontWeight.Bold)
                                Text(formatMoney(currency, total), fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val sb = StringBuilder()
                                        sb.append("*").append(shopProfile.shopName).append("* - ")
                                            .append(context.getString(R.string.iq_quote_title)).append("\n")
                                        if (customer.isNotBlank()) {
                                            sb.append(context.getString(R.string.q_customer)).append(": ")
                                                .append(customer.trim()).append("\n")
                                        }
                                        sb.append("\n")
                                        priced.forEach { (line, linePrice) ->
                                            sb.append("• ").append(line.label).append(": ")
                                                .append(formatMoney(currency, linePrice)).append("\n")
                                        }
                                        sb.append("\n*").append(context.getString(R.string.q_total)).append(": ")
                                            .append(formatMoney(currency, total)).append("*")
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, sb.toString())
                                        }
                                        context.startActivity(
                                            Intent.createChooser(send, context.getString(R.string.q_share)).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.q_share), maxLines = 1)
                                }
                                OutlinedButton(onClick = { quoter.clearQuote() }) {
                                    Text(stringResource(R.string.q_clear_quote), maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // --- Search ---
                item {
                    StoreField(
                        value = query,
                        onValueChange = { quoter.query.value = it },
                        label = stringResource(R.string.iq_search_hint)
                    )
                }

                // --- Models ---
                items(results, key = { "m${it.id}" }) { row ->
                    StoreCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = row.model,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { editing = row }) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = stringResource(R.string.iq_edit_prices),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        QualityRow(
                            label = stringResource(R.string.iq_incell),
                            base = row.incell,
                            discountable = row.discountable,
                            discount = discount,
                            currency = currency,
                            onAdd = {
                                quoter.addLine(row.id, "incell", "${row.model} · ${context.getString(R.string.iq_incell)}")
                            }
                        )
                        QualityRow(
                            label = stringResource(R.string.iq_oled),
                            base = row.oled,
                            discountable = row.discountable,
                            discount = discount,
                            currency = currency,
                            onAdd = {
                                quoter.addLine(row.id, "oled", "${row.model} · ${context.getString(R.string.iq_oled)}")
                            }
                        )
                        QualityRow(
                            label = stringResource(R.string.iq_original),
                            base = row.original,
                            discountable = false,
                            discount = discount,
                            currency = currency,
                            onAdd = {
                                quoter.addLine(row.id, "original", "${row.model} · ${context.getString(R.string.iq_original)}")
                            }
                        )
                        if (!row.discountable) {
                            Text(
                                text = stringResource(R.string.iq_no_discount_model),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.iq_restore))
                    }
                }
            }
        }
    }

    val current = editing
    if (current != null) {
        IphoneRowDialog(
            initial = current,
            onDismiss = { editing = null },
            onSave = { quoter.saveRow(it); editing = null },
            onDelete = { quoter.deleteRow(current.id); editing = null }
        )
    }
    if (adding) {
        IphoneRowDialog(
            initial = null,
            onDismiss = { adding = false },
            onSave = { quoter.saveRow(it); adding = false },
            onDelete = null
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.iq_restore)) },
            text = { Text(stringResource(R.string.iq_restore_confirm)) },
            confirmButton = {
                TextButton(onClick = { quoter.resetTable(); confirmReset = false }) {
                    Text(stringResource(R.string.iq_restore_yes))
                }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.v2_cancel)) } }
        )
    }
}

@Composable
private fun QualityRow(
    label: String,
    base: Double?,
    discountable: Boolean,
    discount: Int,
    currency: String,
    onAdd: (Double) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        if (base == null) {
            Text(
                text = stringResource(R.string.iq_not_available),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(48.dp))
        } else {
            val final = iphonePrice(base, discountable, discount)
            if (final != base) {
                Text(
                    text = formatMoney(currency, base),
                    style = MaterialTheme.typography.bodySmall,
                    textDecoration = TextDecoration.LineThrough,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(formatMoney(currency, final), fontWeight = FontWeight.Bold)
            IconButton(onClick = { onAdd(final) }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.q_add_to_quote), tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun IphoneRowDialog(
    initial: IphonePriceEntity?,
    onDismiss: () -> Unit,
    onSave: (IphonePriceEntity) -> Unit,
    onDelete: (() -> Unit)?
) {
    var model by remember { mutableStateOf(initial?.model ?: "") }
    var incell by remember { mutableStateOf(initial?.incell?.let { trimNumber(it) } ?: "") }
    var oled by remember { mutableStateOf(initial?.oled?.let { trimNumber(it) } ?: "") }
    var original by remember { mutableStateOf(initial?.original?.let { trimNumber(it) } ?: "") }
    var discountable by remember { mutableStateOf(initial?.discountable ?: true) }
    val numeric = KeyboardOptions(keyboardType = KeyboardType.Decimal)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.iq_add_model else R.string.iq_edit_prices)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StoreField(value = model, onValueChange = { model = it }, label = stringResource(R.string.iq_model))
                StoreField(incell, { incell = sanitizeDecimal(it) }, stringResource(R.string.iq_incell), Modifier, numeric)
                StoreField(oled, { oled = sanitizeDecimal(it) }, stringResource(R.string.iq_oled), Modifier, numeric)
                StoreField(original, { original = sanitizeDecimal(it) }, stringResource(R.string.iq_original), Modifier, numeric)
                Text(
                    text = stringResource(R.string.iq_blank_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = discountable, onCheckedChange = { discountable = it })
                    Text(stringResource(R.string.iq_discountable), style = MaterialTheme.typography.bodyMedium)
                }
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text(stringResource(R.string.v2_delete)) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = model.isNotBlank(),
                onClick = {
                    onSave(
                        (initial ?: IphonePriceEntity(model = "")).copy(
                            model = model.trim(),
                            incell = parseDecimal(incell),
                            oled = parseDecimal(oled),
                            original = parseDecimal(original),
                            discountable = discountable
                        )
                    )
                }
            ) { Text(stringResource(R.string.v2_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.v2_cancel)) } }
    )
}
