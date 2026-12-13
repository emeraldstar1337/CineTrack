package io.github.cinetrack.ui.screens.lists

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.domain.CustomListWithItems
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class ListDetailUiState(
    val listWithItems: CustomListWithItems? = null,
    val isLoading: Boolean = true,
)

class ListDetailViewModel(
    private val listId: Long,
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    val uiState: StateFlow<ListDetailUiState> = libraryRepository
        .observeListWithItems(listId)
        .map { data -> ListDetailUiState(listWithItems = data, isLoading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = ListDetailUiState(),
        )

    fun updateList(name: String, description: String?, isRanked: Boolean) {
        viewModelScope.launch {
            libraryRepository.updateList(listId, name, description, isRanked)
        }
    }

    fun deleteList(onDeleted: () -> Unit) {
        viewModelScope.launch {
            libraryRepository.deleteList(listId)
            onDeleted()
        }
    }

    fun removeItem(mediaId: String) {
        viewModelScope.launch {
            libraryRepository.removeItemFromList(listId, mediaId)
        }
    }

    fun moveItem(mediaId: String, moveUp: Boolean) {
        viewModelScope.launch {
            libraryRepository.moveListItem(listId, mediaId, moveUp)
        }
    }
}
