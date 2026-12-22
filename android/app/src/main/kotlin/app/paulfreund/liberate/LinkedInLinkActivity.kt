package app.paulfreund.liberate

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast

/** Optional Android link association. The accessibility service has no access to incoming URLs. */
class LinkedInLinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val link = intent.data
        if (intent.action == Intent.ACTION_VIEW && link != null && link.scheme == "https" &&
            link.encodedAuthority in setOf("www.linkedin.com", "linkedin.com")
        ) {
            val path = link.encodedPath.orEmpty()
            if (path == "/feed" || path.startsWith("/feed/") || path.startsWith("/posts/")) {
                val post = LinkedInPost.permalink(path, link::getQueryParameters)
                val target = if (post == null) link else standalone(link, post)
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, target).setPackage(ViewportRules.LINKEDIN))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this, "Die LinkedIn-App konnte den Link nicht öffnen.", Toast.LENGTH_LONG).show()
                }
            }
        }
        finish()
    }

    private fun standalone(link: Uri, path: String): Uri {
        val result = link.buildUpon().authority("www.linkedin.com").encodedPath(path).clearQuery()
        for (key in link.queryParameterNames) {
            if (key in LinkedInPost.targetKeys || key == "highlightedUpdateType") continue
            link.getQueryParameters(key).forEach { result.appendQueryParameter(key, it) }
        }
        return result.build()
    }
}
