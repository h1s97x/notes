package com.zenkit.notes.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** One emission of a storage flow: a real [value], or a fallback that replaced a failure. */
data class Loaded<out T>(
    val value: T,
    val failed: Boolean = false,
)

/**
 * Tags healthy emissions with `failed = false` and turns an upstream failure into a single
 * fallback emission tagged `failed = true`, so a failing query cannot leave the screen stuck on
 * its loading state or silently look like an empty list. Cancellation is rethrown so structured
 * concurrency keeps working.
 */
fun <T> Flow<T>.asLoaded(fallback: T): Flow<Loaded<T>> =
    map<T, Loaded<T>> { Loaded(it, failed = false) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(Loaded(fallback, failed = true))
        }
