package com.stickbridge.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stickbridge.domain.model.AppSettings
import com.stickbridge.domain.model.ConversionQuality
import com.stickbridge.domain.model.StickerPack
import com.stickbridge.domain.model.ThemeMode
import com.stickbridge.domain.repository.SettingsRepository
import com.stickbridge.domain.repository.StickerPackRepository
import com.stickbridge.domain.telegram.TelegramImporter
import com.stickbridge.domain.usecase.StickBridgeActions
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    packRepository: StickerPackRepository,
    settingsRepository: SettingsRepository,
    private val telegramImporter: TelegramImporter
) : ViewModel() {

    val recentPacks: StateFlow<List<StickerPack>> = packRepository.observeAllPacks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = settingsRepository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _urlError = MutableStateFlow<String?>(null)
    val urlError: StateFlow<String?> = _urlError.asStateFlow()

    fun onUrlChange(value: String) {
        _urlInput.value = value
        _urlError.value = null
    }

    fun validateUrl(): String? {
        val trimmed = _urlInput.value.trim()
        val shortName = telegramImporter.parsePackShortName(trimmed)
        return if (shortName == null) {
            _urlError.value = "Enter a valid t.me/addstickers/PackName link"
            null
        } else {
            trimmed
        }
    }
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val packRepository: StickerPackRepository,
    private val actions: StickBridgeActions
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _cacheSizeBytes = MutableStateFlow(actions.getCacheSizeBytes())
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    fun setLanguage(lang: String) = viewModelScope.launch { settingsRepository.setLanguage(lang) }
    fun setDefaultPublisher(pub: String) = viewModelScope.launch { settingsRepository.setDefaultPublisher(pub) }
    fun setConversionQuality(q: ConversionQuality) = viewModelScope.launch { settingsRepository.setConversionQuality(q) }
    fun setMaxParallel(count: Int) = viewModelScope.launch { settingsRepository.setMaxParallelOperations(count) }
    fun setKeepOriginals(keep: Boolean) = viewModelScope.launch { settingsRepository.setKeepOriginalFiles(keep) }
    fun setBotToken(token: String) = viewModelScope.launch { settingsRepository.setTelegramBotToken(token) }

    fun clearCache() {
        actions.clearCache()
        _cacheSizeBytes.value = actions.getCacheSizeBytes()
    }

    fun clearHistory() = viewModelScope.launch {
        packRepository.clearHistory()
    }
}
