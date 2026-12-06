package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.Offer
import com.example.data.model.Review
import com.example.data.model.UiState
import com.example.data.model.Worker
import com.example.data.model.WorkerAvailability
import com.example.data.model.WorkerRatingSummary
import com.example.ui.components.AvailabilityBadge
import com.example.ui.components.RatingPill
import com.example.ui.components.TradeBadge
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.AvailableGreen
import com.example.ui.theme.AvailableGreenBg
import com.example.ui.theme.BusyAmber
import com.example.ui.theme.BusyAmberBg

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    workersState: UiState<List<Worker>>,
    bookingsState: UiState<List<Booking>>,
    reviewsState: UiState<List<Review>>,
    offersState: UiState<List<Offer>>,
    workerRatings: Map<String, WorkerRatingSummary>,
    isSubmitting: Boolean,
    onSaveWorker: (Worker, Boolean) -> Unit,
    onUpdateAvailability: (workerId: String, availability: WorkerAvailability) -> Unit,
    onDeleteWorker: (workerId: String) -> Unit,
    onUpdateBookingStatus: (bookingId: String, status: BookingStatus, estimatedCharge: Long) -> Unit,
    onModerateReview: (reviewId: String, visible: Boolean, adminReply: String) -> Unit,
    onDeleteReview: (reviewId: String) -> Unit,
    onSaveOffer: (Offer, Boolean) -> Unit,
    onToggleOfferActive: (offerId: String, active: Boolean) -> Unit,
    onDeleteOffer: (offerId: String) -> Unit,
    onSeedStarterData: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingWorker by remember { mutableStateOf<Worker?>(null) }
    var showAddWorker by remember { mutableStateOf(false) }
    var editingOffer by remember { mutableStateOf<Offer?>(null) }
    var showAddOffer by remember { mutableStateOf(false) }
    var moderatingReview by remember { mutableStateOf<Review?>(null) }

    BackHandler(enabled = showAddWorker || editingWorker != null || showAddOffer || editingOffer != null || moderatingReview != null) {
        when {
            moderatingReview != null -> moderatingReview = null
            showAddOffer || editingOffer != null -> {
                showAddOffer = false
                editingOffer = null
            }
            showAddWorker || editingWorker != null -> {
                showAddWorker = false
                editingWorker = null
            }
        }
    }

    val workers = (workersState as? UiState.Success)?.data ?: emptyList()
    val bookings = (bookingsState as? UiState.Success)?.data ?: emptyList()
    val reviews = (reviewsState as? UiState.Success)?.data ?: emptyList()
    val offers = (offersState as? UiState.Success)?.data ?: emptyList()

    val availableWorkers = workers.count { it.active && it.availabilityEnum() == WorkerAvailability.AVAILABLE }
    val pendingBookings = bookings.count { it.statusEnum() == BookingStatus.PENDING }
    val activeOffersCount = offers.count { it.active }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Owner Dashboard",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Manage profiles, availability, reviews & offers",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MetricTile("Workers", "${workers.size} (${availableWorkers} free)", Modifier.weight(1f))
                MetricTile("Pending Jobs", "$pendingBookings", Modifier.weight(1f))
                MetricTile("Reviews", "${reviews.size}", Modifier.weight(1f))
                MetricTile("Offers", "$activeOffersCount live", Modifier.weight(1f))
            }

            if (workers.isEmpty() && offers.isEmpty() && workersState is UiState.Success) {
                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Start fast with village starter profiles & offer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Adds 4 skilled Electricians & Plumbers plus an APNO50 New Customer Welcome Offer to Firestore.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onSeedStarterData,
                            enabled = !isSubmitting,
                            modifier = Modifier.testTag("seed_starter_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Setup Starter Team & Offer")
                        }
                    }
                }
            }
        }

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Workers") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Bookings") }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Reviews") }
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text("Offers") }
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        Button(
                            onClick = { showAddWorker = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("admin_add_worker_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add New Worker Profile")
                        }
                    }
                    items(workers, key = { it.id }) { worker ->
                        AdminWorkerCard(
                            worker = worker,
                            ratingSummary = workerRatings[worker.id] ?: WorkerRatingSummary(),
                            onEdit = { editingWorker = worker },
                            onAvailabilityChange = { avail -> onUpdateAvailability(worker.id, avail) },
                            onDelete = { onDeleteWorker(worker.id) }
                        )
                    }
                }
                1 -> {
                    if (bookings.isEmpty()) {
                        item {
                            Text(
                                text = "No customer bookings received yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(bookings, key = { it.id }) { booking ->
                            AdminBookingCard(
                                booking = booking,
                                onUpdateStatus = { newStatus ->
                                    onUpdateBookingStatus(booking.id, newStatus, booking.estimatedCharge)
                                }
                            )
                        }
                    }
                }
                2 -> {
                    if (reviews.isEmpty()) {
                        item {
                            Text(
                                text = "No customer reviews yet. Reviews from villagers will appear here for moderation.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(reviews, key = { it.id }) { review ->
                            val workerName = workers.firstOrNull { it.id == review.workerId }?.name ?: "Worker"
                            AdminReviewCard(
                                review = review,
                                workerName = workerName,
                                onReplyOrEdit = { moderatingReview = review },
                                onToggleVisible = { onModerateReview(review.id, !review.visible, review.adminReply) },
                                onDelete = { onDeleteReview(review.id) }
                            )
                        }
                    }
                }
                3 -> {
                    item {
                        Button(
                            onClick = { showAddOffer = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("admin_add_offer_button")
                        ) {
                            Icon(Icons.Filled.LocalOffer, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Create New Customer Offer")
                        }
                    }
                    items(offers, key = { it.id }) { offer ->
                        AdminOfferCard(
                            offer = offer,
                            onEdit = { editingOffer = offer },
                            onToggleActive = { onToggleOfferActive(offer.id, !offer.active) },
                            onDelete = { onDeleteOffer(offer.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddWorker || editingWorker != null) {
        WorkerEditorSheet(
            existingWorker = editingWorker,
            isSubmitting = isSubmitting,
            onDismiss = {
                showAddWorker = false
                editingWorker = null
            },
            onSave = { worker, isNew ->
                onSaveWorker(worker, isNew)
                showAddWorker = false
                editingWorker = null
            }
        )
    }

    if (showAddOffer || editingOffer != null) {
        OfferEditorSheet(
            existingOffer = editingOffer,
            isSubmitting = isSubmitting,
            onDismiss = {
                showAddOffer = false
                editingOffer = null
            },
            onSave = { offer, isNew ->
                onSaveOffer(offer, isNew)
                showAddOffer = false
                editingOffer = null
            }
        )
    }

    moderatingReview?.let { review ->
        ReviewReplyDialog(
            review = review,
            onDismiss = { moderatingReview = null },
            onSave = { visible, reply ->
                onModerateReview(review.id, visible, reply)
                moderatingReview = null
            }
        )
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun AdminWorkerCard(
    worker: Worker,
    ratingSummary: WorkerRatingSummary,
    onEdit: () -> Unit,
    onAvailabilityChange: (WorkerAvailability) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = worker.name + if (!worker.active) " (Hidden)" else "",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${worker.area} • ₹${worker.visitCharge} visit",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AvailabilityBadge(availability = worker.availabilityEnum())
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TradeBadge(trade = worker.tradeEnum())
                RatingPill(summary = ratingSummary)
            }

            Text(
                text = "Quick Availability Toggle:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WorkerAvailability.entries.forEach { avail ->
                    FilterChip(
                        selected = worker.availabilityEnum() == avail,
                        onClick = { onAvailabilityChange(avail) },
                        label = {
                            Text(
                                text = when (avail) {
                                    WorkerAvailability.AVAILABLE -> "Available"
                                    WorkerAvailability.BUSY -> "Busy"
                                    WorkerAvailability.OFF_DUTY -> "Off Duty"
                                }
                            )
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit Profile")
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete worker",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminBookingCard(
    booking: Booking,
    onUpdateStatus: (BookingStatus) -> Unit
) {
    val currentStatus = booking.statusEnum()
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${booking.customerName} (${booking.customerPhone})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = if (currentStatus == BookingStatus.COMPLETED) AvailableGreenBg else BusyAmberBg,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = currentStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (currentStatus == BookingStatus.COMPLETED) AvailableGreen else BusyAmber,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = "Worker: ${booking.workerName} • Task: ${booking.serviceTask}",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Address: ${booking.villageAddress} • ${booking.scheduledDate} (${booking.slotEnum().label})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Estimated Charge: ₹${booking.estimatedCharge}" +
                    if (booking.appliedOfferCode.isNotBlank()) " (Offer ${booking.appliedOfferCode})" else "",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BookingStatus.entries.forEach { st ->
                    FilterChip(
                        selected = currentStatus == st,
                        onClick = { onUpdateStatus(st) },
                        label = { Text(st.label) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminReviewCard(
    review: Review,
    workerName: String,
    onReplyOrEdit: () -> Unit,
    onToggleVisible: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${review.reviewerName} → $workerName",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        repeat(review.rating.toInt().coerceIn(1, 5)) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = AmberTertiary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (review.visible) "Public" else "Hidden",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (review.visible) AvailableGreen else MaterialTheme.colorScheme.error
                        )
                    }
                }
                Row {
                    IconButton(onClick = onToggleVisible, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            imageVector = if (review.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = "Toggle visibility"
                        )
                    }
                    IconButton(onClick = onReplyOrEdit, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = "Reply to review")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete review",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            Text(text = review.comment, style = MaterialTheme.typography.bodyMedium)
            if (review.adminReply.isNotBlank()) {
                Text(
                    text = "Your Reply: ${review.adminReply}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun AdminOfferCard(
    offer: Offer,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${offer.title} (${offer.code})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${offer.badgeText()} • Min ₹${offer.minOrderAmount}" +
                            if (offer.newCustomerOnly) " • New Customers Only" else " • All Customers",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = offer.active, onCheckedChange = { onToggleActive() })
            }
            if (offer.description.isNotBlank()) {
                Text(text = offer.description, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onEdit, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit")
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete offer",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
