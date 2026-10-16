package com.debugly.paperfox.reader

/**
 * Hides only explicitly marked ad slots. Network filtering stops the request; this collapses the
 * empty sticky/container UI that some publishers leave behind (PRD FR-20).
 */
internal object CosmeticFilterScript {
    val source =
        """
        (function() {
          var id = "paperfox-cosmetic-filter";
          if (document.getElementById(id)) return;
          var selectors = [
            "ins.adsbygoogle",
            ".google-auto-placed",
            "#google_vignette",
            "[id^='google_ads_iframe_']",
            "[id^='div-gpt-ad']",
            "[data-ad-client]",
            "[data-ad-slot]",
            "[data-ad-unit]",
            "[data-google-query-id]",
            "[aria-label='Advertisement' i]",
            "iframe[src*='doubleclick.net']",
            "iframe[src*='googlesyndication.com']",
            "iframe[src*='googleadservices.com']",
            "[class~='ad-container']",
            "[class~='ad-wrapper']",
            "[class~='ad-slot']",
            "[class~='advertisement']",
            "[id='ad-container']",
            "[id^='ad-container-']",
            "[id^='ad-slot-']"
          ];
          var selector = selectors.join(",");
          var style = document.createElement("style");
          style.id = id;
          style.textContent = selectors.concat("[data-paperfox-ad-shell]").join(",\n") +
            "{display:none!important;visibility:hidden!important;height:0!important;" +
            "min-height:0!important;margin:0!important;padding:0!important;border:0!important}";
          (document.head || document.documentElement).appendChild(style);

          function hide(element) {
            element.style.setProperty("display", "none", "important");
            element.style.setProperty("height", "0", "important");
            element.style.setProperty("min-height", "0", "important");
            element.style.setProperty("margin", "0", "important");
            element.style.setProperty("padding", "0", "important");
          }

          function collapse(element) {
            hide(element);
            var parent = element.parentElement;
            for (var level = 0; parent && parent !== document.body && level < 3; level++) {
              var position = getComputedStyle(parent).position;
              var height = parent.getBoundingClientRect().height;
              var smallFloatingShell = (position === "fixed" || position === "sticky") &&
                height > 0 && height <= Math.max(420, window.innerHeight * 0.5) &&
                parent.childElementCount <= 6;
              if (smallFloatingShell) {
                parent.setAttribute("data-paperfox-ad-shell", "");
                hide(parent);
                return;
              }
              parent = parent.parentElement;
            }
          }

          function scan(root) {
            if (root.nodeType === 1 && root.matches(selector)) collapse(root);
            if (!root.querySelectorAll) return;
            root.querySelectorAll(selector).forEach(collapse);
          }

          scan(document);
          new MutationObserver(function(records) {
            records.forEach(function(record) {
              record.addedNodes.forEach(scan);
            });
          }).observe(document.documentElement, { childList: true, subtree: true });
        })()
        """.trimIndent()
}
