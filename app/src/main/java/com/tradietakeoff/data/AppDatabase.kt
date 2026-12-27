package com.tradietakeoff.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        StageEntity::class,
        MeasurementEntity::class,
        TakeoffEntity::class,
        TakeoffItemEntity::class,
        AssumptionEntity::class,
        ProjectFileEntity::class,
        PlanCalibrationEntity::class,
        PolylineTraceEntity::class,
        AnalysisRunEntity::class,
        ProposedFindingEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun takeoffDao(): TakeoffDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tradie_takeoff.db"
                ).build().also { instance = it }
            }
    }
}
