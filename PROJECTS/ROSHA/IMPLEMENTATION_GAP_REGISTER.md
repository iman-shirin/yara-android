# روشا — ثبت شکاف‌های پیاده‌سازی

| حوزه | وضعیت | اولویت بعدی |
|---|---|---|
| Agent runtime | اسکلت اجرا و سقف گام | cancellation، timeout، state machine |
| Model adapters | قرارداد اولیه، بدون اتصال واقعی | adapter contract و capability discovery |
| Tool registry | interface اولیه | registry نسخه‌دار و schema validation |
| Approval | interface اولیه | approval store امن، single-use atomic consume |
| Memory | هنوز متصل نشده | رمزنگاری، lifecycle، retrieval |
| UI | صفحهٔ bootstrap | گفتگو، تنظیمات، تأیید و رخدادها |
| Voice | پیاده‌سازی نشده | STT/TTS فارسی و آزمون دستگاه |
| Android actions | پیاده‌سازی نشده | ابزارهای محدود با permission policy |
| Avatar | پیاده‌سازی نشده | renderer سه‌بعدی و مدل اختصاصی |
| CI | workflow جدید تعریف شده | تأیید اجرای کامل CI |
| Device validation | انجام نشده | آزمون روی Android 14 |

## معیار تکمیل هر قابلیت
- قرارداد روشن و مستقل
- threat model و کنترل خطا
- تست واحد و تست یکپارچه
- ثبت مجوز وابستگی‌ها
- شواهد CI
- آزمون دستگاه برای قابلیت‌های وابسته به سخت‌افزار
