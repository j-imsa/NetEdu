// ابزارهای تعاملی فصل ۱
(function () {
  "use strict";
  var fa = function (x, digits) {
    return x.toLocaleString("fa-IR", { maximumFractionDigits: digits === undefined ? 2 : digits });
  };
  var reduced = window.matchMedia("(prefers-reduced-motion: reduce)");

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

  // زمان با یکای مناسب
  function time(s) {
    if (s >= 1) return fa(s) + " ثانیه";
    if (s >= 1e-3) return fa(s * 1e3) + " میلی‌ثانیه";
    return fa(s * 1e6) + " میکروثانیه";
  }
  // دو رقم بامعنا، تا عدد روی لغزنده گرد باشد
  function round2(x) { return Number(x.toPrecision(2)); }

  function linkTool() {
    var t = tool("tool-link");
    if (!t) return;
    var X0 = 50, X1 = 370, SPEED = 2e8, RUN = 3000;
    var pkt = t.view("pkt"), frame = 0, now;

    function read() {
      var d = round2(Math.pow(10, 2 + 5.3 * t.input("d").value / 100)); // ۱۰۰ متر تا ۲۰٬۰۰۰ کیلومتر
      var r = round2(Math.pow(10, 4 + 6 * t.input("r").value / 100));   // ۱۰ کیلوبیت تا ۱۰ گیگابیت بر ثانیه
      var l = Number(t.input("l").value);
      return { d: d, r: r, l: l, trans: l * 8 / r, prop: d / SPEED };
    }
    function draw(at) {
      var head = Math.min(1, at / now.prop);
      var tail = Math.min(1, Math.max(0, (at - now.trans) / now.prop));
      pkt.setAttribute("x", X0 + tail * (X1 - X0));
      pkt.setAttribute("width", Math.max(head > tail ? 1.5 : 0, (head - tail) * (X1 - X0)));
      t.view("t").textContent = "زمان: " + time(at);
    }
    function update() {
      cancelAnimationFrame(frame);
      now = read();
      t.output("d").textContent = now.d >= 1000 ? fa(now.d / 1000, 1) + " کیلومتر" : fa(now.d) + " متر";
      t.output("r").textContent = now.r >= 1e9 ? fa(now.r / 1e9) + " گیگابیت بر ثانیه"
        : now.r >= 1e6 ? fa(now.r / 1e6) + " مگابیت بر ثانیه" : fa(now.r / 1e3) + " کیلوبیت بر ثانیه";
      t.output("l").textContent = fa(now.l, 0) + " بایت";
      var ratio = now.trans / now.prop;
      t.view("out").textContent = "ارسال " + time(now.trans) + " و انتشار " + time(now.prop) + " طول می‌کشد. " +
        (Math.abs(ratio - 1) < 0.005 ? "هر دو برابرند."
          : ratio < 1 ? "فرستنده پیش از رسیدن اولین بیت کارش تمام می‌شود."
            : "اولین بیت می‌رسد و فرستنده هنوز مشغول ارسال است.");
      // تصویر ثابت: لحظه‌ای که یکی از دو کار زودتر تمام می‌شود
      draw(Math.min(now.trans, now.prop));
    }
    function play() {
      cancelAnimationFrame(frame);
      var total = now.trans + now.prop;
      if (reduced.matches) { draw(Math.min(now.trans, now.prop)); return; }
      var start = null;
      frame = requestAnimationFrame(function step(ts) {
        if (start === null) start = ts;
        var p = Math.min(1, (ts - start) / RUN);
        draw(p * total);
        if (p < 1) frame = requestAnimationFrame(step);
      });
    }
    t.root.addEventListener("input", update);
    t.view("play").addEventListener("click", play);
    update();
  }

  function queueTool() {
    var t = tool("tool-queue");
    if (!t) return;
    var N = 3000, X0 = 30, X1 = 410, Y0 = 110, Y1 = 10;

    // واحد زمان: مدت ارسال یک بسته. cap تعداد جای انتظار است؛ بستهٔ در حال ارسال جداست.
    function simulate(rho, cap) {
      var at = 0, leave = [], points = [[0, 0]], lost = 0, wait = 0, sent = 0, last = 0;
      for (var i = 0; i < N; i++) {
        at += -Math.log(1 - Math.random()) / rho;
        while (leave.length && leave[0] <= at) { var out = leave.shift(); points.push([out, leave.length]); }
        if (leave.length > cap) { lost++; continue; }
        var begin = Math.max(at, last);
        last = begin + 1;
        wait += begin - at;
        sent++;
        leave.push(last);
        points.push([at, leave.length]);
      }
      return { points: points, end: at, loss: lost / N, wait: wait / sent };
    }
    function update() {
      var rho = t.input("rho").value / 100, cap = Number(t.input("cap").value);
      t.output("rho").textContent = fa(rho);
      t.output("cap").textContent = fa(cap) + " بسته";
      var r = simulate(rho, cap), top = cap + 1;
      var y = function (q) { return (Y0 - q / top * (Y0 - Y1)).toFixed(1); };
      // در هر ستون یک واحدی بیشترین طول صف را بکش تا مسیر کوتاه بماند
      var max = [];
      r.points.forEach(function (p) {
        var c = Math.min(X1 - X0, Math.floor(p[0] / r.end * (X1 - X0)));
        max[c] = Math.max(max[c] || 0, p[1]);
      });
      var d = "M" + X0 + " " + Y0;
      for (var c = 0; c <= X1 - X0; c++) if (max[c] !== undefined) d += "L" + (X0 + c) + " " + y(max[c]);
      t.view("trace").setAttribute("d", d);
      t.view("limit").setAttribute("d", "M" + X0 + " " + y(top) + "H" + X1);
      t.view("out").textContent = "میانگین انتظار " + fa(r.wait, 1) + " برابر زمان ارسال یک بسته و اتلاف " +
        fa(r.loss * 100, 1) + " درصد. " + (rho < 1
          ? "نظریه با صف بی‌سقف: انتظار " + fa(rho / (2 * (1 - rho)), 1) + "."
          : rho > 1 ? "با صف بی‌سقف، انتظار مدام زیاد می‌شود. در اجرای طولانی دست‌کم " + fa((1 - 1 / rho) * 100, 1) + " درصد گم می‌شود."
            : "با صف بی‌سقف، میانگین انتظار بی‌نهایت است.");
    }
    t.root.addEventListener("input", update);
    t.view("run").addEventListener("click", update);
    update();
  }

  linkTool();
  queueTool();
})();
