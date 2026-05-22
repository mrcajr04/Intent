package com.example.intent.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.intent.core.database.Configuration
import com.example.intent.core.engine.AppState
import com.intent.app.IntentApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class IntentViewModel(application: Application) : AndroidViewModel(application) {

    private val intentApp = application as IntentApplication

    val appState: StateFlow<AppState> = intentApp.isReady
        .flatMapLatest { ready ->
            if (ready) intentApp.stateMachine.appState else flowOf(AppState.SETUP)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppState.SETUP)

    val config: StateFlow<Configuration?> = intentApp.isReady
        .filter { it }
        .map { intentApp.repository.getConfig() }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onAppForegrounded() {
        if (intentApp.isReady.value) intentApp.stateMachine.evaluateState()
    }
}
