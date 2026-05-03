package com.eflyuav.aifarm.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eflyuav.aifarm.data.AppDatabase
import com.eflyuav.aifarm.data.TrackPointEntity
import com.eflyuav.aifarm.model.LatLng
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

class TrackViewModel(application: Application) : AndroidViewModel(application) {
    private val trackDao = AppDatabase.getDatabase(application).trackPointDao()
    private val _track = MutableStateFlow<List<TrackPointEntity>>(emptyList())
    val track: StateFlow<List<TrackPointEntity>> = _track

    fun loadTrack(machineId: String) {
        viewModelScope.launch {
            _track.value = trackDao.getTrackForMachine(machineId)
        }
    }

    fun savePoint(
        machineId: String,
        point: LatLng,
        speedMps: Float,
        headingDeg: Float,
        taskId: Long = 0
    ) {
        val last = _track.value.lastOrNull()
        if (last != null &&
            abs(last.latitude - point.latitude) < 0.0000001 &&
            abs(last.longitude - point.longitude) < 0.0000001
        ) {
            return
        }
        viewModelScope.launch {
            trackDao.insertTrackPoint(
                TrackPointEntity(
                    machineId = machineId,
                    taskId = taskId,
                    latitude = point.latitude,
                    longitude = point.longitude,
                    speedMps = speedMps,
                    headingDeg = headingDeg
                )
            )
            _track.value = trackDao.getTrackForMachine(machineId)
        }
    }

    fun clearTrack(machineId: String) {
        viewModelScope.launch {
            trackDao.clearTrack(machineId)
            _track.value = emptyList()
        }
    }
}
