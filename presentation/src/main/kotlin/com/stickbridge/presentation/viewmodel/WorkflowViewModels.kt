package com.stickbridge.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stickbridge.domain.model.ConversionJob
import com.stickbridge.domain.model.PackSplitResultInfo
import com.stickbridge.domain.model.Sticker
import com.stickbridge.domain.model.StickerPack
import com.stickbridge.domain.model.StickerPackWithStickers
import com.stickbridge.domain.model.WhatsAppPack
import com.stickbridge.domain.repository.StickerPackRepository
import com.stickbridge.domain.telegram.ImportProgress
import com.stickbridge.domain.usecase.StickBridgeActions
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.net.URLDecoder
import javax.inject.Inject

@HiltViewModel
class ImportViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val actions: StickBridgeActions
) : ViewModel() {

    private val rawUrl: String = URLDecoder.decode(
        savedStateHandle.get<String>("encodedUrl") ?: "",
        "UTF-8"
    )

    private val _progress = MutableStateFlow<ImportProgress>(ImportProgress.Connecting)
    val progress: StateFlow<ImportProgress> = _progress.asStateFlow()

    private var importJob: Job? = null

    init {
        startImport()
    }

    fun startImport() {
        importJob?.cancel()
        importJob = viewModelScope.launch {
            actions.startImport(rawUrl).collect { state ->
                _progress.value = state
            }
        }
    }

    fun cancelImport() {
        importJob?.cancel()
    }
}

@HiltViewModel
class StickerPreviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: StickerPackRepository
) : ViewModel() {

    private val packId: String = savedStateHandle.get<String>("packId") ?: ""

    val packWithStickers: StateFlow<StickerPackWithStickers?> =
        repository.observePackWithStickers(packId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun toggleSticker(sticker: Sticker) = viewModelScope.launch {
        repository.updateStickerSelection(sticker.id, !sticker.isSelected)
    }

    fun selectAll() = viewModelScope.launch {
        repository.updateAllStickersSelection(packId, true)
    }

    fun deselectAll() = viewModelScope.launch {
        repository.updateAllStickersSelection(packId, false)
    }
}

@HiltViewModel
class ConversionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: StickerPackRepository,
    private val actions: StickBridgeActions
) : ViewModel() {

    val packId: String = savedStateHandle.get<String>("packId") ?: ""

    val packWithStickers: StateFlow<StickerPackWithStickers?> =
        repository.observePackWithStickers(packId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val conversionJob: StateFlow<ConversionJob?> =
        repository.observeLatestConversionJob(packId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        viewModelScope.launch {
            actions.startConversion(packId)
        }
    }

    fun cancel() {
        actions.cancelConversion(packId)
    }
}

@HiltViewModel
class WhatsAppPreviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: StickerPackRepository,
    private val actions: StickBridgeActions
) : ViewModel() {

    private val packId: String = savedStateHandle.get<String>("packId") ?: ""

    private val _splitResult = MutableStateFlow<PackSplitResultInfo?>(null)
    val splitResult: StateFlow<PackSplitResultInfo?> = _splitResult.asStateFlow()

    val installedTargets: List<Pair<String, String>> = actions.getInstalledWhatsAppPackages()

    init {
        refreshPacks()
    }

    fun refreshPacks() = viewModelScope.launch {
        _splitResult.value = actions.buildWhatsAppPacks(packId)
    }

    fun updateMetadata(displayName: String, publisher: String, thumbnailPath: String?) = viewModelScope.launch {
        repository.updatePackMetadata(packId, displayName, publisher, thumbnailPath)
        refreshPacks()
    }

    fun moveSticker(pack: WhatsAppPack, fromIndex: Int, toIndex: Int) = viewModelScope.launch {
        if (fromIndex !in pack.stickers.indices || toIndex !in pack.stickers.indices) return@launch
        val mutable = pack.stickers.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        mutable.forEachIndexed { idx, sticker ->
            repository.updateSticker(sticker.copy(sortOrder = idx))
        }
        refreshPacks()
    }

    fun addToWhatsApp(pack: WhatsAppPack, targetPkg: String? = null) = viewModelScope.launch {
        actions.launchWhatsAppImport(pack, targetPkg)
    }
}

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val repository: StickerPackRepository,
    private val actions: StickBridgeActions
) : ViewModel() {

    val packs: StateFlow<List<StickerPack>> = repository.observeAllPacks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun deletePack(packId: String) = viewModelScope.launch {
        repository.deletePack(packId)
    }

    fun retryConversion(packId: String) = viewModelScope.launch {
        actions.startConversion(packId)
    }
}
