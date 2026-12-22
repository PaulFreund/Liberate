(() => {
  const isReddit = location.hostname.endsWith("reddit.com");
  const site = isReddit ? "reddit" : "linkedin";
  const feedPath = isReddit
    ? /^\/(?:best|hot|new|rising|controversial|top|news|r\/[a-z\d_]+(?:\/(?:best|hot|new|rising|controversial|top))?)?\/?$/i
    : /^\/(?:feed(?:\/(?:foryou|network))?)?\/?$/i;

  // Some notification links point to Home with a single highlighted update.
  // Open the permalink instead of revealing the infinite list behind that update.
  function linkedInPost(url) {
    const keys = ["highlightedUpdateUrn", "updateUrn"];
    const targets = new Set(keys.flatMap(key => url.searchParams.getAll(key)));
    if (targets.size !== 1) return null;
    const [urn] = targets;
    if (!/^urn:li:(?:activity|share|ugcPost):[0-9]{1,20}$/.test(urn)) return null;
    url.pathname = "/feed/update/" + urn + "/";
    for (const key of [...keys, "highlightedUpdateType"]) url.searchParams.delete(key);
    return url.href;
  }

  function applyFeedRule() {
    const feed = feedPath.test(location.pathname);
    if (!isReddit && feed && location.search) {
      const post = linkedInPost(new URL(location.href));
      if (post) {
        location.replace(post);
        return;
      }
    }
    const root = document.documentElement;
    if (!root) return;
    const value = feed ? site : undefined;
    if (root.dataset.liberateFeed === value) return;
    if (value) root.dataset.liberateFeed = value;
    else delete root.dataset.liberateFeed;
  }

  // Read the original link before the page can remove its query string.
  applyFeedRule();
  if (!document.documentElement) document.addEventListener("DOMContentLoaded", applyFeedRule, { once: true });
  window.navigation?.addEventListener("currententrychange", applyFeedRule);
  window.addEventListener("popstate", applyFeedRule);
  window.addEventListener("pageshow", applyFeedRule);
})();
