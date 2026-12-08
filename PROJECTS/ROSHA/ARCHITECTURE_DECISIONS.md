# روشا — معماری اجرایی و تصمیم‌های اقتباس

**وضعیت:** هستهٔ ابزار و سیاست مجوز پیاده‌سازی شده؛ چهار ابزار فقط‌خواندنی به داده‌های واقعی وصل شده‌اند. تغییرات شناسه‌گذاری SQLite، لغو TTS و محدودسازی خروجی ابزار در CI هستند؛ نصب و آزمون روی دستگاه واقعی هنوز انجام نشده است.

## اصول معماری

- Android-first و Kotlin؛ حفظ Compose و هویت فعلی برنامه.
- قابلیت‌های جدید در بسته‌های مستقل زیر `com.yara.assistant.core` ساخته می‌شوند.
- مدل زبانی فقط پیشنهاددهنده ابزار است؛ مجوز اجرای ابزار را خود برنامه تعیین می‌کند.
- ابزار ناشناخته یا ثبت‌نشده باید fail-closed رد شود.
- عملیات حساس و مخرب فقط با تأیید صریح، زمان‌دار و مقید به نام ابزار و آرگومان‌های دقیق مجاز است.
- کلیدها و حافظه در لایه امن برنامه باقی می‌مانند؛ هیچ API key در سورس یا APK ثابت نمی‌شود.
- هر اقتباس upstream باید با commit، مسیر فایل، مجوز و تغییرات محلی ثبت شود؛ فعلاً کدی از Aether کپی نشده است.

## مرجع ممیزی Aether

