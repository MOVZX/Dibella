package org.movzx.dibella.viewmodel

data class SettingsUiState(
    val lastRoute: String? = null,
    val cacheSize: String = "0 MB",
    val cacheLimitGb: Int = 2,
    val memoryLimitMb: Int = 512,
    val apiKey: String = "",
    val backendBaseUrl: String = "",
    val downloadPath: String? = null,
    val favoritesPath: String? = null,
    val effectiveFavoritesPath: String = "",
    val debugEnabled: Boolean = false,
    val hidePlayerControls: Boolean = false,
    val alwaysEnableHD: Boolean = false,
    val alwaysMuteVideo: Boolean = false,
    val feedVideoAutoplay: Boolean = false,
    val amoledMode: Boolean = false,
    val lockPinSet: Boolean = false,
    val lockFingerprint: Boolean = false,
)
