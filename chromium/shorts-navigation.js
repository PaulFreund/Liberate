function isShortsPath(address) {
  const url = new URL(address, location.href);
  return (url.hostname === "youtube.com" || url.hostname.endsWith(".youtube.com")) &&
    /^\/shorts(?:\/|$)/i.test(url.pathname);
}

function stopNavigation(event) {
  event.preventDefault();
  event.stopImmediatePropagation();
}

// YouTube can open its Shorts player without requesting a new document.
window.addEventListener("yt-navigate", event => {
  const endpoint = event.detail?.endpoint;
  const target = endpoint?.commandMetadata?.webCommandMetadata?.url;
  if (endpoint?.reelWatchEndpoint || (target && isShortsPath(target))) {
    stopNavigation(event);
  }
}, true);

for (const type of ["click", "auxclick"]) {
  window.addEventListener(type, event => {
    const link = event.composedPath().find(node => node instanceof HTMLAnchorElement);
    if (link?.href && isShortsPath(link.href)) {
      stopNavigation(event);
    }
  }, true);
}

window.navigation?.addEventListener("navigate", event => {
  if (event.cancelable && isShortsPath(event.destination.url)) {
    event.preventDefault();
  }
});