- مخزن: [aether-aiagent/aether](https://github.com/aether-aiagent/aether)
- شاخه بررسی‌شده: `main`
- commit بررسی‌شده: `1217dae3280982137410b96eaa38fc17527138d3` (2026-11-27، پیام انتشار Aether 3.0؛ commit امضای تأییدشده ندارد)
- فایل‌های بررسی‌شده شامل `AgentEngine.kt`، `Tool.kt`، `ShellPolicy.kt`، `WorkspaceTrust.kt`، `MemoryPolicy.kt`، `ModelCapabilities.kt` و `FallbackPolicy.kt` هستند.
- بررسی سورس برای تحلیل معماری بوده است؛ هیچ کد Aether در این پیاده‌سازی کپی نشده است.

## تصمیم‌های اولیه بر اساس ممیزی

| حوزه | وضعیت فعلی یارا در شاخه مبنا | تصمیم روشا |
|---|---|---|
| Provider routing | چهار شناسه ثابت و fallback محدود | توسعه تدریجی به registry و capability-based routing؛ حفظ privacy gate فعلی |
| Agent orchestration | حلقه ساده گفت‌وگو و فرمان‌های مستقیم؛ چهار ابزار فقط‌خواندنی از dispatcher عبور می‌کنند | توسعه orchestrator مستقل؛ حفظ مسیر فقط‌خواندنی تا زمان تکمیل approval UI/store؛ استفاده از الگوهای AgentEngine/ToolRegistry بدون کپی کد |
| Tool authorization | هنوز لایه سیاست یکپارچه و دقیق دیده نشد | هسته fail-closed با تأیید مقید به نام ابزار و آرگومان پیاده‌سازی شد؛ اتصال به اجرا و مصرف اتمیک مجوز باقی است |
| Memory | SQLite + AES-GCM/Android Keystore؛ بازیابی واژگانی | حفظ رمزنگاری؛ افزودن retrieval رتبه‌بندی‌شده و ایندکس فقط روی متن رمزگشایی‌شده در حافظه |
| Voice | Sherpa/Piper برای TTS؛ Android SpeechRecognizer برای STT | STT اکنون on-device-first است؛ مسیر راه‌دور فقط با opt-in صریح. حفظ TTS فارسی و آزمون دستگاه پیش از هر تعویض |
| Avatar | WebView با SVG دوبعدی؛ VRM وجود ندارد | استفاده از `three@0.186.0` + `@pixiv/three-vrm@3.6.1` به‌عنوان renderer محلی WebGL؛ AIRI مرجع معماری، Open VRM Companion مرجع ایستا و archived؛ مدل VRM یارا جداگانه و با حفظ هویت هنری لازم است |
| Android actions | یادآورها و فرمان‌های داخلی موجود | تعریف tool contract و تأیید هر عملیات حساس؛ استفاده محدود از الگوهای Aether |
| Tests/CI | تست واحد و workflow ساخت APK موجود | تست‌های policy و build gate بدون continue-on-error برای تست‌ها |

## منابع متن‌باز برای بررسی تکمیلی

- [Aether](https://github.com/aether-aiagent/aether): معماری Agent، ابزارها، subagents، router و workspace. نیازمند جداسازی سیاست‌های پرخطر و بررسی سطح دسترسی.
- [AIRI](https://github.com/moeru-ai/airi): companion، آواتار و تعامل زنده؛ باید سازگاری Android و مجوز تمام دارایی‌ها جداگانه بررسی شود.
- [Open VRM Companion](https://github.com/trisanap/open-vrm-companion): نمونه MIT مبتنی بر Flask و Three.js؛ repository در GitHub archived است. فقط مرجع ایستای expression/animation، نه وابستگی runtime.
- [VRM Companion (Unity)](https://github.com/abdulyasir100/vrm-companion): نمونه Unity Android با UniVRM و lip-sync؛ README ادعای MIT دارد اما root license فایل پیدا نشد، پس کد آن تا روشن‌شدن مجوز قابل اقتباس نیست.
- [Open Companion](https://github.com/jaymanh/open-companion): Godot/Android/VRM؛ کد برنامه PolyForm Noncommercial و مدل‌های نمونه دارای محدودیت جداگانه‌اند؛ برای استفاده در محصول قابل توزیع کنار گذاشته شد.
- [pixiv/three-vrm](https://github.com/pixiv/three-vrm): کتابخانه MIT برای بارگذاری VRM در Three.js؛ گزینه پیشنهادی برای renderer محلی WebView.
- [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx): مسیر گفتار محلی موجود در وابستگی‌های یارا؛ حفظ آن تا مقایسه عملی فارسی.

## نکات امنیتی حاصل از بررسی Aether

- Aether چند سطح مجوز دارد؛ از جمله `FULL_ACCESS` که در توضیح کد، لایه‌های sandbox و برخی کنترل‌های ابزار را خاموش می‌کند. این حالت نباید به روشا منتقل شود.
- `WorkspaceTrust` در Aether حالت‌های `ASK_CHANGES`، `ASK_NEW`، `TRUST_ALL` و `BLOCK_ALL` دارد و برای سرورها/پلاگین‌ها hash نگه می‌دارد. روشا باید از اعتماد دائمی و گسترده پرهیز کند و مجوزها را به نسخه دقیق کد/آرگومان محدود کند.
- `ToolRegistry` و `AgentEngine` الگوی مفیدی برای جداسازی ابزار از ارکستریتور هستند؛ اما سیاست‌های اجرای فرمان و Full Access نیازمند بازطراحی مستقل‌اند.
- `MemoryPolicy` در Aether تفکیک CHAT/CODE/SHARED و مالکیت عامل را نشان می‌دهد؛ این الگوی جداسازی دامنه قابل اقتباس است، ولی جایگزین رمزنگاری AES-GCM موجود یارا نیست.
- `ModelCapabilities` و `FallbackPolicy` الگوی مناسب‌تری از انتخاب ثابت چهار ارائه‌دهنده دارند؛ روشا باید قابلیت‌های واقعی مدل را از metadata تأییدنشده جدا کند و fallback ابری از Private LM را همچنان با رضایت صریح کنترل کند.

## پیاده‌سازی انجام‌شده در این مرحله

- `AgentExecutionPolicy`: هسته مستقل سیاست اجرای ابزار.
- `AgentTool`: قرارداد مستقل ابزار و نتیجه اجرا.
- `AgentToolRegistry`: ثبت immutable ابزارها، رد نام تکراری و lookup صریح.
- `AgentToolDispatcher`: اجرای ابزار فقط پس از عبور از policy؛ برای مجوز یک‌بارمصرف، مصرف اتمیک توسط میزبان الزامی است.
- `YaraToolHost`: چهار قابلیت فقط‌خواندنی موجود (`memory.list`, `memory.search`, `reminders.list`, `tasks.list`) را از مسیر dispatcher و `Dispatchers.IO` اجرا می‌کند؛ فرمان فارسی «جستجو در حافظه» نیز به ابزار جستجو متصل است. توصیف و JSON input schema به descriptorها اضافه شده است؛ خطاهای عادی ابزار به نتیجهٔ Failed تبدیل می‌شوند و cancellation منتشر می‌شود؛ خروجی هر ابزار با helper مشترک به ۱۲٬۰۰۰ نویسه محدود می‌شود.
- تست‌های واحد برای ابزار ناشناخته، ابزار تکراری، read-only، تأیید حساس، تطبیق آرگومان، انقضای مجوز و جلوگیری از اجرای دوباره مجوز یک‌بارمصرف اضافه شده‌اند.
- چهار ابزار فقط‌خواندنی به داده‌های واقعی حافظه، یادآورها و کارها متصل شده‌اند؛ عملیات تغییردهنده داده یا دستگاه همچنان از مسیر AgentTool فعال نیست و UI تأیید معتبر وجود ندارد.
- مجوزهای حساس اکنون باید تا زمان انقضا single-use باشند؛ زمان انقضا در لحظهٔ برابری نیز منقضی محسوب می‌شود و digest نامعتبر SHA-256 رد می‌شود.
- تشخیص گفتار روی دستگاه در API 31+ اولویت دارد؛ استفاده از تشخیص راه‌دور پیش‌فرض خاموش است و تنها با opt-in در تنظیمات فعال می‌شود.
- TTS فارسی با توکن نسل قابل‌لغو شده است؛ Stop تولید در حال انجام و پخش را باطل می‌کند و درخواست جدید، درخواست قدیمی صف‌شده را کنار می‌زند.
- شناسه‌های task و reminder از SQLite تولید می‌شوند؛ حذف ابتدا رکورد DB را حذف می‌کند و سپس secret متناظر را پاک می‌کند تا شکست DB باعث حذف زودهنگام عنوان رمزگذاری‌شده نشود.

## موارد مسدود تا بررسی بعدی

1. تکمیل CI برای آخرین تغییرات شناسه‌گذاری ذخیره‌سازی، لغو TTS و محدودسازی خروجی ابزار.
2. اتصال هسته ابزار به UI تأیید معتبر و approval store با مصرف اتمیک.
3. طراحی Agent loop، tool schema validation، cancellation، timeout و audit log.
4. طراحی provider registry با تست قرارداد برای APIهای غیر OpenAI-compatible.
5. ساخت و آزمون renderer محلی Three.js/three-vrm؛ دریافت/تولید مدل VRM اختصاصی یارا همچنان وابسته به asset تأییدشده است.
6. ارزیابی STT/TTS فارسی و آواتار روی دستگاه واقعی.
7. بررسی مجوز دقیق هر وابستگی و asset قبل از استفاده یا توزیع.

## قاعده انتشار

این شاخه فقط شاخه توسعه روشاست. هیچ merge به main، انتشار APK، انتشار عمومی یا استفاده از سرویس پولی بدون تأیید مستقل انجام نمی‌شود.
