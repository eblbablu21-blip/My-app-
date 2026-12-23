package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Locale

const val BOOTSTRAP_ADMIN_EMAIL = "eblbablu21@gmail.com"
const val FREE_DELIVERY_THRESHOLD_CENTS = 10000L // $100.00
const val STANDARD_DELIVERY_FEE_CENTS = 800L // $8.00

fun formatPrice(cents: Long): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale.US)
    return formatter.format(cents / 100.0)
}

enum class ProductCategory(val displayName: String, val shortLabel: String) {
    BOUQUET("Flower Bouquets", "Bouquets"),
    GARLAND("Flower Garlands", "Garlands"),
    MONEY("Money Bouquets", "Money"),
    CHOCOLATE("Chocolate Bouquets", "Chocolate");

    companion object {
        fun fromRaw(raw: String): ProductCategory =
            entries.firstOrNull { it.name == raw } ?: BOUQUET
    }
}

enum class OrderStatus(val displayName: String, val stepIndex: Int) {
    PENDING("Pending", 0),
    PREPARING("Preparing", 1),
    OUT_FOR_DELIVERY("Out for Delivery", 2),
    DELIVERED("Delivered", 3),
    CANCELLED("Cancelled", -1);

    companion object {
        fun fromRaw(raw: String): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentMethod(val displayName: String, val subtitle: String) {
    ONLINE_CARD("Card Payment", "Pay securely online on confirmation"),
    BANK_TRANSFER("Bank / UPI Transfer", "Instant transfer reference sent after order"),
    CASH_ON_DELIVERY("Cash on Delivery", "Pay the courier upon doorstep arrival");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH_ON_DELIVERY
    }
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = ProductCategory.BOUQUET.name,
    val priceCents: Long = 0L,
    val imageKey: String = "bouquet_hero",
    val imageUrl: String = "",
    val available: Boolean = true,
    val featured: Boolean = false,
    val stemCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: ProductCategory
        get() = ProductCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class CartItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    val title: String = "",
    val category: String = ProductCategory.BOUQUET.name,
    val unitPriceCents: Long = 0L,
    val quantity: Long = 1L,
    val imageKey: String = "bouquet_hero",
    val imageUrl: String = "",
    val customDetails: String = "",
    val giftNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val lineTotalCents: Long
        get() = unitPriceCents * quantity
}

@Keep
@IgnoreExtraProperties
data class OrderItem(
    val title: String = "",
    val category: String = ProductCategory.BOUQUET.name,
    val quantity: Long = 1L,
    val unitPriceCents: Long = 0L,
    val imageKey: String = "bouquet_hero",
    val customDetails: String = "",
    val giftNote: String = ""
) {
    fun toMap(): Map<String, Any> {
        val base = mutableMapOf<String, Any>(
            "title" to title.take(120),
            "category" to category,
            "quantity" to quantity,
            "unitPriceCents" to unitPriceCents,
            "imageKey" to imageKey.ifBlank { "bouquet_hero" }
        )
        if (customDetails.isNotBlank()) base["customDetails"] = customDetails.take(400)
        if (giftNote.isNotBlank()) base["giftNote"] = giftNote.take(250)
        return base
    }
}

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerEmail: String = "",
    val recipientName: String = "",
    val phone: String = "",
    val streetAddress: String = "",
    val apartment: String = "",
    val city: String = "",
    val postalCode: String = "",
    val deliveryDateLabel: String = "",
    val deliveryNotes: String = "",
    val paymentMethod: String = PaymentMethod.CASH_ON_DELIVERY.name,
    val status: String = OrderStatus.PENDING.name,
    val subtotalCents: Long = 0L,
    val deliveryFeeCents: Long = 0L,
    val totalCents: Long = 0L,
    val itemCount: Long = 0L,
    val items: List<OrderItem> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: OrderStatus
        get() = OrderStatus.fromRaw(status)

