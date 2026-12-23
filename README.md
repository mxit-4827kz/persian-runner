# دونده پارسی (Persian Runner)

بازی اندرویدی «دونده سه‌خطی» با تم هخامنشی/ایرانی، نوشته‌شده با جاوای خالص و Android SDK (بدون AndroidX و بدون کتابخانه خارجی) برای اجرای روان با **60 FPS** روی گوشی‌های ضعیف و متوسط.

## ویژگی‌های کلیدی
- **پالت هخامنشی**: طلایی (`#D4AF37`)، فیروزه‌ای (`#2E8B8B`)، آجری (`#8B4513`)، لاجوردی (`#1B3A6B`) و شیری (`#F5E6C8`).
- **گرافیک سبک و بهینه**: پس‌زمینه چندلایه با ستون‌های تخت‌جمشید، نقوش فروهر، گل ۱۲پر و درخت زندگی، سکه دریک با درخشش کش‌شده و سرباز جاویدان با انیمیشن دو فریم.
- **مکانیک کامل**: حرکت سه‌خطی، پرش، سرخوردن، تضمین حداقل یک مسیر امن در هر موج، امتیازدهی بر اساس مسافت + سکه دریک و ذخیره بهترین امتیاز با `SharedPreferences.apply()`.
- **عملکرد بدون لگ**: حلقه `Choreographer.FrameCallback` با `deltaTime` محدودشده به `0.05s`، Object Pooling برای موانع و سکه‌ها و صفر تخصیص حافظه (`new`) در حلقه رندر.

---

## ۱. ساخت مخزن GitHub و ارسال کد (Push)

```bash
cd persian-runner
git init
git branch -M main
git add .
git commit -m "Initial commit: Persian Runner Android game"
gh repo create persian-runner --public --source=. --remote=origin --push
```

> **نکته درباره Gradle Wrapper (`gradlew`)**:  
> ورک‌فلو GitHub Actions از `gradle/actions/setup-gradle@v3` با نسخه `8.7` استفاده می‌کند و مستقیماً `gradle assembleDebug` را اجرا می‌کند، بنابراین برای بیلد در GitHub Actions نیازی به `gradlew` نیست. اگر می‌خواهید فایل‌های wrapper را هم در مخزن داشته باشید، در Termux یا سیستم خود اجرا کنید:
> ```bash
> gradle wrapper --gradle-version 8.7
> ```

---

## ۲. اجرای Workflow در تب Actions
1. وارد مخزن خود در GitHub شوید.
2. به تب **Actions** بروید.
3. ورک‌فلو **Build Debug APK** پس از هر `push` روی شاخه `main` به‌طور خودکار اجرا می‌شود؛ همچنین می‌توانید با دکمه **Run workflow** آن را دستی اجرا کنید.

---

## ۳. دانلود APK از Artifacts
1. پس از سبز شدن (موفقیت) اجرای ورک‌فلو، روی آن کلیک کنید.
2. در بخش **Artifacts**، فایل **`app-debug`** را دانلود و از حالت فشرده خارج کنید تا `app-debug.apk` در دسترس باشد.

---

## ۴. دستورات Termux برای کلون و دریافت APK

```bash
pkg update && pkg upgrade -y
pkg install git gh -y
gh auth login
git clone https://github.com/<USERNAME>/persian-runner.git
cd persian-runner
gh run list
gh run download <RUN_ID> -n app-debug
```

---

## ۵. چرا بیلد با GitHub Actions پیشنهاد می‌شود؟
بیلد مستقیم پروژه اندروید داخل Termux نیازمند نصب کامل **Android SDK**، **Build-Tools** و نسخه سازگار **`aapt2`** با معماری ARM64 دستگاه است که در بسیاری از گوشی‌ها با خطای سازگاری باینری یا کمبود رم مواجه می‌شود. استفاده از **GitHub Actions** روی سرورهای لینوکسی x86_64 سریع، رایگان و بدون دردسر است.

---

## ۶. عیب‌یابی (Troubleshooting)
- **خطای `gh: command not found`**: با `pkg install gh -y` نصب کنید.
- **خطای دسترسی به حافظه در Termux**: دستور `termux-setup-storage` را یک‌بار اجرا کنید و دسترسی حافظه را تأیید کنید.
- **خطای احراز هویت در `gh`**: دوباره `gh auth login` را بزنید و گزینه `HTTPS` و ورود از طریق مرورگر را انتخاب کنید.
- **خطای نصب APK روی گوشی**: در تنظیمات اندروید، گزینه **Install unknown apps** را برای فایل‌منیجر یا Termux فعال کنید.
- **عدم اجرای خودکار ورک‌فلو**: مطمئن شوید فایل `.github/workflows/build-apk.yml` روی شاخه `main` یا `master` پوش شده و در تنظیمات مخزن، GitHub Actions فعال است.
