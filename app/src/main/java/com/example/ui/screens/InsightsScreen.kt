package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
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
import com.example.data.entity.JobCardEntity
import com.example.data.model.RepairStage
import com.example.data.repository.repairRevenue
import com.example.ui.AppScreen
import com.example.ui.ShopViewModel
import com.example.ui.StoreViewModel
import com.example.ui.theme.ShopTheme
import com.example.util.V2Prefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val DAY_MS = 24L * 60L * 60L * 1000L

/** Warranties, technician commissions and repurchase opportunities, all computed from existing jobs. */
@Composable
fun InsightsScreen(
    viewModel: ShopViewModel,
    store: StoreViewModel = viewModel()
) {
    val jobs by viewModel.allJobs.collectAsStateWithLifecycle()
    val profile by viewModel.shopProfile.collectAsStateWithLifecycle()
    val parts by store.parts.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val currency = profile.currencySymbol.ifBlank { "$" }

    StoreScaffold(
        title = stringResource(R.string.v2_insights_title),
        subtitle = stringResource(R.string.v2_insights_subtitle),
        onBack = { viewModel.navigateBack() }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.v2_tab_warranty), maxLines = 1) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.v2_tab_commissions), maxLines = 1) })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text(stringResource(R.string.v2_tab_repurchase), maxLines = 1) })
            }
            when (tab) {
                0 -> WarrantyTab(jobs, viewModel)
                1 -> CommissionsTab(jobs, parts.associate { it.id to it.purchaseCost }, currency)
                else -> RepurchaseTab(jobs, viewModel)
            }
        }
    }
}

@Composable
private fun WarrantyTab(jobs: List<JobCardEntity>, viewModel: ShopViewModel) {
    val now = System.currentTimeMillis()
    val fmt = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    val delivered = jobs.filter { it.stage == RepairStage.DELIVERED && it.warrantyUntil > 0L }
    val active = delivered.filter { it.warrantyUntil >= now }.sortedBy { it.warrantyUntil }
    val expired = delivered.filter { it.warrantyUntil < now && now - it.warrantyUntil <= 30 * DAY_MS }
        .sortedByDescending { it.warrantyUntil }

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.v2_warranty_summary, active.size),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (active.isEmpty() && expired.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.v2_warranty_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(active, key = { "a${it.id}" }) { job ->
            val left = ((job.warrantyUntil - now) / DAY_MS).toInt() + 1
            JobLine(
                job = job,
                trailing = stringResource(R.string.v2_warranty_left, left, fmt.format(Date(job.warrantyUntil))),
                highlight = left <= 7,
                onClick = { viewModel.navigateTo(AppScreen.JOB_DETAIL, job.id) }
            )
        }
        if (expired.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.v2_warranty_recent_expired),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            items(expired, key = { "e${it.id}" }) { job ->
                JobLine(
                    job = job,
                    trailing = stringResource(R.string.v2_warranty_expired, fmt.format(Date(job.warrantyUntil))),
                    highlight = false,
                    onClick = { viewModel.navigateTo(AppScreen.JOB_DETAIL, job.id) }
                )
            }
        }
    }
}

