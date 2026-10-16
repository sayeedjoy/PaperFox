// PaperFox Read mode. Runs after Readability.js inside one function scope (see ReadModeScript),
// on the page that is already open in the reader. It only rearranges what the page has loaded on
// this device: it fetches nothing and never touches access controls. Output: title, image, content.
var doc = document;

function abs(url) {
  if (!url) return null;
  try {
    var u = new URL(url.trim(), doc.baseURI);
    if (u.protocol === "http:") u.protocol = "https:";
    return u.protocol === "https:" ? u.href : null;
  } catch (e) {
    return null;
  }
}

function meta(names) {
  for (var i = 0; i < names.length; i++) {
    var el = doc.querySelector('meta[property="' + names[i] + '"], meta[name="' + names[i] + '"]');
    if (el && el.content) return el.content.trim();
  }
  return null;
}

// Publishers mark subscriber-only articles with schema.org isAccessibleForFree=false.
// Read mode respects that and shows nothing from such pages.
function isPaywalled() {
  var scripts = doc.querySelectorAll('script[type="application/ld+json"]');
  for (var i = 0; i < scripts.length; i++) {
    var text = scripts[i].textContent || "";
    if (/"isAccessibleForFree"\s*:\s*(false|"false"|"False")/.test(text)) return true;
  }
  var tier = meta(["article:content_tier"]);
  return tier === "locked" || tier === "metered_locked";
}

function clean(s) {
  return (s || "").replace(/\s+/g, " ").trim();
}

function imageSrc(img) {
  var candidates = [
    img.getAttribute("data-src"), img.getAttribute("data-lazy-src"), img.getAttribute("data-original"),
    img.currentSrc, img.getAttribute("src"),
  ];
  var srcset = img.getAttribute("data-srcset") || img.getAttribute("srcset");
  if (srcset) {
    var parts = srcset.split(",").map(function (s) { return s.trim().split(/\s+/)[0]; });
    candidates.unshift(parts[parts.length - 1]);
  }
  for (var i = 0; i < candidates.length; i++) {
    var c = candidates[i];
    if (c && c.indexOf("data:") !== 0) {
      var a = abs(c);
      if (a) return a;
    }
  }
  return null;
}

function Collector() {
  this.blocks = [];
  this.images = {};
  this.texts = {};
}
Collector.prototype.text = function (type, value) {
  var t = clean(value);
  if (!t || this.texts[t]) return;
  this.texts[t] = true;
  this.blocks.push({ t: type, x: t });
};
Collector.prototype.image = function (img, caption) {
  var src = imageSrc(img);
  var w = parseInt(img.getAttribute("width") || "0", 10);
  var h = parseInt(img.getAttribute("height") || "0", 10);
  if (!src || this.images[src] || (w > 0 && w < 80) || (h > 0 && h < 60)) return;
  this.images[src] = true;
  this.blocks.push({ t: "img", src: src, cap: clean(caption) || null });
};

// Turns Readability's cleaned HTML into simple blocks. DOMParser documents are inert.
function blocksFromHtml(html) {
  var body = new DOMParser().parseFromString(html, "text/html").body;
  var out = new Collector();
  (function walk(node) {
    for (var child = node.firstChild; child; child = child.nextSibling) {
      if (child.nodeType === 3) {
        if (clean(child.textContent).length > 1) out.text("p", child.textContent);
        continue;
      }
      if (child.nodeType !== 1) continue;
      var tag = child.tagName.toLowerCase();
      if (/^h[1-6]$/.test(tag)) out.text("h", child.textContent);
      else if (tag === "p") {
        child.querySelectorAll("img").forEach(function (img) { out.image(img, null); });
        out.text("p", child.textContent);
      } else if (tag === "figure") {
        var cap = child.querySelector("figcaption");
        var img = child.querySelector("img");
        if (img) out.image(img, cap ? cap.textContent : null);
        else if (cap) out.text("p", cap.textContent);
      } else if (tag === "img") out.image(child, null);
      else if (tag === "blockquote") out.text("q", child.textContent);
      else if (tag === "li") out.text("li", child.textContent);
      else if (tag === "pre") out.text("p", child.textContent);
      else if (["br", "hr", "iframe", "video", "audio", "script", "style", "form", "button"].indexOf(tag) < 0) walk(child);
    }
  })(body);
  return out.blocks;
}

