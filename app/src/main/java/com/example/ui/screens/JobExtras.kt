package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.entity.JobCardEntity
import com.example.data.model.RepairStage
import com.example.ui.AppScreen
import com.example.ui.ShopViewModel
import com.example.util.JobPhotos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val DAY_MS = 24L * 60L * 60L * 1000L

/** Technician in charge (for commissions) and the warranty of this repair. */
@Composable
fun JobTechWarrantyCard(job: JobCardEntity, viewModel: ShopViewModel, shopWarrantyDays: Int) {
    val allJobs by viewModel.allJobs.collectAsStateWithLifecycle()
    var tech by rememberSaveable(job.id, job.technician) { mutableStateOf(job.technician) }
    var warranty by rememberSaveable(job.id, job.warrantyDays) {
        mutableStateOf(if (job.warrantyDays >= 0) job.warrantyDays.toString() else "")
    }
    val knownTechs = remember(allJobs) {
        allJobs.map { it.technician.trim() }.filter { it.isNotEmpty() }.distinct().take(8)
    }
    val fmt = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    val now = System.currentTimeMillis()

    StoreCard {
        Text(
            text = stringResource(R.string.v2_tech_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        StoreField(
            value = tech,
            onValueChange = { tech = it },
            label = stringResource(R.string.v2_tech_name)
        )
        if (knownTechs.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                knownTechs.forEach { name ->
                    AssistChip(onClick = { tech = name }, label = { Text(name) })
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        StoreField(
            value = warranty,
            onValueChange = { warranty = it.filter { c -> c.isDigit() }.take(4) },
            label = stringResource(R.string.v2_warranty_days_hint, shopWarrantyDays),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Spacer(Modifier.height(6.dp))
        val status = when {
            job.stage == RepairStage.DELIVERED && job.warrantyUntil > 0L -> {
                if (job.warrantyUntil >= now) {
                    val left = ((job.warrantyUntil - now) / DAY_MS).toInt() + 1
                    stringResource(R.string.v2_warranty_active, fmt.format(Date(job.warrantyUntil)), left)
                } else {
                    stringResource(R.string.v2_warranty_expired, fmt.format(Date(job.warrantyUntil)))
                }
            }
            else -> stringResource(R.string.v2_warranty_pending)
        }
        Text(
            text = status,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(onClick = {
                viewModel.setJobTechnician(tech)
                viewModel.setJobWarrantyDays(warranty.toIntOrNull() ?: shopWarrantyDays)
            }) { Text(stringResource(R.string.v2_save)) }
        }
    }
}

/** Other times this same device (IMEI/serial) or same customer+model came into the shop. */
@Composable
fun JobHistoryCard(job: JobCardEntity, viewModel: ShopViewModel, currency: String) {
    val allJobs by viewModel.allJobs.collectAsStateWithLifecycle()
    val related = remember(allJobs, job.id, job.imeiOrSerial) {
        val imei = job.imeiOrSerial.trim()
        if (imei.length < 4) emptyList() else allJobs.filter {
            it.id != job.id && it.imeiOrSerial.trim().equals(imei, ignoreCase = true)
        }
    }
    if (related.isEmpty()) return
    val fmt = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    StoreCard {
        Text(
            text = stringResource(R.string.v2_history_title, related.size),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.v2_history_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        related.forEach { other ->
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { viewModel.navigateTo(AppScreen.JOB_DETAIL, other.id) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${other.jobNumber} • ${fmt.format(Date(other.createdAt))}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = other.issueDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                    if (other.technician.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.v2_history_tech, other.technician),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = formatMoney(currency, if (other.finalCost > 0.0) other.finalCost else other.estimatedCost),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** Evidence photos: take with the camera or pick from the gallery. */
@Composable
fun JobPhotosCard(job: JobCardEntity, viewModel: ShopViewModel) {
    val context = LocalContext.current
    var pendingName by rememberSaveable { mutableStateOf<String?>(null) }
    var openedPhoto by rememberSaveable { mutableStateOf<String?>(null) }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val name = pendingName
        pendingName = null
        if (name != null) {
            val file = JobPhotos.file(context, name)
            if (ok && JobPhotos.compressInPlace(file)) viewModel.addJobPhoto(name) else file.delete()
        }
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            JobPhotos.importFromUri(context, uri)?.let { viewModel.addJobPhoto(it) }
        }
    }

    StoreCard {
        Text(
            text = stringResource(R.string.v2_photos_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val file = JobPhotos.newPhotoFile(context)
                pendingName = file.name
                takePicture.launch(JobPhotos.uriFor(context, file))
            }) {
                Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.v2_photo_take))
            }
            OutlinedButton(onClick = { pickImage.launch("image/*") }) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.v2_photo_gallery))
            }
        }
        val photos = job.photoFiles
        if (photos.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.v2_photos_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                photos.forEach { name ->
                    PhotoThumb(name = name, size = 96, onClick = { openedPhoto = name })
                }
            }
        }
    }

    val opened = openedPhoto
    if (opened != null) {
        AlertDialog(
            onDismissRequest = { openedPhoto = null },
            text = {
                val bmp by produceState<android.graphics.Bitmap?>(null, opened) {
                    value = withContext(Dispatchers.IO) { JobPhotos.loadBitmap(context, opened, 1280) }
                }
                val shown = bmp
                if (shown != null) {
                    Image(
                        bitmap = shown.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { openedPhoto = null }) { Text(stringResource(R.string.v2_close)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.removeJobPhoto(opened)
                    openedPhoto = null
                }) { Text(stringResource(R.string.v2_delete)) }
            }
        )
    }
}

@Composable
private fun PhotoThumb(name: String, size: Int, onClick: () -> Unit) {
    val context = LocalContext.current
    val bmp by produceState<android.graphics.Bitmap?>(null, name) {
        value = withContext(Dispatchers.IO) { JobPhotos.loadBitmap(context, name, 320) }
    }
    val shown = bmp
    if (shown != null) {
        Image(
            bitmap = shown.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onClick() }
        )
    } else {
        Spacer(
            Modifier
                .size(size.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surface)
        )
    }
}

/** Thermal ticket and QR label printing. */
@Composable
fun JobPrintCard(job: JobCardEntity, viewModel: ShopViewModel) {
    val context = LocalContext.current
    val profile by viewModel.shopProfile.collectAsStateWithLifecycle()
    StoreCard {
        Text(
            text = stringResource(R.string.v2_print_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.v2_print_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { viewModel.printThermal(context, job, com.example.util.ThermalPdf.Kind.TICKET_58) },
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.v2_print_58), maxLines = 1) }
            OutlinedButton(
                onClick = { viewModel.printThermal(context, job, com.example.util.ThermalPdf.Kind.TICKET_80) },
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.v2_print_80), maxLines = 1) }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = { viewModel.printThermal(context, job, com.example.util.ThermalPdf.Kind.LABEL) },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.v2_print_label)) }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = {
                val total = if (job.finalCost > 0.0) job.finalCost else job.estimatedCost
                val msg = com.example.util.LanguageManager.getString(
                    context,
                    R.string.v2_wa_quote,
                    profile.shopName,
                    job.customerName,
                    "${job.deviceBrand} ${job.deviceModel}".trim(),
                    job.jobNumber,
                    formatMoney(profile.currencySymbol, total),
                    profile.whatsappNumber.ifBlank { profile.contactPhone }
                )
                viewModel.prepareCustomWhatsApp(job, msg)
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.v2_quote_send)) }
    }
}
