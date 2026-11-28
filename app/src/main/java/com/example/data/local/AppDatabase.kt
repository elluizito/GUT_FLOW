package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AchievementDao
import com.example.data.local.dao.TaskDao
import com.example.data.local.dao.UserProfileDao
import com.example.data.local.entity.AchievementEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.UserProfileEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        TaskEntity::class,
        UserProfileEntity::class,
        AchievementEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun achievementDao(): AchievementDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "gutflow_database"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .addCallback(DatabaseCallback(scope))
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback(
            private val scope: CoroutineScope
        ) : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    scope.launch(Dispatchers.IO) {
                        populateInitialData(database)
                    }
                }
            }

            override fun onDestructiveMigration(db: SupportSQLiteDatabase) {
                super.onDestructiveMigration(db)
                INSTANCE?.let { database ->
                    scope.launch(Dispatchers.IO) {
                        populateInitialData(database)
                    }
                }
            }
        }

        suspend fun populateInitialData(db: AppDatabase) {
            // Começa 100% zerado: sem atividades pré-carregadas e todas as conquistas bloqueadas
            db.userProfileDao().insertOrUpdate(
                UserProfileEntity(
                    id = 1,
                    xp = 0,
                    level = 1,
                    currentStreak = 0,
                    lastActiveDate = "",
                    totalFocusMinutes = 0,
                    completedTasksCount = 0,
                    evaluatedTasksCount = 0,
                    criticalTasksSolved = 0
                )
            )

            val achievements = listOf(
                AchievementEntity(
                    id = "first_task",
                    title = "Iniciador do Fluxo",
                    description = "Avalie tarefas na Matriz GUT.",
                    iconName = "flag",
                    isUnlocked = false,
                    unlockedAt = null,
                    xpBonus = 50
                ),
                AchievementEntity(
                    id = "crisis_tamer",
                    title = "Domador de Crises",
                    description = "Resolva tarefas de alta prioridade (Score GUT ≥ 60).",
                    iconName = "local_fire_department",
                    isUnlocked = false,
                    unlockedAt = null,
                    xpBonus = 100
                ),
                AchievementEntity(
                    id = "focus_master",
                    title = "Foco Inabalável",
                    description = "Acumule minutos em blocos Pomodoro.",
                    iconName = "timer",
                    isUnlocked = false,
                    unlockedAt = null,
                    xpBonus = 60
                ),
                AchievementEntity(
                    id = "matrix_strategist",
                    title = "Mente Estratégica",
                    description = "Registre decisões priorizadas com consistência.",
                    iconName = "analytics",
                    isUnlocked = false,
                    unlockedAt = null,
                    xpBonus = 80
                ),
                AchievementEntity(
                    id = "streak_champion",
                    title = "Sequência de Ouro",
                    description = "Mantenha dias consecutivos de foco e entregas.",
                    iconName = "bolt",
                    isUnlocked = false,
                    unlockedAt = null,
                    xpBonus = 120
                ),
                AchievementEntity(
                    id = "productivity_titan",
                    title = "Titã da Execução",
                    description = "Conclua tarefas priorizadas no GUTFlow.",
                    iconName = "military_tech",
                    isUnlocked = false,
                    unlockedAt = null,
                    xpBonus = 150
                )
            )
            db.achievementDao().insertAll(achievements)
        }
    }
}
