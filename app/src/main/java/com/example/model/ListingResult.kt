package com.example.model

import android.net.Uri
import java.text.NumberFormat
import java.util.Locale

enum class ProductCondition(val label: String) {
    SIFIR_GIBI("Sıfır Gibi"),
    AZ_KULLANILMIS("Az Kullanılmış"),
    YIPRANMIS("Yıpranmış");

    companion object {
        fun fromRaw(raw: String): ProductCondition {
            val normalized = raw.trim().lowercase(Locale.forLanguageTag("tr-TR"))
            return when {
                "sıfır" in normalized || "sifir" in normalized -> SIFIR_GIBI
                "yıpranmış" in normalized || "yipranmis" in normalized -> YIPRANMIS
                else -> AZ_KULLANILMIS
            }
        }
    }
}

data class ListingResult(
    val detectedProduct: String,
    val title: String,
    val description: String,
    val condition: ProductCondition,
    val conditionReason: String,
    val priceMinTl: Int,
    val priceMaxTl: Int,
    val priceNote: String,
) {
    val formattedPriceRange: String
        get() {
            val formatter = NumberFormat.getIntegerInstance(Locale.forLanguageTag("tr-TR"))
            val low = minOf(priceMinTl, priceMaxTl)
            val high = maxOf(priceMinTl, priceMaxTl)
            return "${formatter.format(low)} TL - ${formatter.format(high)} TL"
        }

    val fullShareableText: String
        get() = buildString {
            appendLine(title)
            appendLine()
            appendLine(description)
            appendLine()
            appendLine("Durum: ${condition.label} ($conditionReason)")
            append("Tahmini Fiyat: $formattedPriceRange")
        }
}

sealed interface ListingUiState {
    data class Sample(val listing: ListingResult) : ListingUiState
    data class Loading(val imageUri: Uri) : ListingUiState
    data class Success(val imageUri: Uri, val listing: ListingResult) : ListingUiState
    data class Error(val imageUri: Uri?, val message: String) : ListingUiState
}
