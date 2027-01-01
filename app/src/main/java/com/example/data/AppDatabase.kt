package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.DutyConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        EmployeeEntity::class,
        DutyRegisterEntity::class,
        DutyAllocationEntity::class,
        OvertimeEntryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dutyDao(): DutyDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val seedScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                "duty_register.db",
            )
                .addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            seedScope.launch {
                                INSTANCE?.let { seedDefaultEmployees(it.dutyDao()) }
                            }
                        }
                    },
                )
                .build()
        }

        suspend fun seedDefaultEmployees(dao: DutyDao) {
            if (dao.getEmployeeCount() == 0) {
                val defaults = DutyConstants.DEFAULT_EMPLOYEES.map {
                    EmployeeEntity(
                        serialNumber = it.serialNumber,
                        designation = it.designation,
                        name = it.name,
                        isActive = true,
                    )
                }
                dao.insertEmployees(defaults)
            }
        }
    }
}
