# راهنمای کامل اجرا و دریافت APK در Termux

این راهنما مراحل دقیق کار با پروژه **دونده پارسی** در محیط Termux اندروید را توضیح می‌دهد.

## ۱. فعال‌سازی دسترسی حافظه و نصب ابزارها

```bash
termux-setup-storage
pkg update && pkg upgrade -y
pkg install git gh unzip -y
```

## ۲. ورود به حساب GitHub

```bash
gh auth login
```
در مراحل پرسش و پاسخ:
- **GitHub.com** را انتخاب کنید.
- پروتکل **HTTPS** را برگزینید.
- ورود از طریق مرورگر (**Login with a web browser**) را انتخاب کرده و کد نمایش‌داده‌شده را در مرورگر وارد کنید.

## ۳. کلون کردن پروژه

```bash
git clone https://github.com/<USERNAME>/persian-runner.git
cd persian-runner
```

## ۴. اجرای دستی ورک‌فلو بیلد APK

```bash
gh workflow run build-apk.yml
```

## ۵. مشاهده زنده وضعیت بیلد

```bash
gh run watch
```
یا مشاهده لیست آخرین اجراها برای برداشتن `RUN_ID`:

```bash
gh run list
```

## ۶. دانلود فایل APK ساخته‌شده

پس از اتمام موفق بیلد، آرتیفکت `app-debug` را دانلود کنید:

```bash
gh run download <RUN_ID> -n app-debug
```

## ۷. انتقال APK به پوشه Downloads گوشی

```bash
cp app-debug.apk ~/storage/downloads/persian-runner-debug.apk
```

## ۸. نصب APK (اختیاری)

می‌توانید فایل `persian-runner-debug.apk` را از طریق فایل‌منیجر گوشی در پوشه **Downloads** باز و نصب کنید، یا در صورت نصب بودن `termux-api` و تنظیم دسترسی، با دستور زیر باز کنید:

```bash
termux-open ~/storage/downloads/persian-runner-debug.apk
```