    val paymentMethodEnum: PaymentMethod
        get() = PaymentMethod.fromRaw(paymentMethod)

    val shortOrderCode: String
        get() = if (id.length >= 6) "#PA-${id.takeLast(6).uppercase()}" else "#PA-ORDER"

    val formattedAddress: String
        get() = buildString {
            append(streetAddress)
            if (apartment.isNotBlank()) append(", $apartment")
            append(", $city $postalCode")
        }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val streetAddress: String = "",
    val apartment: String = "",
    val city: String = "",
    val postalCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ImagePreset(
    val key: String,
    val label: String
)

object ImagePresets {
    const val BOUQUET_HERO = "bouquet_hero"
    const val GARLAND_CLASSIC = "garland_classic"
    const val MONEY_LUXURY = "money_luxury"
    const val CHOCOLATE_TRUFFLE = "chocolate_truffle"

    val all = listOf(
        ImagePreset(BOUQUET_HERO, "Garden Bouquet"),
        ImagePreset(GARLAND_CLASSIC, "Floral Garland"),
        ImagePreset(MONEY_LUXURY, "Money Bouquet"),
        ImagePreset(CHOCOLATE_TRUFFLE, "Chocolate Bouquet")
    )
}

data class StarterProduct(
    val docId: String,
    val title: String,
    val description: String,
    val category: ProductCategory,
    val priceCents: Long,
    val imageKey: String,
    val featured: Boolean,
    val stemCount: Long
)

object StarterCatalog {
    val items = listOf(
        StarterProduct(
            docId = "starter_blush_peony",
            title = "Blush Peony Linen Bouquet",
            description = "Lush garden roses, velvety ivory peonies, and silver dollar eucalyptus tied with trailing blush silk ribbon in crinkled linen paper.",
            category = ProductCategory.BOUQUET,
            priceCents = 7400L,
            imageKey = ImagePresets.BOUQUET_HERO,
            featured = true,
            stemCount = 24L
        ),
        StarterProduct(
            docId = "starter_meadow_rose",
            title = "Morning Dew Rose Arrangement",
            description = "Soft peach and cream spray roses accented with delicate ranunculus and chamomile sprigs for birthdays and anniversaries.",
            category = ProductCategory.BOUQUET,
            priceCents = 5800L,
            imageKey = ImagePresets.BOUQUET_HERO,
            featured = false,
            stemCount = 16L
        ),
        StarterProduct(
            docId = "starter_royal_garland",
            title = "Royal Jasmine & Rose Garland",
            description = "Hand-woven ceremonial garland crafted from fresh ivory jasmine buds, soft peach marigolds, crimson rose petals, and silk tassels.",
            category = ProductCategory.GARLAND,
            priceCents = 4200L,
            imageKey = ImagePresets.GARLAND_CLASSIC,
            featured = true,
            stemCount = 1L
        ),
        StarterProduct(
            docId = "starter_wedding_garland",
            title = "Bridal Varmala Duo Set",
            description = "A matched pair of artisan floral garlands woven with tight pearl jasmine, rosebuds, and gold-thread finishing tassels.",
            category = ProductCategory.GARLAND,
            priceCents = 8800L,
            imageKey = ImagePresets.GARLAND_CLASSIC,
            featured = false,
            stemCount = 2L
        ),
        StarterProduct(
            docId = "starter_money_classic",
            title = "Emerald Origami Money Bouquet",
            description = "Signature celebration gift featuring 15 crisp fan-folded note rosettes arranged with fresh cream roses, baby's breath, and satin gold ribbon.",
            category = ProductCategory.MONEY,
            priceCents = 12500L,
            imageKey = ImagePresets.MONEY_LUXURY,
            featured = true,
            stemCount = 15L
        ),
        StarterProduct(
            docId = "starter_money_grand",
            title = "Grand Prosperity Money Bouquet",
            description = "Impressive 30-rosette keepsake presentation framed in matte forest green wrap with ivory Ecuadorian roses and pearl trim.",
            category = ProductCategory.MONEY,
            priceCents = 21500L,
            imageKey = ImagePresets.MONEY_LUXURY,
            featured = false,
            stemCount = 30L
        ),
        StarterProduct(
            docId = "starter_choco_truffle",
            title = "Golden Truffle Rose Bouquet",
            description = "Decadent bouquet of 18 gold-foil hazelnut pralines, dark cocoa truffles, and fresh blush roses in pleated ivory and kraft wrap.",
            category = ProductCategory.CHOCOLATE,
            priceCents = 6600L,
            imageKey = ImagePresets.CHOCOLATE_TRUFFLE,
            featured = true,
            stemCount = 18L
        ),
        StarterProduct(
            docId = "starter_choco_velvet",
            title = "Velvet Praline Celebration",
            description = "Generous gift bundle uniting artisan Belgian truffles, roasted almond chocolates, and eucalyptus stems with a terracotta silk bow.",
            category = ProductCategory.CHOCOLATE,
            priceCents = 8900L,
            imageKey = ImagePresets.CHOCOLATE_TRUFFLE,
            featured = false,
            stemCount = 28L
        )
    )
}

data class BuilderOption(
    val id: String,
    val label: String,
    val priceDeltaCents: Long,
    val detail: String = ""
)

object CustomBuilderCatalog {
    val styles = listOf(
        BuilderOption("hand_tied", "Hand-Tied Bouquet", 2200L, "Classic wrapped stems"),
        BuilderOption("money_blend", "Money Fan Blend", 4500L, "Includes 10 rosette folds"),
        BuilderOption("choco_blend", "Chocolate Blend", 3200L, "Includes 12 gold truffles"),
        BuilderOption("garland_weave", "Woven Garland", 2800L, "Hand-strung with tassels")
    )

