# نقشهٔ پروژه و بیلدهای آشکار

این فایل نقشهٔ زندهٔ برنامه است: هر بیلد یک ردیف در پایان جدول اضافه می‌کند.
پیش از هر تغییر، همین نقشه را بخوانید تا بدانید هر بخش کجاست و چه چیزی اضافه شده است.

## نقشهٔ کد

| بخش | مسیر | کار |
| --- | --- | --- |
| نقطهٔ ورود | `app/src/main/java/ir/ashkar/app/MainActivity.kt` | Activity اصلی |
| چیدمان برنامه | `app/src/main/java/ir/ashkar/app/AshkarAppRoot.kt` | ریشهٔ Compose |
| وضعیت و مسیریابی | `app/src/main/java/ir/ashkar/app/ui/AshkarApp.kt` | `AppState`، تب‌ها، زیرصفحه‌ها، نوار پایین، هدر |
| تم و رنگ‌ها | `app/src/main/java/ir/ashkar/app/ui/Theme.kt` | توکن‌های شیشه‌ای `NG`، پس‌زمینهٔ شفق، تم روشن پیش‌فرض |
| اجزای مشترک | `app/src/main/java/ir/ashkar/app/ui/Common.kt` | `NgCard`، `PrimaryButton`، `GhostButton`، `MiniButton`، `MetricCard`، سوییچ و نوار پیشرفت |
| صفحهٔ اول | `app/src/main/java/ir/ashkar/app/ui/DashboardScreen.kt` | حلقهٔ امتیاز، کارت کش (سبک MIUI)، کاشی‌های دسترسی سریع، گزارش هفتگی |
| برنامه‌ها | `app/src/main/java/ir/ashkar/app/ui/AppsScreen.kt` | فهرست و جزئیات برنامه، آیکون تنبل، مجوزها |
| دسترسی‌ها | `app/src/main/java/ir/ashkar/app/ui/AccessScreen.kt` | دسترسی‌های ویژه و نمای مجوزها |
| شبکه | `app/src/main/java/ir/ashkar/app/ui/NetworkScreen.kt` | پایش DNS، فهرست برنامه‌های اینترنتی |
| بیشتر | `app/src/main/java/ir/ashkar/app/ui/MoreScreen.kt` | منوی بخش‌ها |
| پاک‌ساز و سلامت | `app/src/main/java/ir/ashkar/app/ui/ToolsScreens.kt` | کش و حافظه، بررسی یکپارچگی |
| کنترل برنامه‌ها | `app/src/main/java/ir/ashkar/app/ui/ControlScreens.kt` | محدودکردن اینترنت، تعلیق، مخفی‌سازی، قفل حذف، مجوزها |
| راهنمای مجوزها | `app/src/main/java/ir/ashkar/app/ui/GuideScreens.kt` | توضیح هر مجوز، راهنمای اولین اجرا |
| به‌روزرسانی | `app/src/main/java/ir/ashkar/app/ui/UpdateScreen.kt` | بررسی GitHub Releases، دانلود، نصب روی نسخهٔ قبل |
| اطلاعات و تنظیمات | `app/src/main/java/ir/ashkar/app/ui/InfoScreens.kt` | تاریخچه، تنظیمات، درباره |
| اسکنر | `app/src/main/java/ir/ashkar/app/core/AppScanner.kt` | تحلیل برنامه‌ها (بدون بارگذاری آیکون در اسکن) |
| کنترل دستگاه | `app/src/main/java/ir/ashkar/app/core/AppControl.kt` | مدیر دستگاه، مجوزها، تعلیق، مخفی‌سازی، قفل حذف، فایروال |
| دسترسی‌های ویژه | `app/src/main/java/ir/ashkar/app/core/SpecialAccess.kt` | باز کردن صفحهٔ تنظیمات هر مجوز |
| پاک‌سازی | `app/src/main/java/ir/ashkar/app/core/StorageCleaner.kt` | حافظه و کش هر برنامه |
| VPN محلی | `app/src/main/java/ir/ashkar/app/net/AshkarVpnService.kt` | DNS محلی، مسدودسازی ردیاب، فایروال برنامه‌ها |
| تنظیمات ذخیره‌شده | `app/src/main/java/ir/ashkar/app/core/Prefs.kt` | تم، فایروال، وضعیت راهنما، کش برنامه‌های مسدود |

## قابلیت‌های کلیدی

