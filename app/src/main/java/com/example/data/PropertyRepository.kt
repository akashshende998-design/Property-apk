package com.example.data

import android.content.Context
import com.example.R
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PropertyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun currentDisplayName(): String {
        val user = auth.currentUser
        val raw = user?.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: user?.email?.substringBefore("@")?.trim()?.takeIf { it.isNotEmpty() }
            ?: "PropDeal Member"
        return raw.take(80)
    }

    fun observePublicProperties(): Flow<List<PropertyListing>> = flow {
        requireUserId()
        emitAll(
            db.collection(COLLECTION_PROPERTIES)
                .whereEqualTo("visibility", ListingVisibility.PUBLIC.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PropertyListing::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, COLLECTION_PROPERTIES)
                    throw error
                }
        )
    }

    fun observeMyListings(userId: String): Flow<List<PropertyListing>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        emitAll(
            db.collection(COLLECTION_PROPERTIES)
                .whereEqualTo("sellerId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PropertyListing::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, COLLECTION_PROPERTIES)
                    throw error
                }
        )
    }

    fun observeIncomingDeals(sellerId: String): Flow<List<PropertyDeal>> = flow {
        val uid = requireUserId()
        check(uid == sellerId) { "Signed-in user mismatch" }
        emitAll(
            db.collection(COLLECTION_DEALS)
                .whereEqualTo("sellerId", sellerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PropertyDeal::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, COLLECTION_DEALS)
                    throw error
                }
        )
    }

    fun observeOutgoingDeals(buyerId: String): Flow<List<PropertyDeal>> = flow {
        val uid = requireUserId()
        check(uid == buyerId) { "Signed-in user mismatch" }
        emitAll(
            db.collection(COLLECTION_DEALS)
                .whereEqualTo("buyerId", buyerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PropertyDeal::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, COLLECTION_DEALS)
                    throw error
                }
        )
    }

    fun observeSavedPropertyIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "$COLLECTION_USERS/$userId/$SUBCOLLECTION_SAVED"
        emitAll(
            db.collection(COLLECTION_USERS)
                .document(userId)
                .collection(SUBCOLLECTION_SAVED)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedProperty::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).mapNotNull { it.propertyId.takeIf(String::isNotBlank) }.toSet()
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createProperty(
        title: String,
        propertyType: PropertyType,
        price: Long,
        areaSqFt: Long,
        bedrooms: Long,
        bathrooms: Long,
        city: String,
        locality: String,
        description: String,
        imageKey: PropertyImageKey
    ): Result<String> {
        var docPath = COLLECTION_PROPERTIES
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanCity = city.trim()
            val cleanLocality = locality.trim()
            val cleanDescription = description.trim()
            validatePropertyFields(
                cleanTitle, price, areaSqFt, bedrooms, bathrooms, cleanCity, cleanLocality, cleanDescription
            )

            val docRef = db.collection(COLLECTION_PROPERTIES).document()
            docPath = docRef.path
            val payload = mapOf(
                "sellerId" to uid,
                "sellerName" to currentDisplayName(),
                "title" to cleanTitle,
                "propertyType" to propertyType.name,
                "price" to price,
                "areaSqFt" to areaSqFt,
                "bedrooms" to bedrooms,
                "bathrooms" to bathrooms,
                "city" to cleanCity,
                "locality" to cleanLocality,
                "description" to cleanDescription,
                "imageKey" to imageKey.name,
                "listingStatus" to ListingStatus.ACTIVE.name,
                "visibility" to ListingVisibility.PUBLIC.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProperty(
        propertyId: String,
        title: String,
        propertyType: PropertyType,
        price: Long,
        areaSqFt: Long,
        bedrooms: Long,
        bathrooms: Long,
        city: String,
        locality: String,
        description: String,
        imageKey: PropertyImageKey,
        visibility: ListingVisibility
    ): Result<Unit> {
        val docPath = "$COLLECTION_PROPERTIES/$propertyId"
        return try {
            requireUserId()
            require(propertyId.isNotBlank()) { "Property ID cannot be blank." }
            val cleanTitle = title.trim()
            val cleanCity = city.trim()
            val cleanLocality = locality.trim()
            val cleanDescription = description.trim()
            validatePropertyFields(
                cleanTitle, price, areaSqFt, bedrooms, bathrooms, cleanCity, cleanLocality, cleanDescription
            )

            db.collection(COLLECTION_PROPERTIES).document(propertyId)
                .update(
                    mapOf(
                        "title" to cleanTitle,
                        "propertyType" to propertyType.name,
                        "price" to price,
                        "areaSqFt" to areaSqFt,
                        "bedrooms" to bedrooms,
                        "bathrooms" to bathrooms,
                        "city" to cleanCity,
                        "locality" to cleanLocality,
                        "description" to cleanDescription,
                        "imageKey" to imageKey.name,
                        "visibility" to visibility.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleVisibility(propertyId: String, newVisibility: ListingVisibility): Result<Unit> {
        val docPath = "$COLLECTION_PROPERTIES/$propertyId"
        return try {
            requireUserId()
            require(propertyId.isNotBlank()) { "Property ID cannot be blank." }
            db.collection(COLLECTION_PROPERTIES).document(propertyId)
                .update(
                    mapOf(
                        "visibility" to newVisibility.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProperty(propertyId: String): Result<Unit> {
        val docPath = "$COLLECTION_PROPERTIES/$propertyId"
        return try {
            requireUserId()
            require(propertyId.isNotBlank()) { "Property ID cannot be blank." }
            db.collection(COLLECTION_PROPERTIES).document(propertyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitDealOffer(
        property: PropertyListing,
        offerPrice: Long,
        note: String
    ): Result<String> {
        var docPath = COLLECTION_DEALS
        return try {
            val buyerId = requireUserId()
            require(property.id.isNotBlank()) { "Property ID cannot be blank." }
            require(property.sellerId != buyerId) { "You cannot make an offer on your own listing." }
            require(property.safeStatus() != ListingStatus.SOLD) { "This property is already sold." }
            require(offerPrice in 1L..MAX_PRICE) { "Offer price must be greater than 0." }
            val cleanNote = note.trim()
            require(cleanNote.length <= 500) { "Note must be 500 characters or fewer." }

            val docRef = db.collection(COLLECTION_DEALS).document()
            docPath = docRef.path
            val payload = mapOf(
                "propertyId" to property.id,
                "propertyTitle" to property.title.take(100),
                "propertyCity" to property.city.take(60),
                "propertyImageKey" to property.safeImage().name,
                "askingPrice" to property.price,
                "offerPrice" to offerPrice,
                "buyerId" to buyerId,
                "buyerName" to currentDisplayName(),
                "sellerId" to property.sellerId,
                "sellerName" to property.sellerName.ifBlank { "Seller" }.take(80),
                "participantUids" to listOf(buyerId, property.sellerId),
                "note" to cleanNote,
                "dealStatus" to DealStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reviseDealOffer(dealId: String, newOfferPrice: Long, newNote: String): Result<Unit> {
        val docPath = "$COLLECTION_DEALS/$dealId"
        return try {
            requireUserId()
            require(dealId.isNotBlank()) { "Deal ID cannot be blank." }
            require(newOfferPrice in 1L..MAX_PRICE) { "Offer price must be greater than 0." }
            val cleanNote = newNote.trim()
            require(cleanNote.length <= 500) { "Note must be 500 characters or fewer." }

            db.collection(COLLECTION_DEALS).document(dealId)
                .update(
                    mapOf(
                        "offerPrice" to newOfferPrice,
                        "note" to cleanNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun withdrawDeal(dealId: String): Result<Unit> {
        val docPath = "$COLLECTION_DEALS/$dealId"
        return try {
            requireUserId()
            require(dealId.isNotBlank()) { "Deal ID cannot be blank." }
            db.collection(COLLECTION_DEALS).document(dealId)
                .update(
                    mapOf(
                        "dealStatus" to DealStatus.WITHDRAWN.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun acceptDeal(deal: PropertyDeal): Result<Unit> {
        val dealPath = "$COLLECTION_DEALS/${deal.id}"
        return try {
            val uid = requireUserId()
            require(deal.id.isNotBlank() && deal.propertyId.isNotBlank()) { "Invalid deal reference." }
            check(deal.sellerId == uid) { "Only the seller can accept this deal." }

            val batch = db.batch()
            val dealRef = db.collection(COLLECTION_DEALS).document(deal.id)
            val propertyRef = db.collection(COLLECTION_PROPERTIES).document(deal.propertyId)

            batch.update(
                dealRef,
                mapOf(
                    "dealStatus" to DealStatus.ACCEPTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                propertyRef,
                mapOf(
                    "listingStatus" to ListingStatus.IN_DEAL.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, dealPath)
            Result.failure(e)
        }
    }

    suspend fun declineDeal(dealId: String): Result<Unit> {
        val docPath = "$COLLECTION_DEALS/$dealId"
        return try {
            requireUserId()
            require(dealId.isNotBlank()) { "Deal ID cannot be blank." }
            db.collection(COLLECTION_DEALS).document(dealId)
                .update(
                    mapOf(
                        "dealStatus" to DealStatus.DECLINED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun completeDeal(deal: PropertyDeal): Result<Unit> {
        val dealPath = "$COLLECTION_DEALS/${deal.id}"
        return try {
            val uid = requireUserId()
            require(deal.id.isNotBlank() && deal.propertyId.isNotBlank()) { "Invalid deal reference." }
            check(deal.sellerId == uid) { "Only the seller can close this deal." }

            val batch = db.batch()
            val dealRef = db.collection(COLLECTION_DEALS).document(deal.id)
            val propertyRef = db.collection(COLLECTION_PROPERTIES).document(deal.propertyId)

            batch.update(
                dealRef,
                mapOf(
                    "dealStatus" to DealStatus.COMPLETED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                propertyRef,
                mapOf(
                    "listingStatus" to ListingStatus.SOLD.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, dealPath)
            Result.failure(e)
        }
    }

    suspend fun toggleSavedProperty(propertyId: String, shouldSave: Boolean): Result<Unit> {
        var docPath = COLLECTION_USERS
        return try {
            val uid = requireUserId()
            require(propertyId.isNotBlank()) { "Property ID cannot be blank." }
            val ref = db.collection(COLLECTION_USERS)
                .document(uid)
                .collection(SUBCOLLECTION_SAVED)
                .document(propertyId)
            docPath = ref.path
            if (shouldSave) {
                ref.set(
                    mapOf(
                        "propertyId" to propertyId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun validatePropertyFields(
        title: String,
        price: Long,
        areaSqFt: Long,
        bedrooms: Long,
        bathrooms: Long,
        city: String,
        locality: String,
        description: String
    ) {
        require(title.length in 3..100) { "Title must be 3 to 100 characters." }
        require(price in 1L..MAX_PRICE) { "Price must be greater than 0." }
        require(areaSqFt in 1L..10_000_000L) { "Area must be between 1 and 10,000,000 sq ft." }
        require(bedrooms in 0L..50L) { "Bedrooms must be between 0 and 50." }
        require(bathrooms in 0L..50L) { "Bathrooms must be between 0 and 50." }
        require(city.length in 2..60) { "City must be 2 to 60 characters." }
        require(locality.length in 2..100) { "Locality must be 2 to 100 characters." }
        require(description.length <= 1000) { "Description must be 1000 characters or fewer." }
    }

    private fun logStreamError(error: Throwable, operationType: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser != null) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    companion object {
        const val COLLECTION_PROPERTIES = "properties"
        const val COLLECTION_DEALS = "deals"
        const val COLLECTION_USERS = "users"
        const val SUBCOLLECTION_SAVED = "saved"
        private const val MAX_PRICE = 1_000_000_000_000L
    }
}
