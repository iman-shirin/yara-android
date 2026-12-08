# ROSHA — گزارش اعتبارسنجی

## Build مستقل روشا
- شاخه: `project/rosha-aether-study`
- ماژول: `:rosha`
- Application ID: `com.rosha.assistant`
- نسخه: `0.1.0` / versionCode `1`
- commit شروع ماژول مستقل: `4ba43f418b54fe99e195945406a643052434f01a`
- workflow run اولیه: `47985023480`
- وضعیت آخرین مشاهده: در حال اجرا؛ نتیجهٔ نهایی هنوز تأیید نشده است.

## دامنهٔ build
workflow فقط `:rosha:testDebugUnitTest` و `:rosha:assembleDebug` را اجرا می‌کند. تا دریافت نتیجهٔ نهایی، ساخت APK و تست‌ها موفق اعلام نمی‌شوند.

## محدودیت‌ها
- APK مستقل تأییدشده هنوز موجود نیست.
- آزمون نصب و اجرا روی دستگاه واقعی انجام نشده است.
- این نسخه صرفاً اسکلت برنامه و runtime اولیه را دارد.
- هیچ artifact قدیمی به‌عنوان خروجی روشا محسوب نمی‌شود.

هر build جدید باید با commit، run URL، نتیجهٔ تست، SHA-256 و artifact مستقل ثبت شود.
