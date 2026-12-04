package com.example.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.BiliRepository
import com.example.domain.model.AspectRatioMode
import com.example.domain.model.VideoDetail
import com.example.domain.model.VideoItem
import com.example.domain.model.VideoPage
import com.example.domain.model.VideoQualityOption
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerUiState(
    val bvid: String = "",
    val detail: VideoDetail? = null,
    val relatedVideos: List<VideoItem> = emptyList(),
    val activePage: VideoPage? = null,
    val availableQualities: List<VideoQualityOption> = emptyList(),
    val selectedQuality: VideoQualityOption? = null,
    val playbackSpeed: Float = 1.0f,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    val isFullscreen: Boolean = false,
    val isScreenLocked: Boolean = false,
    val isFavorite: Boolean = false,
    val initialSeekPositionMs: Long = 0L,
    val showResumeBanner: Boolean = false,
    val isLoadingDetail: Boolean = true,
    val isLoadingStream: Boolean = true,
    val errorMessage: String? = null,
    val streamErrorMessage: String? = null
)

class PlayerViewModel(
    private val initialBvid: String,
    private val repository: BiliRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState(bvid = initialBvid))
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var favoriteJob: Job? = null
    private var loadJob: Job? = null

    init {
        loadVideo(initialBvid)
    }

    fun loadVideo(bvid: String) {
        if (bvid.isBlank()) return
        loadJob?.cancel()
        favoriteJob?.cancel()

        favoriteJob = viewModelScope.launch {
            repository.observeIsFavorite(bvid).collect { fav ->
                _uiState.update { it.copy(isFavorite = fav) }
            }
        }

        loadJob = viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            _uiState.update {
                it.copy(
                    bvid = bvid,
                    detail = null,
                    relatedVideos = emptyList(),
                    activePage = null,
                    availableQualities = emptyList(),
                    selectedQuality = null,
                    playbackSpeed = prefs.defaultPlaybackSpeed,
                    aspectRatioMode = prefs.defaultAspectRatio,
                    initialSeekPositionMs = 0L,
                    showResumeBanner = false,
                    isLoadingDetail = true,
                    isLoadingStream = true,
                    errorMessage = null,
                    streamErrorMessage = null
                )
            }

            // Load video metadata & pages
            val detailResult = repository.getVideoDetail(bvid)
            detailResult.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingDetail = false,
                        isLoadingStream = false,
                        errorMessage = err.localizedMessage ?: "加载视频信息失败"
                    )
                }
                return@launch
            }

            val detail = detailResult.getOrThrow()
            val firstPage = detail.pages.firstOrNull()

            // Check watch history for resume position
            val savedHistory = repository.getSavedHistory(bvid)
            val resumePosMs = if (prefs.autoResumePlayback && savedHistory != null) {
                val totalMs = (detail.video.durationSeconds * 1000L).coerceAtLeast(savedHistory.totalDurationMs)
                if (savedHistory.lastPositionMs in 3_000L..(totalMs - 5_000L).coerceAtLeast(3_000L)) {
                    savedHistory.lastPositionMs
                } else 0L
            } else 0L

            _uiState.update {
                it.copy(
                    detail = detail,
                    activePage = firstPage,
                    initialSeekPositionMs = resumePosMs,
                    showResumeBanner = resumePosMs > 0L,
                    isLoadingDetail = false
                )
            }

            if (firstPage != null) {
                repository.recordVideoOpened(detail.video, firstPage.cid)
                fetchStream(bvid = bvid, cid = firstPage.cid, preferredQn = prefs.preferredQualityQn)
            }

            // Load related videos concurrently without blocking playback
            launch {
                repository.getRelatedVideos(bvid).onSuccess { related ->
                    _uiState.update { it.copy(relatedVideos = related) }
                }
            }
        }
    }

    fun selectPage(page: VideoPage) {
        val state = _uiState.value
        if (state.activePage?.cid == page.cid) return
        viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            _uiState.update {
                it.copy(
                    activePage = page,
                    initialSeekPositionMs = 0L,
                    showResumeBanner = false,
                    isLoadingStream = true,
                    streamErrorMessage = null
                )
            }
            state.detail?.video?.let { repository.recordVideoOpened(it, page.cid) }
            fetchStream(state.bvid, page.cid, preferredQn = state.selectedQuality?.qn ?: prefs.preferredQualityQn)
        }
    }

    fun selectQuality(option: VideoQualityOption, currentPositionMs: Long) {
        if (_uiState.value.selectedQuality?.qn == option.qn) return
        _uiState.update {
            it.copy(
                selectedQuality = option,
                initialSeekPositionMs = currentPositionMs.coerceAtLeast(0L),
                showResumeBanner = false,
                streamErrorMessage = null
            )
        }
    }

    fun retryStream() {
        val state = _uiState.value
        val page = state.activePage ?: return
        viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            _uiState.update { it.copy(isLoadingStream = true, streamErrorMessage = null) }
            fetchStream(state.bvid, page.cid, preferredQn = state.selectedQuality?.qn ?: prefs.preferredQualityQn)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        _uiState.update { it.copy(playbackSpeed = speed) }
    }

    fun setAspectRatioMode(mode: AspectRatioMode) {
        _uiState.update { it.copy(aspectRatioMode = mode) }
    }

    fun setFullscreen(fullscreen: Boolean) {
        _uiState.update { it.copy(isFullscreen = fullscreen, isScreenLocked = if (!fullscreen) false else it.isScreenLocked) }
    }

    fun toggleScreenLock() {
        _uiState.update { it.copy(isScreenLocked = !it.isScreenLocked) }
    }

    fun dismissResumeBanner() {
        _uiState.update { it.copy(showResumeBanner = false) }
    }

    fun toggleFavorite() {
        val video = _uiState.value.detail?.video ?: return
        viewModelScope.launch {
            repository.toggleFavorite(video)
        }
    }

    fun saveWatchProgress(positionMs: Long, totalDurationMs: Long) {
        val bvid = _uiState.value.bvid
        if (bvid.isBlank()) return
        viewModelScope.launch {
            repository.updateWatchProgress(bvid, positionMs, totalDurationMs)
        }
    }

    private suspend fun fetchStream(bvid: String, cid: Long, preferredQn: Int) {
        repository.getPlayUrl(bvid = bvid, cid = cid, preferredQn = preferredQn)
            .onSuccess { playResult ->
                val chosen = playResult.availableQualities.firstOrNull { it.qn == playResult.selectedQn }
                    ?: playResult.availableQualities.firstOrNull()
                _uiState.update {
                    it.copy(
                        availableQualities = playResult.availableQualities,
                        selectedQuality = chosen,
                        isLoadingStream = false,
                        streamErrorMessage = if (chosen == null) "未解析到可用视频流" else null
                    )
                }
            }
            .onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingStream = false,
                        streamErrorMessage = err.localizedMessage ?: "视频流解析失败，请稍后重试"
                    )
                }
            }
    }

    class Factory(
        private val bvid: String,
        private val repository: BiliRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlayerViewModel(bvid, repository, preferencesRepository) as T
        }
    }
}
