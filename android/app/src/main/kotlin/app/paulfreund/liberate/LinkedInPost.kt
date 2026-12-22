package app.paulfreund.liberate

/** A highlighted post in the Home feed has an equivalent standalone permalink. */
internal object LinkedInPost {
    private val feed = Regex("/feed(?:/(?:foryou|network))?/?", RegexOption.IGNORE_CASE)
    private val post = Regex("urn:li:(?:activity|share|ugcPost):[0-9]{1,20}")
    val targetKeys = setOf("highlightedUpdateUrn", "updateUrn")

    fun permalink(path: String, parameters: (String) -> List<String>): String? {
        if (!feed.matches(path)) return null
        val urn = targetKeys.flatMap(parameters).distinct().singleOrNull() ?: return null
        return if (post.matches(urn)) "/feed/update/$urn/" else null
    }
}