    val sizes = listOf(
        BuilderOption("petite", "Petite", 0L, "12 stems"),
        BuilderOption("classic", "Classic", 1800L, "24 stems"),
        BuilderOption("grand", "Grand", 3800L, "36 stems")
    )

    val flowers = listOf(
        BuilderOption("blush_rose", "Blush Roses", 1200L),
        BuilderOption("ivory_peony", "Cream Peonies", 1600L),
        BuilderOption("white_jasmine", "White Jasmine", 1000L),
        BuilderOption("orchids", "Phalaenopsis Orchid", 1800L),
        BuilderOption("ranunculus", "Peach Ranunculus", 1400L),
        BuilderOption("sunflowers", "Golden Sunflowers", 900L)
    )

    val greenery = listOf(
        BuilderOption("eucalyptus", "Silver Eucalyptus", 600L),
        BuilderOption("babys_breath", "Baby's Breath", 500L),
        BuilderOption("olive", "Olive Sprigs", 700L),
        BuilderOption("ruscus", "Italian Ruscus", 600L)
    )

    val wrappings = listOf(
        BuilderOption("alabaster_linen", "Alabaster Linen", 400L, "Warm ivory"),
        BuilderOption("forest_matte", "Forest Matte", 500L, "Deep botanical"),
        BuilderOption("kraft_pleated", "Pleated Kraft", 400L, "Artisan neutral"),
        BuilderOption("ivory_silk", "Blush Silk Trim", 800L, "Luxury ribbon")
    )

    val deliverySlots = listOf(
        "Today Express (4–8 PM)",
        "Tomorrow Morning (9 AM–1 PM)",
        "Tomorrow Afternoon (2–6 PM)",
        "This Weekend"
    )

    fun imageKeyForStyle(styleId: String): String = when (styleId) {
        "money_blend" -> ImagePresets.MONEY_LUXURY
        "choco_blend" -> ImagePresets.CHOCOLATE_TRUFFLE
        "garland_weave" -> ImagePresets.GARLAND_CLASSIC
        else -> ImagePresets.BOUQUET_HERO
    }
}
