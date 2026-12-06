package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DiscountType
import com.example.data.model.Offer
import com.example.data.model.Review
import com.example.data.model.Worker
import com.example.data.model.WorkerAvailability
import com.example.data.model.WorkerTrade

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkerEditorSheet(
    existingWorker: Worker?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (Worker, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(existingWorker?.name ?: "") }
    var trade by remember { mutableStateOf(existingWorker?.tradeEnum() ?: WorkerTrade.ELECTRICIAN) }
    var area by remember { mutableStateOf(existingWorker?.area ?: "") }
    var expStr by remember { mutableStateOf((existingWorker?.experienceYears ?: 3L).toString()) }
    var chargeStr by remember { mutableStateOf((existingWorker?.visitCharge ?: 150L).toString()) }
    var availability by remember { mutableStateOf(existingWorker?.availabilityEnum() ?: WorkerAvailability.AVAILABLE) }
    var skillsText by remember { mutableStateOf(existingWorker?.skills?.joinToString(", ") ?: "") }
    var bio by remember { mutableStateOf(existingWorker?.bio ?: "") }
    var active by remember { mutableStateOf(existingWorker?.active ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existingWorker == null) "Add Skilled Worker" else "Edit Worker Profile",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text("Worker Full Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_worker_name_input")
            )

            Text("Trade / Specialty", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkerTrade.entries.forEach { t ->
                    FilterChip(
                        selected = trade == t,
                        onClick = { trade = t },
                        label = { Text(t.label) }
                    )
                }
            }

            OutlinedTextField(
                value = area,
                onValueChange = { area = it.take(80) },
                label = { Text("Village / Ward Area Covered") },
                placeholder = { Text("e.g., Main Bazaar & Ward 1-4") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_worker_area_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = expStr,
                    onValueChange = { expStr = it.filter(Char::isDigit).take(2) },
                    label = { Text("Experience (Yrs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = chargeStr,
                    onValueChange = { chargeStr = it.filter(Char::isDigit).take(5) },
                    label = { Text("Visit Charge (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Availability Status", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkerAvailability.entries.forEach { avail ->
                    FilterChip(
                        selected = availability == avail,
                        onClick = { availability = avail },
                        label = { Text(avail.label) }
                    )
                }
            }

            OutlinedTextField(
                value = skillsText,
                onValueChange = { skillsText = it },
                label = { Text("Skills (comma separated)") },
                placeholder = { Text("Wiring, MCB, Tap Repair, Tank Fitting") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(300) },
                label = { Text("Short Bio / Tools Note") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Visible to Village Customers", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = active, onCheckedChange = { active = it })
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val exp = expStr.toLongOrNull() ?: -1L
                    val charge = chargeStr.toLongOrNull() ?: -1L
                    when {
                        name.trim().length < 2 -> errorMsg = "Enter worker name (2+ characters)."
                        area.trim().length < 2 -> errorMsg = "Enter village/ward area."
                        exp !in 0L..60L -> errorMsg = "Experience must be 0–60 years."
                        charge !in 0L..10000L -> errorMsg = "Visit charge must be ₹0–₹10,000."
                        else -> {
                            errorMsg = null
                            val skills = skillsText.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(8)
                            val updated = (existingWorker ?: Worker()).copy(
                                name = name.trim(),
                                trade = trade.name,
                                area = area.trim(),
                                experienceYears = exp,
                                visitCharge = charge,
                                availability = availability.name,
                                skills = skills,
                                bio = bio.trim(),
                                active = active
                            )
                            onSave(updated, existingWorker == null)
                        }
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("save_worker_button")
            ) {
                Text(if (isSubmitting) "Saving..." else "Save Worker Profile")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfferEditorSheet(
    existingOffer: Offer?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (Offer, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(existingOffer?.title ?: "New Customer Welcome Offer") }
    var code by remember { mutableStateOf(existingOffer?.code ?: "APNO50") }
    var description by remember { mutableStateOf(existingOffer?.description ?: "") }
    var discountType by remember { mutableStateOf(existingOffer?.discountTypeEnum() ?: DiscountType.FLAT) }
    var valueStr by remember { mutableStateOf((existingOffer?.discountValue ?: 50L).toString()) }
    var minOrderStr by remember { mutableStateOf((existingOffer?.minOrderAmount ?: 100L).toString()) }
    var newCustomerOnly by remember { mutableStateOf(existingOffer?.newCustomerOnly ?: true) }
    var active by remember { mutableStateOf(existingOffer?.active ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existingOffer == null) "Create Customer Offer" else "Edit Offer",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("Offer Title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offer_title_input")
            )

            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(20) },
                label = { Text("Promo Code (e.g., APNO50)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offer_code_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DiscountType.entries.forEach { t ->
                    FilterChip(
                        selected = discountType == t,
                        onClick = { discountType = t },
                        label = { Text(t.label) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = valueStr,
                    onValueChange = { valueStr = it.filter(Char::isDigit).take(4) },
                    label = { Text(if (discountType == DiscountType.FLAT) "Discount (₹)" else "Discount (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = minOrderStr,
                    onValueChange = { minOrderStr = it.filter(Char::isDigit).take(5) },
                    label = { Text("Min Visit (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(240) },
                label = { Text("Offer Description") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("New Customers Only (1st Booking)", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = newCustomerOnly, onCheckedChange = { newCustomerOnly = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Offer Active", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = active, onCheckedChange = { active = it })
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val value = valueStr.toLongOrNull() ?: 0L
                    val minOrder = minOrderStr.toLongOrNull() ?: 0L
                    when {
                        title.trim().length < 3 -> errorMsg = "Title must be at least 3 characters."
                        code.trim().length < 3 -> errorMsg = "Promo code must be at least 3 characters."
                        discountType == DiscountType.FLAT && value !in 1L..5000L -> errorMsg = "Flat discount must be ₹1–₹5000."
                        discountType == DiscountType.PERCENT && value !in 1L..90L -> errorMsg = "Percentage must be 1%–90%."
                        else -> {
                            errorMsg = null
                            val updated = (existingOffer ?: Offer()).copy(
                                title = title.trim(),
                                code = code.trim(),
                                description = description.trim(),
                                discountType = discountType.name,
                                discountValue = value,
                                minOrderAmount = minOrder,
                                newCustomerOnly = newCustomerOnly,
                                active = active
                            )
                            onSave(updated, existingOffer == null)
                        }
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("save_offer_button")
            ) {
                Text(if (isSubmitting) "Saving..." else "Save Offer")
            }
        }
    }
}

@Composable
fun ReviewReplyDialog(
    review: Review,
    onDismiss: () -> Unit,
    onSave: (visible: Boolean, adminReply: String) -> Unit
) {
    var reply by remember { mutableStateOf(review.adminReply) }
    var visible by remember { mutableStateOf(review.visible) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage Review") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${review.reviewerName}: \"${review.comment}\"",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Visible to Public", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = visible, onCheckedChange = { visible = it })
                }
                OutlinedTextField(
                    value = reply,
                    onValueChange = { reply = it.take(300) },
                    label = { Text("Owner Reply (Optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(visible, reply) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
