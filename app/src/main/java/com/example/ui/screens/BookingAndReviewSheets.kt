package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BookingSlot
import com.example.data.model.Offer
import com.example.data.model.Worker
import com.example.data.model.WorkerTrade
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.AvailableGreen
import com.example.ui.theme.AvailableGreenBg

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookWorkerSheet(
    worker: Worker,
    defaultCustomerName: String,
    activeOffers: List<Offer>,
    isNewCustomer: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirmBooking: (
        customerName: String,
        customerPhone: String,
        villageAddress: String,
        serviceTask: String,
        slot: BookingSlot,
        scheduledDate: String,
        notes: String,
        appliedOffer: Offer?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val suggestedTasks = remember(worker.trade) {
        when (worker.tradeEnum()) {
            WorkerTrade.ELECTRICIAN -> listOf(
                "Fan / Light Repair",
                "Switchboard / MCB Fault",
                "House Wiring Check",
                "Inverter / Motor Starter"
            )
            WorkerTrade.PLUMBER -> listOf(
                "Tap / Pipe Leakage",
                "Water Tank Fitting",
                "Submersible / Pump Pipe",
                "Bathroom Sink / Drain"
            )
            WorkerTrade.BOTH -> listOf(
                "Water Motor & Wiring",
                "Switchboard / MCB Fault",
                "Tap / Pipe Leakage",
                "Tank & Pump Setup"
            )
        }
    }

    val eligibleOffers = remember(activeOffers, isNewCustomer, worker.visitCharge) {
        activeOffers.filter { offer ->
            offer.active &&
                (!offer.newCustomerOnly || isNewCustomer) &&
                worker.visitCharge >= offer.minOrderAmount
        }
    }

    var customerName by remember { mutableStateOf(defaultCustomerName.ifBlank { "" }) }
    var customerPhone by remember { mutableStateOf("") }
    var villageAddress by remember { mutableStateOf("") }
    var serviceTask by remember { mutableStateOf(suggestedTasks.first()) }
    var selectedSlot by remember { mutableStateOf(BookingSlot.MORNING) }
    var scheduledDate by remember { mutableStateOf("Today") }
    var notes by remember { mutableStateOf("") }
    var selectedOffer by remember(eligibleOffers) { mutableStateOf(eligibleOffers.firstOrNull()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val discountAmount = selectedOffer?.computeDiscount(worker.visitCharge) ?: 0L
    val finalEstimate = (worker.visitCharge - discountAmount).coerceAtLeast(0L)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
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
                text = "Book ${worker.name}",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "${worker.tradeEnum().label}  •  ${worker.area}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Select Service Needed",
                style = MaterialTheme.typography.titleSmall
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestedTasks.forEach { task ->
                    FilterChip(
                        selected = serviceTask == task,
                        onClick = { serviceTask = task },
                        label = { Text(task) }
                    )
                }
            }
            OutlinedTextField(
                value = serviceTask,
                onValueChange = { serviceTask = it.take(80) },
                label = { Text("Work / Issue Description") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("booking_task_input")
            )

            Text(
                text = "Preferred Day & Time Slot",
                style = MaterialTheme.typography.titleSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Today", "Tomorrow", "Next 2 Days").forEach { day ->
                    FilterChip(
                        selected = scheduledDate == day,
                        onClick = { scheduledDate = day },
                        label = { Text(day) }
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BookingSlot.entries.forEach { slot ->
                    FilterChip(
                        selected = selectedSlot == slot,
                        onClick = { selectedSlot = slot },
                        label = { Text("${slot.label} (${slot.timeHint})") }
                    )
                }
            }

            OutlinedTextField(
                value = customerName,
                onValueChange = { customerName = it.take(60) },
                label = { Text("Your Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("booking_name_input")
            )

            OutlinedTextField(
                value = customerPhone,
                onValueChange = { customerPhone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                label = { Text("Mobile Number") },
                placeholder = { Text("10-digit phone number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("booking_phone_input")
            )

            OutlinedTextField(
                value = villageAddress,
                onValueChange = { villageAddress = it.take(160) },
                label = { Text("Village / Ward / Landmark") },
                placeholder = { Text("e.g., Ward 3, Near Hanuman Mandir") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("booking_address_input")
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                label = { Text("Extra Notes (Optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            if (eligibleOffers.isNotEmpty()) {
                Text(
                    text = "Available Offers",
                    style = MaterialTheme.typography.titleSmall
                )
                eligibleOffers.forEach { offer ->
                    val isSelected = selectedOffer?.id == offer.id
                    Surface(
                        color = if (isSelected) AvailableGreenBg else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedOffer = if (isSelected) null else offer
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.LocalOffer,
                                contentDescription = null,
                                tint = if (isSelected) AvailableGreen else MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${offer.code} • ${offer.badgeText()}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = offer.title,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                text = if (isSelected) "Applied" else "Apply",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) AvailableGreen else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Base Visit Charge", style = MaterialTheme.typography.bodyMedium)
                        Text("₹${worker.visitCharge}", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (discountAmount > 0L) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Offer (${selectedOffer?.code})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AvailableGreen
                            )
                            Text(
                                text = "-₹$discountAmount",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AvailableGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Estimated Visit Payable",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "₹$finalEstimate",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    when {
                        customerName.trim().length < 2 -> validationError = "Please enter your name (at least 2 letters)."
                        customerPhone.trim().length < 8 -> validationError = "Please enter a valid mobile number."
                        villageAddress.trim().length < 4 -> validationError = "Please enter your village / ward address."
                        serviceTask.trim().length < 2 -> validationError = "Please enter the work needed."
                        else -> {
                            validationError = null
                            onConfirmBooking(
                                customerName,
                                customerPhone,
                                villageAddress,
                                serviceTask,
                                selectedSlot,
                                scheduledDate,
                                notes,
                                selectedOffer
                            )
                        }
                    }
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_booking_button")
            ) {
                Text(
                    text = if (isSubmitting) "Booking..." else "Confirm Booking • ₹$finalEstimate",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun WriteReviewDialog(
    workerName: String,
    defaultReviewerName: String,
    onDismiss: () -> Unit,
    onSubmit: (reviewerName: String, rating: Long, comment: String) -> Unit
) {
    var reviewerName by remember { mutableStateOf(defaultReviewerName.ifBlank { "Villager" }) }
    var rating by remember { mutableLongStateOf(5L) }
    var comment by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rate $workerName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    (1L..5L).forEach { star ->
                        IconButton(
                            onClick = { rating = star },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "$star stars",
                                tint = AmberTertiary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = reviewerName,
                    onValueChange = { reviewerName = it.take(60) },
                    label = { Text("Your Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it.take(400) },
                    label = { Text("Share your experience") },
                    placeholder = { Text("Punctual, clean work, fair pricing...") },
                    minLines = 3,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("review_comment_input")
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        reviewerName.trim().length < 2 -> errorMsg = "Name must be at least 2 characters."
                        comment.trim().length < 2 -> errorMsg = "Please write a short review."
                        else -> onSubmit(reviewerName, rating, comment)
                    }
                },
                modifier = Modifier.testTag("submit_review_button")
            ) {
                Text("Post Review")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
