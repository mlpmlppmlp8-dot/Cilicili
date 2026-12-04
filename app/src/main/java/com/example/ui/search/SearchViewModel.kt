package com.example.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.SearchHistoryEntity
import com.example.data.repository.BiliRepository
import com.example.domain.model.HotSearchItem
import com.example.domain.model.SearchSortOrder
import com.example.domain.model.VideoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val submittedQuery: String = "",
    val sortOrder: SearchSortOrder = SearchSortOrder.TOTAL_RANK,
    val hotSearchList: List<HotSearchItem> = emptyList(),
    val results: List<VideoItem> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasSearched: Boolean = false,
    val hasMore: Boolean = false,
    val currentPage: Int = 1,
    val errorMessage: String? = null
)

class SearchViewModel(private val repository: BiliRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = repository.observeSearchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        loadHotSearch()
    }

    fun onQueryChanged(newQuery: String) {
        _uiState.update {
            if (newQuery.isBlank()) {
                it.copy(
                    query = newQuery,
                    hasSearched = false,
                    results = emptyList(),
                    errorMessage = null
                )
            } else {
                it.copy(query = newQuery)
            }
        }
    }

    fun submitSearch(rawQuery: String = _uiState.value.query) {
        val clean = rawQuery.trim()
        if (clean.isEmpty()) return
        _uiState.update {
            it.copy(
                query = clean,
                submittedQuery = clean,
                isLoading = true,
                hasSearched = true,
                errorMessage = null,
                currentPage = 1
            )
        }
        viewModelScope.launch {
            repository.saveSearchQuery(clean)
            executeSearch(clean, page = 1, sortOrder = _uiState.value.sortOrder, append = false)
        }
    }

    fun selectSortOrder(order: SearchSortOrder) {
        if (_uiState.value.sortOrder == order) return
        _uiState.update { it.copy(sortOrder = order) }
        val activeQuery = _uiState.value.submittedQuery
        if (activeQuery.isNotBlank() && _uiState.value.hasSearched) {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, currentPage = 1) }
            viewModelScope.launch {
                executeSearch(activeQuery, page = 1, sortOrder = order, append = false)
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.hasMore || state.submittedQuery.isBlank()) return
        val nextPage = state.currentPage + 1
        _uiState.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            executeSearch(state.submittedQuery, page = nextPage, sortOrder = state.sortOrder, append = true)
        }
    }

    fun deleteHistoryItem(query: String) {
        viewModelScope.launch { repository.deleteSearchQuery(query) }
    }

    fun clearHistory() {
        viewModelScope.launch { repository.clearSearchHistory() }
    }

    private fun loadHotSearch() {
        viewModelScope.launch {
            repository.getHotSearch().onSuccess { hotItems ->
                _uiState.update { it.copy(hotSearchList = hotItems) }
            }
        }
    }

    private suspend fun executeSearch(
        keyword: String,
        page: Int,
        sortOrder: SearchSortOrder,
        append: Boolean
    ) {
        repository.searchVideos(keyword = keyword, page = page, sortOrder = sortOrder)
            .onSuccess { (items, hasMore) ->
                _uiState.update { cur ->
                    val merged = if (append) {
                        val seen = cur.results.map { it.bvid }.toHashSet()
                        cur.results + items.filterNot { it.bvid in seen }
                    } else {
                        items
                    }
                    cur.copy(
                        results = merged,
                        isLoading = false,
                        isLoadingMore = false,
                        hasMore = hasMore,
                        currentPage = page,
                        errorMessage = null
                    )
                }
            }
            .onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = err.localizedMessage ?: "搜索失败，请稍后重试"
                    )
                }
            }
    }

    class Factory(private val repository: BiliRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SearchViewModel(repository) as T
        }
    }
}
