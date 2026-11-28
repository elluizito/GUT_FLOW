package com.example.ui.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.billing.BillingManager
import com.example.billing.BillingProducts
import com.example.billing.BillingUiState
import com.example.billing.SubscriptionTier
import com.example.data.firebase.model.FirestoreUserProfile
import com.example.data.firebase.repository.FirestoreSyncRepository
import com.example.data.local.AppDatabase
import com.example.data.local.entity.AchievementEntity
import com.example.data.local.entity.PriorityLevel
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.repository.GutFlowRepository
import com.example.util.CalendarIntegrationHelper
import com.example.util.ProductivityReportExporter
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class PomodoroMode(val label: String, val defaultMinutes: Int) {
    FOCO("Foco Intenso", 25),
    PAUSA_CURTA("Pausa Curta", 5),
    PAUSA_LONGA("Pausa Longa", 15)
}

data class PomodoroState(
    val mode: PomodoroMode = PomodoroMode.FOCO,
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val sessionsCompleted: Int = 0,
    val linkedTaskId: Long? = null,
    val focusDurationMinutes: Int = 25
) {
    val progress: Float
        get() = if (totalSeconds > 0) 1f - (remainingSeconds.toFloat() / totalSeconds.toFloat()) else 0f

    val formattedTime: String
        get() {
            val minutes = remainingSeconds / 60
            val seconds = remainingSeconds % 60
            return "%02d:%02d".format(minutes, seconds)
        }
}

data class XpCelebrationEvent(
    val xpEarned: Int,
    val taskTitle: String,
    val isLevelUp: Boolean = false,
    val newLevel: Int = 1
)

