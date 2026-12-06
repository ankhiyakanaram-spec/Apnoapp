package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Booking
import com.example.data.model.BookingSlot
import com.example.data.model.BookingStatus
import com.example.data.model.Offer
import com.example.data.model.Review
import com.example.data.model.UiState
import com.example.data.model.Worker
import com.example.data.model.WorkerAvailability
import com.example.data.model.WorkerRatingSummary
import com.example.data.repository.ApnoFixRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ApnoFixViewModel(
    private val repository: ApnoFixRepository,
    val currentUserId: String,
    val currentUserEmail: String?,
    private val isEmailVerified: Boolean,
    val currentDisplayName: String
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(
        isEmailVerified && currentUserEmail.equals(
            ApnoFixRepository.BOOTSTRAPPED_ADMIN_EMAIL,
            ignoreCase = true
        )
    )
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val verifiedAdmin = repository.checkIsAdmin(currentUserId, currentUserEmail, isEmailVerified)
            _isAdmin.value = verifiedAdmin
        }
    }

    val workersState: StateFlow<UiState<List<Worker>>> = _isAdmin
        .flatMapLatest { admin ->
            repository.observeWorkers(admin).toUiState("Failed to load workers")
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val offersState: StateFlow<UiState<List<Offer>>> = _isAdmin
        .flatMapLatest { admin ->
            repository.observeOffers(admin).toUiState("Failed to load offers")
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val bookingsState: StateFlow<UiState<List<Booking>>> = _isAdmin
        .flatMapLatest { admin ->
            repository.observeBookings(currentUserId, admin).toUiState("Failed to load bookings")
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val reviewsState: StateFlow<UiState<List<Review>>> = _isAdmin
        .flatMapLatest { admin ->
            repository.observeReviews(admin).toUiState("Failed to load reviews")
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val workerRatings: StateFlow<Map<String, WorkerRatingSummary>> = reviewsState
        .map { state ->
            val reviews = (state as? UiState.Success)?.data ?: emptyList()
            reviews.filter { it.visible }
                .groupBy { it.workerId }
                .mapValues { (_, list) ->
                    val avg = if (list.isEmpty()) 0.0 else list.map { it.rating }.average()
                    WorkerRatingSummary(average = avg, count = list.size)
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

    val isNewCustomer: StateFlow<Boolean> = bookingsState
        .map { state ->
            val bookings = (state as? UiState.Success)?.data ?: emptyList()
            val ownNonCancelled = bookings.count {
                it.userId == currentUserId && it.statusEnum() != BookingStatus.CANCELLED
            }
            ownNonCancelled == 0
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = true
        )

    private fun <T> Flow<T>.toUiState(fallbackError: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    private fun launchAction(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = block()
            _isSubmitting.value = false
            result.onSuccess {
                _actionMessage.value = successMsg
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Action failed. Please try again."
            }
        }
    }

    fun createBooking(
        worker: Worker,
        customerName: String,
        customerPhone: String,
        villageAddress: String,
        serviceTask: String,
        slot: BookingSlot,
        scheduledDate: String,
        notes: String,
        appliedOffer: Offer?
    ) {
        launchAction("Booking submitted! Worker will confirm shortly.") {
            repository.createBooking(
                worker = worker,
                customerName = customerName,
                customerPhone = customerPhone,
                villageAddress = villageAddress,
                serviceTask = serviceTask,
                slot = slot,
                scheduledDate = scheduledDate,
                notes = notes,
                appliedOffer = appliedOffer
            )
        }
    }

    fun cancelBooking(bookingId: String) {
        launchAction("Booking cancelled.") {
            repository.cancelBooking(bookingId)
        }
    }

    fun submitReview(
        workerId: String,
        bookingId: String?,
        reviewerName: String,
        rating: Long,
        comment: String
    ) {
        launchAction("Thank you! Your review has been published.") {
            repository.submitReview(
                workerId = workerId,
                bookingId = bookingId,
                reviewerName = reviewerName,
                rating = rating,
                comment = comment
            )
        }
    }

    // --- ADMIN ACTIONS ---

    fun saveWorker(worker: Worker, isNew: Boolean) {
        launchAction(if (isNew) "Worker added to ApnoFix." else "Worker profile updated.") {
            repository.saveWorker(worker, isNew)
        }
    }

    fun updateWorkerAvailability(workerId: String, availability: WorkerAvailability) {
        launchAction("Availability updated to ${availability.label}.") {
            repository.updateWorkerAvailability(workerId, availability)
        }
    }

    fun deleteWorker(workerId: String) {
        launchAction("Worker removed.") {
            repository.deleteWorker(workerId)
        }
    }

    fun saveOffer(offer: Offer, isNew: Boolean) {
        launchAction(if (isNew) "New offer published!" else "Offer updated.") {
            repository.saveOffer(offer, isNew)
        }
    }

    fun toggleOfferActive(offerId: String, active: Boolean) {
        launchAction(if (active) "Offer activated." else "Offer paused.") {
            repository.toggleOfferActive(offerId, active)
        }
    }

    fun deleteOffer(offerId: String) {
        launchAction("Offer deleted.") {
            repository.deleteOffer(offerId)
        }
    }

    fun updateBookingStatus(bookingId: String, status: BookingStatus, estimatedCharge: Long) {
        launchAction("Booking marked as ${status.label}.") {
            repository.updateBookingStatus(bookingId, status, estimatedCharge)
        }
    }

    fun moderateReview(reviewId: String, visible: Boolean, adminReply: String) {
        launchAction("Review moderation saved.") {
            repository.moderateReview(reviewId, visible, adminReply)
        }
    }

    fun deleteReview(reviewId: String) {
        launchAction("Review deleted.") {
            repository.deleteReview(reviewId)
        }
    }

    fun seedStarterVillageData() {
        launchAction("Starter village team and welcome offer added!") {
            repository.seedStarterVillageData()
        }
    }

    private companion object {
        const val TAG = "ApnoFixVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
