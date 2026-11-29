package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PropertyListing
import com.example.data.PropertyType
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PropertyListingCard

@Composable
fun BuyScreen(
    propertiesState: UiState<List<PropertyListing>>,
    savedIds: Set<String>,
    currentUserId: String,
    searchQuery: String,
    selectedType: PropertyType?,
    savedOnly: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onTypeSelected: (PropertyType?) -> Unit,
    onToggleSavedOnly: () -> Unit,
    onPropertyClick: (PropertyListing) -> Unit,
    onToggleSave: (String, Boolean) -> Unit,
    onGoToListProperty: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 700.dp) 2 else 1

        when (propertiesState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        icon = Icons.Filled.HomeWork,
                        title = "Unable to Load Properties",
                        subtitle = propertiesState.message
                    )
                }
            }
            is UiState.Success -> {
                val filteredProperties by remember(
                    propertiesState.data,
                    searchQuery,
                    selectedType,
                    savedOnly,
                    savedIds
                ) {
                    derivedStateOf {
                        val q = searchQuery.trim().lowercase()
                        propertiesState.data.filter { prop ->
                            val matchesType = selectedType == null || prop.safeType() == selectedType
                            val matchesSaved = !savedOnly || prop.id in savedIds
                            val matchesQuery = q.isEmpty() ||
                                prop.title.lowercase().contains(q) ||
                                prop.city.lowercase().contains(q) ||
                                prop.locality.lowercase().contains(q)
                            matchesType && matchesSaved && matchesQuery
                        }
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(span = { GridItemSpan(columns) }) {
                        Column {
                            Text(
                                text = "Find Your Next Property",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Browse available homes, apartments, villas & land directly from owners.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                placeholder = {
                                    Text(text = stringResource(R.string.search_properties_hint))
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = null
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { onSearchQueryChange("") }) {
                                            Icon(
                                                imageVector = Icons.Filled.Clear,
                                                contentDescription = "Clear search"
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("search_properties_input")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedType == null && !savedOnly,
                                    onClick = {
                                        onTypeSelected(null)
                                        if (savedOnly) onToggleSavedOnly()
                                    },
                                    label = { Text("All") },
                                    modifier = Modifier.testTag("filter_chip_all")
                                )
                                FilterChip(
                                    selected = savedOnly,
                                    onClick = onToggleSavedOnly,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Favorite,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Saved (${savedIds.size})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    modifier = Modifier.testTag("filter_chip_saved")
                                )
                                PropertyType.entries.forEach { type ->
                                    FilterChip(
                                        selected = selectedType == type,
                                        onClick = {
                                            onTypeSelected(if (selectedType == type) null else type)
                                        },
                                        label = { Text(type.label) },
                                        modifier = Modifier.testTag("filter_chip_${type.name.lowercase()}")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${filteredProperties.size} ${if (filteredProperties.size == 1) "property" else "properties"} available",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (filteredProperties.isEmpty()) {
                        item(span = { GridItemSpan(columns) }) {
                            EmptyStateCard(
                                icon = Icons.Filled.HomeWork,
                                title = stringResource(R.string.empty_buy_title),
                                subtitle = stringResource(R.string.empty_buy_subtitle),
                                actionLabel = "List a Property",
                                onActionClick = onGoToListProperty
                            )
                        }
                    } else {
                        items(
                            items = filteredProperties,
                            key = { it.id }
                        ) { property ->
                            val isSaved = property.id in savedIds
                            PropertyListingCard(
                                property = property,
                                isSaved = isSaved,
                                isOwner = property.sellerId == currentUserId,
                                onCardClick = { onPropertyClick(property) },
                                onToggleSave = { onToggleSave(property.id, isSaved) }
                            )
                        }
                    }
                }
            }
        }
    }
}
