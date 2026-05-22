package com.intent.app

import android.app.Application
import com.example.intent.core.database.Configuration
import com.example.intent.core.engine.BehaviorStateMachine
import com.example.intent.core.engine.ProductionClock
import com.intent.app.core.database.AppDatabase
import com.intent.app.core.database.RoomIntentRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class IntentApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val clock = ProductionClock()

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    lateinit var repository: RoomIntentRepository
        private set
    lateinit var stateMachine: BehaviorStateMachine
        private set

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            val database = AppDatabase.getDatabase(this@IntentApplication)
            repository = RoomIntentRepository(database)
            seedDefaultConfiguration()
            // BehaviorStateMachine.init calls evaluateState(); seeding runs first so
            // evaluateState() finds a populated config and skips the SETUP state.
            // If the seed is somehow incomplete, evaluateState()'s null-config guard
            // keeps the machine in SETUP rather than crashing.
            stateMachine = BehaviorStateMachine(repository, clock)
            _isReady.value = true
        }
    }

    private fun seedDefaultConfiguration() {
        if (repository.getConfig() != null) return
        val config = Configuration(
            restrictedApps = listOf(
                "com.google.android.youtube",
                "com.instagram.android",
                "com.zhiliaoapp.musically",   // TikTok
                "com.android.chrome"
            ),
            intentionText = "I want to be more present and intentional with my time.",
            chosenActivities = listOf(
                "Stretch briefly",
                "Drink water",
                "Breathe slowly",
                "Sit quietly"
            ),
            weeklyTargetHours = 4,
            vulnerabilityTime = "18:00",
            bedtimeOptional = "22:00",
            updatedAt = clock.getCurrentTimeMs()
        )
        repository.saveConfig(config)
    }
}
