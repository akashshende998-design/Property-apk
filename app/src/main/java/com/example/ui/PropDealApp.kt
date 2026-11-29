package com.example.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.signOut
import com.example.data.DealStatus
import com.example.data.PropertyListing
import com.example.data.PropertyRepository
import com.example.data.UiState
import com.example.ui.screens.BuyScreen
import com.example.ui.screens.DealsScreen
import com.example.ui.screens.ListPropertyScreen
import com.example.ui.screens.PropertyDetailScreen
import com.example.ui.screens.SellScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

enum class MainTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    BUY(R.string.tab_buy, Icons.Filled.HomeWork, Icons.Outlined.HomeWork, "nav_tab_buy"),
    SELL(R.string.tab_sell, Icons.Filled.Sell, Icons.Outlined.Sell, "nav_tab_sell"),
    LIST(R.string.tab_list, Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline, "nav_tab_list"),
    DEALS(R.string.tab_deals, Icons.Filled.Handshake, Icons.Outlined.Handshake, "nav_tab_deals")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropDealMainShell(
    currentUserId: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: PropDealViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                PropDealViewModel(PropertyRepository(db), currentUserId)
            }
        }
    )

    val publicPropertiesState by viewModel.publicPropertiesState.collectAsStateWithLifecycle()
    val myListingsState by viewModel.myListingsState.collectAsStateWithLifecycle()
    val incomingDealsState by viewModel.incomingDealsState.collectAsStateWithLifecycle()
    val outgoingDealsState by viewModel.outgoingDealsState.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedIdsState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedType by viewModel.selectedTypeFilter.collectAsStateWithLifecycle()
    val savedOnly by viewModel.savedOnlyFilter.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.BUY) }
    var inspectedPropertyId by remember { mutableStateOf<String?>(null) }
    var editingProperty by remember { mutableStateOf<PropertyListing?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val pendingDealsCount = remember(incomingDealsState, outgoingDealsState) {
        val inc = (incomingDealsState as? UiState.Success)?.data
            ?.count { it.safeStatus() == DealStatus.PENDING } ?: 0
        val out = (outgoingDealsState as? UiState.Success)?.data
            ?.count { it.safeStatus() == DealStatus.PENDING } ?: 0
        inc + out
    }

    val inspectedProperty = remember(inspectedPropertyId, publicPropertiesState, myListingsState) {
        inspectedPropertyId?.let { id ->
            val fromPublic = (publicPropertiesState as? UiState.Success)?.data?.firstOrNull { it.id == id }
            val fromMine = (myListingsState as? UiState.Success)?.data?.firstOrNull { it.id == id }
            fromMine ?: fromPublic
        }
    }

    if (showSignOutDialog) {
        val email = Firebase.auth.currentUser?.email ?: ""
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Sign Out?") },
            text = {
                Text(
                    if (email.isNotBlank()) {
                        "Signed in as $email. Sign out of PropDeal?"
                    } else {
                        "Sign out of PropDeal?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        signOut(credentialManager, scope)
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text(stringResource(R.string.sign_out_label))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val isSubScreen = editingProperty != null || inspectedProperty != null

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (!isSubScreen) {
                    val user = Firebase.auth.currentUser
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = "P",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        actions = {
                            if (user?.photoUrl != null) {
                                AsyncImage(
                                    model = user.photoUrl,
                                    contentDescription = "Account profile photo",
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            IconButton(
                                onClick = { showSignOutDialog = true },
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = stringResource(R.string.sign_out_label)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        )
                    )
                }
            },
            bottomBar = {
                if (!useRail && !isSubScreen) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        pendingDealsCount = pendingDealsCount
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !isSubScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(0.1f))
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        pendingDealsCount = pendingDealsCount
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when {
                        editingProperty != null -> {
                            ListPropertyScreen(
                                editingProperty = editingProperty,
                                isBusy = isBusy,
                                onSubmitNew = { _, _, _, _, _, _, _, _, _, _ -> },
                                onSubmitEdit = { id, title, type, price, area, beds, baths, city, locality, desc, img, vis ->
                                    viewModel.updateProperty(
                                        propertyId = id,
                                        title = title,
                                        propertyType = type,
                                        price = price,
                                        areaSqFt = area,
                                        bedrooms = beds,
                                        bathrooms = baths,
                                        city = city,
                                        locality = locality,
                                        description = desc,
                                        imageKey = img,
                                        visibility = vis,
                                        onSuccess = {
                                            editingProperty = null
                                        }
                                    )
                                },
                                onBack = { editingProperty = null }
                            )
                        }
                        inspectedProperty != null -> {
                            PropertyDetailScreen(
                                property = inspectedProperty,
                                isSaved = inspectedProperty.id in savedIds,
                                isOwner = inspectedProperty.sellerId == currentUserId,
                                isBusy = isBusy,
                                onBack = { inspectedPropertyId = null },
                                onToggleSave = {
                                    viewModel.toggleSaved(
                                        inspectedProperty.id,
                                        inspectedProperty.id in savedIds
                                    )
                                },
                                onEditProperty = {
                                    editingProperty = inspectedProperty
                                },
                                onSubmitOffer = { offerPrice, note, onDone ->
                                    viewModel.submitOffer(inspectedProperty, offerPrice, note) {
                                        onDone()
                                        inspectedPropertyId = null
                                        currentTab = MainTab.DEALS
                                    }
                                }
                            )
                        }
                        else -> {
                            Crossfade(targetState = currentTab, label = "tab_crossfade") { tab ->
                                when (tab) {
                                    MainTab.BUY -> BuyScreen(
                                        propertiesState = publicPropertiesState,
                                        savedIds = savedIds,
                                        currentUserId = currentUserId,
                                        searchQuery = searchQuery,
                                        selectedType = selectedType,
                                        savedOnly = savedOnly,
                                        onSearchQueryChange = viewModel::onSearchQueryChanged,
                                        onTypeSelected = viewModel::onPropertyTypeFilterChanged,
                                        onToggleSavedOnly = viewModel::onSavedOnlyFilterToggled,
                                        onPropertyClick = { prop -> inspectedPropertyId = prop.id },
                                        onToggleSave = viewModel::toggleSaved,
                                        onGoToListProperty = { currentTab = MainTab.LIST }
                                    )
                                    MainTab.SELL -> SellScreen(
                                        myListingsState = myListingsState,
                                        isBusy = isBusy,
                                        onCreateNew = { currentTab = MainTab.LIST },
                                        onViewProperty = { prop -> inspectedPropertyId = prop.id },
                                        onEditProperty = { prop -> editingProperty = prop },
                                        onToggleVisibility = viewModel::toggleListingVisibility,
                                        onDeleteProperty = { prop -> viewModel.deleteProperty(prop.id) }
                                    )
                                    MainTab.LIST -> ListPropertyScreen(
                                        editingProperty = null,
                                        isBusy = isBusy,
                                        onSubmitNew = { title, type, price, area, beds, baths, city, locality, desc, img ->
                                            viewModel.createProperty(
                                                title = title,
                                                propertyType = type,
                                                price = price,
                                                areaSqFt = area,
                                                bedrooms = beds,
                                                bathrooms = baths,
                                                city = city,
                                                locality = locality,
                                                description = desc,
                                                imageKey = img,
                                                onSuccess = {
                                                    currentTab = MainTab.SELL
                                                }
                                            )
                                        },
                                        onSubmitEdit = { _, _, _, _, _, _, _, _, _, _, _, _ -> }
                                    )
                                    MainTab.DEALS -> DealsScreen(
                                        incomingDealsState = incomingDealsState,
                                        outgoingDealsState = outgoingDealsState,
                                        isBusy = isBusy,
                                        onAcceptDeal = viewModel::acceptDeal,
                                        onDeclineDeal = viewModel::declineDeal,
                                        onCompleteDeal = viewModel::completeDeal,
                                        onReviseOffer = viewModel::reviseOffer,
                                        onWithdrawDeal = viewModel::withdrawDeal,
                                        onExploreProperties = { currentTab = MainTab.BUY }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: MainTab,
    selected: Boolean,
    pendingDealsCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == MainTab.DEALS && pendingDealsCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(text = pendingDealsCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = null)
        }
    } else {
        Icon(imageVector = icon, contentDescription = null)
    }
}