// Fallback for pages Readability doesn't treat as articles (section pages, short notices,
// custom layouts): visible text and images from the main area, skipping site chrome.
var SKIP = "nav, header, footer, aside, form, button, script, style, noscript, iframe, svg, " +
  "[role=navigation], [role=banner], [role=contentinfo], [role=complementary], [aria-hidden=true], " +
  "[class*=comment], [id*=comment], [class*=share], [class*=related], [class*=advert], [class*=-ad-], [class*=cookie]";

function isVisible(el) {
  if (el.closest(SKIP)) return false;
  var style = window.getComputedStyle(el);
  return style.display !== "none" && style.visibility !== "hidden" && el.getClientRects().length > 0;
}

function blocksFromPage() {
  var root = doc.querySelector("article, main, [role=main], #content, .content") || doc.body;
  var out = new Collector();
  root.querySelectorAll("h1, h2, h3, p, li, blockquote, figure img, img").forEach(function (el) {
    if (!isVisible(el)) return;
    var tag = el.tagName.toLowerCase();
    if (tag === "img") {
      var rect = el.getBoundingClientRect();
      if (rect.width >= 160) out.image(el, el.closest("figure") && el.closest("figure").querySelector("figcaption")
        ? el.closest("figure").querySelector("figcaption").textContent : null);
    } else if (tag === "p") {
      if (clean(el.textContent).length >= 20) out.text("p", el.textContent);
    } else if (tag === "li") {
      // List items inside menus are navigation; keep only ones in running text.
      if (clean(el.textContent).length >= 40 && !el.querySelector("a:only-child")) out.text("li", el.textContent);
    } else if (tag === "blockquote") out.text("q", el.textContent);
    else if (tag !== "h1") out.text("h", el.textContent);
  });
  return out.blocks;
}

function extract() {
  if (isPaywalled()) return { status: "paywalled" };
  var title = meta(["og:title", "twitter:title"]) || clean(doc.title);
  var leadImage = abs(meta(["og:image", "twitter:image"]));
  var lang = (doc.documentElement.getAttribute("lang") || "").trim() || null;
  var dir = doc.documentElement.getAttribute("dir") || null;

  var blocks = [];
  try {
    var article = new Readability(doc.cloneNode(true), { charThreshold: 200, keepClasses: false }).parse();
    if (article && article.content) {
      blocks = blocksFromHtml(article.content);
      if (article.title) title = clean(article.title);
      if (article.dir) dir = article.dir;
    }
  } catch (e) {
    blocks = [];
  }
  var textLength = blocks.reduce(function (n, b) { return n + (b.x ? b.x.length : 0); }, 0);
  if (textLength < 200) {
    var fallback = blocksFromPage();
    var fallbackLength = fallback.reduce(function (n, b) { return n + (b.x ? b.x.length : 0); }, 0);
    if (fallbackLength > textLength) blocks = fallback;
  }
  // The hero image is shown above the content; don't repeat it.
  if (leadImage) blocks = blocks.filter(function (b) { return !(b.t === "img" && b.src === leadImage && !b.cap); });
  if (!blocks.some(function (b) { return b.t !== "img"; })) return { status: "empty" };
  return { status: "ok", title: title, leadImage: leadImage, lang: lang, dir: dir, blocks: blocks };
}

try {
  return JSON.stringify(extract());
} catch (e) {
  return JSON.stringify({ status: "error", message: String(e) });
}
