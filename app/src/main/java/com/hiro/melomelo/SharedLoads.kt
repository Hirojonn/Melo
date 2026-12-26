package com.hiro.melomelo

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/** A tap can join a prefetch even when its screen is leaving composition. */
internal class SharedLoads<K, V>(private val scope: CoroutineScope) {
    private val pending = mutableMapOf<K, Deferred<V>>()

    suspend fun load(key: K, request: suspend () -> V): V {
        val work = synchronized(pending) {
            pending[key] ?: scope.async(start = CoroutineStart.LAZY) { request() }.also { created ->
                pending[key] = created
                created.invokeOnCompletion {
                    synchronized(pending) { if (pending[key] === created) pending.remove(key) }
                }
            }
        }
        return work.await()
    }
}
