"""بار پواسون روی پیوند ۱ مگابیتی توپولوژی net.sh می‌گذارد.

ip netns exec h1 python3 load.py 0.8 20     شدت ترافیک ۰٫۸ به مدت ۲۰ ثانیه
"""
import random
import socket
import sys
import time

RATE = 1_000_000          # نرخ پیوند میانی، بیت بر ثانیه
PAYLOAD = 1000            # دادهٔ UDP، بایت
FRAME = PAYLOAD + 8 + 20 + 14   # به‌اضافهٔ سرآیند UDP و IPv4 و Ethernet

intensity, seconds = float(sys.argv[1]), float(sys.argv[2])
packets_per_second = intensity * RATE / (FRAME * 8)

sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
start = send_at = time.perf_counter()
while send_at < start + seconds:
    send_at += random.expovariate(packets_per_second)
    time.sleep(max(0, send_at - time.perf_counter()))
    sock.sendto(bytes(PAYLOAD), ("203.0.113.10", 9))