- تم روشن به‌صورت پیش‌فرض؛ گزینه‌های تیره و هماهنگ با گوشی در تنظیمات.
- راهنمای مجوز در اولین اجرا با توضیح کاربرد هر مجوز.
- اسکن سریع در پس‌زمینه با بارگذاری تنبل آیکون‌ها.
- اسکن و پاک‌سازی کش هر برنامه (با دسترسی همهٔ فایل‌ها/آمار استفاده).
- فایروال اینترنت هر برنامه با VPN محلی (بدون روت).
- کنترل برنامه‌ها با مدیر دستگاه: مجوز، اعلان، تعلیق، مخفی‌سازی، قفل حذف.
- به‌روزرسانی درجا با یک لمس؛ همهٔ نسخه‌ها با یک کلید امضا می‌شوند.
- APK یونیورسال برای همهٔ معماری‌ها.

## جدول بیلدها

| نسخه | تاریخ | اجرای ساخت | لینک دانلود | خلاصه |
| --- | --- | --- | --- | --- |
| v1.0.0 | 2026-12-31 | — | https://github.com/signalmajazi/Ashkar/releases/download/v1.0.0/app-debug.apk | نسخهٔ اولیه |
| v2.0.11 | 2027-01-01 | https://github.com/signalmajazi/Ashkar/actions/runs/53106569335 | https://github.com/signalmajazi/Ashkar/releases/download/v2.0.11/ashkar-universal-v2.0.11.apk | رفع خطای نام‌گذاری APK در مرحلهٔ بررسی امضا  |
| v2.0.12 | 2027-01-01 | https://github.com/signalmajazi/Ashkar/actions/runs/53108178038 | https://github.com/signalmajazi/Ashkar/releases/latest/download/ashkar.apk | لینک دانلود ثابت همیشه‌به‌روز: انتشار ashkar.apk در هر Release  |
| v2.0.14 | 2027-01-01 | https://github.com/signalmajazi/Ashkar/actions/runs/53117398779 | https://github.com/signalmajazi/Ashkar/releases/latest/download/ashkar.apk | اصلاح واگذاری وضعیت زمان قفل در MainActivity  |
| v2.0.16 | 2027-01-01 | https://github.com/signalmajazi/Ashkar/actions/runs/53122333975 | https://github.com/signalmajazi/Ashkar/releases/latest/download/ashkar.apk | رفع خطای کامپایل: ستتر پیام خودبست، انتقال resumeTick به ردیف کنترل مجوز  |
| v2.0.17 | 2027-01-01 | https://github.com/signalmajazi/Ashkar/actions/runs/53127032632 | https://github.com/signalmajazi/Ashkar/releases/latest/download/ashkar.apk | قفل مطمئن پس از پس‌زمینه و خاموش‌شدن صفحه، پنجرهٔ اثر انگشت خودکار با نگهبان بازگشت، اسکن بدافزار/باج‌افزار محلی با بررس |
| v2.0.18 | 2027-01-01 | https://github.com/signalmajazi/Ashkar/actions/runs/53160518966 | https://github.com/signalmajazi/Ashkar/releases/latest/download/ashkar.apk | v2.0.18: اسکنر قوی‌تر، حذف برنامه و APK، حریم خصوصی و تنظیمات بروز  |
| v2.0.20 | 2027-01-01 | https://github.com/signalmajazi/Ashkar/actions/runs/53164766011 | https://github.com/signalmajazi/Ashkar/releases/latest/download/ashkar.apk | رفع دو خطای کامپایل صفحهٔ اصلی و پاک‌ساز  |
| v2.0.21 | 2027-01-01 | https://github.com/signalmajazi/Ashkar/actions/runs/53170612561 | https://github.com/signalmajazi/Ashkar/releases/latest/download/ashkar.apk | رفع واقعی توقف پایشگر شبکه (اقدام START/STOP و خاموش‌کردن مستقیم سرویس و اعلان) و بستن کامل برنامه‌ها و آزادسازی رم با Shizuku (forceStopPackage/am force-stop با uid پوسته)  |
| v2.0.23 | 2027-01-01 | https://github.com/signalmajazi/Ashkar/actions/runs/53185506939 | https://github.com/signalmajazi/Ashkar/releases/latest/download/ashkar.apk | حذف Shizuku، میان‌برهای صرفاً تنظیماتی و قابلیت‌های تشخیصی حدسی  |
