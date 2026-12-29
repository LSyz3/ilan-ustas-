package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.FirebaseListingAiRepository
import com.example.data.ListingAiRepository
import com.example.model.ListingResult
import com.example.model.ListingUiState
import com.example.model.ProductCondition
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "ListingViewModel"

class ListingViewModel(
    private val repository: ListingAiRepository = FirebaseListingAiRepository()
) : ViewModel() {

    private val sampleListing = ListingResult(
        detectedProduct = "Sony WH-1000XM5 Kablosuz Kulaklık",
        title = "Tertemiz Sony WH-1000XM5 ANC Kulaklık - Evden Çalışma İçin Alındı",
        description = "Evden çalışma döneminde müzik ve toplantılar için özenle kullandığım Sony WH-1000XM5 kablosuz kulaklığımı model değişikliği sebebiyle satıyorum.\n\n" +
            "Kozmetik olarak en ufak bir çizik, soyulma ya da pedlerde ezilme yoktur. Aktif gürültü engelleme (ANC), dokunmatik kontroller ve batarya performansı ilk günkü kondisyonundadır.\n\n" +
            "Sadece masa başında, sigara içilmeyen temiz ortamda muhafaza edildi. İhtiyacı olan güvenle alıp uzun yıllar kullanabilir. Pazarlık sünnettir, ciddi alıcılara yardımcı olurum. Alıcısına şimdiden hayırlı olsun!",
        condition = ProductCondition.AZ_KULLANILMIS,
        conditionReason = "Mat siyah gövdede belirgin çizik veya aşınma görünmüyor; kulak pedleri formunu korumuş.",
        priceMinTl = 7200,
        priceMaxTl = 8600,
        priceNote = "Türkiye ikinci el piyasasında kozmetiği temiz WH-1000XM5 modelleri genellikle bu aralıkta alıcı buluyor.",
    )

    private val _uiState = MutableStateFlow<ListingUiState>(ListingUiState.Sample(sampleListing))
    val uiState: StateFlow<ListingUiState> = _uiState.asStateFlow()

    private var lastAnalyzedUri: Uri? = null

    fun analyzePhoto(context: Context, imageUri: Uri) {
        val appContext = context.applicationContext
        lastAnalyzedUri = imageUri

        if (FirebaseApp.getApps(appContext).isEmpty() && FirebaseApp.initializeApp(appContext) == null) {
            _uiState.value = ListingUiState.Error(
                imageUri = imageUri,
                message = appContext.getString(R.string.error_firebase_missing)
            )
            return
        }

        _uiState.value = ListingUiState.Loading(imageUri)

        viewModelScope.launch {
            try {
                val result = repository.analyzeProductImage(appContext, imageUri)
                _uiState.value = ListingUiState.Success(imageUri, result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Analysis timed out", e)
                _uiState.value = ListingUiState.Error(
                    imageUri = imageUri,
                    message = appContext.getString(R.string.error_timeout)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Photo analysis failed", e)
                val rawMessage = e.localizedMessage.orEmpty()
                val friendlyMessage = if ("Default FirebaseApp is not initialized" in rawMessage) {
                    appContext.getString(R.string.error_firebase_missing)
                } else {
                    rawMessage.ifBlank { appContext.getString(R.string.error_generic) }
                }
                _uiState.value = ListingUiState.Error(
                    imageUri = imageUri,
                    message = friendlyMessage
                )
            }
        }
    }

    fun retryLastPhoto(context: Context) {
        val uri = lastAnalyzedUri ?: return
        analyzePhoto(context, uri)
    }

    fun showError(message: String) {
        _uiState.value = ListingUiState.Error(imageUri = lastAnalyzedUri, message = message)
    }

    fun resetToSample() {
        lastAnalyzedUri = null
        _uiState.value = ListingUiState.Sample(sampleListing)
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ListingViewModel(FirebaseListingAiRepository()) as T
            }
        }
    }
}
