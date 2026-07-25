package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.ActionButtonEntity

@Database(entities = [ActionButtonEntity::class], version = 1, exportSchema = false)
abstract class ActionCraftDatabase : RoomDatabase() {
    abstract fun actionButtonDao(): ActionButtonDao

    companion object {
        @Volatile
        private var INSTANCE: ActionCraftDatabase? = null

        fun getDatabase(context: Context): ActionCraftDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ActionCraftDatabase::class.java,
                    "action_craft_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
