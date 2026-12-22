(() => {
  const videoIdPattern = /^[a-zA-Z0-9_-]{11}$/;
  const shortsFlag = /\\*"embeddedPlayerFlags\\*"\s*:\s*\{[^{}]{0,512}\\*"isShortsExperienceEligible\\*"\s*:\s*true\b/;
  const originalPlay = HTMLMediaElement.prototype.play;
  const request = window.fetch.bind(window);
  const checks = new Map();
  let notice;

  function watchId() {
    if (location.pathname !== "/watch") return null;
    const id = new URLSearchParams(location.search).get("v");
    return id && videoIdPattern.test(id) ? id : null;
  }

  async function classify(id) {
    const response = await request(`/embed/${id}`, {
      credentials: "omit",
      signal: AbortSignal.timeout(3500),
    });
    if (!response.ok || new URL(response.url).pathname !== `/embed/${id}`) return "unknown";
    const embeddedPlayer = await response.text();
    return shortsFlag.test(embeddedPlayer) ? "short" : "regular";
  }

  function check(id) {
    if (checks.has(id)) return checks.get(id);
    const entry = { verdict: "pending" };
    entry.result = classify(id).catch(() => "unknown").then(verdict => {
      entry.verdict = verdict;
      if (verdict === "short") renderBlock(id);
      return verdict;
    });
    if (checks.size >= 128) checks.delete(checks.keys().next().value);
    checks.set(id, entry);
    return entry;
  }

  function renderBlock(id) {
    if (watchId() !== id) return;
    const player = document.querySelector("#movie_player");
    if (!player) return;
    document.documentElement.dataset.youtubeShortsBlocked = id;
    if (!notice?.isConnected) {
      notice = document.createElement("div");
      notice.id = "youtube-shorts-blocked";
      notice.textContent = "YouTube Short blockiert.";
      player.append(notice);
    }
    for (const media of player.querySelectorAll("video, audio")) media.pause();
  }

  function refresh() {
    const id = watchId();
    if (document.documentElement?.dataset.youtubeShortsBlocked !== id) {
      if (document.documentElement) delete document.documentElement.dataset.youtubeShortsBlocked;
      notice?.remove();
    }
    if (id && check(id).verdict === "short") renderBlock(id);
  }

  function blockedError() {
    return new DOMException("YouTube Short blocked", "NotAllowedError");
  }

  HTMLMediaElement.prototype.play = function (...args) {
    const id = watchId();
    if (!id) return Reflect.apply(originalPlay, this, args);
    const entry = check(id);
    if (entry.verdict === "short") {
      renderBlock(id);
      return Promise.reject(blockedError());
    }
    if (entry.verdict !== "pending") return Reflect.apply(originalPlay, this, args);
    return entry.result.then(verdict => {
      if (id !== watchId()) throw new DOMException("Navigation changed", "AbortError");
      if (verdict === "short") {
        renderBlock(id);
        throw blockedError();
      }
      return Reflect.apply(originalPlay, this, args);
    });
  };

  // Cover browser-driven autoplay, which can bypass the JavaScript play method.
  document.addEventListener("play", event => {
    const id = watchId();
    const media = event.target;
    if (!id || !(media instanceof HTMLMediaElement)) return;
    const entry = check(id);
    if (entry.verdict === "short") {
      media.pause();
      renderBlock(id);
    }
    if (entry.verdict === "pending") {
      media.pause();
      entry.result.then(verdict => {
        if (verdict !== "short" && media.isConnected && id === watchId()) {
          Reflect.apply(originalPlay, media, []).catch(() => {});
        }
      });
    }
  }, true);

  document.addEventListener("DOMContentLoaded", refresh, { once: true });
  window.addEventListener("yt-navigate-finish", refresh);
  window.addEventListener("popstate", refresh);
  window.navigation?.addEventListener("navigatesuccess", refresh);
  refresh();
})();
