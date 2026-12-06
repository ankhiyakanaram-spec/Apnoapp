package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class WorkerTrade(val label: String) {
    ELECTRICIAN("Electrician"),
    PLUMBER("Plumber"),
    BOTH("Electric & Plumbing");

    companion object {
        fun fromRaw(raw: String): WorkerTrade =
            entries.firstOrNull { it.name == raw } ?: ELECTRICIAN
    }
}

enum class WorkerAvailability(val label: String) {
    AVAILABLE("Available Now"),
    BUSY("Busy on Job"),
    OFF_DUTY("Off Duty");

    companion object {
        fun fromRaw(raw: String): WorkerAvailability =
            entries.firstOrNull { it.name == raw } ?: AVAILABLE
    }
}

enum class DiscountType(val label: String) {
    FLAT("Flat ₹ Off"),
    PERCENT("% Off");

    companion object {
        fun fromRaw(raw: String): DiscountType =
            entries.firstOrNull { it.name == raw } ?: FLAT
    }
}

enum class BookingSlot(val label: String, val timeHint: String) {
    MORNING("Morning", "8 AM – 12 PM"),
    AFTERNOON("Afternoon", "12 PM – 4 PM"),
    EVENING("Evening", "4 PM – 8 PM"),
    EMERGENCY("Urgent", "Within 1–2 hrs");

    companion object {
        fun fromRaw(raw: String): BookingSlot =
            entries.firstOrNull { it.name == raw } ?: MORNING
    }
}

enum class BookingStatus(val label: String) {
    PENDING("Pending"),
    CONFIRMED("Confirmed"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String): BookingStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class Worker(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val trade: String = WorkerTrade.ELECTRICIAN.name,
    val area: String = "",
    val experienceYears: Long = 1L,
    val visitCharge: Long = 150L,
    val availability: String = WorkerAvailability.AVAILABLE.name,
    val bio: String = "",
    val skills: List<String> = emptyList(),
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun tradeEnum(): WorkerTrade = WorkerTrade.fromRaw(trade)
    fun availabilityEnum(): WorkerAvailability = WorkerAvailability.fromRaw(availability)
}

@Keep
@IgnoreExtraProperties
data class Offer(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val title: String = "",
    val code: String = "",
    val description: String = "",
    val discountType: String = DiscountType.FLAT.name,
    val discountValue: Long = 50L,
    val minOrderAmount: Long = 0L,
    val newCustomerOnly: Boolean = true,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun discountTypeEnum(): DiscountType = DiscountType.fromRaw(discountType)

    fun computeDiscount(baseAmount: Long): Long {
        if (!active || baseAmount < minOrderAmount) return 0L
        return when (discountTypeEnum()) {
            DiscountType.FLAT -> discountValue.coerceAtMost(baseAmount)
            DiscountType.PERCENT -> ((baseAmount * discountValue) / 100L).coerceAtMost(baseAmount)
        }
    }

    fun badgeText(): String = when (discountTypeEnum()) {
        DiscountType.FLAT -> "₹$discountValue OFF"
        DiscountType.PERCENT -> "$discountValue% OFF"
    }
}

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val villageAddress: String = "",
    val workerId: String = "",
    val workerName: String = "",
    val workerTrade: String = WorkerTrade.ELECTRICIAN.name,
    val serviceTask: String = "",
    val preferredSlot: String = BookingSlot.MORNING.name,
    val scheduledDate: String = "",
    val notes: String = "",
    val appliedOfferCode: String = "",
    val discountAmount: Long = 0L,
    val estimatedCharge: Long = 0L,
    val status: String = BookingStatus.PENDING.name,
    val reviewed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun tradeEnum(): WorkerTrade = WorkerTrade.fromRaw(workerTrade)
    fun slotEnum(): BookingSlot = BookingSlot.fromRaw(preferredSlot)
    fun statusEnum(): BookingStatus = BookingStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class Review(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workerId: String = "",
    val bookingId: String = "",
    val reviewerName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val visible: Boolean = true,
    val adminReply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class WorkerRatingSummary(
    val average: Double = 0.0,
    val count: Int = 0
)
