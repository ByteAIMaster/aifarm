package com.eflyuav.aifarm.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eflyuav.aifarm.data.AppDatabase
import com.eflyuav.aifarm.data.FieldEntity
import com.eflyuav.aifarm.model.LatLng
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class FieldViewModel(application: Application) : AndroidViewModel(application) {
    private val fieldDao = AppDatabase.getDatabase(application).fieldDao()
    
    private val _fields = MutableStateFlow<List<FieldEntity>>(emptyList())
    val fields: StateFlow<List<FieldEntity>> = _fields

    init {
        loadFields()
    }

    private fun loadFields() {
        viewModelScope.launch {
            _fields.value = fieldDao.getAllFields()
        }
    }

    fun saveField(name: String, area: Double, points: List<LatLng>) {
        viewModelScope.launch {
            val gson = com.google.gson.Gson()
            val pointsJson = gson.toJson(points)
            fieldDao.insertField(FieldEntity(name = name, area = area, boundaryPointsJson = pointsJson))
            loadFields()
        }
    }

    fun updateField(field: FieldEntity, name: String, area: Double, points: List<LatLng>) {
        viewModelScope.launch {
            val pointsJson = com.google.gson.Gson().toJson(points)
            fieldDao.updateField(field.copy(name = name, area = area, boundaryPointsJson = pointsJson))
            loadFields()
        }
    }

    fun deleteField(field: FieldEntity) {
        viewModelScope.launch {
            fieldDao.deleteField(field)
            loadFields()
        }
    }
}
