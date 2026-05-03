package com.eflyuav.aifarm.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eflyuav.aifarm.data.AppDatabase
import com.eflyuav.aifarm.data.TerminalEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class TerminalViewModel(application: Application) : AndroidViewModel(application) {
    private val terminalDao = AppDatabase.getDatabase(application).terminalDao()

    private val _terminals = MutableStateFlow<List<TerminalEntity>>(emptyList())
    val terminals: StateFlow<List<TerminalEntity>> = _terminals

    init {
        loadTerminals()
    }

    fun loadTerminals() {
        viewModelScope.launch {
            _terminals.value = terminalDao.getAllTerminals()
        }
    }

    fun addTerminal(name: String, type: String, systemId: Int, componentId: Int) {
        viewModelScope.launch {
            terminalDao.insertTerminal(
                TerminalEntity(
                    name = name,
                    type = type,
                    mavlinkSystemId = systemId,
                    mavlinkComponentId = componentId
                )
            )
            loadTerminals()
        }
    }

    fun updateFromMavlink(terminal: TerminalEntity, online: Boolean, lastValue: String) {
        viewModelScope.launch {
            terminalDao.updateTerminalStatus(
                id = terminal.id,
                status = if (online) "ONLINE" else "OFFLINE",
                lastValue = lastValue,
                lastSeenMs = if (online) System.currentTimeMillis() else terminal.lastSeenMs
            )
            loadTerminals()
        }
    }

    fun deleteTerminal(terminal: TerminalEntity) {
        viewModelScope.launch {
            terminalDao.deleteTerminal(terminal.id)
            loadTerminals()
        }
    }
}
