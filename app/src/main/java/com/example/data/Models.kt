package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PropertyType(val label: String, val defaultImageKey: PropertyImageKey) {
    HOUSE("House", PropertyImageKey.HOUSE),
    APARTMENT("Apartment", PropertyImageKey.APARTMENT),
    VILLA("Villa", PropertyImageKey.VILLA),
    LAND("Plot / Land", PropertyImageKey.LAND),
    COMMERCIAL("Commercial", PropertyImageKey.APARTMENT);

    companion object {
        fun fromRaw(raw: String): PropertyType =
            entries.firstOrNull { it.name == raw } ?: HOUSE
    }
}

enum class PropertyImageKey(val label: String, @DrawableRes val drawableRes: Int) {
    HOUSE("Modern House", R.drawable.img_prop_house),
    APARTMENT("Urban Residence", R.drawable.img_prop_apartment),
    VILLA("Luxury Villa", R.drawable.img_prop_villa),
    LAND("Scenic Land", R.drawable.img_prop_land);

    companion object {
        fun fromRaw(raw: String): PropertyImageKey =
            entries.firstOrNull { it.name == raw } ?: HOUSE
    }
}

enum class ListingStatus(val label: String) {
    ACTIVE("Available"),
    IN_DEAL("In Deal"),
    SOLD("Sold");

    companion object {
        fun fromRaw(raw: String): ListingStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class ListingVisibility(val label: String) {
    PUBLIC("Public"),
    PRIVATE("Hidden");

    companion object {
        fun fromRaw(raw: String): ListingVisibility =
            entries.firstOrNull { it.name == raw } ?: PUBLIC
    }
}

enum class DealStatus(val label: String) {
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    DECLINED("Declined"),
    COMPLETED("Closed Deal"),
    WITHDRAWN("Withdrawn");

    companion object {
        fun fromRaw(raw: String): DealStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class PropertyListing(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val title: String = "",
    val propertyType: String = PropertyType.HOUSE.name,
    val price: Long = 0L,
    val areaSqFt: Long = 0L,
    val bedrooms: Long = 0L,
    val bathrooms: Long = 0L,
    val city: String = "",
    val locality: String = "",
    val description: String = "",
    val imageKey: String = PropertyImageKey.HOUSE.name,
    val listingStatus: String = ListingStatus.ACTIVE.name,
    val visibility: String = ListingVisibility.PUBLIC.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun safeType(): PropertyType = PropertyType.fromRaw(propertyType)
    fun safeImage(): PropertyImageKey = PropertyImageKey.fromRaw(imageKey)
    fun safeStatus(): ListingStatus = ListingStatus.fromRaw(listingStatus)
    fun safeVisibility(): ListingVisibility = ListingVisibility.fromRaw(visibility)
}

@Keep
@IgnoreExtraProperties
data class PropertyDeal(
    @DocumentId val id: String = "",
    val propertyId: String = "",
    val propertyTitle: String = "",
    val propertyCity: String = "",
    val propertyImageKey: String = PropertyImageKey.HOUSE.name,
    val askingPrice: Long = 0L,
    val offerPrice: Long = 0L,
    val buyerId: String = "",
    val buyerName: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val participantUids: List<String> = emptyList(),
    val note: String = "",
    val dealStatus: String = DealStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun safeStatus(): DealStatus = DealStatus.fromRaw(dealStatus)
    fun safeImage(): PropertyImageKey = PropertyImageKey.fromRaw(propertyImageKey)
}

@Keep
@IgnoreExtraProperties
data class SavedProperty(
    @DocumentId val id: String = "",
    val propertyId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
