package org.mwave.seqtik.probe.core

/** Current scan results have their own bounded capacity; a selected link is retained separately. */
class ScanCatalog<T>(private val capacity: Int = 30) {
    init {
        require(capacity > 0)
    }

    private val found = linkedMapOf<String, T>()
    var retained: Pair<String, T>? = null
        private set

    fun beginScan() {
        found.clear()
    }

    fun offer(key: String, value: T) {
        if (found.size < capacity || key in found) found[key] = value
    }

    fun retain(key: String, value: T) {
        retained = key to value
    }

    fun release() {
        retained = null
    }

    operator fun get(key: String): T? = found[key] ?: retained?.takeIf { it.first == key }?.second

    fun entries(): Map<String, T> =
        found.toMutableMap().apply { retained?.let { (key, value) -> putIfAbsent(key, value) } }

    fun isCurrentResult(key: String): Boolean = key in found
}
