package com.eflyuav.aifarm.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import com.eflyuav.aifarm.model.TaskStatus
import com.eflyuav.aifarm.model.WorkMode
import com.eflyuav.aifarm.model.LatLng
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

@Entity(tableName = "fields")
data class FieldEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val area: Double,
    val boundaryPointsJson: String
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val workMode: WorkMode,
    val machineId: String,
    val fieldId: String,
    val status: TaskStatus,
    val plannedDate: String,
    val progress: Float = 0f,
    val targetSpeedMps: Float = 0.6f,
    val workingWidthM: Float = 0f,
    val depthCm: Float = 0f,
    val activeTaskId: Long = 0
)

@Entity(tableName = "terminals")
data class TerminalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val mavlinkSystemId: Int,
    val mavlinkComponentId: Int,
    val status: String = "OFFLINE",
    val lastValue: String = "",
    val lastSeenMs: Long = 0
)

@Entity(tableName = "track_points")
data class TrackPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val machineId: String,
    val taskId: Long = 0,
    val latitude: Double,
    val longitude: Double,
    val speedMps: Float = 0f,
    val headingDeg: Float = 0f,
    val timestampMs: Long = System.currentTimeMillis()
)

@Dao
interface FieldDao {
    @Query("SELECT * FROM fields")
    suspend fun getAllFields(): List<FieldEntity>

    @Insert
    suspend fun insertField(field: FieldEntity)

    @Update
    suspend fun updateField(field: FieldEntity)

    @Delete
    suspend fun deleteField(field: FieldEntity)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY id DESC")
    suspend fun getAllTasks(): List<TaskEntity>

    @Insert
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("UPDATE tasks SET status = :status, progress = :progress, activeTaskId = :activeTaskId WHERE id = :id")
    suspend fun updateTaskProgress(id: Long, status: TaskStatus, progress: Float, activeTaskId: Long)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTask(id: Long)
}

@Dao
interface TerminalDao {
    @Query("SELECT * FROM terminals ORDER BY id DESC")
    suspend fun getAllTerminals(): List<TerminalEntity>

    @Insert
    suspend fun insertTerminal(terminal: TerminalEntity): Long

    @Update
    suspend fun updateTerminal(terminal: TerminalEntity)

    @Query("UPDATE terminals SET status = :status, lastValue = :lastValue, lastSeenMs = :lastSeenMs WHERE id = :id")
    suspend fun updateTerminalStatus(id: Long, status: String, lastValue: String, lastSeenMs: Long)

    @Query("DELETE FROM terminals WHERE id = :id")
    suspend fun deleteTerminal(id: Long)
}

@Dao
interface TrackPointDao {
    @Query("SELECT * FROM track_points WHERE machineId = :machineId ORDER BY timestampMs ASC")
    suspend fun getTrackForMachine(machineId: String): List<TrackPointEntity>

    @Insert
    suspend fun insertTrackPoint(point: TrackPointEntity): Long

    @Query("DELETE FROM track_points WHERE machineId = :machineId")
    suspend fun clearTrack(machineId: String)
}

class Converters {
    private val gson = Gson()

    @TypeConverter
    fun fromLatLngList(value: List<LatLng>?): String {
        return gson.toJson(value ?: emptyList<LatLng>())
    }

    @TypeConverter
    fun toLatLngList(value: String?): List<LatLng> {
        if (value.isNullOrEmpty()) return emptyList()
        val listType = object : TypeToken<List<LatLng>>() {}.type
        return gson.fromJson(value, listType)
    }
}

@Database(
    entities = [FieldEntity::class, TaskEntity::class, TerminalEntity::class, TrackPointEntity::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun fieldDao(): FieldDao
    abstract fun taskDao(): TaskDao
    abstract fun terminalDao(): TerminalDao
    abstract fun trackPointDao(): TrackPointDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "aifarm_database"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
