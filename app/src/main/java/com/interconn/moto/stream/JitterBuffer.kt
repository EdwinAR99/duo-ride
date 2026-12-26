package com.interconn.moto.stream

import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** Formato único del audio transmitido (design.md, D2). */
object Pcm {
    const val RATE = 48_000
    const val CHANNELS = 2
    const val CHUNK_MS = 20
    const val CHUNK_BYTES = RATE / 1000 * CHUNK_MS * CHANNELS * 2
}

/**
 * Cola de bloques entre dos hilos que prefiere el directo (design.md, D4): espera a tener [start]
 * bloques para empezar y, si se juntan más de [max], descarta los más antiguos.
 */
class JitterBuffer(private val start: Int, private val max: Int) {
    private val lock = ReentrantLock()
    private val changed = lock.newCondition()
    private val queue = ArrayDeque<ByteArray>()
    private var buffering = true

    @Volatile var closed = false
        private set
    @Volatile var dropped = 0L
        private set

    fun put(chunk: ByteArray) = lock.withLock {
        if (closed) return
        queue.addLast(chunk)
        if (queue.size > max) {
            while (queue.size > start) {
                queue.removeFirst()
                dropped++
            }
        }
        changed.signalAll()
    }

    /** Siguiente bloque, o null si no hay en [timeoutMs] o si se cerró. */
    fun take(timeoutMs: Long): ByteArray? = lock.withLock {
        var left = TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        while (!closed) {
            if (queue.isEmpty()) buffering = true
            else if (queue.size >= start) buffering = false
            if (!buffering) return queue.removeFirst()
            if (left <= 0) return null
            left = changed.awaitNanos(left)
        }
        null
    }

    fun close() = lock.withLock {
        closed = true
        queue.clear()
        changed.signalAll()
    }
}
