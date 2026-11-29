package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DealStatus
import com.example.data.PropertyDeal
import com.example.data.UiState
import com.example.ui.components.DealStatusPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatCurrency
import kotlin.math.roundToInt

@Composable
fun DealsScreen(
    incomingDealsState: UiState<List<PropertyDeal>>,
    outgoingDealsState: UiState<List<PropertyDeal>>,
    isBusy: Boolean,
    onAcceptDeal: (PropertyDeal) -> Unit,
    onDeclineDeal: (String) -> Unit,
    onCompleteDeal: (PropertyDeal) -> Unit,
    onReviseOffer: (String, Long, String, () -> Unit) -> Unit,
    onWithdrawDeal: (String) -> Unit,
    onExploreProperties: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSegment by remember { mutableIntStateOf(0) }
    var revisingDeal by remember { mutableStateOf<PropertyDeal?>(null) }

    revisingDeal?.let { deal ->
        ReviseOfferDialog(
            deal = deal,
            isBusy = isBusy,
            onDismiss = { revisingDeal = null },
            onConfirm = { newPrice, newNote ->
                onReviseOffer(deal.id, newPrice, newNote) {
                    revisingDeal = null
                }
            }
        )
    }

    val incomingList = (incomingDealsState as? UiState.Success)?.data.orEmpty()
    val outgoingList = (outgoingDealsState as? UiState.Success)?.data.orEmpty()
    val pendingIncoming = incomingList.count { it.safeStatus() == DealStatus.PENDING }
    val pendingOutgoing = outgoingList.count { it.safeStatus() == DealStatus.PENDING }
    val acceptedTotal = (incomingList + outgoingList).count { it.safeStatus() == DealStatus.ACCEPTED }
    val closedTotal = (incomingList + outgoingList).count { it.safeStatus() == DealStatus.COMPLETED }

    val activeState = if (selectedSegment == 0) incomingDealsState else outgoingDealsState

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Deals & Negotiations",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Track offers received on your properties and bids you've placed.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Deal Summary Strip
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                DealStatItem(label = "Pending", count = pendingIncoming + pendingOutgoing)
                DealStatItem(label = "Accepted", count = acceptedTotal)
                DealStatItem(label = "Closed", count = closedTotal)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = selectedSegment == 0,
                onClick = { selectedSegment = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("deals_tab_incoming")
            ) {
                Text("Incoming ($pendingIncoming)")
            }
            SegmentedButton(
                selected = selectedSegment == 1,
                onClick = { selectedSegment = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("deals_tab_outgoing")
            ) {
                Text("My Offers ($pendingOutgoing)")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (activeState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.Filled.Handshake,
                        title = "Unable to Load Deals",
                        subtitle = activeState.message
                    )
                }
            }
            is UiState.Success -> {
                val deals = activeState.data
                if (deals.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        EmptyStateCard(
                            icon = Icons.Filled.Handshake,
                            title = stringResource(R.string.empty_deals_title),
                            subtitle = stringResource(R.string.empty_deals_subtitle),
                            actionLabel = "Browse Properties",
                            onActionClick = onExploreProperties
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(items = deals, key = { it.id }) { deal ->
                            DealCard(
                                deal = deal,
                                isSellerView = selectedSegment == 0,
                                isBusy = isBusy,
                                onAccept = { onAcceptDeal(deal) },
                                onDecline = { onDeclineDeal(deal.id) },
                                onComplete = { onCompleteDeal(deal) },
                                onRevise = { revisingDeal = deal },
                                onWithdraw = { onWithdrawDeal(deal.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DealStatItem(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
        )
    }
}

@Composable
private fun DealCard(
    deal: PropertyDeal,
    isSellerView: Boolean,
    isBusy: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onComplete: () -> Unit,
    onRevise: () -> Unit,
    onWithdraw: () -> Unit
) {
    val status = deal.safeStatus()
    val diffPercent = if (deal.askingPrice > 0) {
        (((deal.offerPrice - deal.askingPrice).toDouble() / deal.askingPrice.toDouble()) * 100.0).roundToInt()
    } else {
        0
    }
    val diffLabel = when {
        diffPercent > 0 -> "+$diffPercent% above ask"
        diffPercent < 0 -> "$diffPercent% vs ask"
        else -> "At asking price"
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("deal_card_${deal.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = deal.safeImage().drawableRes),
                    contentDescription = "${deal.propertyTitle} thumbnail",
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DealStatusPill(status = status)
                        Text(
                            text = diffLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = deal.propertyTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isSellerView) {
                            "Offer from ${deal.buyerName} • ${deal.propertyCity}"
                        } else {
                            "Seller: ${deal.sellerName} • ${deal.propertyCity}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Asking Price",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatCurrency(deal.askingPrice),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Deal Offer",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatCurrency(deal.offerPrice),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (deal.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "\"${deal.note}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isSellerView && status == DealStatus.PENDING) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDecline,
                        enabled = !isBusy,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("decline_deal_${deal.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Decline")
                    }
                    Button(
                        onClick = onAccept,
                        enabled = !isBusy,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("accept_deal_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Accept Deal")
                    }
                }
            } else if (isSellerView && status == DealStatus.ACCEPTED) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onComplete,
                    enabled = !isBusy,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("complete_deal_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DoneAll,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Close Deal & Mark Property Sold")
                }
            } else if (!isSellerView && status == DealStatus.PENDING) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onWithdraw,
                        enabled = !isBusy,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Withdraw")
                    }
                    Button(
                        onClick = onRevise,
                        enabled = !isBusy,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Revise Offer")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviseOfferDialog(
    deal: PropertyDeal,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, String) -> Unit
) {
    var priceText by remember(deal.id) { mutableStateOf(deal.offerPrice.toString()) }
    var note by remember(deal.id) { mutableStateOf(deal.note) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Revise Offer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Property: ${deal.propertyTitle} (Ask: ${formatCurrency(deal.askingPrice)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter(Char::isDigit).take(12) },
                    label = { Text("New Offer Amount ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 500) note = it },
                    label = { Text("Note to Seller") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = priceText.toLongOrNull() ?: 0L
                    if (amount <= 0L) {
                        error = "Enter an amount greater than 0."
                    } else {
                        onConfirm(amount, note.trim())
                    }
                },
                enabled = !isBusy
            ) {
                Text("Update Offer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
