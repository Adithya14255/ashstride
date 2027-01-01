package com.ashstride.app.sync

/** Something that writes steps: how many in the last two weeks, and how many of them in the last few days. */
data class StepSource(val packageName: String, val steps: Long, val recent: Long = steps)

/**
 * Which one source the steps are read from. Pure rules, unit-tested.
 *
 * From Android 14 on Health Connect counts the phone's own steps, on any make of phone. Up to June 2026 it filed them under
 * "android"; since then under a name made up for this phone and this app, such as com.android.healthconnect.phone.jd5bdd37…,
 * which must not be written down anywhere in the app. Both are the same steps of the same phone, so they are one source here,
 * called [PHONE].
 */
object SourceRules {
    const val PHONE = "android"
    private const val PHONE_PREFIX = "com.android.healthconnect.phone."

    /** Not an app: the step recorder of this phone itself, read without Health Connect (see [PhoneRecorder]). */
    const val RECORDER = "this.phone.recorder"

    /** Fewer steps than this in a few days say nothing about a source. */
    const val WORTH_SWITCHING = 1_000L

    /** Days of silence after which Auto may leave a source. */
    const val QUIET_DAYS = 3L

    fun isPhone(packageName: String): Boolean = packageName == PHONE || packageName.startsWith(PHONE_PREFIX)

    /** The one name of a source, whatever Health Connect calls it today. */
    fun family(packageName: String): String = if (isPhone(packageName)) PHONE else packageName

    /** Every name [source] may be filed under, given the names [seen] on this phone. */
    fun names(source: String, seen: Set<String>): Set<String> =
        if (isPhone(source)) setOf(PHONE) + seen.filter(::isPhone) else setOf(source)

    /** The sources, most steps first, with the phone's own steps as one of them. */
    fun group(raw: List<StepSource>): List<StepSource> = raw
        .groupBy { family(it.packageName) }
        .map { (name, all) -> StepSource(name, all.sumOf { it.steps }, all.sumOf { it.recent }) }
        .sortedWith(compareByDescending<StepSource> { it.steps }.thenBy { it.packageName })

    /**
     * The source Auto reads. It stays with the one it has, so the count cannot flip between two that differ a little. Only when
     * that one has written nothing for [QUIET_DAYS] days while another did (a new phone, an app removed, a watch left in a
     * drawer) does it go over to the busiest of the others. Null when there is none at all.
     */
    fun auto(current: String?, sources: List<StepSource>): String? {
        val now = current?.let(::family) ?: return sources.maxByOrNull { it.steps }?.packageName
        if ((sources.firstOrNull { it.packageName == now }?.recent ?: 0L) > 0L) return now
        return sources.filter { it.packageName != now && it.recent >= WORTH_SWITCHING }.maxByOrNull { it.recent }?.packageName ?: now
    }
}
