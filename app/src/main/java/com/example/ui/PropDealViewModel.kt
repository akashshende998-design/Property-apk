package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ListingVisibility
import com.example.data.PropertyDeal
import com.example.data.PropertyImageKey
import com.example.data.PropertyListing
import com.example.data.PropertyRepository
import com.example.data.PropertyType
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PropDealViewModel(
    private val repository: PropertyRepository,
    val currentUserId: String
) : ViewModel() {

    val publicPropertiesState: StateFlow<UiState<List<PropertyListing>>> =
        repository.observePublicProperties()
            .asUiState("Failed to load marketplace properties")

    val myListingsState: StateFlow<UiState<List<PropertyListing>>> =
        repository.observeMyListings(currentUserId)
            .asUiState("Failed to load your listings")

    val incomingDealsState: StateFlow<UiState<List<PropertyDeal>>> =
        repository.observeIncomingDeals(currentUserId)
            .asUiState("Failed to load incoming deals")

    val outgoingDealsState: StateFlow<UiState<List<PropertyDeal>>> =
        repository.observeOutgoingDeals(currentUserId)
            .asUiState("Failed to load your offers")

    val savedIdsState: StateFlow<Set<String>> =
        repository.observeSavedPropertyIds(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing saved IDs", firestoreError ?: error)
                emit(emptySet())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptySet()
            )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTypeFilter = MutableStateFlow<PropertyType?>(null)
    val selectedTypeFilter: StateFlow<PropertyType?> = _selectedTypeFilter.asStateFlow()

    private val _savedOnlyFilter = MutableStateFlow(false)
    val savedOnlyFilter: StateFlow<Boolean> = _savedOnlyFilter.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onPropertyTypeFilterChanged(type: PropertyType?) {
        _selectedTypeFilter.value = type
    }

    fun onSavedOnlyFilterToggled() {
        _savedOnlyFilter.value = !_savedOnlyFilter.value
    }

    fun createProperty(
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
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createProperty(
                title = title,
                propertyType = propertyType,
                price = price,
                areaSqFt = areaSqFt,
                bedrooms = bedrooms,
                bathrooms = bathrooms,
                city = city,
                locality = locality,
                description = description,
                imageKey = imageKey
            )
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Property listed on the marketplace!")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to publish property")
            }
        }
    }

    fun updateProperty(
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
        visibility: ListingVisibility,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateProperty(
                propertyId = propertyId,
                title = title,
                propertyType = propertyType,
                price = price,
                areaSqFt = areaSqFt,
                bedrooms = bedrooms,
                bathrooms = bathrooms,
                city = city,
                locality = locality,
                description = description,
                imageKey = imageKey,
                visibility = visibility
            )
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Listing updated")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to update listing")
            }
        }
    }

    fun toggleListingVisibility(property: PropertyListing) {
        val nextVisibility = if (property.safeVisibility() == ListingVisibility.PUBLIC) {
            ListingVisibility.PRIVATE
        } else {
            ListingVisibility.PUBLIC
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.toggleVisibility(property.id, nextVisibility)
            _isBusy.value = false
            result.onSuccess {
                val msg = if (nextVisibility == ListingVisibility.PUBLIC) {
                    "Listing is now visible to buyers"
                } else {
                    "Listing hidden from public Buy feed"
                }
                _events.tryEmit(msg)
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Could not change visibility")
            }
        }
    }

    fun deleteProperty(propertyId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteProperty(propertyId)
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Listing removed")
                onDeleted()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Could not delete listing")
            }
        }
    }

    fun submitOffer(
        property: PropertyListing,
        offerPrice: Long,
        note: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.submitDealOffer(property, offerPrice, note)
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Deal offer sent to ${property.sellerName}!")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Could not send offer")
            }
        }
    }

    fun reviseOffer(dealId: String, newOfferPrice: Long, newNote: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.reviseDealOffer(dealId, newOfferPrice, newNote)
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Offer updated")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Could not update offer")
            }
        }
    }

    fun withdrawDeal(dealId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.withdrawDeal(dealId)
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Offer withdrawn")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Could not withdraw offer")
            }
        }
    }

    fun acceptDeal(deal: PropertyDeal) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.acceptDeal(deal)
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Deal accepted! Property is now In Deal.")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Could not accept deal")
            }
        }
    }

    fun declineDeal(dealId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.declineDeal(dealId)
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Offer declined")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Could not decline offer")
            }
        }
    }

    fun completeDeal(deal: PropertyDeal) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.completeDeal(deal)
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit("Congratulations! Deal closed and property marked Sold.")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Could not close deal")
            }
        }
    }

    fun toggleSaved(propertyId: String, currentlySaved: Boolean) {
        viewModelScope.launch {
            val result = repository.toggleSavedProperty(propertyId, !currentlySaved)
            result.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to update saved properties")
            }
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackMessage: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackMessage, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private companion object {
        const val TAG = "PropDealVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
