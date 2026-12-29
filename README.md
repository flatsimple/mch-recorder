# mch-recorder
# mc1h Recorder (Fabric, Minecraft 1.21.11)

ضبط کامندها، منوها، کلیک‌ها و پیام‌های سرور در یک گزارش متنی.

وضعیت: هنوز کامپایل و داخل بازی تست نشده.

## بیلد

هر push روی GitHub، ورک‌فلو `.github/workflows/build.yml` را اجرا می‌کند.
فایل ماد در تب Actions، داخل artifact به نام `mc1h-recorder` است (zip؛ داخلش jar اصلی، نه `-sources`).

## نصب

`mc1h-recorder-1.0.0.jar` و Fabric API برای 1.21.11 را در پوشه‌ی `mods` بگذار.

## استفاده

1. اول وارد سرور شو و لاگین کن.
2. Right Shift ← Start recording (کلید از Controls قابل تغییر است).
3. کارها را انجام بده، منوی سرور را ببند، Right Shift ← Stop recording.
4. Right Shift ← Copy report. همان متن در `mc1h-recorder/report-*.txt` داخل پوشه‌ی بازی هم ذخیره می‌شود.

# mc1h Bamboo Compressor (پوشه‌ی `bamboo/`)

وقتی اینونتوری پر شد، `/tabdil` را می‌زند، بامبو را Compressed و بعد Essence می‌کند. فقط بامبو.

وضعیت: کامپایل در GitHub Actions؛ منطق با سرور شبیه‌سازی‌شده تست شده؛ داخل بازی هنوز تأیید نشده.

## نصب

`mc1h-bamboo-1.1.0.jar` و Fabric API برای 1.21.11 را در پوشه‌ی `mods` بگذار.
ماد Recorder را بردار، چون کلید منوی هر دو Right Shift است.

## استفاده

- Right Shift ← `Auto: ON` (کلید از Controls قابل تغییر است؛ وضعیت ذخیره می‌شود).
- `Convert now` بدون پر بودن اینونتوری تبدیل را اجرا می‌کند.
- اگر چیزی درست کار نکرد: Right Shift ← `Copy log` و متن را بفرست.

## همراه با Baritone و Pameska (نسخه‌ی 1.1.0)

- قبل از باز کردن منو، Baritone را pause می‌کند (بدون cancel)، صبر می‌کند بازیکن بایستد، و بعد از تمام شدن resume می‌کند.
- وقتی Auto Eat در Pameska می‌خواهد غذا بخورد، Baritone تا پایان غذا خوردن pause می‌شود.
- با baritone-meteor 1.21.11 و pameska-client 3.2 بررسی شده است.
