<?php
/**
 * legal.php — صفحهٔ عمومی اطلاعات حقوقی
 *
 * متن‌ها از تنظیمات پنل (app_legal) خوانده می‌شوند و اگر خالی بودند،
 * متن پیش‌فرض همین فایل نمایش داده می‌شود. لینک‌های حریم خصوصی، شرایط
 * و امنیت که برای انتشار در بازار/مایکت لازم‌اند به همین صفحه می‌آیند.
 */
error_reporting(E_ALL);
ini_set('display_errors','0');

$LEGAL_FALLBACK = json_decode(<<<'JSON'
{"fa":{"privacy":"حریم خصوصی NetGozar\nآخرین بروزرسانی: آذر ۱۴۰۴\n\nNetGozar برای ارائهٔ سرویس فقط داده‌هایی را جمع می‌کند که در همین متن آمده است. هیچ داده‌ای فروخته نمی‌شود و محتوای ترافیک شما ثبت یا بررسی نمی‌شود.\n\n۱) چه اطلاعاتی جمع می‌کنیم\n• شناسهٔ ناشناس دستگاه (HWID): رشتهٔ هش‌شده از شناسهٔ نصب و مشخصات فنی دستگاه. فقط برای قفل اشتراک روی دستگاه‌های شما و جلوگیری از استفادهٔ هم‌زمان بیش از حد مجاز.\n• شناسهٔ نصب: یک شناسهٔ تصادفی برای شناخت نصب در پنل، ارسال اعلان و پشتیبانی.\n• شمارهٔ موبایل: فقط اگر خودتان آن را در خرید، بازیابی سریال یا تیکت وارد کنید.\n• سریال اشتراک و وضعیت آن: فعال یا منقضی، تاریخ انقضا و حجم باقی‌مانده.\n• حجم مصرفی آپلود و دانلود: فقط برای محاسبهٔ سهمیه. این عدد فقط وقتی ثبت می‌شود که از سرورهای اشتراک استفاده می‌کنید؛ سرورهایی که خودتان اضافه کرده‌اید حجم اشتراک را کم نمی‌کنند.\n• مشخصات فنی برای پشتیبانی: نسخهٔ برنامه، مدل دستگاه، نسخهٔ اندروید، معماری پردازنده، زبان، منطقهٔ زمانی و اندازهٔ صفحه.\n• تنظیمات اختیاری: وضعیت اتصال، کیل سوئیچ، حالت بازی و تعداد دفعات اجرای برنامه.\n• پیام‌های پشتیبانی و گزارش خطا: متن پیام شما و در گزارش خطا، نسخهٔ برنامه و آخرین لاگ فنی برنامه. این‌ها فقط وقتی ارسال می‌شوند که خودتان دکمهٔ ارسال را بزنید.\n• عکس رسید پرداخت: فقط اگر خرید انجام دهید و رسید بفرستید.\n\n۲) چه چیزی جمع نمی‌کنیم\n• محتوای ترافیک شما (سایت‌ها، پیام‌ها، فایل‌ها، ویدیوها) نه ذخیره می‌شود، نه خوانده می‌شود و نه به کسی نشان داده می‌شود.\n• تاریخچهٔ مرور، مخاطبین، پیامک، عکس‌ها و فایل‌های گوشی خوانده نمی‌شود.\n• پین، الگو، اثر انگشت و رمز عبور شما هیچ‌گاه به سرور فرستاده نمی‌شود.\n• فهرست برنامه‌های نصب‌شده فقط روی همان گوشی و فقط برای انتخاب برنامه‌هایی که باید از تونل عبور کنند استفاده می‌شود و به سرور ارسال نمی‌شود.\n• موقعیت مکانی (GPS) و میکروفون استفاده نمی‌شود.\n\n۳) چرا این داده‌ها را جمع می‌کنیم\n• ارائه و نگهداری سرویس و برقراری اتصال\n• احراز هویت اشتراک و محاسبهٔ دقیق حجم\n• پشتیبانی و پاسخ به تیکت‌ها\n• جلوگیری از سوءاستفاده، اشتراک‌گذاری غیرمجاز و تقلب\n• اطلاع‌رسانی دربارهٔ اعلان‌ها و نسخه‌های جدید\n\n۴) اشتراک‌گذاری داده\n• داده‌های شما فروخته، اجاره یا برای تبلیغات به شرکت دیگری داده نمی‌شود.\n• فقط در حد لازم با ارائه‌دهندهٔ سرور یا پنل، برای ساخت و مدیریت اشتراک شما.\n• در صورت الزام قانونی، فقط با مرجع صلاحیت‌دار و در حد همان الزام.\n\n۵) نگهداری و حذف\n• داده‌های اشتراک تا زمانی که اشتراک فعال است و حداکثر تا ۱۲ ماه پس از پایان آن نگه داشته می‌شود.\n• عکس رسید پس از بررسی سفارش و حداکثر تا ۹۰ روز نگه داشته می‌شود.\n• می‌توانید از پشتیبانی حذف داده‌هایتان را بخواهید. حذف حداکثر تا ۳۰ روز انجام می‌شود، مگر داده‌ای که قانون نگهداری آن را الزام کرده باشد.\n\n۶) امنیت داده\n• ارتباط برنامه با سرورها با HTTPS/TLS رمزنگاری می‌شود.\n• شناسهٔ دستگاه به‌صورت هش ذخیره می‌شود، نه متن خام.\n• دسترسی به داده‌ها محدود به مدیر سرویس است و با رمز و نشست امن انجام می‌شود.\n\n۷) کودکان\n• این سرویس برای افراد زیر ۱۳ سال طراحی نشده و اطلاعات آن‌ها را آگاهانه جمع نمی‌کنیم. اگر متوجه شویم چنین داده‌ای ثبت شده، آن را حذف می‌کنیم.\n\n۸) حقوق شما\n• اطلاع از داده‌هایی که نگه می‌داریم، اصلاح دادهٔ نادرست، حذف داده و مخالفت با پردازش، تا حدی که با ارائهٔ سرویس سازگار باشد.\n• برای هر کدام از این موارد از بخش «پشتیبانی» برنامه یا ربات بله پیام بدهید.\n\n۹) تغییرات این سیاست\n• نسخهٔ جدید در همین صفحه و داخل برنامه منتشر می‌شود. ادامهٔ استفاده از برنامه یعنی پذیرش نسخهٔ جدید.\n\n۱۰) تماس\n• ربات بله پشتیبانی یا بخش «پشتیبانی» داخل برنامه.","terms":"شرایط استفاده از NetGozar\nآخرین بروزرسانی: آذر ۱۴۰۴\n\nبا نصب یا استفاده از برنامه، این شرایط را می‌پذیرید. اگر با آن موافق نیستید، برنامه را نصب یا استفاده نکنید.\n\n۱) توضیح سرویس\nNetGozar یک نرم‌افزار دسترسی امن است که ترافیک دستگاه شما را از یک تونل رمزنگاری‌شده عبور می‌دهد. سرویس با سریال، لینک اشتراک یا کد QR سرور فعال می‌شود.\n\n۲) حساب و سریال\n• هر سریال فقط برای تعداد محدودی دستگاه است (پیش‌فرض ۳ دستگاه). سقف هر سریال در پنل قابل تغییر است.\n• مسئولیت نگهداری و محرمانه بودن سریال با شماست.\n• اگر دستگاهتان عوض شد، در ربات بله دستور /reset را بزنید تا جایگاه دستگاه آزاد شود.\n• اگر سریال را فراموش کردید، با شمارهٔ موبایلی که خرید کرده‌اید می‌توانید آن را در برنامه بازیابی کنید.\n\n۳) خرید، پرداخت و فعال‌سازی\n• پرداخت به‌صورت کارت‌به‌کارت انجام می‌شود و عکس رسید باید از داخل برنامه ارسال شود.\n• سفارش پس از بررسی و تأیید مدیر فعال می‌شود. تا پیش از تأیید، هیچ حجمی فعال نمی‌شود.\n• قیمت‌ها به تومان و در صفحهٔ خرید برنامه نمایش داده می‌شوند و ممکن است تغییر کنند. قیمت لحظهٔ ثبت سفارش ملاک است.\n• شمارهٔ موبایلی که وارد می‌کنید باید واقعی و در اختیار خودتان باشد؛ برای بازیابی و پشتیبانی از همان استفاده می‌شود.\n\n۴) بازگشت وجه\n• خرید پس از فعال‌سازی قابل بازگشت نیست.\n• اگر سرویس به دلیل نقص فنی از سمت ما کار نکند و مشکل در مدت معقول حل نشود، می‌توانید درخواست بازگشت وجه بدهید.\n• حجم مصرف‌شده در هیچ حالتی قابل بازگشت نیست.\n\n۵) استفادهٔ مجاز و موارد ممنوع\nاستفاده فقط برای دسترسی شخصی و قانونی مجاز است. موارد زیر ممنوع است و باعث قطع دسترسی بدون بازگشت وجه می‌شود:\n• فروش مجدد، توزیع یا اشتراک‌گذاری عمومی سریال و لینک اشتراک\n• استفادهٔ تجاری بدون اجازهٔ کتبی\n• حمله، اسکن پورت، ارسال هرزنامه، توزیع بدافزار یا هر فعالیت مخرب\n• نقض حقوق اشخاص ثالث، نقض حق نشر یا محتوای غیرقانونی\n• تلاش برای دور زدن محدودیت حجم، دستگاه یا سرعت\n\n۶) محدودیت‌های سرویس\n• سرعت، حجم و تعداد دستگاه طبق پلنی است که خریده‌اید.\n• برای حفظ پایداری سرویس، ممکن است سرورها تغییر کنند یا موقتاً محدود شوند.\n• سرعت واقعی به شبکهٔ اپراتور، فاصلهٔ جغرافیایی و شرایط کشور بستگی دارد و عدد ثابتی تضمین نمی‌شود.\n\n۷) در دسترس بودن سرویس\n• سرویس «همان‌گونه که هست» ارائه می‌شود.\n• قطعی شبکهٔ اپراتور، محدودیت‌های کشور، قطعی برق یا خرابی سرور ممکن است پیش بیاید. تلاش می‌کنیم مشکل را در سریع‌ترین زمان حل کنیم، اما در دسترس بودن ۱۰۰٪ تضمین نمی‌شود.\n\n۸) تعلیق و پایان سرویس\n• در صورت تخلف از این شرایط، دسترسی شما بدون بازگشت وجه قطع می‌شود.\n• می‌توانید در هر زمان استفاده را متوقف کنید؛ توقف استفاده به معنی بازگشت وجه نیست.\n\n۹) مالکیت فکری\n• نرم‌افزار، نام و نشان NetGozar متعلق به ارائه‌دهندهٔ سرویس است. استفاده از آن فقط در چارچوب همین شرایط مجاز است.\n\n۱۰) محدودیت مسئولیت\n• مسئولیت ما در هر حالت حداکثر تا مبلغی است که برای دورهٔ جاری پرداخت کرده‌اید.\n• مسئولیت استفادهٔ غیرقانونی یا نقض این شرایط با خود شماست.\n\n۱۱) تغییر شرایط\n• این شرایط ممکن است بروزرسانی شود. نسخهٔ جدید در همین صفحه و داخل برنامه منتشر می‌شود و ادامهٔ استفاده یعنی پذیرش آن.\n\n۱۲) تماس\n• برای هر پرسش دربارهٔ این شرایط، از بخش «پشتیبانی» برنامه یا ربات بله پیام بدهید.","security":"امنیت NetGozar\n\n۱) رمزنگاری اتصال\n• اتصال با پروتکل‌های VLESS، VMess، Trojan و Shadowsocks و با لایهٔ امن TLS یا Reality برقرار می‌شود.\n• ارتباط برنامه با سرورهای سایت با HTTPS انجام می‌شود.\n\n۲) کلیدها و هویت\n• برای هر دستگاه کلید و شناسهٔ جداگانه ساخته می‌شود.\n• رمز عبور یا کلید خصوصی شما روی سرور به‌صورت قابل خواندن نگه داشته نمی‌شود.\n\n۳) جلوگیری از نشتی\n• سوکت‌های هستهٔ اتصال از خود تونل محافظت می‌شوند تا ترافیک برنامه به بیرون تونل نشت نکند.\n• کیل سوئیچ اختیاری است: اگر اتصال قطع شود، می‌توانید عبور ترافیک را متوقف کنید تا بدون محافظت به اینترنت نروید.\n• در حالت هوشمند، سایت‌های ایرانی مستقیم و بقیه از تونل عبور می‌کنند؛ می‌توانید همه را از تونل بفرستید.\n\n۴) قفل برنامه\n• قفل با پین چهاررقمی یا الگوی ۹نقطه‌ای، به‌همراه اثر انگشت.\n• پین و الگو با الگوریتم PBKDF2 و نمک تصادفی ذخیره می‌شوند؛ متن خام رمز هیچ‌جا نگه داشته نمی‌شود.\n• بعد از چند تلاش اشتباه، ورود برای مدتی قفل می‌شود تا حدس زدن رمز ممکن نباشد.\n• با رفتن برنامه به پس‌زمینه دوباره قفل می‌شود و از عکس‌برداری از صفحه جلوگیری می‌شود.\n• اثر انگشت توسط سیستم اندروید بررسی می‌شود و تصویر آن در اختیار برنامه قرار نمی‌گیرد.\n\n۵) دسترسی‌ها\n• مجوز VPN فقط برای عبور ترافیک دستگاه استفاده می‌شود.\n• دوربین فقط برای اسکن کد QR سرور یا لینک اشتراک استفاده می‌شود و عکسی ذخیره یا ارسال نمی‌کند.\n• فهرست برنامه‌ها فقط روی گوشی و فقط برای انتخاب برنامه‌های تونل استفاده می‌شود.\n• برنامه به مخاطبین، پیامک، موقعیت مکانی و میکروفون دسترسی ندارد.\n\n۶) لاگ‌ها و گزارش خطا\n• گزارش‌های داخلی برنامه فقط روی همان گوشی ذخیره می‌شوند.\n• گزارش خطا فقط با فشردن دکمهٔ شما و شامل نسخهٔ برنامه و آخرین لاگ‌های فنی ارسال می‌شود؛ محتوای ترافیک در آن نیست.\n\n۷) بروزرسانی\n• نسخهٔ جدید را فقط از منبع رسمی (سایت NetGozar یا فروشگاه‌های معتبر) دریافت کنید.\n• برنامه لینک بروزرسانی را از سرور رسمی می‌خواند.\n\n۸) گزارش آسیب‌پذیری\n• اگر مشکل امنیتی پیدا کردید، از بخش پشتیبانی به ما اطلاع دهید و پیش از رفع آن، از آن سوءاستفاده نکنید.","about":"دربارهٔ NetGozar\n\nNetGozar یک برنامهٔ دسترسی امن برای کاربران ایرانی است. با یک سریال، لینک اشتراک یا کد QR سرور وصل می‌شوید و همهٔ ترافیک دستگاه از یک تونل رمزنگاری‌شده عبور می‌کند.\n\nچه چیزی به شما می‌دهد\n• اتصال سریع با VLESS، VMess، Trojan و Shadowsocks\n• هدیهٔ ۱ گیگابایتی برای هر نصب تازه، بدون نیاز به خرید\n• مسیریابی هوشمند: سایت‌های ایرانی مستقیم، بقیه از تونل\n• «سایت‌های من»: هر سایتی که باز نمی‌شود را اضافه کنید تا از تونل عبور کند\n• فهرست سایت‌های تحریمی با تست باز یا بسته بودن\n• DNS اختصاصی با انتخاب بهترین سرور به‌صورت خودکار\n• حالت بازی برای پینگ پایین‌تر\n• انتخاب برنامه‌ها: فقط برنامه‌های دلخواه از تونل عبور کنند\n• تست پینگ، جیتر و پکت‌لاس سرورها و DNS\n• تست سرعت و کارت پایداری اینترنت\n• رادار شبکه، بررسی دامنه، دانلود امن و تحریم‌شکن کلادفلر\n• قفل برنامه با پین، الگو و اثر انگشت\n• خرید و تمدید از داخل برنامه، بازیابی سریال با شمارهٔ موبایل\n• پشتیبانی و تیکت از داخل برنامه\n\nچرا NetGozar\n• بدون تبلیغ و بدون فروش داده\n• محتوای ترافیک شما ثبت نمی‌شود\n• پشتیبانی فارسی، از طریق برنامه و ربات بله\n• بروزرسانی نسخه از داخل برنامه\n\nپشتیبانی\n• بخش «پشتیبانی» در برنامه یا ربات بله. برای پاسخ سریع‌تر، سریال و نسخهٔ برنامه را بنویسید."},"en":{"privacy":"NetGozar Privacy Policy\nLast updated: December 2026\n\nNetGozar collects only the data described here. We never sell your data, and the content of your traffic is never logged or inspected.\n\n1) What we collect\n• Anonymous device ID (HWID): a hashed string built from the install ID and device details. Used only to bind your subscription to your devices and to prevent simultaneous use beyond your limit.\n• Install ID: a random identifier used to recognise this installation for the panel, notifications and support.\n• Mobile number: only if you enter it yourself when buying, recovering a serial, or opening a ticket.\n• Subscription serial and its status: active or expired, expiry date and remaining traffic.\n• Upload and download totals: used only to calculate your quota. This is recorded only while you use subscription servers; servers you added yourself do not use your subscription quota.\n• Technical details for support: app version, device model, Android version, CPU architecture, language, time zone and screen size.\n• Optional settings: connection state, kill switch, game mode and launch count.\n• Support messages and error reports: your message text and, for error reports, the app version and recent technical logs. These are sent only when you press the send button yourself.\n• Payment receipt photo: only if you make a purchase and upload a receipt.\n\n2) What we never collect\n• The content of your traffic (websites, messages, files, videos) is never stored, read or shown to anyone.\n• Browsing history, contacts, SMS, photos and files on your phone are not accessed.\n• Your PIN, pattern, fingerprint and password are never sent to any server.\n• The list of installed apps is used only on your phone, only to choose which apps should use the tunnel, and is never uploaded.\n• Location (GPS) and microphone are not used.\n\n3) Why we collect it\n• To provide and maintain the service and keep the connection running\n• To authenticate your subscription and calculate traffic accurately\n• To provide support and answer tickets\n• To prevent abuse, unauthorised sharing and fraud\n• To inform you about notices and new versions\n\n4) Data sharing\n• Your data is never sold, rented or shared with advertisers.\n• Only as much as needed with the server or panel provider that creates and manages your subscription.\n• If legally required, only with the competent authority and only to the extent required.\n\n5) Retention and deletion\n• Subscription data is kept while the subscription is active and for up to 12 months after it ends.\n• Receipt photos are kept after the order is reviewed for up to 90 days.\n• You can ask support to delete your data. Deletion is completed within 30 days, except for data we are legally required to keep.\n\n6) Data security\n• All communication between the app and our servers is encrypted with HTTPS/TLS.\n• The device ID is stored as a hash, not as raw text.\n• Access to data is limited to the service administrator and protected by a password and a secure session.\n\n7) Children\n• This service is not intended for children under 13 and we do not knowingly collect their data. If we learn that such data was stored, we delete it.\n\n8) Your rights\n• To know what data we hold, to correct inaccurate data, to delete data, and to object to processing, as far as this is compatible with providing the service.\n• For any of these, message us from the in-app Support section or the Bale bot.\n\n9) Changes to this policy\n• A new version is published on this page and inside the app. Continuing to use the app means you accept the new version.\n\n10) Contact\n• The Bale support bot or the Support section inside the app.","terms":"NetGozar Terms of Use\nLast updated: December 2026\n\nBy installing or using the app you accept these terms. If you do not agree, please do not install or use the app.\n\n1) The service\nNetGozar is a secure access app that routes your device traffic through an encrypted tunnel. It is activated with a serial, a subscription link or a server QR code.\n\n2) Account and serial\n• Each serial is valid for a limited number of devices (3 by default). The limit can be changed by the service administrator.\n• You are responsible for keeping your serial confidential.\n• If you change devices, send /reset to the Bale bot to free a device slot.\n• If you forget your serial, you can recover it in the app using the mobile number you purchased with.\n\n3) Purchase, payment and activation\n• Payment is by card-to-card transfer and the receipt photo must be sent from inside the app.\n• An order is activated after the administrator reviews and approves it. Nothing is activated before approval.\n• Prices are shown in Toman on the in-app purchase page and may change. The price at the moment of ordering applies.\n• The mobile number you enter must be real and belong to you; it is used for recovery and support.\n\n4) Refunds\n• Purchases are non-refundable once activated.\n• If the service does not work because of a technical fault on our side and the problem is not resolved within a reasonable time, you may request a refund.\n• Traffic already consumed is never refundable.\n\n5) Acceptable use and prohibited conduct\nThe service is for personal and lawful access only. The following are prohibited and lead to termination without refund:\n• Reselling, redistributing or publicly sharing the serial or subscription link\n• Commercial use without written permission\n• Attacks, port scanning, spam, malware distribution or any destructive activity\n• Infringing third-party rights, copyright infringement or illegal content\n• Attempting to bypass traffic, device or speed limits\n\n6) Service limits\n• Speed, traffic and device count follow the plan you purchased.\n• Servers may change or be temporarily limited to keep the service stable.\n• Actual speed depends on your carrier network, distance and country conditions; no fixed number is guaranteed.\n\n7) Availability\n• The service is provided \"as is\".\n• Carrier outages, country-level restrictions, power cuts or server failures may happen. We try to resolve them as quickly as possible, but 100% availability is not guaranteed.\n\n8) Suspension and termination\n• If you violate these terms, your access is terminated without refund.\n• You may stop using the service at any time; stopping does not entitle you to a refund.\n\n9) Intellectual property\n• The NetGozar software, name and logo belong to the service provider. Use is permitted only within these terms.\n\n10) Limitation of liability\n• Our liability is in any case limited to the amount you paid for the current period.\n• You are responsible for any unlawful use or breach of these terms.\n\n11) Changes\n• These terms may be updated. The new version is published on this page and inside the app, and continued use means acceptance.\n\n12) Contact\n• For any question about these terms, message us from the in-app Support section or the Bale bot.","security":"NetGozar Security\n\n1) Encryption\n• Connections use VLESS, VMess, Trojan or Shadowsocks with TLS or Reality.\n• Communication between the app and our website servers uses HTTPS.\n\n2) Keys and identity\n• Each device gets its own key and identifier.\n• Your password or private key is never stored on the server in readable form.\n\n3) Leak prevention\n• Core sockets are protected against the tunnel so app traffic cannot leak outside it.\n• An optional kill switch stops traffic if the connection drops, so you do not go online unprotected.\n• In smart mode, Iranian sites go direct and everything else uses the tunnel; you can also send everything through the tunnel.\n\n4) App lock\n• Lock with a 4-digit PIN or a 9-dot pattern, plus fingerprint.\n• PIN and pattern are stored with PBKDF2 and a random salt; the raw secret is never stored.\n• After several wrong attempts, unlocking is blocked for a while so the code cannot be guessed.\n• The app re-locks when it goes to the background and blocks screenshots.\n• Fingerprint is verified by Android itself; the app never receives your fingerprint image.\n\n5) Permissions\n• The VPN permission is used only to route device traffic.\n• The camera is used only to scan a server QR code or subscription link and never stores or uploads a photo.\n• The installed-apps list is used only on your phone, only to choose which apps use the tunnel.\n• The app has no access to contacts, SMS, location or microphone.\n\n6) Logs and error reports\n• In-app logs are stored only on this phone.\n• An error report is sent only when you press the button, and contains the app version and recent technical logs; it never contains traffic content.\n\n7) Updates\n• Get new versions only from the official source (the NetGozar website or trusted stores).\n• The app reads the update link from the official server.\n\n8) Reporting vulnerabilities\n• If you find a security issue, tell us through the Support section and do not exploit it before it is fixed.","about":"About NetGozar\n\nNetGozar is a secure access app built for users in Iran. Connect with a serial, a subscription link or a server QR code and all device traffic goes through an encrypted tunnel.\n\nWhat you get\n• Fast connections with VLESS, VMess, Trojan and Shadowsocks\n• A 1 GB gift for every fresh install, no purchase needed\n• Smart routing: Iranian sites direct, everything else through the tunnel\n• \"My sites\": add any site that does not open so it goes through the tunnel\n• A blocked-sites list with open/blocked checks\n• Custom DNS with automatic selection of the fastest server\n• Game mode for lower ping\n• Per-app tunnelling: only the apps you choose use the tunnel\n• Ping, jitter and packet-loss tests for servers and DNS\n• Speed test and a connection-stability score\n• Network radar, domain check, safe download and Cloudflare worker proxy\n• App lock with PIN, pattern and fingerprint\n• In-app purchase and renewal, serial recovery by mobile number\n• In-app support and tickets\n\nWhy NetGozar\n• No ads and no selling of your data\n• The content of your traffic is never logged\n• Persian support through the app and the Bale bot\n• Version updates from inside the app\n\nSupport\n• The Support section in the app or the Bale bot. Include your serial and app version for a faster answer."}}
JSON, true);

