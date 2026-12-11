# ساخت و نصب

## Android Studio

1. JDK 17 و Android SDK Platform 36 را نصب کن.
2. پوشه ریشه PortfoMan را در Android Studio باز کن.
3. اجازه بده Gradle Sync و دریافت کتابخانه‌ها کامل شود.
4. Build → Build APK(s) را اجرا کن.
5. فایل خروجی `app/build/outputs/apk/debug/app-debug.apk` را روی گوشی نصب کن.

## ساخت APK با GitHub Actions

با push کردن پروژه به شاخه `main` یا `master`، workflow موجود در `.github/workflows/android.yml` فایل APK دیباگ را می‌سازد و به‌عنوان Artifact ذخیره می‌کند. همچنین می‌توانی از تب Actions گزینه Run workflow را اجرا کنی.

## نصب روی گوشی

فایل APK را به گوشی منتقل و نصب از منبع موردنظر را در Android فعال کن. برای دریافت خودکار SMS، مجوزهای دریافت و خواندن پیامک را از داخل تنظیمات PortfoMan تأیید کن.

نسخه Debug برای تست است. برای توزیع پایدار، APK باید با کلید release شخصی امضا شود.