@Composable
private fun JobLine(job: JobCardEntity, trailing: String, highlight: Boolean, onClick: () -> Unit) {
    StoreCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${job.jobNumber} • ${job.customerName}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${job.deviceBrand} ${job.deviceModel}".trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailing,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = if (highlight) ShopTheme.colors.alert else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class TechRow(val name: String, val jobs: Int, val revenue: Double, val base: Double)

@Composable
private fun CommissionsTab(jobs: List<JobCardEntity>, partCosts: Map<Long, Double>, currency: String) {
    val context = LocalContext.current
    var periodDays by rememberSaveable { mutableIntStateOf(30) } // 7, 30, 0 = all
    var percentText by rememberSaveable { mutableStateOf(trimPercent(V2Prefs.commissionPercent(context))) }
    val percent = parseDecimal(percentText)?.coerceIn(0.0, 100.0) ?: 0.0
    val unassigned = stringResource(R.string.v2_comm_unassigned)
    val now = System.currentTimeMillis()

    val rows = remember(jobs, periodDays, partCosts, unassigned) {
        val from = if (periodDays == 0) 0L else now - periodDays * DAY_MS
        jobs.filter { j ->
            j.stage == RepairStage.DELIVERED && (j.deliveredAt ?: j.updatedAt) >= from
        }.groupBy { it.technician.trim().ifEmpty { unassigned } }
            .map { (name, list) ->
                val revenue = list.sumOf { repairRevenue(it) }
                val partsCost = list.sumOf { j ->
                    j.linkedPartIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }
                        .sumOf { id -> partCosts[id] ?: 0.0 }
                }
                TechRow(name, list.size, revenue, (revenue - partsCost).coerceAtLeast(0.0))
            }
            .sortedByDescending { it.base }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = periodDays == 7, onClick = { periodDays = 7 }, label = { Text(stringResource(R.string.v2_comm_7d)) })
                FilterChip(selected = periodDays == 30, onClick = { periodDays = 30 }, label = { Text(stringResource(R.string.v2_comm_30d)) })
                FilterChip(selected = periodDays == 0, onClick = { periodDays = 0 }, label = { Text(stringResource(R.string.v2_comm_all)) })
            }
        }
        item {
            StoreField(
                value = percentText,
                onValueChange = {
                    percentText = sanitizeDecimal(it).take(6)
                    parseDecimal(percentText)?.let { v -> V2Prefs.setCommissionPercent(context, v.toFloat()) }
                },
                label = stringResource(R.string.v2_comm_percent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.v2_comm_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (rows.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.v2_comm_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(rows, key = { it.name }) { r ->
            StoreCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(r.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = stringResource(R.string.v2_comm_line, r.jobs, formatMoney(currency, r.revenue), formatMoney(currency, r.base)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatMoney(currency, r.base * percent / 100.0),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ShopTheme.colors.repaired
                    )
                }
            }
        }
    }
}

private fun trimPercent(v: Float): String =
    if (v == v.toInt().toFloat()) v.toInt().toString() else v.toString()

private val REPURCHASE_KEYWORDS = listOf("batter", "bater", "pantalla", "screen", "display", "mica", "glass", "cristal")

@Composable
private fun RepurchaseTab(jobs: List<JobCardEntity>, viewModel: ShopViewModel) {
    val context = LocalContext.current
    val profile by viewModel.shopProfile.collectAsStateWithLifecycle()
    var monthsText by rememberSaveable { mutableStateOf(V2Prefs.repurchaseMonths(context).toString()) }
    val months = monthsText.toIntOrNull()?.coerceIn(1, 120) ?: V2Prefs.DEFAULT_REPURCHASE_MONTHS
    val now = System.currentTimeMillis()
    val cutoff = now - months * 30L * DAY_MS

    val candidates = remember(jobs, months) {
        val newestByCustomerDevice = jobs.groupBy { it.customerPhone.filter(Char::isDigit) + "|" + it.deviceModel.trim().lowercase() }
        jobs.filter { j ->
            val text = (j.issueTagsCsv + " " + j.issueDescription).lowercase()
            j.stage == RepairStage.DELIVERED &&
                (j.deliveredAt ?: j.updatedAt) <= cutoff &&
                REPURCHASE_KEYWORDS.any { text.contains(it) }
        }.filter { j ->
            // Skip customers who already came back for this device after that repair.
            val key = j.customerPhone.filter(Char::isDigit) + "|" + j.deviceModel.trim().lowercase()
            newestByCustomerDevice[key].orEmpty().none { (it.deliveredAt ?: it.createdAt) > (j.deliveredAt ?: j.updatedAt) }
        }.distinctBy { it.customerPhone.filter(Char::isDigit) + "|" + it.deviceModel.trim().lowercase() }
            .sortedBy { it.deliveredAt ?: it.updatedAt }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            StoreField(
                value = monthsText,
                onValueChange = {
                    monthsText = it.filter { c -> c.isDigit() }.take(3)
                    monthsText.toIntOrNull()?.let { m -> V2Prefs.setRepurchaseMonths(context, m) }
                },
                label = stringResource(R.string.v2_rep_months),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.v2_rep_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (candidates.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.v2_rep_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(candidates, key = { it.id }) { job ->
            val ago = (((now - (job.deliveredAt ?: job.updatedAt)) / DAY_MS) / 30).toInt()
            StoreCard {
                Text(
                    text = "${job.customerName} • ${job.deviceBrand} ${job.deviceModel}".trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.v2_rep_line, ago, job.issueDescription),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = {
                    val msg = com.example.util.LanguageManager.getString(
                        context,
                        R.string.v2_wa_repurchase,
                        profile.shopName, job.customerName, "${job.deviceBrand} ${job.deviceModel}".trim(), ago
                    )
                    viewModel.prepareCustomWhatsApp(job, msg)
                }) { Text(stringResource(R.string.v2_rep_send)) }
            }
        }
    }
}
