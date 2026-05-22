package com.intent.app

import android.app.Application
import com.example.intent.core.database.Configuration
import com.example.intent.core.database.InMemoryIntentRepository
import com.example.intent.core.engine.BehaviorStateMachine
import com.example.intent.core.engine.ProductionClock

class IntentApplication : Application() {

    val clock = ProductionClock()
    val repository = InMemoryIntentRepository()
    lateinit var stateMachine: BehaviorStateMachine
        private set

    override fun onCreate() {
        super.onCreate()
        seedDefaultConfiguration()
        stateMachine = BehaviorStateMachine(repository, clock)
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
