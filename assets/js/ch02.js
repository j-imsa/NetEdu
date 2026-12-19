// ابزارهای تعاملی فصل ۲
(function () {
  "use strict";
  var fa = function (x, digits) {
    return x.toLocaleString("fa-IR", { maximumFractionDigits: digits === undefined ? 2 : digits });
  };
  var NS = "http://www.w3.org/2000/svg";

  function tool(id) {
    var root = document.getElementById(id);
    if (!root) return null;
    return {
      root: root,
      input: function (n) { return root.querySelector('[data-i="' + n + '"]'); },
      output: function (n) { return root.querySelector('[data-o="' + n + '"]'); },
      view: function (n) { return root.querySelector('[data-v="' + n + '"]'); }
    };
  }
  function el(name, attrs, text) {
    var e = document.createElementNS(NS, name);
    for (var k in attrs) e.setAttribute(k, attrs[k]);
    if (text !== undefined) e.textContent = text;
    return e;
  }
  function time(s) {
    if (!isFinite(s)) return "بی‌نهایت";
    if (s >= 86400) return fa(s / 86400, 1) + " روز";
    if (s >= 3600) return fa(s / 3600, 1) + " ساعت";
    if (s >= 1) return fa(s) + " ثانیه";
    return fa(s * 1e3, 0) + " میلی‌ثانیه";
  }
  function listen(t, names, fn) {
    names.forEach(function (n) { t.input(n).addEventListener("input", fn); });
    fn();
  }

  // زمان بار شدن صفحه با پنج روش
  function httpTool() {
    var t = tool("tool-http");
    if (!t) return;
    var bars = t.view("bars");
    function update() {
      var n = Number(t.input("n").value);
      var rtt = Number(t.input("rtt").value) / 1000;
      var size = Number(t.input("size").value);          // کیلوبایت
      var rate = Number(t.input("rate").value) * 1e6;    // بیت بر ثانیه
      var tls = t.input("tls").checked;
      var c = tls ? 3 : 2;                               // رفت و برگشت برای اتصال تازه و اولین شیء
      var send = (n + 1) * size * 8000 / rate;           // همهٔ فایل‌ها از یک پیوند می‌گذرند
      var modes = [
        ["ناپایدار، یکی‌یکی", c * (n + 1)],
        ["ناپایدار، ۶ موازی", c + c * Math.ceil(n / 6)],
        ["پایدار، یکی‌یکی", c + n],
        ["HTTP/2", c + (n ? 1 : 0)],
        ["HTTP/3", 2 + (n ? 1 : 0)]
      ];
      t.output("n").textContent = fa(n);
      t.output("rtt").textContent = fa(rtt * 1000) + " میلی‌ثانیه";
      t.output("size").textContent = fa(size) + " کیلوبایت";
      t.output("rate").textContent = fa(rate / 1e6) + " مگابیت بر ثانیه";
      var total = modes.map(function (m) { return m[1] * rtt + send; });
      var max = Math.max.apply(null, total);
      while (bars.firstChild) bars.removeChild(bars.firstChild);
      modes.forEach(function (m, i) {
        var y = 8 + i * 36, w = Math.max(2, 200 * total[i] / max);
        var wSend = total[i] ? w * send / total[i] : 0;
        bars.appendChild(el("text", { x: 412, y: y + 17, "class": "fig-text", "text-anchor": "start", direction: i > 2 ? "ltr" : "rtl" }, m[0]));
        if (i > 2) bars.lastChild.setAttribute("text-anchor", "end");
        bars.appendChild(el("rect", { x: 290 - w, y: y, width: w - wSend, height: 24, "class": "fig-band" }));
        bars.appendChild(el("rect", { x: 290 - wSend, y: y, width: wSend, height: 24, "class": "fig-fill" }));
        bars.appendChild(el("text", { x: 284 - w, y: y + 17, "class": "fig-text", "text-anchor": "start" }, fa(total[i]) + " ث"));
      });
      t.view("out").textContent = "ارسال خود فایل‌ها " + time(send) + " طول می‌کشد و در هر پنج روش یکی است (تکهٔ آبی). بقیه انتظار برای رفت و برگشت است: از " +
        fa(modes[0][1]) + " رفت و برگشت در روش اول تا " + fa(modes[4][1]) + " در HTTP/3.";
    }
    listen(t, ["n", "rtt", "size", "rate", "tls"], update);
    t.input("tls").addEventListener("change", update);
  }

  // حافظهٔ نهان مشترک و صف پیوند دسترسی
  function cacheTool() {
    var t = tool("tool-cache");
    if (!t) return;
    var L = 1e6, INTERNET = 2, LAN = 0.01, X0 = 40, X1 = 410, Y0 = 120, Y1 = 14;
    function delay(h, a, r) {
      var rho = a * (1 - h) * L / r;
      if (rho >= 1) return Infinity;
      return h * LAN + (1 - h) * (INTERNET + (L / r) / (1 - rho));
    }
    function update() {
      var h = Number(t.input("h").value) / 100;
      var a = Number(t.input("a").value);
      var r = Number(t.input("r").value) * 1e6;
      t.output("h").textContent = fa(h);
      t.output("a").textContent = fa(a);
      t.output("r").textContent = fa(r / 1e6) + " مگابیت بر ثانیه";
      var top = 6, d = "", pen = false;
      for (var i = 0; i <= 100; i++) {
        var v = delay(i / 100, a, r);
        if (v > top) { pen = false; continue; }
        d += (pen ? "L" : "M") + (X0 + (X1 - X0) * i / 100).toFixed(1) + " " + (Y0 - (Y0 - Y1) * v / top).toFixed(1);
        pen = true;
      }
      t.view("curve").setAttribute("d", d);
      t.view("ymax").textContent = top + " s";
      var now = delay(h, a, r), dot = t.view("dot");
      dot.setAttribute("cx", X0 + (X1 - X0) * h);
      dot.setAttribute("cy", Y0 - (Y0 - Y1) * Math.min(now, top) / top);
      var rho = a * (1 - h) * L / r;
      t.view("out").textContent = "شدت ترافیک روی پیوند " + fa(rho) + (rho >= 1
        ? " است. پیوند اشباع شده و صف بی‌کران رشد می‌کند؛ نرخ اصابت را بالا ببرید."
        : " و میانگین زمان پاسخ " + time(now) + " است. بدون حافظهٔ نهان " + time(delay(0, a, r)) + " می‌شد.");
    }
    listen(t, ["h", "a", "r"], update);
  }

  // زمان توزیع فایل در دو معماری
  function p2pTool() {
    var t = tool("tool-p2p");
    if (!t) return;
    var F = 8e9, DMIN = 10e6, X0 = 40, X1 = 410, Y0 = 140, Y1 = 14, LOGMAX = 5;
    function cs(n, us) { return Math.max(n * F / us, F / DMIN); }
    function pp(n, us, u) { return Math.max(F / us, F / DMIN, n * F / (us + n * u)); }
    function update() {
      var n = Math.round(Math.pow(10, LOGMAX * t.input("n").value / 100));
      var u = Number(t.input("u").value) / 10 * 1e6;
      var us = Number(t.input("us").value) * 1e6;
      t.output("n").textContent = fa(n);
      t.output("u").textContent = fa(u / 1e6) + " مگابیت بر ثانیه";
      t.output("us").textContent = fa(us / 1e6) + " مگابیت بر ثانیه";
      var lo = Math.log10(F / DMIN), hi = Math.log10(cs(Math.pow(10, LOGMAX), us));
      function y(v) { return Y0 - (Y0 - Y1) * (Math.log10(v) - lo) / (hi - lo || 1); }
      var a = "", b = "";
      for (var i = 0; i <= 100; i++) {
        var k = Math.pow(10, LOGMAX * i / 100), x = (X0 + (X1 - X0) * i / 100).toFixed(1);
        a += (i ? "L" : "M") + x + " " + y(cs(k, us)).toFixed(1);
        b += (i ? "L" : "M") + x + " " + y(pp(k, us, u)).toFixed(1);
      }
      t.view("cs").setAttribute("d", a);
      t.view("pp").setAttribute("d", b);
      var dot = t.view("dot");
      dot.setAttribute("cx", X0 + (X1 - X0) * t.input("n").value / 100);
      dot.setAttribute("cy", y(pp(n, us, u)));
      t.view("out").textContent = "با " + fa(n) + " همتا: کارخواه و کارساز دست‌کم " + time(cs(n, us)) +
        "، همتابه‌همتا دست‌کم " + time(pp(n, us, u)) + ". محور عمودی هم لگاریتمی است.";
    }
    listen(t, ["n", "u", "us"], update);
  }

  httpTool();
  cacheTool();
  p2pTool();
})();
