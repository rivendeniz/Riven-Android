package com.example.data.runtime

import com.example.domain.model.JavaDownloadState
import com.example.domain.model.JavaMajorVersion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Foreground Service ile UI ekranları arasında JRE indirme/çıkarma
 * durumlarını eşzamanlı paylaşan tekil (singleton) durum deposu.
 */
@Singleton
class JavaDownloadStateHolder @Inject constructor() {

    private val _states = MutableStateFlow<Map<JavaMajorVersion, JavaDownloadState>>(emptyMap())
    val states: StateFlow<Map<JavaMajorVersion, JavaDownloadState>> = _states.asStateFlow()

    fun updateState(version: JavaMajorVersion, state: JavaDownloadState) {
        _states.update { current ->
            current.toMutableMap().apply {
                if (state is JavaDownloadState.Idle) remove(version) else put(version, state)
            }
        }
    }

    fun getState(version: JavaMajorVersion): JavaDownloadState {
        return _states.value[version] ?: JavaDownloadState.Idle
    }
}
