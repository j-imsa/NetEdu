/* اسکریپت کلاسیک، بدون ماژول و fetch، تا کتاب با file:// هم باز شود. */
(function () {
  "use strict";

  var BOOK = window.BOOK;
  var IDS = BOOK.tracks.map(function (t) { return t.id; });
  var KEY = "netedu.tracks";
  var root = document.querySelector("[data-root]").getAttribute("data-root");
  var sheet = document.querySelector(".sheet");
  var chapterNo = Number(sheet.getAttribute("data-chapter")) || 0;

  function el(tag, attrs, children) {
    var node = document.createElement(tag);
    Object.keys(attrs || {}).forEach(function (k) {
      if (k === "text") node.textContent = attrs[k];
      else node.setAttribute(k, attrs[k]);
    });
    (children || []).forEach(function (c) { if (c) node.appendChild(c); });
    return node;
  }
  function fa(n) {
    return String(n).replace(/\d/g, function (d) { return "۰۱۲۳۴۵۶۷۸۹"[d]; });
  }
  function sources(ch) {
    return (ch.kurose ? "کوروس: " + ch.kurose : "کوروس: ندارد") + "؛ تننبام: " + ch.tanenbaum;
  }

  /* ---------- وضعیت فیلتر ---------- */
  function parse(value) {
    if (value === null || value === undefined) return null;
    var picked = value.split(",");
    return IDS.filter(function (id) { return picked.indexOf(id) > -1; });
  }
  function load() {
    var fromUrl = parse(new URLSearchParams(location.search).get("show"));
    if (fromUrl) return fromUrl;
    try { return parse(localStorage.getItem(KEY)) || IDS.slice(); }
    catch (e) { return IDS.slice(); }
  }
  function save() {
    try { localStorage.setItem(KEY, active.join(",")); } catch (e) { /* حافظه در دسترس نیست */ }
    if (new URLSearchParams(location.search).has("show")) {
      try { history.replaceState(null, "", "?show=" + active.join(",") + location.hash); } catch (e) { /* file:// */ }
    }
  }
  var active = load();

  /* ---------- سربرگ، آغاز فصل، فصل قبل و بعد ---------- */
  if (chapterNo || sheet.hasAttribute("data-page")) {
    sheet.insertBefore(el("nav", { "class": "running-head", "aria-label": "مسیر" }, [
      el("a", { href: root + "index.html#toc", text: "فهرست مطالب" }),
      el("a", { href: root + "index.html", text: BOOK.title })
    ]), sheet.firstChild);
  }

  if (chapterNo) {
    var ch = BOOK.chapters[chapterNo - 1];
    var opener = sheet.querySelector(".opener");
    opener.insertBefore(el("p", { "class": "opener-no", text: "فصل " + fa(chapterNo) }), opener.firstChild);
    opener.appendChild(el("p", { "class": "opener-topics", text: ch.topics }));
    opener.appendChild(el("p", { "class": "opener-sources", text: sources(ch) }));

    var prev = BOOK.chapters[chapterNo - 2];
    var next = BOOK.chapters[chapterNo];
    sheet.appendChild(el("nav", { "class": "turn", "aria-label": "فصل قبل و بعد" }, [
      prev ? el("a", { href: prev.file, rel: "prev" }, [el("span", { text: "فصل قبل" }), el("b", { text: prev.title })]) : el("span"),
      next ? el("a", { href: next.file, rel: "next", "class": "turn-next" }, [el("span", { text: "فصل بعد" }), el("b", { text: next.title })]) : null
    ]));
  }

  /* ---------- فهرست کتاب ---------- */
  var toc = document.getElementById("toc-list");
  if (toc) {
    BOOK.chapters.forEach(function (c, i) {
      toc.appendChild(el("li", {}, [
        el("span", { "class": "toc-no", "aria-hidden": "true", text: fa(i + 1) }),
        el("div", {}, [
          el("a", { href: "chapters/" + c.file, text: c.title }),
          el("p", { text: c.topics })
        ]),
        el("p", { "class": "toc-sources" }, [
          el("span", { text: c.kurose ? "کوروس: " + c.kurose : "کوروس: ندارد" }),
          el("span", { text: "تننبام: " + c.tanenbaum })
        ])
      ]));
    });
  }

  /* ---------- فهرست بخش‌های همین فصل ---------- */
  var localToc = [];
  var headings = Array.prototype.slice.call(sheet.querySelectorAll("h2[id]"));
  var openerNode = sheet.querySelector(".opener");
  if (openerNode && headings.length > 1) {
    var ol = el("ol");
    headings.forEach(function (h) {
      var li = el("li", {}, [el("a", { href: "#" + h.id, text: h.textContent })]);
      localToc.push({ heading: h, item: li });
      ol.appendChild(li);
    });
    openerNode.parentNode.insertBefore(
      el("nav", { "class": "local-toc", "aria-label": "بخش‌های این فصل" }, [ol]), openerNode.nextSibling);
  }

  /* ---------- ترتیب واژه‌های لاتین پشت سر هم ----------
     بدون این نشانه، «HTTP، DNS» در متن راست‌به‌چپ از چپ خوانده می‌شود. */
  var walker = document.createTreeWalker(sheet, NodeFilter.SHOW_TEXT);
  while (walker.nextNode()) {
    var textNode = walker.currentNode;
    if (textNode.parentElement.closest("pre, code, svg, [dir='ltr']")) continue;
    var fixed = textNode.data.replace(/([A-Za-z0-9)][،؛])(?=\s*[A-Za-z])/g, "$1\u200F");
    if (fixed !== textNode.data) textNode.data = fixed;
  }

  /* ---------- زبانه‌های فیلتر ---------- */
  var status = el("p", { "class": "tabs-status", role: "status" });
  var showAll = el("button", { type: "button", "class": "tabs-all", text: "نمایش همه" });
  var buttons = BOOK.tracks.map(function (t) {
    var b = el("button", { type: "button", "class": "tab", "data-tab": t.id, text: t.label });
    b.addEventListener("click", function () {
      active = IDS.filter(function (id) {
        return id === t.id ? active.indexOf(id) < 0 : active.indexOf(id) > -1;
      });
      save();
      apply();
    });
    return b;
  });
  showAll.addEventListener("click", function () {
    active = IDS.slice();
    save();
    apply();
    buttons[0].focus();
  });
  var tabs = el("div", { "class": "tabs", role: "group", "aria-label": "نوع محتوایی که نشان داده می‌شود" }, [
    el("div", { "class": "tabs-inner" }, [
      el("div", { "class": "tabs-row" }, buttons), status, showAll
    ])
  ]);
  sheet.parentNode.insertBefore(tabs, sheet);

  function apply() {
    var blocks = Array.prototype.slice.call(sheet.querySelectorAll("[data-track]"));
    /* جای خواندن را نگه دار: اولین بلوک روی صفحه که پس از تغییر هم می‌ماند */
    var anchor = Array.prototype.slice.call(sheet.querySelectorAll("h2, h3, p, figure, pre, table")).filter(function (n) {
      var t = n.closest("[data-track]");
      return n.getBoundingClientRect().height && n.getBoundingClientRect().bottom > 0 && (!t || isOn(t));
    })[0];
    var before = anchor ? anchor.getBoundingClientRect().top : 0;

    blocks.forEach(function (b) { b.hidden = !isOn(b); });
    localToc.forEach(function (x) { x.item.hidden = !!x.heading.closest("[hidden]"); });
    buttons.forEach(function (b) {
      b.setAttribute("aria-pressed", String(active.indexOf(b.getAttribute("data-tab")) > -1));
    });
    if (anchor && window.scrollY > 0) window.scrollBy(0, anchor.getBoundingClientRect().top - before);

    var hiddenCount = blocks.filter(function (b) {
      return b.hidden && !(b.parentElement && b.parentElement.closest("[hidden]"));
    }).length;
    var all = active.length === IDS.length;
    if (all) status.textContent = "";
    else if (hiddenCount) status.textContent = fa(hiddenCount) + " بخش پنهان است";
    else if (!active.length) status.textContent = "هیچ نوعی انتخاب نشده است";
    else status.textContent = chapterNo ? "" : "در همهٔ فصل‌ها اعمال می‌شود";
    showAll.hidden = all;
    tabs.classList.toggle("is-filtered", !all);
  }
  function isOn(block) {
    return block.getAttribute("data-track").split(/\s+/).some(function (id) { return active.indexOf(id) > -1; });
  }
  apply();

  /* بعضی مرورگرها حافظهٔ هر فایل file:// را جدا نگه می‌دارند؛ انتخاب را با پیوند می‌فرستیم. */
  if (location.protocol === "file:") {
    document.addEventListener("click", function (e) {
      var a = e.target.closest && e.target.closest("a[href]");
      var href = a && a.getAttribute("href");
      if (!href || href.charAt(0) === "#" || /^[a-z]+:/i.test(href)) return;
      var m = /^([^?#]*)(?:\?[^#]*)?(#.*)?$/.exec(href);
      a.setAttribute("href", m[1] + "?show=" + active.join(",") + (m[2] || ""));
    }, true);
  }
})();
