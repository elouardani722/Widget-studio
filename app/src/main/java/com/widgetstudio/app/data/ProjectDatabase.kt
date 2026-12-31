package com.widgetstudio.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val backgroundColor: Int,
    val elementsJson: String,
    val updatedAt: Long,
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latest(): ProjectEntity?

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun find(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: String)
}

@Database(entities = [ProjectEntity::class], version = 1, exportSchema = false)
abstract class ProjectDatabase : RoomDatabase() {
    abstract fun projects(): ProjectDao

    companion object {
        @Volatile
        private var instance: ProjectDatabase? = null

        fun get(context: Context): ProjectDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                ProjectDatabase::class.java,
                "widget-studio.db",
            ).build().also { instance = it }
        }
    }
}

fun WidgetProject.toEntity(): ProjectEntity = ProjectEntity(
    id = id,
    title = title,
    canvasWidth = canvasWidth,
    canvasHeight = canvasHeight,
    backgroundColor = backgroundColor,
    elementsJson = ProjectCodec.encode(copy(elements = elements.map { it.copy(imageData = null) })),
    updatedAt = updatedAt,
)

fun ProjectEntity.toProject(): WidgetProject {
    val decoded = ProjectCodec.decode(
        JSONObjectProjectEnvelope.create(elementsJson, id, title, canvasWidth, canvasHeight, backgroundColor, updatedAt),
    )
    return decoded.copy(id = id, updatedAt = updatedAt)
}

private object JSONObjectProjectEnvelope {
    fun create(elementsJson: String, id: String, title: String, width: Int, height: Int, background: Int, updatedAt: Long): String {
        val stored = org.json.JSONObject(elementsJson)
        stored.put("id", id)
            .put("title", title)
            .put("canvasWidth", width)
            .put("canvasHeight", height)
            .put("backgroundColor", background)
            .put("updatedAt", updatedAt)
        return stored.toString()
    }
}
