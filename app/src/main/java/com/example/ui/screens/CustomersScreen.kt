package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.entity.CustomerEntity
import com.example.data.model.normalizeKhataKey
import com.example.ui.ShopViewModel
import com.example.ui.StoreViewModel
import com.example.util.LanguageManager

/** Customer directory: everyone with repair history plus customers registered without any order. */
@Composable
fun CustomersScreen(
    viewModel: ShopViewModel,
    store: StoreViewModel = viewModel()
) {
    val context = LocalContext.current
    val customers by viewModel.customerPickList.collectAsStateWithLifecycle()
    val registered by viewModel.registeredCustomers.collectAsStateWithLifecycle()
    val profile by viewModel.shopProfile.collectAsStateWithLifecycle()
    val currency = profile.currencySymbol.ifBlank { "$" }
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<CustomerEntity?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<CustomerEntity?>(null) }

    StoreMessageEffect(store)

    val registeredByKey = remember(registered) {
        registered.associateBy { normalizeKhataKey(it.name, it.phone) }
    }
    val list = remember(customers, query) {
        val q = query.trim().lowercase()
        val qDigits = q.filter { it.isDigit() }
        customers
            .filter {
                q.isEmpty() || it.customerName.lowercase().contains(q) ||
                    (qDigits.length >= 3 && it.customerPhone.filter { c -> c.isDigit() }.contains(qDigits))
            }
            .sortedBy { it.customerName.lowercase() }
    }

    StoreScaffold(
        title = stringResource(R.string.cu_title),
        subtitle = stringResource(R.string.cu_count, customers.size),
        onBack = { viewModel.navigateBack() },
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = null; showForm = true }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.cu_add))
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            StoreField(
                value = query,
                onValueChange = { query = it },
                label = stringResource(R.string.cu_search)
            )
            if (list.isEmpty()) {
                Text(
                    text = stringResource(R.string.cu_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list) { c ->
                    val reg = registeredByKey[c.customerKey]
                    StoreCard(onClick = {
                        if (c.totalJobsCount > 0) viewModel.openKhataDetail(c.customerKey)
                        else if (reg != null) { editing = reg; showForm = true }
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = c.customerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (c.customerPhone.isNotBlank()) {
                                    Text(
                                        text = c.customerPhone,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val info = if (c.totalJobsCount > 0)
                                    stringResource(R.string.cu_orders, c.totalJobsCount)
                                else stringResource(R.string.cu_no_orders)
                                Text(
                                    text = if (c.totalPendingDue > 0.01)
                                        info + " · " + stringResource(R.string.cu_due, formatMoney(currency, c.totalPendingDue))
                                    else info,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (c.totalPendingDue > 0.01) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { viewModel.startNewJobForCustomer(c.customerName, c.customerPhone) }) {
                                Icon(Icons.Default.NoteAdd, contentDescription = stringResource(R.string.cu_new_order))
                            }
                            if (reg != null) {
                                IconButton(onClick = { editing = reg; showForm = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.cu_edit))
                                }
                                if (c.totalJobsCount == 0) {
                                    IconButton(onClick = { toDelete = reg }) {
                                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.v2_delete))
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }

    if (showForm) {
        CustomerFormDialog(
            initial = editing,
            onDismiss = { showForm = false },
            onSave = { saved ->
                val key = normalizeKhataKey(saved.name, saved.phone)
                val duplicate = customers.any { it.customerKey == key } &&
                    (editing == null || normalizeKhataKey(editing!!.name, editing!!.phone) != key)
                if (duplicate) {
                    Toast.makeText(context, context.getString(R.string.cu_duplicate), Toast.LENGTH_LONG).show()
                } else {
                    store.saveCustomer(saved)
                    showForm = false
                }
            }
        )
    }

    toDelete?.let { c ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.cu_delete_title)) },
            text = { Text(stringResource(R.string.cu_delete_text, c.name)) },
            confirmButton = {
                TextButton(onClick = { store.deleteCustomer(c); toDelete = null }) {
                    Text(stringResource(R.string.v2_delete))
                }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.bk_cancel)) } }
        )
    }
}

@Composable
private fun CustomerFormDialog(
    initial: CustomerEntity?,
    onDismiss: () -> Unit,
    onSave: (CustomerEntity) -> Unit
) {
    val context = LocalContext.current
    // Existing phones are stored as "+52 6561234567"; split them back into prefix and number
    val initPhone = initial?.phone.orEmpty()
    val hasPlus = initPhone.startsWith("+")
    var prefix by remember {
        mutableStateOf(
            if (hasPlus) initPhone.drop(1).substringBefore(' ').filter { it.isDigit() }
            else if (initial == null) LanguageManager.getCountryCode(context) else ""
        )
    }
    var phone by remember { mutableStateOf(if (hasPlus) initPhone.substringAfter(' ', "") else initPhone) }
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var email by remember { mutableStateOf(initial?.email.orEmpty()) }
    var address by remember { mutableStateOf(initial?.address.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.cu_add else R.string.cu_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StoreField(value = name, onValueChange = { name = it }, label = stringResource(R.string.cu_name))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StoreField(
                        value = prefix,
                        onValueChange = { prefix = it.filter { c -> c.isDigit() }.take(4) },
                        label = stringResource(R.string.label_phone_prefix),
                        modifier = Modifier.weight(0.35f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    StoreField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = stringResource(R.string.cu_phone),
                        modifier = Modifier.weight(0.65f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                }
                StoreField(
                    value = email,
                    onValueChange = { email = it },
                    label = stringResource(R.string.cu_email),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
                StoreField(value = address, onValueChange = { address = it }, label = stringResource(R.string.cu_address))
                StoreField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = stringResource(R.string.cu_notes),
                    singleLine = false
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    val raw = phone.trim()
                    val digits = prefix.filter { it.isDigit() }
                    val full = if (raw.isNotEmpty() && digits.isNotEmpty() && !raw.startsWith("+") &&
                        raw.filter { it.isDigit() }.length <= 10
                    ) "+$digits $raw" else raw
                    if (digits.isNotEmpty()) LanguageManager.setCountryCode(context, digits)
                    onSave(
                        (initial ?: CustomerEntity(name = "")).copy(
                            name = name.trim(),
                            phone = full,
                            email = email.trim(),
                            address = address.trim(),
                            notes = notes.trim()
                        )
                    )
                }
            ) { Text(stringResource(R.string.cu_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.bk_cancel)) } }
    )
}
