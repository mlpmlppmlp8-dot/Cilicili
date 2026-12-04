package com.example.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.BiliRepository
import com.example.domain.model.BiliCategory
import com.example.domain.model.VideoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val selectedCategory: BiliCategory = BiliCategory.POPULAR,
    val videos: List<VideoItem> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val currentPage: Int = 1,
    val errorMessage: String? = null
)

class HomeViewModel(private val repository: BiliRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadCategory(BiliCategory.POPULAR)
    }

    fun selectCategory(category: BiliCategory) {
        if (_uiState.value.selectedCategory == category && _uiState.value.videos.isNotEmpty()) return
        loadCategory(category)
    }

    fun refresh() {
        loadCategory(_uiState.value.selectedCategory, isRefresh = true)
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.hasMore || !state.selectedCategory.isPopular) return

        val nextPage = state.currentPage + 1
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            repository.getCategoryVideos(state.selectedCategory, page = nextPage)
                .onSuccess { (moreVideos, hasMore) ->
                    _uiState.update { cur ->
                        val existingIds = cur.videos.map { it.bvid }.toHashSet()
                        val distinctNew = moreVideos.filterNot { it.bvid in existingIds }
                        cur.copy(
                            videos = cur.videos + distinctNew,
                            isLoadingMore = false,
                            hasMore = hasMore,
                            currentPage = nextPage,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingMore = false,
                            errorMessage = err.localizedMessage ?: "加载更多失败"
                        )
                    }
                }
        }
    }

    private fun loadCategory(category: BiliCategory, isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedCategory = category,
                    isLoading = !isRefresh,
                    isRefreshing = isRefresh,
                    errorMessage = null,
                    currentPage = 1
                )
            }
            repository.getCategoryVideos(category, page = 1)
                .onSuccess { (items, hasMore) ->
                    _uiState.update {
                        it.copy(
                            videos = items,
                            isLoading = false,
                            isRefreshing = false,
                            hasMore = hasMore,
                            currentPage = 1,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = err.localizedMessage ?: "网络连接失败，请稍后重试"
                        )
                    }
                }
        }
    }

    class Factory(private val repository: BiliRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository) as T
        }
    }
}
