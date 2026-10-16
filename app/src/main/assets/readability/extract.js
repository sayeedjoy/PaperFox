// PaperFox Read mode. Runs after Readability.js inside one function scope (see ReadModeScript),
// on the page that is already open in the reader. It only rearranges what the page has loaded on
// this device: it fetches nothing and never touches access controls. Output: title, image, content.
var doc = document;

function clean(s) {
  return (typeof s === "string" || typeof s === "number" ? String(s) : "").replace(/\s+/g, " ").trim();
}

function abs(url) {
  if (!url || typeof url !== "string") return null;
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
    if (el && el.content) return clean(el.content);
  }
  return null;
}

function typeNames(node) {
  var value = node && node["@type"];
  return Array.isArray(value) ? value : value ? [value] : [];
}

function isArticleNode(node) {
  var articleTypes = {
    Article: true, NewsArticle: true, AnalysisNewsArticle: true,
    BackgroundNewsArticle: true, OpinionNewsArticle: true, ReportageNewsArticle: true,
    BlogPosting: true, LiveBlogPosting: true, Report: true, ReviewNewsArticle: true,
    ScholarlyArticle: true, TechArticle: true,
  };
  return typeNames(node).some(function (type) {
    var shortName = String(type).split(/[\/#]/).pop();
    return !!articleTypes[shortName];
  });
}

function samePage(value) {
  var candidate = abs(typeof value === "string" ? value : value && (value["@id"] || value.url));
  if (!candidate) return false;
  try {
    var a = new URL(candidate);
    var b = new URL(doc.location.href);
    return a.host === b.host && a.pathname.replace(/\/$/, "") === b.pathname.replace(/\/$/, "");
  } catch (e) {
    return false;
  }
}

// Readability understands JSON-LD too, but publishers often split it across several scripts or
// use @graph/@type arrays. Keep the best typed article node for headline/image/body fallbacks.
function structuredArticle() {
  var scripts = doc.querySelectorAll('script[type="application/ld+json"]');
  var best = null;
  var bestScore = -1;
  var visited = 0;
  for (var i = 0; i < scripts.length && i < 30; i++) {
    var source = scripts[i].textContent || "";
    if (!source || source.length > 2000000) continue;
    var parsed;
    try { parsed = JSON.parse(source); } catch (e) { continue; }
    var queue = Array.isArray(parsed) ? parsed.slice() : [parsed];
    while (queue.length && visited++ < 1500) {
      var node = queue.shift();
      if (!node || typeof node !== "object") continue;
      if (Array.isArray(node)) {
        for (var childIndex = 0; childIndex < node.length; childIndex++) queue.push(node[childIndex]);
        continue;
      }
      if (isArticleNode(node)) {
        var score = 10;
        if (clean(node.headline || node.name).length >= 8) score += 6;
        if (node.image || node.thumbnailUrl) score += 3;
        if (clean(node.articleBody).length >= 100) score += 4;
        if (samePage(node.url) || samePage(node.mainEntityOfPage)) score += 8;
        if (score > bestScore) { best = node; bestScore = score; }
      }
      Object.keys(node).forEach(function (key) {
        var value = node[key];
        if (value && typeof value === "object") queue.push(value);
      });
    }
  }
  return best;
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

function bestSrcset(value) {
  if (!value || value.indexOf("data:") === 0) return null;
  var best = null;
  var bestSize = -1;
  value.split(",").forEach(function (part) {
    var fields = part.trim().split(/\s+/);
    var size = fields[1] ? parseFloat(fields[1]) : 0;
    if (fields[0] && size >= bestSize) { best = fields[0]; bestSize = size; }
  });
  return best;
}

function imageSrc(img) {
  var candidates = [
    img.currentSrc,
    bestSrcset(img.getAttribute("data-srcset") || img.getAttribute("srcset")),
    img.getAttribute("data-src"), img.getAttribute("data-lazy-src"),
    img.getAttribute("data-original"), img.getAttribute("data-image-src"),
    img.getAttribute("src"),
  ];
  var picture = img.closest && img.closest("picture");
  if (picture) picture.querySelectorAll("source").forEach(function (source) {
    candidates.push(bestSrcset(source.getAttribute("data-srcset") || source.getAttribute("srcset")));
  });
  for (var i = 0; i < candidates.length; i++) {
    if (candidates[i] && candidates[i].indexOf("data:") !== 0) {
      var resolved = abs(candidates[i]);
      if (resolved) return resolved;
    }
  }
  return null;
}

function imageValue(value) {
  if (typeof value === "string") return abs(value);
  if (Array.isArray(value)) {
    for (var i = 0; i < value.length; i++) {
      var fromArray = imageValue(value[i]);
      if (fromArray) return fromArray;
    }
  } else if (value && typeof value === "object") {
    return imageValue(value.url || value.contentUrl || value.thumbnailUrl || value["@id"]);
  }
  return null;
}

function isBrandImageUrl(url) {
  if (!url) return false;
  var value = url;
  try { value = decodeURIComponent(url); } catch (e) { /* use the encoded URL */ }
  return /(?:^|[\/_\-.])(logo|logotype|favicon|sprite|avatar|branding|masthead|placeholder|tracking|pixel)(?:[\/_\-.]|$)/i.test(value);
}

function isBrandImage(img, src) {
  var hints = [img.getAttribute("alt"), img.getAttribute("title"), img.id, img.className].join(" ");
  return isBrandImageUrl(src) || /\b(logo|logotype|favicon|icon|avatar|branding|masthead)\b/i.test(hints) ||
    !!img.closest("header, nav, [role=banner], [role=navigation]");
}

function sameImage(first, second) {
  if (first === second) return true;
  try {
    var a = new URL(first);
    var b = new URL(second);
    return a.host === b.host && decodeURIComponent(a.pathname) === decodeURIComponent(b.pathname);
  } catch (e) {
    return false;
  }
}

function Collector() {
  this.blocks = [];
  this.images = {};
  this.texts = {};
}
Collector.prototype.text = function (type, value) {
  var text = clean(value);
  if (!text || this.texts[text]) return;
  this.texts[text] = true;
  this.blocks.push({ t: type, x: text });
};
Collector.prototype.image = function (img, caption) {
  var src = imageSrc(img);
  var width = parseInt(img.getAttribute("width") || "0", 10);
  var height = parseInt(img.getAttribute("height") || "0", 10);
  if (!src || this.images[src] || isBrandImage(img, src) ||
      (width > 0 && width < 80) || (height > 0 && height < 60)) return;
  this.images[src] = true;
  this.blocks.push({ t: "img", src: src, cap: clean(caption) || null });
};

// Turns inert HTML from Readability or articleBody into simple, safely rendered blocks.
function blocksFromHtml(html) {
  var body = new DOMParser().parseFromString(html || "", "text/html").body;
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
        var caption = child.querySelector("figcaption");
        var image = child.querySelector("img");
        if (image) out.image(image, caption ? caption.textContent : null);
        else if (caption) out.text("p", caption.textContent);
      } else if (tag === "img") out.image(child, null);
      else if (tag === "blockquote") out.text("q", child.textContent);
      else if (tag === "li") out.text("li", child.textContent);
      else if (tag === "pre") out.text("p", child.textContent);
      else if (["br", "hr", "iframe", "video", "audio", "script", "style", "form", "button"].indexOf(tag) < 0) walk(child);
    }
  })(body);
  return out.blocks;
}

