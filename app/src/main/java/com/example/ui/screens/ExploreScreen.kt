package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BookingSlot
import com.example.data.model.Offer
import com.example.data.model.Review
import com.example.data.model.UiState
import com.example.data.model.Worker
import com.example.data.model.WorkerAvailability
import com.example.data.model.WorkerRatingSummary
import com.example.data.model.WorkerTrade
import com.example.ui.components.OfferBannerCard
import com.example.ui.components.WorkerDetailSheet
import com.example.ui.components.WorkerProfileCard

enum class TradeFilter(val label: String) {
    ALL("All"),
    ELECTRICIAN("Electricians"),
    PLUMBER("Plumbers")
}

@Composable
fun ExploreScreen(
    workersState: UiState<List<Worker>>,
    offersState: UiState<List<Offer>>,
    reviewsState: UiState<List<Review>>,
    workerRatings: Map<String, WorkerRatingSummary>,
    isNewCustomer: Boolean,
    isAdmin: Boolean,
    isSubmitting: Boolean,
    userName: String,
    onCreateBooking: (
        worker: Worker,
        customerName: String,
        customerPhone: String,
        villageAddress: String,
        serviceTask: String,
        slot: BookingSlot,
        scheduledDate: String,
        notes: String,
        appliedOffer: Offer?
    ) -> Unit,
    onSubmitReview: (workerId: String, reviewerName: String, rating: Long, comment: String) -> Unit,
    onOpenAdminDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTrade by remember { mutableStateOf(TradeFilter.ALL) }
    var availableOnly by remember { mutableStateOf(false) }

    var detailWorker by remember { mutableStateOf<Worker?>(null) }
    var bookingWorker by remember { mutableStateOf<Worker?>(null) }
    var reviewTargetWorker by remember { mutableStateOf<Worker?>(null) }

    BackHandler(enabled = detailWorker != null || bookingWorker != null || reviewTargetWorker != null) {
        when {
            reviewTargetWorker != null -> reviewTargetWorker = null
            bookingWorker != null -> bookingWorker = null
            detailWorker != null -> detailWorker = null
        }
    }

    val workers = (workersState as? UiState.Success)?.data ?: emptyList()
    val visibleWorkers = remember(workers, searchQuery, selectedTrade, availableOnly) {
        workers.filter { it.active }.filter { worker ->
            val tradeMatch = when (selectedTrade) {
                TradeFilter.ALL -> true
                TradeFilter.ELECTRICIAN -> worker.tradeEnum() == WorkerTrade.ELECTRICIAN || worker.tradeEnum() == WorkerTrade.BOTH
                TradeFilter.PLUMBER -> worker.tradeEnum() == WorkerTrade.PLUMBER || worker.tradeEnum() == WorkerTrade.BOTH
            }
            val availMatch = !availableOnly || worker.availabilityEnum() == WorkerAvailability.AVAILABLE
            val queryMatch = searchQuery.isBlank() ||
                worker.name.contains(searchQuery, ignoreCase = true) ||
                worker.area.contains(searchQuery, ignoreCase = true) ||
                worker.skills.any { it.contains(searchQuery, ignoreCase = true) }
            tradeMatch && availMatch && queryMatch
        }
    }

    val activeOffers = ((offersState as? UiState.Success)?.data ?: emptyList()).filter { it.active }
    val allVisibleReviews = ((reviewsState as? UiState.Success)?.data ?: emptyList()).filter { it.visible }
    val availableCount = workers.count { it.active && it.availabilityEnum() == WorkerAvailability.AVAILABLE }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Namaste, ${userName.substringBefore(" ").ifBlank { "Friend" }}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Need an Electrician or Plumber?",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "$availableCount workers available in your village",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_village),
                        contentDescription = "Village repair workers",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }
        }

        if (activeOffers.isNotEmpty()) {
            item {
                val primaryOffer = activeOffers.firstOrNull { !it.newCustomerOnly || isNewCustomer }
                    ?: activeOffers.first()
                OfferBannerCard(
                    offer = primaryOffer,
                    isNewCustomer = isNewCustomer,
                    onActionClick = {
                        val firstAvail = visibleWorkers.firstOrNull {
                            it.availabilityEnum() != WorkerAvailability.OFF_DUTY
                        } ?: visibleWorkers.firstOrNull()
                        if (firstAvail != null) {
                            bookingWorker = firstAvail
                        }
                    }
                )
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TradeQuickCard(
                    title = "Electrician",
                    subtitle = "Wiring, Fan, MCB",
                    imageRes = R.drawable.img_electrician,
                    selected = selectedTrade == TradeFilter.ELECTRICIAN,
                    onClick = {
                        selectedTrade = if (selectedTrade == TradeFilter.ELECTRICIAN) TradeFilter.ALL else TradeFilter.ELECTRICIAN
                    },
                    modifier = Modifier.weight(1f)
                )
                TradeQuickCard(
                    title = "Plumber",
                    subtitle = "Pipes, Tap, Tank",
                    imageRes = R.drawable.img_plumber,
                    selected = selectedTrade == TradeFilter.PLUMBER,
                    onClick = {
                        selectedTrade = if (selectedTrade == TradeFilter.PLUMBER) TradeFilter.ALL else TradeFilter.PLUMBER
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search by name, ward, or repair skill...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("worker_search_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TradeFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedTrade == filter,
                        onClick = { selectedTrade = filter },
                        label = { Text(filter.label) }
                    )
                }
                FilterChip(
                    selected = availableOnly,
                    onClick = { availableOnly = !availableOnly },
                    leadingIcon = if (availableOnly) {
                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    label = { Text("Available") }
                )
            }
        }

        when (workersState) {
            is UiState.Loading -> {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp)
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = workersState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                if (visibleWorkers.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Build,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = if (workers.isEmpty()) "No village workers listed yet" else "No workers match your filter",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (workers.isEmpty() && isAdmin) {
                                        "Open your Owner Dashboard to add workers or set up starter team."
                                    } else {
                                        "Try clearing your search or switching category filters."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (workers.isEmpty() && isAdmin) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(onClick = onOpenAdminDashboard) {
                                        Text("Open Owner Dashboard")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(visibleWorkers, key = { it.id }) { worker ->
                        WorkerProfileCard(
                            worker = worker,
                            ratingSummary = workerRatings[worker.id] ?: WorkerRatingSummary(),
                            onViewProfile = { detailWorker = worker },
                            onBookNow = { bookingWorker = worker }
                        )
                    }
                }
            }
        }
    }

    detailWorker?.let { worker ->
        val workerReviews = allVisibleReviews.filter { it.workerId == worker.id }
        WorkerDetailSheet(
            worker = worker,
            ratingSummary = workerRatings[worker.id] ?: WorkerRatingSummary(),
            reviews = workerReviews,
            onDismiss = { detailWorker = null },
            onBookNow = {
                detailWorker = null
                bookingWorker = worker
            },
            onWriteReview = {
                reviewTargetWorker = worker
            }
        )
    }

    bookingWorker?.let { worker ->
        BookWorkerSheet(
            worker = worker,
            defaultCustomerName = userName,
            activeOffers = activeOffers,
            isNewCustomer = isNewCustomer,
            isSubmitting = isSubmitting,
            onDismiss = { bookingWorker = null },
            onConfirmBooking = { cName, cPhone, address, task, slot, date, notes, offer ->
                onCreateBooking(worker, cName, cPhone, address, task, slot, date, notes, offer)
                bookingWorker = null
            }
        )
    }

    reviewTargetWorker?.let { worker ->
        WriteReviewDialog(
            workerName = worker.name,
            defaultReviewerName = userName,
            onDismiss = { reviewTargetWorker = null },
            onSubmit = { name, rating, comment ->
                onSubmitReview(worker.id, name, rating, comment)
                reviewTargetWorker = null
            }
        )
    }
}

@Composable
private fun TradeQuickCard(
    title: String,
    subtitle: String,
    imageRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 4.dp else 1.dp),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
