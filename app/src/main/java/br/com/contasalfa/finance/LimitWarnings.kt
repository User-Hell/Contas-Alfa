package br.com.contasalfa.finance

internal data class LimitWarningObservation(val key: String, val name: String, val limit: Long, val used: Long, val warning: Int) {
    val thresholds: Set<Int> get() = setOf(warning, 100)

    fun reached(percent: Int): Boolean = limit > 0L &&
        used.toBigInteger() * 100.toBigInteger() >= limit.toBigInteger() * percent.toBigInteger()
}

internal fun crossedLimitThreshold(
    previous: String?, limit: Long, reached: Boolean, startDay: Int, warning: Int,
): Boolean = reached && previous == "$limit:false:$startDay:$warning"
