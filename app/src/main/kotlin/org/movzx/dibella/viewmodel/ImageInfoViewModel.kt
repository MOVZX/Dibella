package org.movzx.dibella.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.movzx.dibella.data.FeedRepository
import org.movzx.dibella.model.GenerationInfo

@HiltViewModel
class ImageInfoViewModel
@Inject
constructor(
    private val feedRepository: FeedRepository,
) : ViewModel() {
    private val _info = MutableStateFlow<GenerationInfo?>(null)
    val info: StateFlow<GenerationInfo?> = _info.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var loadJob: Job? = null
    private val cache = mutableMapOf<Long, GenerationInfo>()

    fun load(image: org.movzx.dibella.model.CivitaiImage) {
        loadJob?.cancel()
        _info.value = null

        if (!image.url.startsWith("http", true)) {
            _isLoading.value = false
            _info.value =
                org.movzx.dibella.model.GenerationInfo(
                    error = "Local file - no online generation info",
                )

            return
        }

        cache[image.id]?.let { cached ->
            _info.value = cached

            return
        }

        _isLoading.value = true

        loadJob =
            viewModelScope.launch {
                val info = feedRepository.getGenerationInfo(image.id)

                // Keselamatan jaringan tidak disimpan, supaya pembukaan ulang mencobanya lagi.
                if (info.error.isNullOrBlank()) cache[image.id] = info

                _info.value = info
                _isLoading.value = false
            }
    }
}
