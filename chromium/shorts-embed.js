(() => {
  const shortsFlag = /\\*"embeddedPlayerFlags\\*"\s*:\s*\{[^{}]{0,512}\\*"isShortsExperienceEligible\\*"\s*:\s*true\b/;
  const checkedScripts = new WeakSet();
  const originalPlay = HTMLMediaElement.prototype.play;
  let blocked = false;
  let notice;

  function isShortEmbed() {
    if (blocked) return true;
    for (const script of document.scripts) {
      if (script.src || checkedScripts.has(script) || !script.textContent) continue;
      checkedScripts.add(script);
      if (shortsFlag.test(script.textContent)) {
        blocked = true;
        break;
      }
    }
    return blocked;
  }

  function showBlock() {
    if (!document.body || notice) return;
    notice = document.createElement("div");
    notice.id = "youtube-shorts-blocked";
    notice.textContent = "YouTube Short blockiert.";
    notice.style.cssText = "position:fixed;inset:0;z-index:2147483647;display:grid;place-items:center;background:#171717;color:#fff;font:1rem system-ui";
    document.body.append(notice);
    for (const media of document.querySelectorAll("video, audio")) media.pause();
  }

  HTMLMediaElement.prototype.play = function (...args) {
    if (isShortEmbed()) {
      showBlock();
      return Promise.reject(new DOMException("YouTube Short blocked", "NotAllowedError"));
    }
    return Reflect.apply(originalPlay, this, args);
  };

  document.addEventListener("play", event => {
    if (isShortEmbed() && event.target instanceof HTMLMediaElement) {
      event.target.pause();
      showBlock();
    }
  }, true);

  document.addEventListener("DOMContentLoaded", () => {
    if (isShortEmbed()) showBlock();
  }, { once: true });
})();
