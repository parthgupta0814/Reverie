package com.parth.reverie.core.common

import androidx.lifecycle.SavedStateHandle

/**
 * Type-safe navigation argument readers preventing ClassCastException when a
 * SavedStateHandle key holds a Long/Int default value and an Elvis fallback calls get<String>().
 */
fun SavedStateHandle.readLongArg(key: String, defaultValue: Long = -1L): Long {
    val raw: Any? = get<Any?>(key)
    return when (raw) {
        is Long -> raw
        is Int -> raw.toLong()
        is String -> raw.toLongOrNull() ?: defaultValue
        else -> defaultValue
    }
}

fun SavedStateHandle.readIntArg(key: String, defaultValue: Int = 0): Int {
    val raw: Any? = get<Any?>(key)
    return when (raw) {
        is Int -> raw
        is Long -> raw.toInt()
        is String -> raw.toIntOrNull() ?: defaultValue
        else -> defaultValue
    }
}
