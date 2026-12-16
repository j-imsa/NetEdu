/* سرفصل‌های کتاب: تنها جای تعریف عنوان، مبحث‌ها و منبع هر فصل */
window.BOOK = {
  title: "شبکه‌های کامپیوتری",
  tracks: [
    { id: "bsc", label: "کارشناسی" },
    { id: "msc", label: "ارشد" },
    { id: "lab", label: "عملی" },
    { id: "exercise", label: "تمرین" }
  ],
  chapters: [
    { file: "01-introduction.html", title: "مقدمه",
      topics: "مدل‌های لایه‌ای، تأخیر و گذردهی",
      kurose: "فصل ۱", tanenbaum: "فصل ۱" },
    { file: "02-application-layer.html", title: "لایهٔ کاربرد",
      topics: "HTTP، DNS، ایمیل، P2P، CDN و سوکت",
      kurose: "فصل ۲", tanenbaum: "فصل ۷" },
    { file: "03-transport-layer.html", title: "لایهٔ انتقال",
      topics: "UDP، انتقال مطمئن، TCP و کنترل ازدحام",
      kurose: "فصل ۳", tanenbaum: "فصل ۶" },
    { file: "04-network-data-plane.html", title: "لایهٔ شبکه: صفحهٔ داده",
      topics: "IP، آدرس‌دهی، NAT، IPv6 و معماری روتر",
      kurose: "فصل ۴", tanenbaum: "فصل ۵، بخش IP" },
    { file: "05-network-control-plane.html", title: "لایهٔ شبکه: صفحهٔ کنترل",
      topics: "الگوریتم‌های مسیریابی، OSPF، BGP و SDN",
      kurose: "فصل ۵", tanenbaum: "فصل ۵، مسیریابی، ازدحام و QoS" },
    { file: "06-link-layer.html", title: "لایهٔ پیوند",
      topics: "تشخیص و تصحیح خطا، دسترسی چندگانه، Ethernet، سوئیچ و VLAN",
      kurose: "فصل ۶", tanenbaum: "فصل‌های ۳ و ۴" },
    { file: "07-physical-layer.html", title: "لایهٔ فیزیکی",
      topics: "سیگنال، مدولاسیون، رسانه‌ها و مالتی‌پلکسینگ",
      kurose: null, tanenbaum: "فصل ۲" },
    { file: "08-wireless-mobile.html", title: "بی‌سیم و موبایل",
      topics: "WiFi، شبکهٔ سلولی و جابه‌جایی (Mobility)",
      kurose: "فصل ۷", tanenbaum: "بخش‌های بی‌سیم فصل‌های ۲ و ۴" },
    { file: "09-security.html", title: "امنیت",
      topics: "رمزنگاری، TLS، IPsec و فایروال",
      kurose: "فصل ۸", tanenbaum: "فصل ۸" }
  ]
};
