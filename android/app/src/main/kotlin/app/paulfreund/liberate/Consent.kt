package app.paulfreund.liberate

/* The disclosure covers only the named apps. A new app needs renewed consent before it is read.
 * Bump the disclosure version if the processing or retained data changes for a covered app.
 */

data class ConsentRecord(val date: String, val version: Int, val apps: List<String>)

object Consent {
    const val DISCLOSURE_VERSION = 4
    private val DAY = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    /**
     * The [watched] packages the stored [record] covers, in [watched]'s order.
     * Version 4 adds touch blocking in two apps. Preserve earlier consent for the others.
     */
    fun agreedApps(record: ConsentRecord?, watched: List<String>): List<String> {
        if (record == null || record.version !in 2..DISCLOSURE_VERSION || !DAY.matches(record.date)) return emptyList()
        val named = record.apps.toSet()
        return watched.filter {
            val blocksTouch = it == ViewportRules.INSTAGRAM || it == ViewportRules.LINKEDIN
            it in named && (!blocksTouch || record.version == DISCLOSURE_VERSION)
        }
    }

    /** What "I agree" stores: the day, this disclosure's version and every watched app (the disclosure names them all). */
    fun recordFor(day: String, watched: List<String>): ConsentRecord = ConsentRecord(day, DISCLOSURE_VERSION, watched.toList())
}
