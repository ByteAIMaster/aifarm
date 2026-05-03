package com.eflyuav.aifarm.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eflyuav.aifarm.data.AppDatabase
import com.eflyuav.aifarm.data.TaskEntity
import com.eflyuav.aifarm.model.TaskStatus
import com.eflyuav.aifarm.model.WorkMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class TaskViewModel(application: Application) : AndroidViewModel(application) {
    private val taskDao = AppDatabase.getDatabase(application).taskDao()

    private val _tasks = MutableStateFlow<List<TaskEntity>>(emptyList())
    val tasks: StateFlow<List<TaskEntity>> = _tasks

    init {
        loadTasks()
    }

    fun loadTasks() {
        viewModelScope.launch {
            _tasks.value = taskDao.getAllTasks()
        }
    }

    fun createTask(
        name: String,
        workMode: WorkMode,
        machineId: String,
        fieldId: String,
        plannedDate: String,
        targetSpeedMps: Float,
        workingWidthM: Float,
        depthCm: Float,
        activeTaskId: Long = 0
    ) {
        viewModelScope.launch {
            taskDao.insertTask(
                TaskEntity(
                    name = name,
                    workMode = workMode,
                    machineId = machineId,
                    fieldId = fieldId,
                    status = TaskStatus.PENDING,
                    plannedDate = plannedDate,
                    targetSpeedMps = targetSpeedMps,
                    workingWidthM = workingWidthM,
                    depthCm = depthCm,
                    activeTaskId = activeTaskId
                )
            )
            loadTasks()
        }
    }

    fun markDispatched(taskId: Long, activeTaskId: Long) {
        viewModelScope.launch {
            taskDao.updateTaskProgress(taskId, TaskStatus.ONGOING, 0.05f, activeTaskId)
            loadTasks()
        }
    }

    fun updateProgress(task: TaskEntity, progress: Float) {
        viewModelScope.launch {
            val status = when {
                progress >= 1f -> TaskStatus.COMPLETED
                progress <= 0f -> TaskStatus.PENDING
                else -> TaskStatus.ONGOING
            }
            taskDao.updateTaskProgress(task.id, status, progress.coerceIn(0f, 1f), task.activeTaskId)
            loadTasks()
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            taskDao.deleteTask(task.id)
            loadTasks()
        }
    }
}
