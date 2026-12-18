package com.example.shalatku

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.shalatku.data.PrayerLogDao
import com.example.shalatku.data.PrayerLogEntry
import com.example.shalatku.data.PrayerRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import com.example.shalatku.data.SalatKuSettingsRepository
import com.example.shalatku.data.LocationProvider

class SalatKuViewModel(
    private val dao: PrayerLogDao,
    private val settingsRepository: SalatKuSettingsRepository,
    private val locationProvider: LocationProvider,
    private val repository: PrayerRepository = PrayerRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(SalatKuUiState())
    val uiState: StateFlow<SalatKuUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    private val today: String
        get() = LocalDate.now().toString()

    // Room adalah satu-satunya sumber donePrayers.
    init {
        viewModelScope.launch {
            settingsRepository.roundSize.collect { size ->
                _uiState.update { it.copy(roundSize = size) }
            }
        }
        viewModelScope.launch {
            dao.observeByDate(today).collect { entries ->
                val done = entries.filter { it.isDone }.map { it.prayerName }
                _uiState.update { it.copy(donePrayers = done) }
            }
        }
    }

    // M13 CP3: the one public entry point.
    fun onEvent(event: SalatKuEvent) {
        when (event) {
            is SalatKuEvent.PrayerToggled -> togglePrayer(event.name)
            SalatKuEvent.PrayersCleared -> clearPrayers()
            is SalatKuEvent.DaySelected -> selectDay(event.index)
            SalatKuEvent.TasbihIncremented -> incrementTasbih()
            SalatKuEvent.TasbihReset -> resetTasbih()
            is SalatKuEvent.RoundSizeSelected -> setRoundSize(event.size)
            SalatKuEvent.PrayersLoadRequested -> loadPrayers()
            SalatKuEvent.PrayersLoadRequestedWithFailure -> loadPrayers(shouldFail = true)
            SalatKuEvent.PrayersLoadCancelled -> cancelLoading()
            SalatKuEvent.QiblaLoadRequested -> loadQibla()
        }
    }

    private fun loadPrayers(shouldFail: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                coroutineScope {
                    val prayersDeferred = async {
                        if (shouldFail) {
                            // Tombol tes error tetap memakai simulasi gagal
                            repository.getPrayersWithFailure()
                        } else {
                            // Tahap 4: jadwal asli dari AlAdhan API
                            val (lat, lng) = locationProvider.getLastLocation()
                            repository.getPrayersFromApi(lat, lng)
                        }
                    }
                    val reminderDeferred = async { repository.getReminder() }
                    val prayers = prayersDeferred.await()
                    val reminder = reminderDeferred.await()
                    _uiState.update {
                        it.copy(prayers = prayers, reminder = reminder, isLoading = false)
                    }
                }
            } catch (e: IOException) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message) }
            }
        }
    }

    private fun cancelLoading() {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = false) }
    }
    private fun loadQibla() {
        viewModelScope.launch {
            try {
                val (lat, lng) = locationProvider.getLastLocation()
                val direction = repository.getQiblaDirection(lat, lng)
                _uiState.update { it.copy(qiblaDirection = direction, errorMessage = null) }
            } catch (e: IOException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    // Hanya menulis ke Room. Tampilan berubah sendiri lewat init{} di atas.
    private fun togglePrayer(name: String) {
        val isCurrentlyDone = name in _uiState.value.donePrayers
        viewModelScope.launch {
            dao.upsert(
                PrayerLogEntry(
                    prayerName = name,
                    date = today,
                    isDone = !isCurrentlyDone
                )
            )
        }
    }

    private fun clearPrayers() {
        viewModelScope.launch { dao.clearDate(today) }
    }

    private fun selectDay(index: Int) {
        _uiState.update { it.copy(selectedDay = index) }
    }

    private fun incrementTasbih() {
        _uiState.update { state ->
            val next = state.tasbihCount + 1
            if (next == state.roundSize) {
                state.copy(tasbihCount = 0, completedRounds = state.completedRounds + 1)
            } else {
                state.copy(tasbihCount = next)
            }
        }
    }

    private fun resetTasbih() {
        _uiState.update { it.copy(tasbihCount = 0, completedRounds = 0) }
    }

    private fun setRoundSize(size: Int) {
        // HW12 rule: a new target resets the current count but keeps the completed rounds.
        _uiState.update { it.copy(roundSize = size, tasbihCount = 0) }
        viewModelScope.launch { settingsRepository.setRoundSize(size) }
    }
}