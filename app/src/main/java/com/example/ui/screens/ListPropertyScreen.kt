package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ListingVisibility
import com.example.data.PropertyImageKey
import com.example.data.PropertyListing
import com.example.data.PropertyType

@Composable
fun ListPropertyScreen(
    editingProperty: PropertyListing?,
    isBusy: Boolean,
    onSubmitNew: (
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
    ) -> Unit,
    onSubmitEdit: (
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
    ) -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    var title by remember(editingProperty?.id) { mutableStateOf(editingProperty?.title ?: "") }
    var propertyType by remember(editingProperty?.id) {
        mutableStateOf(editingProperty?.safeType() ?: PropertyType.HOUSE)
    }
    var imageKey by remember(editingProperty?.id) {
        mutableStateOf(editingProperty?.safeImage() ?: PropertyImageKey.HOUSE)
    }
    var priceText by remember(editingProperty?.id) {
        mutableStateOf(editingProperty?.price?.takeIf { it > 0 }?.toString() ?: "")
    }
    var areaText by remember(editingProperty?.id) {
        mutableStateOf(editingProperty?.areaSqFt?.takeIf { it > 0 }?.toString() ?: "")
    }
    var bedroomsText by remember(editingProperty?.id) {
        mutableStateOf(editingProperty?.bedrooms?.toString() ?: "3")
    }
    var bathroomsText by remember(editingProperty?.id) {
        mutableStateOf(editingProperty?.bathrooms?.toString() ?: "2")
    }
    var city by remember(editingProperty?.id) { mutableStateOf(editingProperty?.city ?: "") }
    var locality by remember(editingProperty?.id) { mutableStateOf(editingProperty?.locality ?: "") }
    var description by remember(editingProperty?.id) {
        mutableStateOf(editingProperty?.description ?: "")
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
                Column {
                    Text(
                        text = if (editingProperty == null) {
                            stringResource(R.string.list_property_header)
                        } else {
                            stringResource(R.string.edit_property_header)
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Fill in key property details so buyers can explore & send offers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Property Type",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PropertyType.entries.forEach { type ->
                    FilterChip(
                        selected = propertyType == type,
                        onClick = {
                            propertyType = type
                            if (editingProperty == null) {
                                imageKey = type.defaultImageKey
                            }
                            if (type == PropertyType.LAND) {
                                bedroomsText = "0"
                                bathroomsText = "0"
                            }
                        },
                        label = { Text(type.label) },
                        modifier = Modifier.testTag("type_chip_${type.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Showcase Style",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PropertyImageKey.entries.forEach { key ->
                    val selected = imageKey == key
                    Box(
                        modifier = Modifier
                            .width(124.dp)
                            .height(86.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { imageKey = key }
                    ) {
                        Image(
                            painter = painterResource(id = key.drawableRes),
                            contentDescription = key.label,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected showcase image",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(22.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 100) title = it },
                label = { Text("Listing Title *") },
                placeholder = { Text("e.g., Sunlit 3BHK Garden Villa") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_property_title")
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { input ->
                        priceText = input.filter { it.isDigit() }.take(12)
                    },
                    label = { Text("Asking Price ($) *") },
                    placeholder = { Text("450000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_property_price")
                )
                OutlinedTextField(
                    value = areaText,
                    onValueChange = { input ->
                        areaText = input.filter { it.isDigit() }.take(7)
                    },
                    label = { Text("Area (sq ft) *") },
                    placeholder = { Text("2200") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_property_area")
                )
            }

            if (propertyType != PropertyType.LAND) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = bedroomsText,
                        onValueChange = { input ->
                            bedroomsText = input.filter { it.isDigit() }.take(2)
                        },
                        label = { Text("Bedrooms") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_property_beds")
                    )
                    OutlinedTextField(
                        value = bathroomsText,
                        onValueChange = { input ->
                            bathroomsText = input.filter { it.isDigit() }.take(2)
                        },
                        label = { Text("Bathrooms") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_property_baths")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = city,
                    onValueChange = { if (it.length <= 60) city = it },
                    label = { Text("City *") },
                    placeholder = { Text("Austin") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_property_city")
                )
                OutlinedTextField(
                    value = locality,
                    onValueChange = { if (it.length <= 100) locality = it },
                    label = { Text("Neighborhood *") },
                    placeholder = { Text("Zilker") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_property_locality")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 1000) description = it },
                label = { Text("Highlights & Details") },
                placeholder = { Text("Describe amenities, parking, nearby schools, or deal terms…") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_property_description")
            )

            validationError?.let { err ->
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanCity = city.trim()
                    val cleanLocality = locality.trim()
                    val price = priceText.toLongOrNull() ?: 0L
                    val area = areaText.toLongOrNull() ?: 0L
                    val beds = (bedroomsText.toLongOrNull() ?: 0L).coerceIn(0L, 50L)
                    val baths = (bathroomsText.toLongOrNull() ?: 0L).coerceIn(0L, 50L)

                    validationError = when {
                        cleanTitle.length < 3 -> "Title must be at least 3 characters."
                        price <= 0L -> "Enter a valid asking price greater than 0."
                        area <= 0L -> "Enter a valid area in square feet."
                        cleanCity.length < 2 -> "Enter a valid city name."
                        cleanLocality.length < 2 -> "Enter a valid neighborhood or locality."
                        else -> null
                    }

                    if (validationError == null) {
                        if (editingProperty == null) {
                            onSubmitNew(
                                cleanTitle,
                                propertyType,
                                price,
                                area,
                                beds,
                                baths,
                                cleanCity,
                                cleanLocality,
                                description.trim(),
                                imageKey
                            )
                        } else {
                            onSubmitEdit(
                                editingProperty.id,
                                cleanTitle,
                                propertyType,
                                price,
                                area,
                                beds,
                                baths,
                                cleanCity,
                                cleanLocality,
                                description.trim(),
                                imageKey,
                                editingProperty.safeVisibility()
                            )
                        }
                    }
                },
                enabled = !isBusy,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("submit_property_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = if (editingProperty == null) {
                            stringResource(R.string.publish_listing_cta)
                        } else {
                            stringResource(R.string.save_changes_cta)
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