$legal = array();
$root = __DIR__;
foreach (array($root.'/netgozar-api', $root.'/api', $root) as $base) {
    if (is_file($base.'/config.php')) { try { require_once $base.'/config.php'; } catch (Throwable $e) {} break; }
}
if (function_exists('getDb')) {
    try {
        $st = getDb()->prepare('SELECT value FROM ng_settings WHERE key_name = ? LIMIT 1');
        $st->execute(array('app_legal'));
        $raw = (string)$st->fetchColumn();
        $j = json_decode($raw, true);
        if (is_array($j)) $legal = $j;
    } catch (Throwable $e) {}
}
function lg_pick($legal, $fallback, $key, $lang) {
    if (!empty($legal[$key]) && is_array($legal[$key]) && !empty($legal[$key][$lang])) return (string)$legal[$key][$lang];
    if (!empty($fallback[$lang][$key])) return (string)$fallback[$lang][$key];
    return '';
}
$sections = array(
    'privacy'  => array('حریم خصوصی', 'Privacy policy'),
    'terms'    => array('شرایط استفاده', 'Terms of use'),
    'security' => array('امنیت', 'Security'),
    'about'    => array('دربارهٔ ما', 'About us'),
);
$body = array();
foreach ($sections as $k => $labels) {
    $body[$k] = array(
        'fa' => lg_pick($legal, $LEGAL_FALLBACK, $k, 'fa'),
        'en' => lg_pick($legal, $LEGAL_FALLBACK, $k, 'en'),
        'faT' => $labels[0],
        'enT' => $labels[1],
    );
}
$active = isset($_GET['s']) && isset($body[$_GET['s']]) ? (string)$_GET['s'] : 'privacy';
if (isset($_GET['s']) && $_GET['s'] === 'terms') $active = 'terms';
header('Content-Type: text/html; charset=utf-8');
header('Cache-Control: public, max-age=600');
?>
<!DOCTYPE html>
<html lang="fa" dir="rtl">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="color-scheme" content="dark">
<meta name="theme-color" content="#04080f">
<title>اطلاعات حقوقی — NetGozar</title>
<meta name="description" content="حریم خصوصی، شرایط استفاده و امنیت NetGozar — متن کامل فارسی و انگلیسی برای کاربران و فروشگاه‌های اپلیکیشن.">
<meta name="robots" content="index,follow">
<style>
:root{--bg:#04080f;--sf:#0b1728;--sf2:#102338;--ln:rgba(120,180,225,.14);--ln2:rgba(120,180,225,.28);--tx:#eaf4ff;--mu:#93aec8;--fa:#5f7c98;--te:#2dd4bf;--cy:#22d3ee;--ac:#a3e635;--r:16px}
*{box-sizing:border-box}
html,body{margin:0;padding:0;background:var(--bg);color:var(--tx);font-family:"Vazirmatn","Segoe UI",Tahoma,system-ui,sans-serif;font-size:15px;line-height:1.95;-webkit-text-size-adjust:100%}
a{color:var(--cy);text-decoration:none}
.wrap{width:min(900px,100% - 28px);margin:0 auto;padding:18px 0 48px}
.top{display:flex;align-items:center;gap:10px;padding:14px 0 16px;border-bottom:1px solid var(--ln);flex-wrap:wrap}
.logo{display:flex;align-items:center;gap:9px;color:var(--tx);font-weight:900;font-size:16px}
.logo i{width:36px;height:36px;border-radius:12px;display:grid;place-items:center;font-style:normal;color:#041820;background:linear-gradient(140deg,var(--te),var(--cy))}
.top .sp{flex:1}
.top a.btn{display:inline-flex;align-items:center;gap:6px;padding:9px 13px;border-radius:11px;font-size:12.5px;font-weight:800;color:var(--tx);border:1px solid var(--ln2);background:rgba(120,180,225,.06)}
h1{font-size:clamp(20px,4.4vw,27px);margin:20px 0 4px;font-weight:900}
.sub{color:var(--mu);font-size:12.5px;margin:0 0 16px}
.tabs{display:flex;gap:6px;overflow-x:auto;padding:5px;border:1px solid var(--ln2);border-radius:13px;background:rgba(4,8,15,.6);margin-bottom:16px}
.tabs a{padding:9px 14px;border-radius:9px;font-size:12.5px;font-weight:800;color:var(--mu);white-space:nowrap;min-height:40px;display:inline-flex;align-items:center}
.tabs a.on{color:#041820;background:linear-gradient(135deg,var(--te),var(--cy))}
.card{border:1px solid var(--ln);border-radius:var(--r);background:linear-gradient(168deg,var(--sf),rgba(11,23,40,.7));padding:20px}
.doc{white-space:pre-wrap;font-size:14px;line-height:2.05;color:#dbe9f7}
.doc h2{font-size:18px;margin:0 0 10px}
.lang{display:inline-flex;gap:4px;padding:4px;border:1px solid var(--ln2);border-radius:10px;margin-bottom:14px;background:rgba(4,8,15,.5)}
.lang button{padding:7px 13px;border:0;border-radius:8px;background:none;color:var(--mu);font:inherit;font-size:12px;font-weight:800;cursor:pointer;min-height:36px}
.lang button.on{background:rgba(45,212,191,.18);color:var(--te)}
.foot{margin-top:20px;padding-top:14px;border-top:1px solid var(--ln);display:flex;gap:10px;flex-wrap:wrap;font-size:12px;color:var(--fa)}
@media(max-width:520px){.card{padding:15px}.doc{font-size:13.5px}.top a.btn{padding:8px 10px;font-size:11.5px}}
</style>
</head>
<body>
<div class="wrap">
  <div class="top">
    <a class="logo" href="/"><i>NG</i><span>NetGozar</span></a>
    <span class="sp"></span>
    <a class="btn" href="/">بازگشت به سایت</a>
    <a class="btn" href="/#support">پشتیبانی</a>
  </div>
  <h1>اطلاعات حقوقی</h1>
  <p class="sub">حریم خصوصی، شرایط استفاده و امنیت برنامه — برای بازار، مایکت و گوگل‌پلی هم قابل استفاده است.</p>
  <nav class="tabs">
    <?php foreach ($body as $k => $v): ?>
      <a href="?s=<?php echo urlencode($k); ?>" class="<?php echo $k === $active ? 'on' : ''; ?>"><?php echo htmlspecialchars($v['faT'], ENT_QUOTES, 'UTF-8'); ?></a>
    <?php endforeach; ?>
  </nav>
  <div class="lang">
    <button type="button" data-l="fa" class="on">فارسی</button>
    <button type="button" data-l="en">English</button>
  </div>
  <?php foreach ($body as $k => $v): ?>
  <article class="card" data-sec="<?php echo htmlspecialchars($k, ENT_QUOTES, 'UTF-8'); ?>" <?php echo $k === $active ? '' : 'hidden'; ?>>
    <h2><?php echo htmlspecialchars($v['faT'], ENT_QUOTES, 'UTF-8'); ?></h2>
    <div class="doc" data-fa="<?php echo htmlspecialchars($v['fa'], ENT_QUOTES, 'UTF-8'); ?>" data-en="<?php echo htmlspecialchars($v['en'], ENT_QUOTES, 'UTF-8'); ?>" dir="rtl"><?php echo htmlspecialchars($v['fa'], ENT_QUOTES, 'UTF-8'); ?></div>
  </article>
  <?php endforeach; ?>
  <div class="foot">
    <span>آخرین بروزرسانی متن‌ها از پنل مدیریت انجام می‌شود.</span>
  </div>
</div>
<script>
(function(){
  var lang="fa";
  function paint(){
    document.querySelectorAll("[data-sec] .doc").forEach(function(el){
      var t=el.getAttribute(lang==="en"?"data-en":"data-fa")||"";
      el.textContent=t;
      el.setAttribute("dir",lang==="en"?"ltr":"rtl");
      el.style.textAlign=lang==="en"?"left":"right";
    });
    document.querySelectorAll(".lang button").forEach(function(b){b.classList.toggle("on",b.getAttribute("data-l")===lang)});
    document.documentElement.setAttribute("lang",lang);
    document.documentElement.setAttribute("dir",lang==="en"?"ltr":"rtl");
  }
  document.querySelector(".lang").addEventListener("click",function(e){
    var b=e.target.closest("[data-l]");if(!b)return;lang=b.getAttribute("data-l");paint();
  });
})();
</script>
</body>
</html>
