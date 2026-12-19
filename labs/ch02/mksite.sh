#!/usr/bin/env bash
# سایت آزمایشی را در پوشهٔ www می‌سازد: یک index.html و ده تصویر SVG که هرکدام دقیقاً ۳۰۰۰ بایت است.
# اجرا:  bash mksite.sh
set -e
cd "$(dirname "$0")"; mkdir -p www
{
  echo '<!doctype html><html lang="en"><head><meta charset="utf-8"><title>NetEdu lab page</title></head><body>'
  echo '<h1>www.example.com</h1><p>One base HTML file and ten objects of 3000 bytes each.</p>'
  for i in $(seq -w 1 10); do echo "<img src=\"img$i.svg\" width=\"60\" height=\"60\" alt=\"object $i\">"; done
  echo '<p><a href="visits">visits</a></p></body></html>'
} > www/index.html
for i in $(seq -w 1 10); do
  head="<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 60 60\"><rect width=\"60\" height=\"60\" fill=\"hsl($((10#$i * 36)) 60% 55%)\"/><text x=\"30\" y=\"37\" text-anchor=\"middle\">$i</text><!--"
  tail='--></svg>'
  pad=$((3000 - ${#head} - ${#tail} - 1))
  { printf '%s' "$head"; head -c $pad /dev/zero | tr '\0' '.'; printf '%s\n' "$tail"; } > www/img$i.svg
done
# زمان تغییر ثابت، تا Last-Modified در هر دستگاه یکی باشد
touch -d '2026-12-01 08:00:00 UTC' www/*
ls -l www
