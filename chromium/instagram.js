(() => {
  let redirecting = false;

  function openFollowing() {
    if (redirecting) return;
    const destination = new URL(location.href);
    if (/^\/reels\/?$/i.test(destination.pathname)) {
      destination.pathname = "/";
      destination.search = "";
      destination.hash = "";
    } else if (destination.pathname !== "/" ||
      ["following", "favorites"].includes(destination.searchParams.get("variant"))) {
      return;
    }

    // Declarative rules cover document loads. This also covers navigation inside Instagram.
    destination.searchParams.set("variant", "following");
    redirecting = true;
    location.replace(destination.href);
  }

  window.navigation?.addEventListener("currententrychange", openFollowing);
  window.addEventListener("pageshow", openFollowing);
  openFollowing();
})();