class GutFlowViewModel(
    application: Application,
    private val repository: GutFlowRepository,
    private val firestoreRepository: FirestoreSyncRepository? = null
) : AndroidViewModel(application) {

    val currentGoogleUser = MutableStateFlow(Firebase.auth.currentUser)

    private val _cloudProfile = MutableStateFlow<FirestoreUserProfile?>(null)
    val cloudProfile: StateFlow<FirestoreUserProfile?> = _cloudProfile.asStateFlow()

    private var cloudProfileJob: Job? = null

    val billingManager: BillingManager = BillingManager(
        context = application,
        onEntitlementUpdated = { record ->
            val uid = currentGoogleUser.value?.uid
            if (uid != null && firestoreRepository != null) {
                firestoreRepository.syncSubscriptionPurchase(record)
            }
        }
    )

    val billingState: StateFlow<BillingUiState> = billingManager.uiState

    val activePlanTier: StateFlow<SubscriptionTier> = combine(
        billingState,
        cloudProfile
    ) { billing, cloud ->
        val cloudTier = SubscriptionTier.fromFirestoreKey(cloud?.planTier)
        if (billing.isPro) billing.activeTier else cloudTier
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SubscriptionTier.FREE
    )

    val isPro: StateFlow<Boolean> = activePlanTier
        .map { it.isPro }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val streakShields: StateFlow<Int> = combine(isPro, cloudProfile) { pro, cloud ->
        if (pro) (cloud?.streakShields ?: BillingProducts.DEFAULT_STREAK_SHIELDS_PRO).coerceAtLeast(1) else 0
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    val userProfile: StateFlow<UserProfileEntity> = repository.userProfile
        .combine(MutableStateFlow(Unit)) { profile, _ ->
            profile ?: UserProfileEntity()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserProfileEntity()
        )

    val pendingTasks: StateFlow<List<TaskEntity>> = repository.pendingTasks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val canCreateMoreTasks: StateFlow<Boolean> = combine(isPro, pendingTasks) { pro, pending ->
        pro || pending.size < BillingProducts.FREE_ACTIVE_TASKS_LIMIT
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val completedTasks: StateFlow<List<TaskEntity>> = repository.completedTasks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val topTask: StateFlow<TaskEntity?> = repository.topPendingTask
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val achievements: StateFlow<List<AchievementEntity>> = repository.achievements
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Filters for Priority List Screen
    private val _selectedFilter = MutableStateFlow<PriorityFilter>(PriorityFilter.CRITICAS)
    val selectedFilter: StateFlow<PriorityFilter> = _selectedFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Filtered tasks combining query & priority
    val filteredTasks: StateFlow<List<TaskEntity>> = combine(
        repository.allTasks,
        _selectedFilter,
        _searchQuery
    ) { all, filter, query ->
        all.filter { task ->
            val matchesQuery = query.isBlank() ||
                task.title.contains(query, ignoreCase = true) ||
                task.description.contains(query, ignoreCase = true) ||
                task.category.contains(query, ignoreCase = true)

            val matchesFilter = when (filter) {
                PriorityFilter.TODAS -> !task.isCompleted
                PriorityFilter.CRITICAS -> !task.isCompleted && task.priorityLevel == PriorityLevel.CRITICA
                PriorityFilter.ALTAS -> !task.isCompleted && task.priorityLevel == PriorityLevel.ALTA
                PriorityFilter.MEDIAS -> !task.isCompleted && task.priorityLevel == PriorityLevel.MEDIA
                PriorityFilter.BAIXAS -> !task.isCompleted && task.priorityLevel == PriorityLevel.BAIXA
                PriorityFilter.CONCLUIDAS -> task.isCompleted
            }

            matchesQuery && matchesFilter
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Pomodoro Timer State
    private val _pomodoroState = MutableStateFlow(PomodoroState())
    val pomodoroState: StateFlow<PomodoroState> = _pomodoroState.asStateFlow()
    private var timerJob: Job? = null

    // XP Celebration Event
    private val _celebrationEvent = MutableSharedFlow<XpCelebrationEvent>()
    val celebrationEvent: SharedFlow<XpCelebrationEvent> = _celebrationEvent.asSharedFlow()

    init {
        billingManager.startConnection()

        // Observe authenticated user to bind Firestore profile & subscription entitlement
        viewModelScope.launch {
            currentGoogleUser.collect { firebaseUser ->
                cloudProfileJob?.cancel()
                if (firebaseUser == null) {
                    _cloudProfile.value = null
                } else if (firestoreRepository != null) {
                    cloudProfileJob = viewModelScope.launch {
                        try {
                            firestoreRepository.ensureUserProfile()
                            firestoreRepository.observeUserProfile(firebaseUser.uid)
                                .catch { err ->
                                    Log.w("GUTFlow", "Cloud profile listener error: ${err.message}")
                                }
                                .collect { profile ->
                                    _cloudProfile.value = profile
                                    if (profile != null) {
                                        val cloudTier = SubscriptionTier.fromFirestoreKey(profile.planTier)
                                        if (cloudTier.isPro) {
                                            billingManager.applyCloudEntitlement(cloudTier)
                                            if (profile.customFocusMinutes in 5..90 &&
                                                !_pomodoroState.value.isRunning &&
                                                _pomodoroState.value.mode == PomodoroMode.FOCO &&
                                                _pomodoroState.value.focusDurationMinutes != profile.customFocusMinutes
                                            ) {
                                                val secs = profile.customFocusMinutes * 60
                                                _pomodoroState.value = _pomodoroState.value.copy(
                                                    focusDurationMinutes = profile.customFocusMinutes,
                                                    totalSeconds = secs,
                                                    remainingSeconds = secs
                                                )
                                            }
                                        }
                                    }
                                }
                        } catch (e: Exception) {
                            Log.w("GUTFlow", "Failed to initialize cloud user profile: ${e.message}")
                        }
                    }
                }
            }
        }

        viewModelScope.launch {
            repository.pendingTasks.collect { pending ->
                val currentFilter = _selectedFilter.value
                val isTierFilter = currentFilter in listOf(
                    PriorityFilter.CRITICAS,
                    PriorityFilter.ALTAS,
                    PriorityFilter.MEDIAS,
                    PriorityFilter.BAIXAS
                )
                if (isTierFilter && pending.isNotEmpty()) {
                    val hasCurrentTier = when (currentFilter) {
                        PriorityFilter.CRITICAS -> pending.any { it.priorityLevel == PriorityLevel.CRITICA }
                        PriorityFilter.ALTAS -> pending.any { it.priorityLevel == PriorityLevel.ALTA }
                        PriorityFilter.MEDIAS -> pending.any { it.priorityLevel == PriorityLevel.MEDIA }
                        PriorityFilter.BAIXAS -> pending.any { it.priorityLevel == PriorityLevel.BAIXA }
                        else -> true
                    }
                    if (!hasCurrentTier) {
                        cascadeToNextTier(currentFilter, pending)
                    }
                }
            }
        }
    }

    // Billing actions
    fun purchasePlan(activity: Activity, tier: SubscriptionTier) {
        billingManager.launchPurchaseFlow(activity, tier)
    }

    fun restorePurchases() {
        billingManager.restorePurchases()
    }

    fun clearBillingMessages() {
        billingManager.clearMessages()
    }

    fun openGooglePlaySubscriptions(context: Context) {
        val sku = activePlanTier.value.productId
        val pkg = context.packageName
        val uri = if (sku.isNotBlank()) {
            Uri.parse("https://play.google.com/store/account/subscriptions?sku=$sku&package=$pkg")
        } else {
            Uri.parse("https://play.google.com/store/account/subscriptions")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // Safe no-op if browser/Play Store is absent
        }
    }

    fun exportProductivityReport(context: Context): Boolean {
        return ProductivityReportExporter.shareProductivityReport(
            context = context,
            profile = userProfile.value,
            pendingTasks = pendingTasks.value,
            completedTasks = completedTasks.value,
            planName = activePlanTier.value.displayName
        )
    }

    private fun cascadeToNextTier(fromFilter: PriorityFilter, pending: List<TaskEntity>) {
        val hasCritical = pending.any { it.priorityLevel == PriorityLevel.CRITICA }
        val hasHigh = pending.any { it.priorityLevel == PriorityLevel.ALTA }
        val hasMedium = pending.any { it.priorityLevel == PriorityLevel.MEDIA }
        val hasLow = pending.any { it.priorityLevel == PriorityLevel.BAIXA }

        val nextFilter = when (fromFilter) {
            PriorityFilter.CRITICAS -> when {
                hasHigh -> PriorityFilter.ALTAS
                hasMedium -> PriorityFilter.MEDIAS
                hasLow -> PriorityFilter.BAIXAS
                else -> PriorityFilter.CRITICAS
            }
            PriorityFilter.ALTAS -> when {
                hasMedium -> PriorityFilter.MEDIAS
                hasLow -> PriorityFilter.BAIXAS
                hasCritical -> PriorityFilter.CRITICAS
                else -> PriorityFilter.ALTAS
            }
            PriorityFilter.MEDIAS -> when {
                hasLow -> PriorityFilter.BAIXAS
                hasCritical -> PriorityFilter.CRITICAS
                hasHigh -> PriorityFilter.ALTAS
                else -> PriorityFilter.MEDIAS
            }
            PriorityFilter.BAIXAS -> when {
                hasCritical -> PriorityFilter.CRITICAS
                hasHigh -> PriorityFilter.ALTAS
                hasMedium -> PriorityFilter.MEDIAS
                else -> PriorityFilter.BAIXAS
            }
            else -> fromFilter
        }
        _selectedFilter.value = nextFilter
    }

    fun autoSelectHighestAvailableTier() {
        val pending = pendingTasks.value
        when {
            pending.any { it.priorityLevel == PriorityLevel.CRITICA } -> _selectedFilter.value = PriorityFilter.CRITICAS
            pending.any { it.priorityLevel == PriorityLevel.ALTA } -> _selectedFilter.value = PriorityFilter.ALTAS
            pending.any { it.priorityLevel == PriorityLevel.MEDIA } -> _selectedFilter.value = PriorityFilter.MEDIAS
            pending.any { it.priorityLevel == PriorityLevel.BAIXA } -> _selectedFilter.value = PriorityFilter.BAIXAS
            else -> _selectedFilter.value = PriorityFilter.TODAS
        }
    }

    fun setFilter(filter: PriorityFilter) {
        _selectedFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun addNewTask(
        title: String,
        description: String,
        category: String,
        gravity: Int,
        urgency: Int,
        trend: Int
    ) {
        viewModelScope.launch {
            val score = gravity * urgency * trend
            repository.insertTask(
                title = title.trim(),
                description = description.trim(),
                category = category.ifBlank { "Geral" },
                gravity = gravity.coerceIn(1, 5),
                urgency = urgency.coerceIn(1, 5),
                trend = trend.coerceIn(1, 5)
            )
            _selectedFilter.value = when {
                score >= 100 -> PriorityFilter.CRITICAS
                score >= 60 -> PriorityFilter.ALTAS
                score >= 25 -> PriorityFilter.MEDIAS
                else -> PriorityFilter.BAIXAS
            }

            val uid = currentGoogleUser.value?.uid
            if (uid != null && firestoreRepository != null) {
                try {
                    firestoreRepository.addTask(
                        title = title.trim(),
                        description = description.trim(),
                        category = category.ifBlank { "Geral" },
                        gravity = gravity,
                        urgency = urgency,
                        trend = trend
                    )
                } catch (e: Exception) {
                    Log.w("GUTFlow", "Cloud sync skipped: ${e.message}")
                }
            }
        }
    }

    fun scheduleTaskInCalendar(context: Context, task: TaskEntity) {
        viewModelScope.launch {
            CalendarIntegrationHelper.insertEventIntoCalendar(
                context = context,
                title = task.title,
                description = task.description.ifBlank { "Missão GUT Score: ${task.gutScore} (${task.priorityLevel.label})" }
            )
        }
    }

    fun toggleCalendarSync(enabled: Boolean) {
        viewModelScope.launch {
            val uid = currentGoogleUser.value?.uid
            if (uid != null && firestoreRepository != null) {
                try {
                    firestoreRepository.updateCalendarSync(enabled)
                } catch (e: Exception) {
                    Log.w("GUTFlow", "Calendar sync update skipped: ${e.message}")
                }
            }
        }
    }

    fun updateTaskGUT(task: TaskEntity, gravity: Int, urgency: Int, trend: Int) {
        viewModelScope.launch {
            repository.updateTaskGUT(task, gravity, urgency, trend)
        }
    }

    fun completeTask(task: TaskEntity) {
        viewModelScope.launch {
            val previousLevel = userProfile.value.level
            val xpEarned = repository.completeTask(task)
            if (xpEarned > 0) {
                val newLevel = userProfile.value.level
                _celebrationEvent.emit(
                    XpCelebrationEvent(
                        xpEarned = xpEarned,
                        taskTitle = task.title,
                        isLevelUp = newLevel > previousLevel,
                        newLevel = newLevel
                    )
                )
            }
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
            if (_pomodoroState.value.linkedTaskId == taskId) {
                _pomodoroState.value = _pomodoroState.value.copy(linkedTaskId = null)
            }
        }
    }

    // Pomodoro Actions
    fun linkTaskToPomodoro(taskId: Long) {
        _pomodoroState.value = _pomodoroState.value.copy(linkedTaskId = taskId)
    }

    fun setCustomFocusMinutes(minutes: Int) {
        val safeMinutes = minutes.coerceIn(5, 90)
        pausePomodoro()
        val secs = safeMinutes * 60
        _pomodoroState.value = _pomodoroState.value.copy(
            mode = PomodoroMode.FOCO,
            focusDurationMinutes = safeMinutes,
            totalSeconds = secs,
            remainingSeconds = secs,
            isRunning = false
        )
        viewModelScope.launch {
            val uid = currentGoogleUser.value?.uid
            if (uid != null && firestoreRepository != null) {
                try {
                    firestoreRepository.updateCustomFocusMinutes(safeMinutes)
                } catch (e: Exception) {
                    Log.w("GUTFlow", "Custom focus duration sync skipped: ${e.message}")
                }
            }
        }
    }

    fun setPomodoroMode(mode: PomodoroMode) {
        pausePomodoro()
        val minutes = if (mode == PomodoroMode.FOCO) _pomodoroState.value.focusDurationMinutes else mode.defaultMinutes
        val secs = minutes * 60
        _pomodoroState.value = _pomodoroState.value.copy(
            mode = mode,
            totalSeconds = secs,
            remainingSeconds = secs,
            isRunning = false
        )
    }

    fun togglePomodoro() {
        if (_pomodoroState.value.isRunning) {
            pausePomodoro()
        } else {
            startPomodoro()
        }
    }

    fun startPomodoro() {
        if (_pomodoroState.value.isRunning) return
        _pomodoroState.value = _pomodoroState.value.copy(isRunning = true)
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_pomodoroState.value.remainingSeconds > 0 && _pomodoroState.value.isRunning) {
                delay(1000L)
                val currentRemaining = _pomodoroState.value.remainingSeconds - 1
                if (currentRemaining <= 0) {
                    onPomodoroCompleted()
                    break
                } else {
                    _pomodoroState.value = _pomodoroState.value.copy(remainingSeconds = currentRemaining)
                }
            }
        }
    }

    fun pausePomodoro() {
        timerJob?.cancel()
        _pomodoroState.value = _pomodoroState.value.copy(isRunning = false)
    }

    fun resetPomodoro() {
        pausePomodoro()
        val minutes = if (_pomodoroState.value.mode == PomodoroMode.FOCO) {
            _pomodoroState.value.focusDurationMinutes
        } else {
            _pomodoroState.value.mode.defaultMinutes
        }
        val secs = minutes * 60
        _pomodoroState.value = _pomodoroState.value.copy(
            totalSeconds = secs,
            remainingSeconds = secs,
            isRunning = false
        )
    }

    private suspend fun onPomodoroCompleted() {
        val completedMode = _pomodoroState.value.mode
        val minutesSpent = if (completedMode == PomodoroMode.FOCO) {
            _pomodoroState.value.focusDurationMinutes
        } else {
            completedMode.defaultMinutes
        }
        pausePomodoro()

        if (completedMode == PomodoroMode.FOCO) {
            val xp = repository.completeFocusSession(minutesSpent)
            val newSessions = _pomodoroState.value.sessionsCompleted + 1
            _pomodoroState.value = _pomodoroState.value.copy(
                remainingSeconds = 0,
                isRunning = false,
                sessionsCompleted = newSessions
            )
            _celebrationEvent.emit(
                XpCelebrationEvent(
                    xpEarned = xp,
                    taskTitle = "Sessão de Foco Pomodoro ($minutesSpent min)"
                )
            )
            setPomodoroMode(PomodoroMode.PAUSA_CURTA)
        } else {
            setPomodoroMode(PomodoroMode.FOCO)
        }
    }

    fun resetAllProgress() {
        viewModelScope.launch {
            pausePomodoro()
            val focusMins = _pomodoroState.value.focusDurationMinutes
            _pomodoroState.value = PomodoroState(
                mode = PomodoroMode.FOCO,
                totalSeconds = focusMins * 60,
                remainingSeconds = focusMins * 60,
                isRunning = false,
                sessionsCompleted = 0,
                linkedTaskId = null,
                focusDurationMinutes = focusMins
            )
            _selectedFilter.value = PriorityFilter.CRITICAS
            repository.resetAllProgress()

            val uid = currentGoogleUser.value?.uid
            if (uid != null && firestoreRepository != null) {
                try {
                    firestoreRepository.resetUserProgress()
                } catch (e: Exception) {
                    Log.w("GUTFlow", "Cloud progress reset skipped: ${e.message}")
                }
            }
        }
    }

    fun resetDemoData() {
        viewModelScope.launch {
            repository.resetDemoData()
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        cloudProfileJob?.cancel()
        billingManager.destroy()
    }
}

enum class PriorityFilter(val label: String) {
    CRITICAS("Críticas"),
    ALTAS("Altas"),
    MEDIAS("Médias"),
    BAIXAS("Baixas"),
    TODAS("Todas"),
    CONCLUIDAS("Concluídas")
}

class GutFlowViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GutFlowViewModel::class.java)) {
            val database = AppDatabase.getDatabase(
                application,
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO)
            )
            val repository = GutFlowRepository(
                database.taskDao(),
                database.userProfileDao(),
                database.achievementDao()
            )
            val dbId = application.getString(com.example.R.string.firestore_database_id)
            val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance(dbId)
            val firestoreRepository = FirestoreSyncRepository(firestore)

            return GutFlowViewModel(application, repository, firestoreRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