function blocksFromStructuredBody(value) {
  if (!value || typeof value !== "string") return [];
  var html = value;
  if (/&lt;\/?[a-z][\s\S]*&gt;/i.test(html)) {
    var textarea = doc.createElement("textarea");
    textarea.innerHTML = html;
    html = textarea.value;
  }
  return blocksFromHtml(html);
}

// Fallback for pages Readability doesn't treat as articles (short notices and custom layouts).
var SKIP = "nav, header, footer, aside, form, button, script, style, noscript, iframe, svg, " +
  "[role=navigation], [role=banner], [role=contentinfo], [role=complementary], [aria-hidden=true], " +
  "[class*=comment], [id*=comment], [class*=share], [class*=related], [class*=recommend], " +
  "[class*=advert], [class*=-ad-], [class*=cookie], [class*=newsletter], [class*=subscription]";

function isVisible(el) {
  if (el.closest(SKIP)) return false;
  var style = window.getComputedStyle(el);
  return style.display !== "none" && style.visibility !== "hidden" && el.getClientRects().length > 0;
}

function rootScore(el) {
  if (el.closest(SKIP)) return -1;
  var paragraphs = el.querySelectorAll("p");
  var contentLength = 0;
  for (var i = 0; i < paragraphs.length; i++) {
    var length = clean(paragraphs[i].textContent).length;
    if (length >= 20) contentLength += length;
  }
  if (!contentLength) contentLength = clean(el.textContent).length;
  var linkLength = 0;
  el.querySelectorAll("a").forEach(function (link) { linkLength += clean(link.textContent).length; });
  var score = contentLength * (1 - Math.min(0.9, linkLength / Math.max(1, contentLength))) + paragraphs.length * 60;
  if (el.tagName.toLowerCase() === "article") score += 300;
  if (el.matches("[itemprop=articleBody]")) score += 500;
  return score;
}

function bestContentRoot() {
  var selector = "article, main, [role=main], [itemprop=articleBody], .article-body, .article-content, " +
    ".story-body, .story-content, .post-content, .entry-content";
  var candidates = doc.querySelectorAll(selector);
  var best = null;
  var score = -1;
  for (var i = 0; i < candidates.length; i++) {
    var candidateScore = rootScore(candidates[i]);
    if (candidateScore > score) { best = candidates[i]; score = candidateScore; }
  }
  return best || doc.body;
}

