package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CartItem
import com.example.data.CustomBuilderCatalog
import com.example.data.FREE_DELIVERY_THRESHOLD_CENTS
import com.example.data.PaymentMethod
import com.example.data.UserProfile
import com.example.data.formatPrice
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FloralImage
import com.example.ui.components.QuantityStepper
import com.example.viewmodel.UiState

@Composable
fun CartScreen(
    cartState: UiState<List<CartItem>>,
    userProfile: UserProfile?,
    userDisplayName: String,
    isSubmitting: Boolean,
    lastOrderId: String?,
    subtotalCentsFor: (List<CartItem>) -> Long,
    deliveryFeeCentsFor: (Long) -> Long,
    onUpdateQuantity: (String, Long) -> Unit,
    onRemoveItem: (String) -> Unit,
    onPlaceOrder: (
        items: List<CartItem>,
        recipientName: String,
        phone: String,
        streetAddress: String,
        apartment: String,
        city: String,
        postalCode: String,
        deliveryDateLabel: String,
        deliveryNotes: String,
        paymentMethod: PaymentMethod
    ) -> Unit,
    onDismissConfirmation: () -> Unit,
    onNavigateToShop: () -> Unit,
    onNavigateToOrders: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCheckoutSheet by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text(
                    text = "YOUR SELECTION",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Shopping Bag",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (lastOrderId != null) {
                OrderConfirmationCard(
                    orderId = lastOrderId,
                    onViewOrders = {
                        onDismissConfirmation()
                        onNavigateToOrders()
                    },
                    onContinueShopping = {
                        onDismissConfirmation()
                        onNavigateToShop()
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            } else {
                when (cartState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    is UiState.Error -> {
                        Box(modifier = Modifier.padding(16.dp)) {
                            EmptyStateCard(
                                title = "Could not load your cart",
                                subtitle = cartState.message,
                                icon = Icons.Outlined.ShoppingBag
                            )
                        }
                    }
                    is UiState.Success -> {
                        val items = cartState.data
                        if (items.isEmpty()) {
                            Box(modifier = Modifier.padding(16.dp)) {
                                EmptyStateCard(
                                    title = "Your bag is empty",
                                    subtitle = "Explore our bouquets, garlands, money gifts, and chocolate arrangements to begin.",
                                    icon = Icons.Outlined.ShoppingBag,
                                    action = {
                                        Button(
                                            onClick = onNavigateToShop,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.testTag("empty_cart_browse_button")
                                        ) {
                                            Text("Browse Collection")
                                        }
                                    }
                                )
                            }
                        } else {
                            val subtotal = subtotalCentsFor(items)
                            val delivery = deliveryFeeCentsFor(subtotal)
                            val total = subtotal + delivery
                            val freeProgress = (subtotal.toFloat() / FREE_DELIVERY_THRESHOLD_CENTS.toFloat()).coerceIn(0f, 1f)
                            val remaining = (FREE_DELIVERY_THRESHOLD_CENTS - subtotal).coerceAtLeast(0L)

                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Outlined.LocalShipping,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = if (remaining == 0L) {
                                                        "Complimentary delivery unlocked!"
                                                    } else {
                                                        "Add ${formatPrice(remaining)} more for free delivery"
                                                    },
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            LinearProgressIndicator(
                                                progress = { freeProgress },
                                                color = MaterialTheme.colorScheme.primary,
                                                trackColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(50))
                                            )
                                        }
                                    }
                                }

                                items(items, key = { it.id }) { item ->
                                    CartItemRow(
                                        item = item,
                                        onDecrement = { onUpdateQuantity(item.id, item.quantity - 1L) },
                                        onIncrement = { onUpdateQuantity(item.id, item.quantity + 1L) },
                                        onRemove = { onRemoveItem(item.id) }
                                    )
                                }

                                item {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OrderSummaryCard(
                                        subtotalCents = subtotal,
                                        deliveryCents = delivery,
                                        totalCents = total,
                                        onCheckout = { showCheckoutSheet = true }
                                    )
                                    Spacer(modifier = Modifier.height(20.dp))
                                }
                            }

                            if (showCheckoutSheet) {
                                CheckoutSheet(
                                    cartItems = items,
                                    subtotalCents = subtotal,
                                    deliveryCents = delivery,
                                    totalCents = total,
                                    userProfile = userProfile,
                                    userDisplayName = userDisplayName,
                                    isSubmitting = isSubmitting,
                                    onDismiss = { showCheckoutSheet = false },
                                    onConfirmOrder = { recipient, phone, street, apt, city, postal, dateLabel, notes, payment ->
                                        onPlaceOrder(
                                            items,
                                            recipient,
                                            phone,
                                            street,
                                            apt,
                                            city,
                                            postal,
                                            dateLabel,
                                            notes,
                                            payment
                                        )
                                        showCheckoutSheet = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CartItemRow(
    item: CartItem,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            FloralImage(
                imageKey = item.imageKey,
                imageUrl = item.imageUrl,
                contentDescription = item.title,
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.testTag("remove_cart_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Remove ${item.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (item.customDetails.isNotBlank()) {
                    Text(
                        text = item.customDetails,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                if (item.giftNote.isNotBlank()) {
                    Text(
                        text = "Card: \"${item.giftNote}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuantityStepper(
                        quantity = item.quantity,
                        onDecrement = onDecrement,
                        onIncrement = onIncrement,
                        minQuantity = 0L
                    )
                    Text(
                        text = formatPrice(item.lineTotalCents),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun OrderSummaryCard(
    subtotalCents: Long,
    deliveryCents: Long,
    totalCents: Long,
    onCheckout: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Order Summary",
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(modifier = Modifier.height(12.dp))
            SummaryLine("Subtotal", formatPrice(subtotalCents))
            Spacer(modifier = Modifier.height(6.dp))
            SummaryLine(
                "Delivery",
                if (deliveryCents == 0L) "Complimentary" else formatPrice(deliveryCents)
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 12.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Total", style = MaterialTheme.typography.titleLarge)
                Text(
                    formatPrice(totalCents),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onCheckout,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("proceed_checkout_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Enter Delivery Address & Order",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun OrderConfirmationCard(
    orderId: String,
    onViewOrders: () -> Unit,
    onContinueShopping: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Order confirmed",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Order Confirmed!",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(6.dp))
            val code = if (orderId.length >= 6) "#PA-${orderId.takeLast(6).uppercase()}" else "#PA-NEW"
            Text(
                text = "Thank you for ordering with Petal Atelier. Reference $code has been received by our florists.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onViewOrders,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("track_new_order_button")
            ) {
                Text("Track My Order")
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onContinueShopping,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Continue Shopping")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CheckoutSheet(
    cartItems: List<CartItem>,
    subtotalCents: Long,
    deliveryCents: Long,
    totalCents: Long,
    userProfile: UserProfile?,
    userDisplayName: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirmOrder: (
        recipientName: String,
        phone: String,
        streetAddress: String,
        apartment: String,
        city: String,
        postalCode: String,
        deliveryDateLabel: String,
        deliveryNotes: String,
        paymentMethod: PaymentMethod
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var recipientName by remember { mutableStateOf(userProfile?.displayName?.ifBlank { userDisplayName } ?: userDisplayName) }
    var phone by remember { mutableStateOf(userProfile?.phone ?: "") }
    var street by remember { mutableStateOf(userProfile?.streetAddress ?: "") }
    var apartment by remember { mutableStateOf(userProfile?.apartment ?: "") }
    var city by remember { mutableStateOf(userProfile?.city ?: "") }
    var postalCode by remember { mutableStateOf(userProfile?.postalCode ?: "") }
    var deliveryDate by remember { mutableStateOf(CustomBuilderCatalog.deliverySlots.first()) }
    var notes by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH_ON_DELIVERY) }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Delivery & Checkout", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${cartItems.sumOf { it.quantity }} items • Total ${formatPrice(totalCents)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close checkout")
                }
            }

            if (validationError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError ?: "",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedTextField(
                value = recipientName,
                onValueChange = { recipientName = it.take(100) },
                label = { Text("Recipient Full Name *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_name_input")
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.take(30) },
                label = { Text("Contact Phone Number *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_phone_input")
            )
            OutlinedTextField(
                value = street,
                onValueChange = { street = it.take(200) },
                label = { Text("Street Address *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_street_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = apartment,
                    onValueChange = { apartment = it.take(100) },
                    label = { Text("Apt / Suite") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = postalCode,
                    onValueChange = { postalCode = it.take(20) },
                    label = { Text("Postal Code *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("checkout_postal_input")
                )
            }
            OutlinedTextField(
                value = city,
                onValueChange = { city = it.take(100) },
                label = { Text("City *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_city_input")
            )

            Text(
                text = "Preferred Delivery Window",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 4.dp)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CustomBuilderCatalog.deliverySlots.forEach { slot ->
                    FilterChip(
                        selected = deliveryDate == slot,
                        onClick = { deliveryDate = slot },
                        label = { Text(slot, style = MaterialTheme.typography.labelMedium) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            Text(
                text = "Payment Option",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 4.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PaymentMethod.entries.forEach { method ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (paymentMethod == method) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (paymentMethod == method) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { paymentMethod = method }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(method.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    method.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.Payments,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                label = { Text("Courier Instructions (Optional)") },
                placeholder = { Text("Gate code, call upon arrival, leave at porch…") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    when {
                        recipientName.trim().length < 2 -> validationError = "Please enter the recipient's full name."
                        phone.trim().length < 6 -> validationError = "Please enter a valid contact phone number."
                        street.trim().length < 4 -> validationError = "Please enter a complete street address."
                        city.trim().length < 2 -> validationError = "Please enter your delivery city."
                        postalCode.trim().length < 3 -> validationError = "Please enter your postal code."
                        else -> {
                            validationError = null
                            onConfirmOrder(
                                recipientName.trim(),
                                phone.trim(),
                                street.trim(),
                                apartment.trim(),
                                city.trim(),
                                postalCode.trim(),
                                deliveryDate,
                                notes.trim(),
                                paymentMethod
                            )
                        }
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("place_order_confirm_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(
                        text = "Place Order • ${formatPrice(totalCents)}",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            Text(
                text = "Subtotal ${formatPrice(subtotalCents)} + Delivery ${if (deliveryCents == 0L) "Free" else formatPrice(deliveryCents)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}
