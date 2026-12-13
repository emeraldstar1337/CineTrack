package io.github.cinetrack.ui.screens.stats

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.domain.ExtendedStats
import io.github.cinetrack.domain.ExtendedStatsCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@Immutable
data class StatsUiState(
    val stats: ExtendedStats = ExtendedStatsCalculator.compute(emptyList(), emptyList(), null),
)

class StatsViewModel(
    libraryRepository: LibraryRepository,
) : ViewModel() {

    private val selectedYear = MutableStateFlow<Int?>(null)

    val uiState: StateFlow<StatsUiState> = combine(
        libraryRepository.observeAllItems(),
        libraryRepository.observeAllDiaryEntries(),
        selectedYear,
    ) { items, diary, year ->
        StatsUiState(
            stats = ExtendedStatsCalculator.compute(
                items = items,
                diaryEntries = diary,
                selectedYear = year,
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = StatsUiState(),
    )

    fun selectYear(year: Int?) {
        selectedYear.value = year
    }
}
