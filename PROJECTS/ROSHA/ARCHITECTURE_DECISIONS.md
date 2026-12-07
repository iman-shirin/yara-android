# روشا — معماری اجرایی و تصمیم‌های اقتباس

**وضعیت:** پیاده‌سازی پایه و طراحی؛ هنوز به UI یا چرخه اجرای واقعی ابزارها متصل نشده است.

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
| Agent orchestration | حلقه ساده گفت‌وگو و فرمان‌های مستقیم | ساخت orchestrator مستقل؛ استفاده از الگوهای AgentEngine/ToolRegistry در طراحی، بدون کپی کد |
| Tool authorization | هنوز لایه سیاست یکپارچه و دقیق دیده نشد | هسته fail-closed با تأیید مقید به نام ابزار و آرگومان پیاده‌سازی شد؛ اتصال به اجرا و مصرف اتمیک مجوز باقی است |
| Memory | SQLite + AES-GCM/Android Keystore؛ بازیابی واژگانی | حفظ رمزنگاری؛ افزودن retrieval رتبه‌بندی‌شده و ایندکس فقط روی متن رمزگشایی‌شده در حافظه |
| Voice | sherpa-onnx در وابستگی‌ها و YaraVoice | حفظ مسیر فارسی؛ ارزیابی VAD/streaming و آزمون دستگاه قبل از تعویض |
| Avatar | WebView asset فعلی | نگه‌داشتن بسته فعلی؛ بررسی Open VRM Companion/AIRI برای VRM و lip-sync، بدون جایگزینی هویت هنری |
| Android actions | یادآورها و فرمان‌های داخلی موجود | تعریف tool contract و تأیید هر عملیات حساس؛ استفاده محدود از الگوهای Aether |
| Tests/CI | تست واحد و workflow ساخت APK موجود | تست‌های policy و build gate بدون continue-on-error برای تست‌ها |

## منابع متن‌باز برای بررسی تکمیلی

- [Aether](https://github.com/aether-aiagent/aether): معماری Agent، ابزارها، subagents، router و workspace. نیازمند جداسازی سیاست‌های پرخطر و بررسی سطح دسترسی.
- [AIRI](https://github.com/moeru-ai/airi): companion، آواتار و تعامل زنده؛ باید سازگاری Android و مجوز تمام دارایی‌ها جداگانه بررسی شود.
- [Open VRM Companion](https://github.com/trisanap/open-vrm-companion): مسیر فنی VRM/Three.js و تعامل آواتار؛ مناسب بررسی به‌عنوان جزء WebView، نه هسته اندروید.
- [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx): مسیر گفتار محلی موجود در وابستگی‌های یارا؛ حفظ آن تا مقایسه عملی فارسی.

## نکات امنیتی حاصل از بررسی Aether

- Aether چند سطح مجوز دارد؛ از جمله `FULL_ACCESS` که در توضیح کد، لایه‌های sandbox و برخی کنترل‌های ابزار را خاموش می‌کند. این حالت نباید به روشا منتقل شود.
- `WorkspaceTrust` در Aether حالت‌های `ASK_CHANGES`، `ASK_NEW`، `TRUST_ALL` و `BLOCK_ALL` دارد و برای سرورها/پلاگین‌ها hash نگه می‌دارد. روشا باید از اعتماد دائمی و گسترده پرهیز کند و مجوزها را به نسخه دقیق کد/آرگومان محدود کند.
- `ToolRegistry` و `AgentEngine` الگوی مفیدی برای جداسازی ابزار از ارکستریتور هستند؛ اما سیاست‌های اجرای فرمان و Full Access نیازمند بازطراحی مستقل‌اند.
- `MemoryPolicy` در Aether تفکیک CHAT/CODE/SHARED و مالکیت عامل را نشان می‌دهد؛ این الگوی جداسازی دامنه قابل اقتباس است، ولی جایگزین رمزنگاری AES-GCM موجود یارا نیست.
- `ModelCapabilities` و `FallbackPolicy` الگوی مناسب‌تری از انتخاب ثابت چهار ارائه‌دهنده دارند؛ روشا باید قابلیت‌های واقعی مدل را از metadata تأییدنشده جدا کند و fallback ابری از Private LM را همچنان با رضایت صریح کنترل کند.

## پیاده‌سازی انجام‌شده در این مرحله

- `AgentExecutionPolicy`: هسته مستقل سیاست اجرای ابزار.
- `AgentExecutionPolicyTest`: آزمون ابزار ناشناخته، دسترسی فقط‌خواندنی، تأیید حساس، تطبیق دقیق آرگومان، انقضای تأیید و الزام تأیید برای ابزار کم‌خطر.
- این policy هنوز به هیچ ابزار یا UI متصل نیست؛ بنابراین در این مرحله هیچ عملیات دستگاهی اجرا نمی‌شود.

## موارد مسدود تا بررسی بعدی

1. ساخت و اجرای واقعی Gradle در محیط build.
2. بازبینی SecureSecretStore و اصلاح هر نقص در چرخه کلید.
3. طراحی provider registry با تست قرارداد برای APIهای غیر OpenAI-compatible.
4. طراحی Agent loop، tool schema validation، cancellation، timeout و audit log.
5. ارزیابی runtime گفتار فارسی و آواتار روی دستگاه واقعی.
6. بررسی مجوز دقیق هر وابستگی و asset قبل از استفاده یا توزیع.

## قاعده انتشار

این شاخه فقط شاخه توسعه روشاست. هیچ merge به main، انتشار APK، انتشار عمومی یا استفاده از سرویس پولی بدون تأیید مستقل انجام نمی‌شود.
