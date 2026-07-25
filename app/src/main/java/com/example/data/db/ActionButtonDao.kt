package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.ActionButtonEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ActionButtonDao {
    @Query("SELECT * FROM action_buttons ORDER BY isFavorite DESC, usageCount DESC, id DESC")
    fun getAllButtons(): Flow<List<ActionButtonEntity>>

    @Query("SELECT * FROM action_buttons WHERE id = :id LIMIT 1")
    suspend fun getButtonById(id: Int): ActionButtonEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertButton(button: ActionButtonEntity): Long

    @Update
    suspend fun updateButton(button: ActionButtonEntity)

    @Query("DELETE FROM action_buttons WHERE id = :id")
    suspend fun deleteButtonById(id: Int)

    @Query("UPDATE action_buttons SET usageCount = usageCount + 1 WHERE id = :id")
    suspend fun incrementUsage(id: Int)

    @Query("UPDATE action_buttons SET isFavorite = NOT isFavorite WHERE id = :id")
    suspend fun toggleFavorite(id: Int)
}
