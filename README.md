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
