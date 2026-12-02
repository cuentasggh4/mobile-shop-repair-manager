package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.entity.PriceItemEntity
import com.example.ui.ImportState
import com.example.ui.QuoterViewModel
import com.example.ui.ShopViewModel
import com.example.ui.priceOf
import com.example.util.ScreenTariff
import com.example.util.TariffTier
import com.example.ui.theme.ShopTheme

@Composable
fun QuoterScreen(
    viewModel: ShopViewModel,
    quoter: QuoterViewModel = viewModel()
) {
    val allItems by quoter.allItems.collectAsStateWithLifecycle()
    val results by quoter.results.collectAsStateWithLifecycle()
    val categories by quoter.categories.collectAsStateWithLifecycle()
    val selectedCategory by quoter.category.collectAsStateWithLifecycle()
    val query by quoter.query.collectAsStateWithLifecycle()
    val importState by quoter.importState.collectAsStateWithLifecycle()
    val message by quoter.message.collectAsStateWithLifecycle()
    val marginText by quoter.marginText.collectAsStateWithLifecycle()
    val laborText by quoter.laborText.collectAsStateWithLifecycle()
    val customerName by quoter.customerName.collectAsStateWithLifecycle()
    val lines by quoter.lines.collectAsStateWithLifecycle()
    val discount by quoter.discountPercent.collectAsStateWithLifecycle()
    val marketplace by quoter.marketplaceQuote.collectAsStateWithLifecycle()
    val shopProfile by viewModel.shopProfile.collectAsStateWithLifecycle()
    val currency = shopProfile.currencySymbol.ifBlank { "$" }
    val colors = ShopTheme.colors
    val context = LocalContext.current

    var replaceExisting by remember { mutableStateOf(true) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) quoter.importPdf(uri, replaceExisting)
    }

    LaunchedEffect(message) {
        val text = message
        if (text != null) {
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            quoter.consumeMessage()
        }
    }

    val tariffVersion by quoter.tariffVersion.collectAsStateWithLifecycle()
    var editingItem by remember { mutableStateOf<PriceItemEntity?>(null) }
    var showAddItem by remember { mutableStateOf(false) }
    var showTariffEditor by remember { mutableStateOf(false) }

    val margin = quoter.marginPercent()
    // Re-created when the margin, discount or the edited tabulator change, so every price below refreshes.
    val price: (String, Double) -> Double = remember(margin, discount, marketplace, tariffVersion) {
        { category: String, cost: Double -> priceOf(category, cost, margin, discount, marketplace) }
    }
    val labor = parseDecimal(laborText) ?: 0.0
    val partsTotal = lines.sumOf { price(it.category, it.cost) * it.qty }
    val total = partsTotal + labor

    StoreScaffold(
        title = stringResource(R.string.q_title),
        subtitle = stringResource(R.string.q_subtitle),
        onBack = { viewModel.navigateBack() },
        actions = {
            IconButton(onClick = { showAddItem = true }) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = stringResource(R.string.qe_add_item),
                    tint = ShopTheme.colors.topBarContent
                )
            }
            IconButton(onClick = { picker.launch(arrayOf("application/pdf")) }) {
                Icon(
                    Icons.Default.UploadFile,
                    contentDescription = stringResource(R.string.q_import_pdf),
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
                // --- Import ---
                item {
                    StoreCard {
                        Text(
                            text = stringResource(R.string.q_catalog_count, allItems.size),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val source = allItems.firstOrNull { it.source.isNotBlank() }?.source
                        if (!source.isNullOrBlank()) {
                            Text(
                                text = source,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = replaceExisting, onCheckedChange = { replaceExisting = it })
                            Text(
                                text = stringResource(R.string.q_replace_list),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { picker.launch(arrayOf("application/pdf")) },
                                enabled = importState != ImportState.Working,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.q_import_pdf), maxLines = 1)
                            }
                            if (allItems.isNotEmpty()) {
                                OutlinedButton(onClick = { quoter.clearCatalog() }) {
                                    Text(stringResource(R.string.q_clear_list), maxLines = 1)
                                }
                            }
                        }
                        when (val st = importState) {
                            ImportState.Working -> {
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.width(20.dp).height(20.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(stringResource(R.string.q_importing), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            is ImportState.Done -> {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.q_import_done, st.count, st.skipped),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.repaired
                                )
                            }
                            is ImportState.Failed -> {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = st.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.alert
                                )
                            }
                            ImportState.Idle -> Unit
                        }
                        if (allItems.isEmpty() && importState == ImportState.Idle) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.q_empty_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // --- Quote ---
                item {
                    StoreCard {
                        Text(
                            text = stringResource(R.string.q_quote_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        StoreField(
                            value = customerName,
                            onValueChange = { quoter.customerName.value = it },
                            label = stringResource(R.string.q_customer)
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StoreField(
                                value = marginText,
                                onValueChange = { quoter.setMargin(sanitizeDecimal(it)) },
                                label = stringResource(R.string.q_margin),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            StoreField(
                                value = laborText,
                                onValueChange = { quoter.laborText.value = sanitizeDecimal(it) },
                                label = stringResource(R.string.q_labor),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = marketplace,
                                onCheckedChange = { quoter.marketplaceQuote.value = it }
                            )
                            Text(
                                text = stringResource(R.string.q_marketplace),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Text(
                            text = stringResource(R.string.q_discount_title),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ScreenTariff.DISCOUNTS) { pct ->
                                FilterChip(
                                    selected = (if (marketplace) 0 else discount) == pct,
                                    enabled = !marketplace,
                                    onClick = { quoter.discountPercent.value = pct },
                                    label = {
                                        Text(
                                            when (pct) {
                                                0 -> stringResource(R.string.q_no_discount)
                                                25 -> "25% " + stringResource(R.string.q_max)
                                                else -> "$pct%"
                                            }
                                        )
                                    }
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.q_tariff_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { showTariffEditor = true }) {
                            Text(stringResource(R.string.qe_edit_tariff))
                        }
                        Spacer(Modifier.height(8.dp))
                        if (lines.isEmpty()) {
                            Text(
                                text = stringResource(R.string.q_quote_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            lines.forEach { line ->
                                val unit = price(line.category, line.cost)
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(line.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                                        Text(
                                            text = formatMoney(currency, unit) + " × " + line.qty,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { quoter.changeQty(line.itemId, -1) }) {
                                        Icon(Icons.Default.Remove, contentDescription = null)
                                    }
                                    Text(line.qty.toString(), fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { quoter.changeQty(line.itemId, 1) }) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                    }
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            QuoteRow(stringResource(R.string.q_parts_total), formatMoney(currency, partsTotal))
                            QuoteRow(stringResource(R.string.q_labor), formatMoney(currency, labor))
                            QuoteRow(stringResource(R.string.q_total), formatMoney(currency, total), bold = true)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val text = buildQuoteText(
                                            context = context,
                                            shop = shopProfile.shopName,
                                            customer = customerName,
                                            currency = currency,
                                            lines = lines.map { Triple(it.name, price(it.category, it.cost), it.qty) },
                                            labor = labor,
                                            total = total
                                        )
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, text)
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
                        label = stringResource(R.string.q_search_hint)
                    )
                }
                if (categories.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = { quoter.category.value = null },
                                    label = { Text(stringResource(R.string.q_all)) }
                                )
                            }
                            items(categories) { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { quoter.category.value = if (selectedCategory == cat) null else cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }
                }

                // --- Results ---
                if (allItems.isNotEmpty() && results.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.q_no_results),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                items(results, key = { "p${it.id}" }) { item ->
                    StoreCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 3
                                )
                                Text(
                                    text = stringResource(
                                        R.string.q_cost_price,
                                        formatMoney(currency, item.cost),
                                        formatMoney(currency, price(item.category, item.cost))
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { editingItem = item }) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = stringResource(R.string.qe_edit_item),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { quoter.addToInventory(item) }) {
                                Icon(
                                    Icons.Default.Inventory2,
                                    contentDescription = stringResource(R.string.q_to_inventory),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { quoter.addLine(item) }) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = stringResource(R.string.q_add_to_quote),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val editing = editingItem
    if (editing != null) {
        ItemEditDialog(
            initial = editing,
            onDismiss = { editingItem = null },
            onSave = { name, category, cost ->
                quoter.updateItem(editing.copy(name = name, category = category, cost = cost))
                editingItem = null
            }
        )
    }
    if (showAddItem) {
        ItemEditDialog(
            initial = null,
            onDismiss = { showAddItem = false },
            onSave = { name, category, cost ->
                quoter.addManualItem(name, category, cost)
                showAddItem = false
            }
        )
    }
    if (showTariffEditor) {
        TariffEditorDialog(
            onDismiss = { showTariffEditor = false },
            onSave = { tiers, surcharges ->
                quoter.saveTariff(tiers, surcharges)
                showTariffEditor = false
            },
            onReset = {
                quoter.resetTariff()
                showTariffEditor = false
            }
        )
    }
}

@Composable
private fun QuoteRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}

private fun buildQuoteText(
    context: android.content.Context,
    shop: String,
    customer: String,
    currency: String,
    lines: List<Triple<String, Double, Int>>,
    labor: Double,
    total: Double
): String {
    val sb = StringBuilder()
    sb.append("*").append(shop).append("* - ").append(context.getString(R.string.q_quote_title)).append("\n")
    if (customer.isNotBlank()) sb.append(context.getString(R.string.q_customer)).append(": ").append(customer.trim()).append("\n")
    sb.append("\n")
    lines.forEach { (name, unit, qty) ->
        sb.append("• ").append(name).append(" × ").append(qty).append(": ")
            .append(formatMoney(currency, unit * qty)).append("\n")
    }
    if (labor > 0.0) {
        sb.append(context.getString(R.string.q_labor)).append(": ").append(formatMoney(currency, labor)).append("\n")
    }
    sb.append("\n*").append(context.getString(R.string.q_total)).append(": ").append(formatMoney(currency, total)).append("*")
    return sb.toString()
}

@Composable
private fun ItemEditDialog(
    initial: PriceItemEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, category: String, cost: Double) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "") }
    var cost by remember { mutableStateOf(initial?.cost?.let { trimNumber(it) } ?: "") }
    val parsedCost = parseDecimal(cost)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.qe_add_item else R.string.qe_edit_item)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StoreField(value = name, onValueChange = { name = it }, label = stringResource(R.string.qe_name), singleLine = false)
                StoreField(value = category, onValueChange = { category = it }, label = stringResource(R.string.qe_category))
                StoreField(
                    value = cost,
                    onValueChange = { cost = sanitizeDecimal(it) },
                    label = stringResource(R.string.qe_cost),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Text(
                    text = stringResource(R.string.qe_category_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && parsedCost != null,
                onClick = { onSave(name.trim(), category.trim(), parsedCost ?: 0.0) }
            ) { Text(stringResource(R.string.v2_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.v2_cancel)) } }
    )
}

private class TierFields(t: TariffTier) {
    var max by mutableStateOf(t.maxCost.toString())
    var base by mutableStateOf(trimNumber(t.base))
    var d10 by mutableStateOf(trimNumber(t.d10))
    var d15 by mutableStateOf(trimNumber(t.d15))
    var d20 by mutableStateOf(trimNumber(t.d20))
    var d25 by mutableStateOf(trimNumber(t.d25))

    fun toTier(): TariffTier? {
        val m = max.toIntOrNull() ?: return null
        return TariffTier(
            m,
            parseDecimal(base) ?: return null,
            parseDecimal(d10) ?: return null,
            parseDecimal(d15) ?: return null,
            parseDecimal(d20) ?: return null,
            parseDecimal(d25) ?: return null
        )
    }
}

@Composable
private fun TariffEditorDialog(
    onDismiss: () -> Unit,
    onSave: (List<TariffTier>, List<Double>) -> Unit,
    onReset: () -> Unit
) {
    val rows = remember { ScreenTariff.tiers.map { TierFields(it) } }
    val surcharges = remember { ScreenTariff.surcharges.map { trimNumber(it) }.toMutableStateList() }
    val numeric = KeyboardOptions(keyboardType = KeyboardType.Decimal)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.qe_edit_tariff)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.qe_tariff_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                rows.forEach { r ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StoreField(
                                value = r.max,
                                onValueChange = { r.max = it.filter { c -> c.isDigit() }.take(5) },
                                label = stringResource(R.string.qe_up_to_cost),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            StoreField(
                                value = r.base,
                                onValueChange = { r.base = sanitizeDecimal(it) },
                                label = stringResource(R.string.qe_base_price),
                                keyboardOptions = numeric,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StoreField(r.d10, { r.d10 = sanitizeDecimal(it) }, "10%", Modifier.weight(1f), numeric)
                            StoreField(r.d15, { r.d15 = sanitizeDecimal(it) }, "15%", Modifier.weight(1f), numeric)
                            StoreField(r.d20, { r.d20 = sanitizeDecimal(it) }, "20%", Modifier.weight(1f), numeric)
                            StoreField(r.d25, { r.d25 = sanitizeDecimal(it) }, "25%", Modifier.weight(1f), numeric)
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.qe_surcharges),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StoreField(surcharges[0], { surcharges[0] = sanitizeDecimal(it) }, stringResource(R.string.qe_surcharge_a), Modifier.weight(1f), numeric)
                    StoreField(surcharges[1], { surcharges[1] = sanitizeDecimal(it) }, stringResource(R.string.qe_surcharge_b), Modifier.weight(1f), numeric)
                    StoreField(surcharges[2], { surcharges[2] = sanitizeDecimal(it) }, stringResource(R.string.qe_surcharge_c), Modifier.weight(1f), numeric)
                }
                TextButton(onClick = onReset) { Text(stringResource(R.string.qe_restore_tariff)) }
            }
        },
        confirmButton = {
            val tiers = rows.map { it.toTier() }
            val sur = surcharges.map { parseDecimal(it) }
            val valid = tiers.none { it == null } && sur.none { it == null } &&
                tiers.filterNotNull().zipWithNext().all { (a, b) -> a.maxCost < b.maxCost }
            TextButton(
                enabled = valid,
                onClick = { onSave(tiers.filterNotNull(), sur.filterNotNull()) }
            ) { Text(stringResource(R.string.v2_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.v2_cancel)) } }
    )
}
