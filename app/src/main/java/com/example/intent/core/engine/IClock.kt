package com.example.intent.core.engine

interface IClock {
    fun getCurrentTimeMs(): Long
}

class ProductionClock : IClock {
    override fun getCurrentTimeMs(): Long {
        return System.currentTimeMillis()
    }
}

class SimulativeDeveloperClock(initialSimulatedTimeMs: Long = System.currentTimeMillis()) : IClock {
    private var baseRealTimeMs: Long = System.currentTimeMillis()
    private var baseSimulatedTimeMs: Long = initialSimulatedTimeMs
    private var timeMultiplier: Double = 1.0

    override fun getCurrentTimeMs(): Long {
        val elapsedRealTime = System.currentTimeMillis() - baseRealTimeMs
        return baseSimulatedTimeMs + (elapsedRealTime * timeMultiplier).toLong()
    }

    fun advanceByMinutes(minutes: Long) {
        baseSimulatedTimeMs = getCurrentTimeMs() + minutes * 60 * 1000
        baseRealTimeMs = System.currentTimeMillis()
    }

    fun setTime(hour: Int, minute: Int) {
        val currentSimTime = getCurrentTimeMs()
        val calendar = java.util.Calendar.getInstance().apply {
            timeInMillis = currentSimTime
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, minute)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        baseSimulatedTimeMs = calendar.timeInMillis
        baseRealTimeMs = System.currentTimeMillis()
    }

    fun setMultiplier(multiplier: Double) {
        // Sync baselines right before changing multiplier to preserve continuum
        baseSimulatedTimeMs = getCurrentTimeMs()
        baseRealTimeMs = System.currentTimeMillis()
        timeMultiplier = multiplier
    }

    fun getMultiplier(): Double = timeMultiplier
}