function visibleHeadline() {
  var candidates = doc.querySelectorAll("h1, [itemprop=headline]");
  var best = null;
  var score = -1;
  for (var i = 0; i < candidates.length; i++) {
    var el = candidates[i];
    var text = clean(el.textContent);
    if (text.length < 8 || text.length > 400 || !isVisible(el)) continue;
    var candidateScore = el.tagName.toLowerCase() === "h1" ? 20 : 10;
    if (el.closest("article, main, [role=main], [itemprop=articleBody]")) candidateScore += 30;
    if (/headline|article.?title|story.?title/i.test((el.id || "") + " " + (el.className || ""))) candidateScore += 10;
    candidateScore += Math.min(15, text.length / 20);
    if (candidateScore > score) { best = text; score = candidateScore; }
  }
  return best;
}

function blocksFromPage() {
  var root = bestContentRoot();
  var out = new Collector();
  root.querySelectorAll("h1, h2, h3, p, li, blockquote, figure img, img").forEach(function (el) {
    if (!isVisible(el)) return;
    var tag = el.tagName.toLowerCase();
    if (tag === "img") {
      var rect = el.getBoundingClientRect();
      var declaredWidth = parseInt(el.getAttribute("width") || "0", 10);
      if (rect.width >= 160 || declaredWidth >= 160) {
        var figure = el.closest("figure");
        var caption = figure && figure.querySelector("figcaption");
        out.image(el, caption ? caption.textContent : null);
      }
    } else if (tag === "p") {
      if (clean(el.textContent).length >= 20) out.text("p", el.textContent);
    } else if (tag === "li") {
      if (clean(el.textContent).length >= 40 && !el.querySelector("a:only-child")) out.text("li", el.textContent);
    } else if (tag === "blockquote") out.text("q", el.textContent);
    else if (tag !== "h1") out.text("h", el.textContent);
  });
  return out.blocks;
}

function textLength(blocks) {
  return blocks.reduce(function (total, block) { return total + (block.x ? block.x.length : 0); }, 0);
}

function withoutRepeatedTitle(blocks, title) {
  var normalizedTitle = clean(title).toLocaleLowerCase();
  var textBlocksSeen = 0;
  return blocks.filter(function (block) {
    if (!block.x || textBlocksSeen++ >= 4) return true;
    return clean(block.x).toLocaleLowerCase() !== normalizedTitle;
  });
}

function extract() {
  if (isPaywalled()) return { status: "paywalled" };
  var schema = structuredArticle();
  var schemaTitle = schema && clean(schema.headline || schema.name);
  var pageHeadline = visibleHeadline();
  var title = schemaTitle || pageHeadline || meta(["og:title", "twitter:title"]) || clean(doc.title);
  var lang = clean(doc.documentElement.getAttribute("lang")) || (schema && clean(schema.inLanguage)) || null;
  var dir = doc.documentElement.getAttribute("dir") || null;

  var blocks = [];
  var readableTitle = null;
  try {
    var article = new Readability(doc.cloneNode(true), { charThreshold: 200, keepClasses: false }).parse();
    if (article && article.content) {
      blocks = blocksFromHtml(article.content);
      readableTitle = clean(article.title);
      if (article.dir) dir = article.dir;
    }
  } catch (e) {
    blocks = [];
  }
  title = schemaTitle || pageHeadline || readableTitle || title;

  var length = textLength(blocks);
  if (length < 200 && schema && schema.articleBody) {
    var structuredBlocks = blocksFromStructuredBody(schema.articleBody);
    if (textLength(structuredBlocks) > length) { blocks = structuredBlocks; length = textLength(blocks); }
  }
  var fallback = blocksFromPage();
  var fallbackLength = textLength(fallback);
  if (fallbackLength > length && (length < 200 || fallbackLength > length * 1.35)) blocks = fallback;

  blocks = withoutRepeatedTitle(blocks, title);
  var schemaImage = schema && imageValue(schema.image || schema.thumbnailUrl);
  var socialImage = abs(meta(["og:image", "twitter:image", "twitter:image:src"]));
  var leadImage = !isBrandImageUrl(schemaImage) ? schemaImage : null;
  if (!leadImage && !isBrandImageUrl(socialImage)) leadImage = socialImage;
  if (leadImage) blocks = blocks.filter(function (block) {
    return !(block.t === "img" && sameImage(block.src, leadImage) && !block.cap);
  });
  if (!blocks.some(function (block) { return block.t !== "img"; })) return { status: "empty" };
  return { status: "ok", title: title, leadImage: leadImage, lang: lang, dir: dir, blocks: blocks };
}

try {
  return JSON.stringify(extract());
} catch (e) {
  return JSON.stringify({ status: "error", message: String(e) });
}
