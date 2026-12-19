#!/usr/bin/env bash
# توپولوژی کارگاه فصل ۲:  h1 --- r1 --- r2 --- h2   (همان شبکهٔ فصل ۱، با نام برای کارسازها)
# پوستهٔ تعاملی، بدون sudo:   unshare -Urnm bash net.sh
# اجرای یک دستور و خروج:     unshare -Urnm bash net.sh ip netns exec h1 ping -c 3 www.example.com
# صف پیوند میانی به‌طور پیش‌فرض ۲۰ بسته است؛ برای صف بزرگ‌تر:  QLIMIT=100 unshare -Urnm bash net.sh
# با بستن پوسته (exit) همه‌چیز پاک می‌شود و شبکهٔ خود دستگاه دست نمی‌خورد.
set -e
mount -t tmpfs tmpfs /run
for n in h1 r1 r2 h2; do ip netns add $n; ip -n $n link set lo up; done

# سه پیوند، هرکدام یک زیرشبکه از بازه‌های مستندسازی (RFC 5737)
link() { # نام۱ آدرس۱ نام۲ آدرس۲
  ip link add $1-$3 netns $1 type veth peer name $3-$1 netns $3
  ip -n $1 addr add $2 dev $1-$3; ip -n $1 link set $1-$3 up
  ip -n $3 addr add $4 dev $3-$1; ip -n $3 link set $3-$1 up
  # بدون این دو خط، هسته چند قطعهٔ TCP را یک‌جا تحویل می‌دهد و در Wireshark قاب بزرگ‌تر از MTU می‌بینید
  ip netns exec $1 ethtool -K $1-$3 tso off gso off gro off >/dev/null 2>&1 || true
  ip netns exec $3 ethtool -K $3-$1 tso off gso off gro off >/dev/null 2>&1 || true
}
link h1 192.0.2.10/24    r1 192.0.2.1/24
link r1 198.51.100.1/24  r2 198.51.100.2/24
link r2 203.0.113.1/24   h2 203.0.113.10/24

ip -n h1 route add default via 192.0.2.1
ip -n h2 route add default via 203.0.113.1
ip -n r1 route add 203.0.113.0/24 via 198.51.100.2
ip -n r2 route add 192.0.2.0/24  via 198.51.100.1
for r in r1 r2; do ip netns exec $r sysctl -qw net.ipv4.ip_forward=1; done

# پیوند میانی: نرخ ۱ مگابیت بر ثانیه و تأخیر انتشار ۱۰ میلی‌ثانیه در هر جهت
tc -n r1 qdisc add dev r1-r2 root netem rate 1mbit delay 10ms limit ${QLIMIT:-20}
tc -n r2 qdisc add dev r2-r1 root netem rate 1mbit delay 10ms limit ${QLIMIT:-20}

# نام‌ها فقط داخل همین پوسته: h2 هم کارساز وب است، هم نام و هم ایمیل (RFC 2606)
printf '%s\n' '127.0.0.1 localhost' '192.0.2.10 h1 client.example.com' \
  '203.0.113.10 h2 www.example.com ns1.example.com mail.example.com' > /run/hosts
mount --bind /run/hosts /etc/hosts

if [ $# -gt 0 ]; then "$@"; exit; fi
echo "آماده است. نمونه: ip netns exec h1 ping -c 3 www.example.com"
export PS1='lab# '
[ -t 0 ] && exec bash --norc || exec bash
