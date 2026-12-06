package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.Booking
import com.example.data.model.BookingSlot
import com.example.data.model.BookingStatus
import com.example.data.model.DiscountType
import com.example.data.model.Offer
import com.example.data.model.Review
import com.example.data.model.Worker
import com.example.data.model.WorkerAvailability
import com.example.data.model.WorkerTrade
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ApnoFixRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "ankhiyakanaram@gmail.com"
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    suspend fun checkIsAdmin(uid: String, email: String?, emailVerified: Boolean): Boolean {
        if (uid.isBlank()) return false
        if (emailVerified && email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
            return true
        }
        return try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$uid")
            false
        }
    }

    fun observeWorkers(isAdmin: Boolean): Flow<List<Worker>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("workers")
        } else {
            db.collection("workers").whereEqualTo("active", true)
        }
        query.snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Worker::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(
                    compareBy<Worker> {
                        when (it.availabilityEnum()) {
                            WorkerAvailability.AVAILABLE -> 0
                            WorkerAvailability.BUSY -> 1
                            WorkerAvailability.OFF_DUTY -> 2
                        }
                    }.thenBy { it.name.lowercase() }
                )
            }
            .catch { error ->
                logFlowErrorIfSignedIn(error, uid, "workers")
                throw error
            }
            .collect { emit(it) }
    }

    fun observeOffers(isAdmin: Boolean): Flow<List<Offer>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("offers")
        } else {
            db.collection("offers").whereEqualTo("active", true)
        }
        query.snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Offer::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logFlowErrorIfSignedIn(error, uid, "offers")
                throw error
            }
            .collect { emit(it) }
    }

    fun observeBookings(userId: String, isAdmin: Boolean): Flow<List<Booking>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("bookings")
        } else {
            db.collection("bookings").whereEqualTo("userId", userId)
        }
        query.snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Booking::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logFlowErrorIfSignedIn(error, uid, "bookings")
                throw error
            }
            .collect { emit(it) }
    }

    fun observeReviews(isAdmin: Boolean): Flow<List<Review>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("reviews")
        } else {
            db.collection("reviews").whereEqualTo("visible", true)
        }
        query.snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Review::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logFlowErrorIfSignedIn(error, uid, "reviews")
                throw error
            }
            .collect { emit(it) }
    }

    private fun logFlowErrorIfSignedIn(error: Throwable, expectedUid: String, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
    }

    // --- ADMIN WORKER MANAGEMENT ---

    suspend fun saveWorker(worker: Worker, isNew: Boolean): Result<Unit> {
        var docPath = "workers"
        return try {
            val uid = requireUserId()
            val cleanName = worker.name.trim()
            val cleanArea = worker.area.trim()
            val cleanBio = worker.bio.trim().take(300)
            require(cleanName.length in 2..60) { "Worker name must be 2 to 60 characters." }
            require(cleanArea.length in 2..80) { "Village/area must be 2 to 80 characters." }
            require(worker.experienceYears in 0L..60L) { "Experience must be 0 to 60 years." }
            require(worker.visitCharge in 0L..10000L) { "Visit charge must be ₹0 to ₹10,000." }
            val cleanSkills = worker.skills.map { it.trim() }.filter { it.isNotBlank() }.take(8)

            if (isNew) {
                val docRef = db.collection("workers").document()
                docPath = docRef.path
                val payload = mapOf(
                    "ownerId" to uid,
                    "name" to cleanName,
                    "trade" to WorkerTrade.fromRaw(worker.trade).name,
                    "area" to cleanArea,
                    "experienceYears" to worker.experienceYears,
                    "visitCharge" to worker.visitCharge,
                    "availability" to WorkerAvailability.fromRaw(worker.availability).name,
                    "bio" to cleanBio,
                    "skills" to cleanSkills,
                    "active" to worker.active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                require(worker.id.isNotBlank()) { "Worker ID missing." }
                val docRef = db.collection("workers").document(worker.id)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "trade" to WorkerTrade.fromRaw(worker.trade).name,
                        "area" to cleanArea,
                        "experienceYears" to worker.experienceYears,
                        "visitCharge" to worker.visitCharge,
                        "availability" to WorkerAvailability.fromRaw(worker.availability).name,
                        "bio" to cleanBio,
                        "skills" to cleanSkills,
                        "active" to worker.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateWorkerAvailability(workerId: String, availability: WorkerAvailability): Result<Unit> {
        val docPath = "workers/$workerId"
        return try {
            requireUserId()
            require(workerId.isNotBlank()) { "Worker ID missing." }
            db.collection("workers").document(workerId)
                .update(
                    mapOf(
                        "availability" to availability.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWorker(workerId: String): Result<Unit> {
        val docPath = "workers/$workerId"
        return try {
            requireUserId()
            require(workerId.isNotBlank()) { "Worker ID missing." }
            db.collection("workers").document(workerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- ADMIN OFFER MANAGEMENT ---

    suspend fun saveOffer(offer: Offer, isNew: Boolean): Result<Unit> {
        var docPath = "offers"
        return try {
            val uid = requireUserId()
            val cleanTitle = offer.title.trim()
            val cleanCode = offer.code.trim().uppercase()
            val cleanDesc = offer.description.trim().take(240)
            val type = DiscountType.fromRaw(offer.discountType)
            require(cleanTitle.length in 3..80) { "Offer title must be 3 to 80 characters." }
            require(cleanCode.length in 3..20) { "Offer code must be 3 to 20 characters." }
            if (type == DiscountType.FLAT) {
                require(offer.discountValue in 1L..5000L) { "Flat discount must be ₹1 to ₹5000." }
            } else {
                require(offer.discountValue in 1L..90L) { "Percent discount must be 1% to 90%." }
            }
            require(offer.minOrderAmount in 0L..50000L) { "Minimum order must be ₹0 to ₹50,000." }

            if (isNew) {
                val docRef = db.collection("offers").document()
                docPath = docRef.path
                val payload = mapOf(
                    "ownerId" to uid,
                    "title" to cleanTitle,
                    "code" to cleanCode,
                    "description" to cleanDesc,
                    "discountType" to type.name,
                    "discountValue" to offer.discountValue,
                    "minOrderAmount" to offer.minOrderAmount,
                    "newCustomerOnly" to offer.newCustomerOnly,
                    "active" to offer.active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                require(offer.id.isNotBlank()) { "Offer ID missing." }
                val docRef = db.collection("offers").document(offer.id)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "code" to cleanCode,
                        "description" to cleanDesc,
                        "discountType" to type.name,
                        "discountValue" to offer.discountValue,
                        "minOrderAmount" to offer.minOrderAmount,
                        "newCustomerOnly" to offer.newCustomerOnly,
                        "active" to offer.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleOfferActive(offerId: String, active: Boolean): Result<Unit> {
        val docPath = "offers/$offerId"
        return try {
            requireUserId()
            require(offerId.isNotBlank()) { "Offer ID missing." }
            db.collection("offers").document(offerId)
                .update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteOffer(offerId: String): Result<Unit> {
        val docPath = "offers/$offerId"
        return try {
            requireUserId()
            require(offerId.isNotBlank()) { "Offer ID missing." }
            db.collection("offers").document(offerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- BOOKINGS (CUSTOMER & ADMIN) ---

    suspend fun createBooking(
        worker: Worker,
        customerName: String,
        customerPhone: String,
        villageAddress: String,
        serviceTask: String,
        slot: BookingSlot,
        scheduledDate: String,
        notes: String,
        appliedOffer: Offer?
    ): Result<Unit> {
        var docPath = "bookings"
        return try {
            val uid = requireUserId()
            val cleanName = customerName.trim()
            val cleanPhone = customerPhone.trim()
            val cleanAddress = villageAddress.trim()
            val cleanTask = serviceTask.trim()
            val cleanDate = scheduledDate.trim()
            val cleanNotes = notes.trim().take(300)

            require(worker.id.isNotBlank()) { "Please select a valid worker." }
            require(cleanName.length in 2..60) { "Please enter your full name (2–60 chars)." }
            require(cleanPhone.length in 8..15) { "Please enter a valid 10-digit mobile number." }
            require(cleanAddress.length in 4..160) { "Please enter your village / ward address." }
            require(cleanTask.length in 2..80) { "Please select or describe the work needed." }
            require(cleanDate.length in 4..30) { "Please pick a date for the visit." }

            val discount = appliedOffer?.computeDiscount(worker.visitCharge) ?: 0L
            val finalEstimate = (worker.visitCharge - discount).coerceAtLeast(0L)

            val docRef = db.collection("bookings").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "customerName" to cleanName,
                "customerPhone" to cleanPhone,
                "villageAddress" to cleanAddress,
                "workerId" to worker.id,
                "workerName" to worker.name.take(60),
                "workerTrade" to WorkerTrade.fromRaw(worker.trade).name,
                "serviceTask" to cleanTask,
                "preferredSlot" to slot.name,
                "scheduledDate" to cleanDate,
                "notes" to cleanNotes,
                "appliedOfferCode" to (appliedOffer?.code?.take(24) ?: ""),
                "discountAmount" to discount.coerceIn(0L, 5000L),
                "estimatedCharge" to finalEstimate.coerceIn(0L, 50000L),
                "status" to BookingStatus.PENDING.name,
                "reviewed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelBooking(bookingId: String): Result<Unit> {
        val docPath = "bookings/$bookingId"
        return try {
            requireUserId()
            require(bookingId.isNotBlank()) { "Booking ID missing." }
            db.collection("bookings").document(bookingId)
                .update(
                    mapOf(
                        "status" to BookingStatus.CANCELLED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBookingStatus(
        bookingId: String,
        status: BookingStatus,
        estimatedCharge: Long
    ): Result<Unit> {
        val docPath = "bookings/$bookingId"
        return try {
            requireUserId()
            require(bookingId.isNotBlank()) { "Booking ID missing." }
            require(estimatedCharge in 0L..50000L) { "Charge must be ₹0 to ₹50,000." }
            db.collection("bookings").document(bookingId)
                .update(
                    mapOf(
                        "status" to status.name,
                        "estimatedCharge" to estimatedCharge,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- REVIEWS (CUSTOMER & ADMIN MODERATION) ---

    suspend fun submitReview(
        workerId: String,
        bookingId: String?,
        reviewerName: String,
        rating: Long,
        comment: String
    ): Result<Unit> {
        var docPath = "reviews"
        return try {
            val uid = requireUserId()
            val cleanName = reviewerName.trim().ifBlank { "Villager" }.take(60)
            val cleanComment = comment.trim()
            require(workerId.isNotBlank()) { "Worker ID missing." }
            require(cleanName.length >= 2) { "Reviewer name must be at least 2 characters." }
            require(rating in 1L..5L) { "Rating must be 1 to 5 stars." }
            require(cleanComment.length in 2..400) { "Review comment must be 2 to 400 characters." }

            val docRef = db.collection("reviews").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "workerId" to workerId,
                "bookingId" to (bookingId ?: ""),
                "reviewerName" to cleanName,
                "rating" to rating,
                "comment" to cleanComment,
                "visible" to true,
                "adminReply" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            if (!bookingId.isNullOrBlank()) {
                db.collection("bookings").document(bookingId)
                    .update(
                        mapOf(
                            "reviewed" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun moderateReview(
        reviewId: String,
        visible: Boolean,
        adminReply: String
    ): Result<Unit> {
        val docPath = "reviews/$reviewId"
        return try {
            requireUserId()
            require(reviewId.isNotBlank()) { "Review ID missing." }
            db.collection("reviews").document(reviewId)
                .update(
                    mapOf(
                        "visible" to visible,
                        "adminReply" to adminReply.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteReview(reviewId: String): Result<Unit> {
        val docPath = "reviews/$reviewId"
        return try {
            requireUserId()
            require(reviewId.isNotBlank()) { "Review ID missing." }
            db.collection("reviews").document(reviewId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- ADMIN STARTER SETUP ---

    suspend fun seedStarterVillageData(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            val starterWorkers = listOf(
                mapOf(
                    "ownerId" to uid,
                    "name" to "Ramesh Vishwakarma",
                    "trade" to WorkerTrade.ELECTRICIAN.name,
                    "area" to "Main Bazaar & Ward 1–3",
                    "experienceYears" to 9L,
                    "visitCharge" to 150L,
                    "availability" to WorkerAvailability.AVAILABLE.name,
                    "bio" to "House wiring, inverter setup, MCB faults & agricultural starter repair.",
                    "skills" to listOf("House Wiring", "MCB & Fuse", "Inverter", "Motor Starter"),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "ownerId" to uid,
                    "name" to "Suresh Choudhary",
                    "trade" to WorkerTrade.PLUMBER.name,
                    "area" to "Bus Stand & Ward 4–6",
                    "experienceYears" to 7L,
                    "visitCharge" to 150L,
                    "availability" to WorkerAvailability.AVAILABLE.name,
                    "bio" to "Overhead tank fitting, submersible pipe repair, taps & bathroom leakage.",
                    "skills" to listOf("Pipe Leakage", "Tank Fitting", "Tap Repair", "Submersible"),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "ownerId" to uid,
                    "name" to "Mahesh Prajapat",
                    "trade" to WorkerTrade.BOTH.name,
                    "area" to "Panchayat Chowk & Nearby",
                    "experienceYears" to 11L,
                    "visitCharge" to 200L,
                    "availability" to WorkerAvailability.BUSY.name,
                    "bio" to "All-in-one water pump wiring, borewell motor & home plumbing solutions.",
                    "skills" to listOf("Water Pump", "Borewell Wiring", "Cooler Motor", "Pipe Fitting"),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                mapOf(
                    "ownerId" to uid,
                    "name" to "Dinesh Sharma",
                    "trade" to WorkerTrade.ELECTRICIAN.name,
                    "area" to "School Road & East Colony",
                    "experienceYears" to 5L,
                    "visitCharge" to 120L,
                    "availability" to WorkerAvailability.AVAILABLE.name,
                    "bio" to "Fast service for ceiling fans, switches, tube lights, and socket repair.",
                    "skills" to listOf("Ceiling Fan", "Switchboard", "LED Fitting", "Earthing"),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            starterWorkers.forEach { payload ->
                val ref = db.collection("workers").document()
                batch.set(ref, payload)
            }

            val welcomeOfferRef = db.collection("offers").document()
            batch.set(
                welcomeOfferRef,
                mapOf(
                    "ownerId" to uid,
                    "title" to "New Customer Welcome Offer",
                    "code" to "APNO50",
                    "description" to "Get ₹50 instant discount on your very first electric or plumbing visit in the village!",
                    "discountType" to DiscountType.FLAT.name,
                    "discountValue" to 50L,
                    "minOrderAmount" to 100L,
                    "newCustomerOnly" to true,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "workers,offers")
            Result.failure(e)
        }
    }
}
