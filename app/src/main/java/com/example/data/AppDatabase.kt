package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.DutyConstants
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Database(
    entities = [
        EmployeeEntity::class,
        DutyRegisterEntity::class,
        DutyAllocationEntity::class,
        OvertimeEntryEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dutyDao(): DutyDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val seedMutex = Mutex()

        /**
         * Non-destructive migration from v1 to v2:
         * Adds stable employeeCode (EMP001..EMP015+) and optional Firebase Auth link fields
         * without removing or altering any existing duty registers, allocations, or OT entries.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE employees ADD COLUMN employeeCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE employees ADD COLUMN linkedUid TEXT")
                db.execSQL("ALTER TABLE employees ADD COLUMN linkedEmail TEXT")
                db.execSQL(
                    """
                    UPDATE employees
                    SET employeeCode = 'EMP' || printf('%03d', id)
                    WHERE employeeCode = ''
                    """.trimIndent(),
                )
            }
        }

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
                .addMigrations(MIGRATION_1_2)
                .build()
        }

        /**
         * Thread-safe, idempotent seeding of the 15 default employees with stable EMP001..EMP015 codes.
         */
        suspend fun seedDefaultEmployees(dao: DutyDao) {
            seedMutex.withLock {
                if (dao.getEmployeeCount() == 0) {
                    val defaults = DutyConstants.DEFAULT_EMPLOYEES.map {
                        EmployeeEntity(
                            serialNumber = it.serialNumber,
                            designation = it.designation,
                            name = it.name,
                            isActive = true,
                            employeeCode = DutyConstants.formatEmployeeCode(it.serialNumber),
                        )
                    }
                    dao.insertEmployees(defaults)
                } else {
                    // Backfill any blank employeeCode safely without duplicates
                    val existing = dao.getAllEmployeesOnce()
                    val usedCodes = existing.mapNotNull { it.employeeCode.ifBlank { null } }.toMutableSet()
                    existing.filter { it.employeeCode.isBlank() }.forEach { emp ->
                        var candidateNum = emp.id.coerceAtLeast(emp.serialNumber).coerceAtLeast(1)
                        var candidate = DutyConstants.formatEmployeeCode(candidateNum)
                        while (candidate in usedCodes) {
                            candidateNum++
                            candidate = DutyConstants.formatEmployeeCode(candidateNum)
                        }
                        usedCodes.add(candidate)
                        dao.updateEmployee(emp.copy(employeeCode = candidate))
                    }
                    // Apply requested spelling correction for existing local records
                    dao.renameEmployeeName("Nandan Singh", "Dadan Singh")
                    dao.renameEmployeeInAllocations("Nandan Singh", "Dadan Singh")
                    dao.renameEmployeeInOvertime("Nandan Singh", "Dadan Singh")
                }
            }
        }
    }
}
