// Run with node --test tests/linkedin-routes.test.cjs from the repository root.
const test = require("node:test");
const assert = require("node:assert/strict");
const vm = require("node:vm");
const fs = require("node:fs");
const code = fs.readFileSync(require.resolve("../chromium/feed-routes.js"), "utf8");

function page(start, early = false) {
  const events = {};
  const root = { dataset: {} };
  const listen = (event, fn) => { events[event] = fn; };
  const context = {
    URL, document: { documentElement: early ? null : root, addEventListener: listen },
    window: { addEventListener: listen, navigation: { addEventListener: listen } },
  };
  const navigate = (url, event) => {
    let target;
    context.location = Object.assign(new URL(url, "https://www.linkedin.com"), {
      replace: href => { target = new URL(href); },
    });
    if (event) events[event]();
    else vm.runInNewContext(code, context);
    return { target, mask: root.dataset.liberateFeed };
  };
  return { initial: navigate(start), navigate };
}

test("highlighted updates open as individual posts and preserve the linked comment", () => {
  for (const type of ["activity", "share", "ugcPost"]) {
    const urn = "urn:li:" + type + ":1234567890123456789";
    const { initial } = page("/feed/?highlightedUpdateType=SHARED_BY_YOUR_NETWORK&highlightedUpdateUrn=" +
      encodeURIComponent(urn) + "&commentUrn=abc#comments");
    assert.equal(initial.target.pathname, "/feed/update/" + urn + "/");
    assert.equal(initial.target.search, "?commentUrn=abc");
    assert.equal(initial.target.hash, "#comments");
  }
});

test("the initial URL is checked before the page creates its root element", () => {
  const { initial } = page("/feed/?highlightedUpdateUrn=urn:li:activity:123", true);
  assert.equal(initial.target.pathname, "/feed/update/urn:li:activity:123/");
});

test("normal and ambiguous feeds stay blocked, direct links and history stay usable", () => {
  const { initial, navigate } = page("/feed/");
  assert.equal(initial.mask, "linkedin");
  for (const url of ["/feed/update/urn:li:activity:123/", "/posts/author-123", "/jobs/", "/messaging/"]) {
    assert.equal(navigate(url, "currententrychange").mask, undefined);
  }
  for (const url of ["/", "/feed/foryou/", "/feed/network/", "/feed/?trk=123",
    "/feed/?updateUrn=urn:li:person:123", "/feed/?highlightedUpdateUrn=urn:li:activity:12%2F..",
    "/feed/?highlightedUpdateUrn=urn:li:activity:123&updateUrn=urn:li:activity:456"]) {
    const result = navigate(url, "popstate");
    assert.equal(result.mask, "linkedin");
    assert.equal(result.target, undefined);
  }
  const jump = navigate("/feed/network/?updateUrn=urn:li:share:456", "currententrychange");
  assert.equal(jump.target.pathname, "/feed/update/urn:li:share:456/");
  assert.equal(navigate(jump.target, "pageshow").mask, undefined);
});

test("Reddit never uses the LinkedIn link handler", () => {
  const { initial } = page("https://www.reddit.com/?highlightedUpdateUrn=urn:li:activity:123");
  assert.equal(initial.mask, "reddit");
  assert.equal(initial.target, undefined);
});
