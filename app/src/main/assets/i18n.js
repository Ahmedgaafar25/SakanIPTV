"use strict";
(function () {
  const dictionary = {
    الرئيسية: "Home",
    "البث المباشر": "Live TV",
    الأفلام: "Movies",
    المسلسلات: "Series",
    المفضلة: "Favorites",
    حساباتي: "My accounts",
    الإعدادات: "Settings",
    "مرحبًا بك": "Welcome",
    "عالمك.. على شاشتك": "Your world, on your screen",
    "غير متصل": "Offline",
    متصل: "Connected",
    "القائمة الرئيسية": "Main navigation",
    "الصفحة الرئيسية": "Home",
    البحث: "Search",
    إغلاق: "Close",
    "ابحث عن قناة أو فيلم...": "Search channels or movies...",
    "تنقّل بالريموت أو اللمس": "Navigate with your remote or touch",
    "اضغط مطوّلًا لإضافة المحتوى إلى المفضلة": "Long-press to add to favorites",
    "جارٍ الاتصال…": "Connecting…",
    "عالم من الترفيه": "A world of entertainment",
    "متعة المشاهدة تبدأ هنا": "Your entertainment starts here",
    "تابع قنواتك المفضلة واستمتع بالأفلام والمسلسلات.":
      "Watch your favorite channels, movies and series.",
    "كل محتواك، في مكان واحد.": "All your content, in one place.",
    "شاهد الآن": "Watch now",
    "تصفّح المكتبة": "Browse library",
    "إضافة حسابك": "Add your account",
    "Xtream Codes أو MAC Portal": "Xtream Codes or MAC Portal",
    "القنوات المفضلة": "Favorite channels",
    "قنوات البث المباشر": "Live channels",
    "مكتبة الأفلام": "Movie library",
    "عالم المسلسلات": "Series library",
    "عرض الكل": "View all",
    "سجّل حسابك لعرض قنواتك": "Connect your account to view channels",
    "سجّل حسابك لعرض مكتبتك": "Connect your account to view your library",
    "جارٍ تحميل القنوات…": "Loading channels…",
    "جارٍ تحميل المكتبة…": "Loading library…",
    "لا يوجد محتوى متاح في هذا القسم": "No content available in this section",
    "إعادة المحاولة": "Try again",
    مباشر: "Live TV",
    "إزالة من المفضلة": "Remove from favorites",
    "إضافة إلى المفضلة": "Add to favorites",
    "ابحث بالاسم...": "Search by name...",
    تحديث: "Refresh",
    "كل التصنيفات": "All categories",
    "مكتبتك في انتظارك": "Your library is waiting",
    "أضف بيانات اشتراكك لتظهر القنوات والأفلام هنا.":
      "Add your subscription to see your channels and movies here.",
    "تعذر تحميل المكتبة": "Could not load library",
    "لم تضف مفضلة بعد": "No favorites yet",
    "لا توجد نتائج": "No results",
    "اضغط مطوّلًا على قناة أو فيلم لإضافته هنا.":
      "Long-press a channel or movie to add it here.",
    "جرّب اسمًا أو تصنيفًا آخر.": "Try another name or category.",
    "عرض المزيد": "Load more",
    عنصر: "items",
    حلقة: "Episode",
    رجوع: "Back",
    "جارٍ تحميل المحتوى…": "Loading content…",
    "من مكتبتك": "From your library",
    "جاهز للمشاهدة من اشتراكك.": "Ready to watch with your subscription.",
    "في المفضلة": "In favorites",
    "كل اشتراكاتك في مكان واحد": "All your subscriptions in one place",
    "اختر حسابًا أو أضف اشتراكك باستخدام Xtream أو بوابة MAC.":
      "Choose an account or add your Xtream or MAC portal subscription.",
    "حذف الحساب؟": "Delete account?",
    حذف: "Delete",
    "سيُحذف من هذا الجهاز.": "This account will be removed from this device.",
    "تعديل الحساب": "Edit account",
    "حذف الحساب": "Delete account",
    "ربط اشتراكك": "Connect your subscription",
    "تعديل حساب ": "Edit ",
    "إضافة حساب ": "Add ",
    "إضافة حساب": "Add account",
    "استخدم رابط البوابة وعنوان MAC المسجّل لدى مزودك.":
      "Use the portal URL and MAC address registered with your provider.",
    "أدخل بيانات الاشتراك التي حصلت عليها من مزود الخدمة.":
      "Enter the subscription details supplied by your provider.",
    "اسم الحساب": "Account name",
    اشتراكي: "My subscription",
    "رابط البوابة": "Portal URL",
    "رابط السيرفر": "Server URL",
    "عنوان MAC": "MAC address",
    اختياري: "Optional",
    "حسب مزودك": "As required by your provider",
    "اسم المستخدم": "Username",
    "كلمة المرور": "Password",
    "اتصال وحفظ": "Connect and save",
    "أكمل بيانات الاتصال أولًا": "Enter your connection details first",
    "جارٍ التحقق من الاشتراك…": "Checking subscription…",
    "جارٍ الاتصال بحسابك…": "Connecting to your account…",
    "جارٍ استعادة حسابك…": "Restoring your account…",
    "جارٍ تحميل الحلقات…": "Loading episodes…",
    "جارٍ تجهيز البث…": "Preparing stream…",
    "جارٍ تجهيز الفيديو…": "Preparing video…",
    "أضف بيانات اشتراكك داخل التطبيق":
      "Add your subscription details in the app",
    "المسلسلات غير متاحة لقوائم M3U حاليًا":
      "Series are not available for M3U playlists yet",
    "أُضيف إلى المفضلة": "Added to favorites",
    "أُزيل من المفضلة": "Removed from favorites",
    "مشاهدة تناسب جهازك": "Make yourself at home",
    "إعدادات التشغيل": "Playback settings",
    "لو قناة لا تعمل، غيّر صيغة البث أو تعريف المشغّل ثم جرّبها مرة أخرى.":
      "If a channel does not play, try another stream format or player user agent.",
    "صيغة قنوات Xtream": "Xtream live stream format",
    "تلقائي — HLS ثم TS": "Auto — HLS, then TS",
    "HLS أولًا": "HLS first",
    "MPEG-TS أولًا": "MPEG-TS first",
    "تعريف المشغّل للسيرفر": "Player user agent",
    "VLC — توافق موسّع": "VLC — wider compatibility",
    "يتم تجربة الصيغة البديلة تلقائيًا عند فشل تشغيل قنوات Xtream. روابط MAC تُطلب مباشرة من البوابة. تفاصيل الخطأ الفعلية تظهر عند تعذّر التشغيل.":
      "An alternative format is tried automatically for Xtream live channels. MAC stream links are obtained from the portal. Playback errors include diagnostic details.",
    "حفظ الإعدادات": "Save settings",
    "إدارة الحسابات": "Manage accounts",
    "بيانات دخولك محفوظة مشفّرة على جهازك":
      "Your login details are encrypted on your device",
    "استخدام HTTP (بدون تشفير) لهذا المنفذ":
      "Use HTTP (unencrypted) on this port",
    "تم تعديل الرابط فقط؛ اضغط اتصال وحفظ لإعادة المحاولة.":
      "Only the URL has changed. Select Connect and save to try again.",
    "تم حفظ إعدادات التشغيل": "Playback settings saved",
    "لغة الواجهة": "Interface language",
    "أدخل اسم المستخدم وكلمة المرور": "Enter your username and password",
    "أضف حسابًا واتصل به أولًا": "Add and connect an account first",
    "إعادة الاتصال": "Reconnect",
    "إغلاق Sakan IPTV؟": "Close Sakan IPTV?",
    "اختر قناة أو حلقة من القائمة": "Select a channel or episode",
    "اختر مسلسلًا من القائمة": "Select a series from the library",
    "الحساب غير موجود": "Account not found",
    "السيرفر لم يرسل بيانات في المهلة المحددة":
      "The server did not send data before the timeout",
    الصيغة: "Format",
    "انتهت مهلة الاتصال بالسيرفر. جرّب مرة أخرى.":
      "The server connection timed out. Try again.",
    "السيرفر لا يرد حاليًا. تعذر تجهيز البث، جرّب مرة أخرى بعد قليل.": "The server is not responding right now. Could not prepare the stream, try again in a little while.",
    "السيرفر لا يرد حاليًا. جرّب مرة أخرى بعد قليل.": "The server is not responding right now. Try again in a little while.",
    "البوابة لم ترجع رابط تشغيل صالحًا لهذا العنصر. جرّب إعادة المحاولة أو عنصرًا آخر.": "The portal did not return a valid stream link for this item. Try again or pick another item.",
    "انتهت مهلة بدء البث": "Stream startup timed out",
    "بث مباشر": "Live stream",
    "تجديد جلسة MAC…": "Renewing MAC session…",
    "ترميز الصوت أو الفيديو تعذر تشغيله على الجهاز":
      "The device could not decode this audio or video format",
    "تشخيص التشغيل": "Playback diagnostics",
    تشغيل: "Playback",
    "تعذر إكمال الاتصال": "Could not complete the connection",
    "تعذر الاتصال بعنوان البث": "Could not connect to the stream",
    "تعذر العثور على السيرفر. راجع الرابط والإنترنت.":
      "Server not found. Check the URL and internet connection.",
    "تعذر العثور على عنوان سيرفر البث": "Stream server address not found",
    "تعذر بدء البث": "Could not start stream",
    "تعذر قراءة أو تشغيل البث": "Could not read or play the stream",
    "تعذر قراءة الحسابات؛ أضف حسابك مرة أخرى":
      "Saved accounts could not be read. Add your account again.",
    "تلقائي · HLS ثم TS": "Auto · HLS, then TS",
    "جارٍ الاتصال": "Connecting",
    "جارٍ تجهيز رابط البث…": "Preparing stream URL…",
    "رد السيرفر ليس صيغة فيديو مدعومة أو البث غير صالح":
      "The server response is not a supported video format or the stream is invalid",
    "صيغة البث المفضلة": "Preferred stream format",
    "عنوان السيرفر": "server address",
    فيديو: "Video",
    "لم نتمكن من تشغيل الصيغ المتاحة. جرّب قناة أخرى؛ لو تكرر نفس الكود ابعت صورة الرسالة.":
      "None of the available formats could be played. Try another channel. If the same code appears, send a screenshot of this message.",
    "محاولة ": "Attempt ",
    "مكتبة غير صحيحة": "Invalid library",
    "ملء الشاشة": "Full screen",
    "مهلة الاتصال انتهت": "Connection timed out",
    "نوع حساب غير صحيح": "Invalid account type",
    "تدوير الشاشة": "Rotate screen",
    "أدخل رابط سيرفر صحيح بدون بيانات دخول أو استعلام":
      "Enter a valid server URL without login details or query parameters",
    "اختر تصنيف أصغر لعرض مكتبة الأفلام":
      "Choose a smaller category to load the movie library",
    "اسم المستخدم أو كلمة المرور غير صحيحة": "Incorrect username or password",
    "البوابة لم ترجع رابط تشغيل HTTP صالح":
      "The portal did not return a valid HTTP stream URL",
    "البوابة لم ترجع رمز دخول": "The portal did not return an access token",
    "البوابة لم ترجع قنوات": "The portal did not return channels",
    "السيرفر لم يرجع بيانات Xtream صالحة. راجع رابط السيرفر والمنفذ.":
      "The server did not return valid Xtream data. Check the server URL and port.",
    "السيرفر يحاول تحويل اتصال آمن إلى غير آمن":
      "The server tried to redirect a secure connection to an insecure connection",
    "تحويل غير صالح": "Invalid redirect",
    "تحويل غير مدعوم": "Unsupported redirect",
    "تحويلات كثيرة من السيرفر": "Too many server redirects",
    "تعذر تسجيل MAC. راجع رابط البوابة وتفعيل اشتراكك.":
      "MAC login failed. Check the portal URL and subscription activation.",
    "حالة الاشتراك: ": "Subscription status: ",
    "رابط غير مدعوم": "Unsupported URL",
    "رد البوابة غير صالح": "Invalid portal response",
    "عنوان MAC غير صحيح": "Invalid MAC address",
    "قائمة السيرفر أكبر من الحد المدعوم":
      "The server list exceeds the supported size",
    "لا توجد قائمة صالحة من السيرفر": "The server did not return a valid list",
    "لم ترجع البوابة رابط HTTP صالحًا":
      "The portal did not return a valid HTTP URL",
    "هذا الاشتراك موقوف لدى المزود":
      "This subscription is blocked by the provider",
    "المنفذ لم يرجع رد TLS صالحًا. غالبًا الرابط يستخدم HTTPS على منفذ HTTP. استخدم البروتوكول والمنفذ اللذين حددهما مزودك؛ يمكنك تعديل الرابط إلى HTTP إذا كان هو رابط الخدمة الصحيح.":
      "This port did not return a valid TLS response. The URL may be using HTTPS on an HTTP port. Use the protocol and port supplied by your provider. Change to HTTP only if that is the correct service URL.",
    "فشل اتصال TLS. راجع بروتوكول الرابط والمنفذ وصلاحية شهادة السيرفر. لا يتم تعطيل التحقق من الشهادات.":
      "TLS connection failed. Check the URL protocol, port and server certificate. Certificate validation remains enabled.",
    "رُفض طلب الوصول. راجع بيانات الاشتراك وتفعيل الجهاز مع مزودك.":
      "Access was denied. Check your subscription details and device activation with your provider.",
    "المسار أو رابط المحتوى غير موجود. راجع رابط البوابة والمنفذ.":
      "The path or content URL was not found. Check the portal URL and port.",
    "السيرفر حدّد عدد الطلبات أو الاتصالات. أوقف التشغيل على الأجهزة الأخرى ثم أعد المحاولة.":
      "The server has limited requests or connections. Stop playback on other devices and try again.",
    "رد HTTP 488 غير قياسي؛ قد يصدر من البوابة أو وسيط الاتصال. تأكد من رابط MAC الصحيح وتفعيله لدى المزود. الكود وحده لا يحدد سبب الرفض.":
      "HTTP 488 is a nonstandard response from the portal or an intermediary. Check the MAC portal URL and activation with your provider. This code alone does not identify the cause.",
    "HTTP 511 يشير إلى طلب تصريح وصول للشبكة. قد يصدر من بوابة شبكة أو وسيط اتصال، وقد يستخدمه المزود بمعنى خاص. جرّب شبكة أخرى، ثم تحقق من رابط البث والتفعيل مع المزود. تغيير صيغة الفيديو لا يفسّر هذا الرفض.":
      "HTTP 511 normally requests network access authentication. A network gateway or intermediary may be responding, or the provider may use the code differently. Try another network, then check the stream URL and activation with your provider.",
    "خطأ من خادم أو وسيط اتصال أثناء الطلب.":
      "A server or intermediary returned an error while processing the request.",
    "الطرف الذي استقبل الطلب أعاد خطأ HTTP.":
      "The receiving endpoint returned an HTTP error.",
    "تحديثات التطبيق": "App updates",
    "مستودع GitHub العام": "Public GitHub repository",
    "فحص التحديثات تلقائيًا عند فتح التطبيق":
      "Check for updates automatically when the app opens",
    "فحص التحديثات الآن": "Check for updates now",
    "يجب أن يحتوي آخر إصدار منشور على APK موقّع وملف update.json. ستؤكد التثبيت في أندرويد بعد التحقق من التوقيع.":
      "The latest published release must contain a signed APK and update.json. Android will ask you to confirm installation after the signature is verified.",
    "دليل البرامج": "Programme guide",
    تفاصيل: "Details",
    "أكمل المشاهدة": "Continue watching",
    "آخر مشاهدة": "Recently watched",
    "مسح السجل": "Clear history",
    "مسح سجل المشاهدة؟": "Clear watch history?",
    "سيتم مسح السجل ونقاط الاستكمال لهذا الحساب.":
      "This clears the history and resume positions for this account.",
    السنة: "Year",
    النوع: "Genre",
    المدة: "Duration",
    المخرج: "Director",
    الممثلون: "Cast",
    الحلقات: "Episodes",
    "استكمال المشاهدة": "Resume",
    "من البداية": "Start over",
    "فتح آخر قناة عند تشغيل التطبيق":
      "Open the last channel when the app starts",
    "إعادة الاتصال الذكية عند انقطاع البث":
      "Smart reconnect when the stream drops",
    "تشغيل الحلقة التالية تلقائيًا": "Play the next episode automatically",
    "نافذة عائمة تلقائيًا عند مغادرة المشغل":
      "Enter floating playback when leaving the player",
    "الرقابة الأبوية": "Parental controls",
    "اختبار الاتصال": "Connection test",
    "تشخيص تاريخ الانتهاء": "Expiry date diagnostics",
    "جارٍ سؤال السيرفر…": "Asking the server…",
    "أسماء الحقول وشكل قيم الانتهاء فقط، بدون بيانات حساب. صوّر الشاشة أو انسخ النص وابعته للمطوّر.": "Field names and expiry value shapes only, no account data. Screenshot or copy the text and send it to the developer.",
    "أسماء الحقول فقط، بدون أي قيم أو بيانات حساب. صوّر الشاشة أو انسخ النص وابعته للمطوّر.":
      "Field names only, no values or account data. Screenshot or copy the text and send it to the developer.",
    "نسخ التشخيص": "Copy diagnostics",
    "تم نسخ التشخيص": "Diagnostics copied",
    "قفل الأقسام الآن": "Lock protected sections now",
    "هذا القسم محمي برقم سري. افتحه من القائمة الرئيسية.":
      "This section is PIN protected. Unlock it from the navigation menu.",
    "التخزين المؤقت": "Buffering",
    "سريع · انتظار أقل": "Fast · shorter wait",
    "متوازن · موصى به": "Balanced · recommended",
    "ثبات · تخزين وانتظار أطول": "Stable · longer buffer and wait",
    "يُطبق على البث التالي. التخزين الأكبر قد يزيد تأخير البث ولا يعالج نقص سرعة الإنترنت.":
      "Applies to the next stream. A larger buffer may increase live delay and cannot fix insufficient bandwidth.",
    "ترتيب القنوات والباقات": "Organize channels and categories",
    "إظهار وإخفاء الباقات والقنوات": "Show / hide categories and channels",
    "يتم فحص التحديثات تلقائيًا في الخلفية كل مرة تفتح فيها التطبيق، ويظهر تنبيه عند توفر إصدار أحدث.":
      "Updates are checked in the background every time you open the app. A prompt appears when a newer version is available.",
    مسلسلات: "Series",
    أفلام: "Movies",
    "انتهاء الاشتراك": "Subscription expires",
    "غير متاح من المزوّد": "Not supplied by provider",
    "أضف حسابك أولًا": "Add an account first",
    "غير محدد المدة": "No expiry date",
    "آخر القنوات المشغّلة": "Recent channels",
    "ستظهر القنوات التي تشغّلها هنا.": "Channels you play will appear here.",
    "اضغط النجمة بجوار قناة لإضافتها إلى المفضلة.":
      "Tap the star on a channel to save it here.",
    "جارٍ التحديث…": "Refreshing…",
    "تحديث المحتوى": "Refresh content",
    "تم تحديث المحتوى": "Content refreshed",
    "كل القنوات": "All channels",
    "الباقات والتصنيفات": "Channel groups and categories",
    "خيارات القناة": "Channel options",
    "اختر قناة للمعاينة": "Select a channel to preview",
    "جارٍ تشغيل المعاينة…": "Starting preview…",
    "اضغط القناة مرة أخرى أو اضغط المعاينة لملء الشاشة.":
      "Select the channel again or press the preview to open full screen.",
    "ابحث في الباقات": "Search categories",
    "لم تبدأ المشاهدة": "Not watched yet",
    الكل: "All",
    "أضف عناصر من هذا القسم إلى المفضلة.":
      "Add items from this section to favorites.",
    "لا توجد مشاهدات بعد": "Nothing watched yet",
    "ستظهر مشاهدات هذا القسم هنا.":
      "Recently watched items from this section appear here.",
    "سيتم مسح السجل ونقاط الاستكمال لهذا القسم فقط.":
      "Only this section’s watch history and resume positions will be cleared.",
    "إضافة السيرفر": "Add server",
    "ابحث في جميع القنوات...": "Search all channels...",
    "ابحث في الأفلام...": "Search movies...",
    "ابحث في المسلسلات...": "Search series...",
    "ابحث في الحلقات...": "Search episodes...",
    "ابحث في حلقات هذا الموسم...": "Search this season's episodes...",
    "الحساب المتصل": "Logged in as",
    "اختر قناة لعرض دليل البرامج من خياراتها.":
      "Choose a channel and open its options for the programme guide.",
    "مرحبًا بك في Sakan IPTV": "Welcome to Sakan IPTV",
    "اختر نوع الجهاز": "Choose your device",
    "اختر طريقة العرض المناسبة لجهازك.":
      "Choose the layout that suits your device.",
    موبايل: "Mobile",
    شاشة: "TV",
    "واجهة لمس بالعرض": "Landscape touch layout",
    "واجهة مناسبة للريموت": "Designed for your remote",
    "يمكنك تغيير نوع الجهاز لاحقًا من الإعدادات.":
      "You can change device mode later in Settings.",
    "نوع الجهاز": "Device mode",
    "اختر موبايل أو شاشة.": "Choose Mobile or TV.",
    "اختر موبايل أو شاشة أولًا.": "Choose Mobile or TV first.",
    "تعذر حفظ نوع الجهاز. حاول مرة أخرى.":
      "Could not save device mode. Try again.",
    "جارٍ الدخول إلى حسابك…": "Signing in to your account…",
    "جارٍ فتح التطبيق…": "Opening the app…",
    "يتم استعادة آخر حساب تم الدخول إليه بنجاح.":
      "Restoring your last successfully used account.",
    "تعذر تسجيل الدخول": "Sign-in failed",
    "راجع رابط السيرفر وبيانات الدخول.":
      "Check the server URL and login details.",
    "تعديل البيانات": "Edit details",
    "حساب آخر": "Another account",
    "اختيار سيرفر آخر": "Choose another server",
    "إضافة حساب جديد": "Add a new account",
    "رفض السيرفر تسجيل الدخول. راجع الهوست واسم المستخدم وكلمة المرور.":
      "The server rejected sign-in. Check the host, username and password.",
    "تعذر الوصول إلى خدمة Xtream على هذا الرابط. راجع الهوست والمنفذ.":
      "The Xtream service could not be reached at this URL. Check the host and port.",
    "رد السيرفر لا يحتوي على بيانات دخول Xtream. راجع الهوست والمنفذ.":
      "The server response contains no Xtream login data. Check the host and port.",
    "انتهى الاشتراك. يرجى التجديد لدى المزود.":
      "The subscription has expired. Renew it with your provider.",
    "الاشتراك غير نشط أو موقوف لدى المزود.":
      "The subscription is inactive or suspended by the provider.",
    "البوابة لم تؤكد صلاحية الحساب. راجع رابط البوابة وعنوان MAC.":
      "The portal did not confirm the account. Check the portal URL and MAC address.",
    "البوابة رفضت الحساب. راجع عنوان MAC وتفعيل الاشتراك.":
      "The portal rejected the account. Check the MAC address and subscription activation.",
    "رابط السيرفر غير صحيح. راجع الهوست والمنفذ.":
      "The server URL is invalid. Check the host and port.",
    "خيارات العرض": "Display options",
    "اختر حسابًا أو أضف اشتراكك باستخدام Xtream أو بوابة MAC أو قائمة M3U.":
      "Choose an account or add your subscription using Xtream, a MAC portal, or an M3U playlist.",
    "أدخل رابط قائمة M3U أو M3U8 من مزودك. الأفلام والحلقات الواضحة في القائمة تظهر في قسم الأفلام.":
      "Enter the M3U or M3U8 playlist URL from your provider. Clear movies and episodes in the playlist appear under Movies.",
    "رابط قائمة M3U": "M3U playlist URL",
    "رابط دليل البرامج XMLTV · اختياري": "XMLTV programme guide URL · optional",
    "رابط دليل البرامج غير صحيح.": "The programme guide URL is invalid.",
    "مظهر الواجهة": "Interface theme",
    فاتح: "Light",
    داكن: "Dark",
    "حجم الخط": "Font size",
    صغير: "Small",
    عادي: "Normal",
    كبير: "Large",
    "كبير جدًا": "Extra large",
    "المزامنة مع جهاز آخر": "Sync with another device",
    "زامن سيرفر واحد بين الموبايل والشاشة على نفس الواي فاي برمز QR، من غير سحابة. على الشاشة اعرض الرمز، وعلى الموبايل امسحه، وبعدين اختر اتجاه المزامنة والسيرفر. باقي السيرفرات مش هتتلمس.": "Sync one server between phone and TV on the same Wi-Fi with a QR code, no cloud. Show the code on the TV, scan it on the phone, then choose the direction and the server. Other servers are not touched.",
    "زامن الحسابات والمفضلة وآخر المشاهدات والإعدادات بين الموبايل والشاشة على نفس الواي فاي برمز QR، من غير سحابة. على الشاشة اعرض الرمز، وعلى الموبايل امسحه، وبعدين اختر اتجاه المزامنة.": "Sync accounts, favorites, history and settings between phone and TV on the same Wi-Fi with a QR code, no cloud. Show the code on the TV, scan it on the phone, then choose the sync direction.",
    "عرض QR للمزامنة": "Show QR for sync",
    "مسح QR": "Scan QR",
    "النسخة الاحتياطية": "Backup",
    "احفظ الحسابات والمفضلة والإعدادات في ملف مشفر بكلمة مرور، أو استعدها على جهاز آخر. الاستيراد يستبدل البيانات الحالية.":
      "Save accounts, favorites and settings in a passphrase-encrypted file, or restore them on another device. Importing replaces current data.",
    "تصدير نسخة مشفرة": "Export encrypted backup",
    "استيراد نسخة": "Import backup",
    "بدون تصنيف": "Uncategorized",
    "ستُحفظ الحسابات والمفضلة والإعدادات في ملف مشفر بكلمة مرور تختارها. احتفظ بها، فلا يمكن استعادة الملف بدونها.":
      "Accounts, favorites and settings will be saved in a file encrypted with a passphrase you choose. Keep it safe; the file cannot be restored without it.",
    "اختر ملف النسخة الاحتياطية ثم أدخل كلمة المرور التي حُفظ بها. سيتم استبدال الحسابات والإعدادات الحالية.":
      "Choose the backup file, then enter the passphrase it was saved with. Current accounts and settings will be replaced.",
    "كلمة مرور النسخة الاحتياطية": "Backup passphrase",
    "تأكيد كلمة المرور": "Confirm passphrase",
    "تصدير نسخة احتياطية مشفرة": "Export encrypted backup",
    "استيراد نسخة احتياطية": "Import backup",
    "اختيار مكان الحفظ": "Choose save location",
    "اختيار الملف": "Choose file",
    إلغاء: "Cancel",
    "اختر كلمة مرور للنسخة الاحتياطية من 6 أحرف على الأقل":
      "Choose a backup passphrase of at least 6 characters",
    "كلمتا المرور غير متطابقتين": "The passphrases do not match",
    "لا يوجد تطبيق ملفات على هذا الجهاز لاختيار النسخة الاحتياطية":
      "No files app on this device can choose the backup",
    "تم حفظ النسخة الاحتياطية المشفرة": "Encrypted backup saved",
    "تمت استعادة النسخة الاحتياطية": "Backup restored",
    "تعذرت استعادة النسخة الاحتياطية": "Could not restore the backup",
    "تعذرت عملية النسخة الاحتياطية": "Backup operation failed",
    "تعذر كتابة ملف النسخة الاحتياطية": "Could not write the backup file",
    "تعذر قراءة ملف النسخة الاحتياطية": "Could not read the backup file",
    "ملف النسخة الاحتياطية أكبر من الحد المدعوم":
      "The backup file is larger than the supported limit",
    "هذا الملف ليس نسخة احتياطية صالحة من Sakan IPTV":
      "This file is not a valid Sakan IPTV backup",
    "كلمة مرور النسخة الاحتياطية غير صحيحة أو الملف تالف":
      "The backup passphrase is wrong or the file is damaged",
    "الملف ليس قائمة M3U صالحة": "The file is not a valid M3U playlist",
    "تعذر تحميل قائمة M3U من هذا الرابط. راجع الرابط وصلاحية الاشتراك.":
      "Could not load the M3U playlist from this URL. Check the URL and subscription.",
    "أدخل رابط قائمة M3U أو M3U8 من مزودك، أو اختر ملف M3U من الجهاز. الأفلام والحلقات الواضحة في القائمة تظهر في قسم الأفلام.": "Enter the M3U or M3U8 playlist URL from your provider, or choose an M3U file from this device. Clear movies and episodes in the playlist appear under Movies.",
    " اختيار ملف M3U من الجهاز": " Choose an M3U file from this device",
    "تم اختيار ملف محفوظ على الجهاز": "A saved file on this device is selected",
    "أو اختر ملف .m3u / .m3u8 بدل الرابط": "Or choose a .m3u / .m3u8 file instead of a URL",
    "القائمة فارغة أو ليست قائمة M3U صالحة":
      "The playlist is empty or not a valid M3U playlist",
    "أدخل رابط قائمة M3U صحيح بدون بيانات دخول مدمجة":
      "Enter a valid M3U playlist URL without embedded credentials",
    "أدخل رابط قائمة M3U صحيح": "Enter a valid M3U playlist URL",
    "رابط البث في القائمة غير صالح":
      "The stream URL in the playlist is invalid",
    "الملف أكبر من الحد المدعوم": "The file is larger than the supported limit",
    "آخر المشاهدات": "Recently watched",
    "لا توجد مشاهدات أخيرة بعد": "No recent watching yet",
    قناة: "Channel",
    فيلم: "Movie",
    المتبقي: "Remaining",
    "تضخيم الصوت": "Audio boost",
    طبيعي: "Normal",
    "قد يشوّه تضخيم الصوت الأصوات العالية":
      "Audio boost may distort loud audio",
    "تضخيم الصوت غير متاح على هذا الجهاز":
      "Audio boost is not available on this device",
  };
  const entries = Object.entries(dictionary).sort(
    (a, b) => b[0].length - a[0].length,
  );
  const reverse = Object.entries(dictionary).sort(
    (a, b) => b[1].length - a[1].length,
  );
  let language = "en";
  const original = new WeakMap(),
    attributes = new WeakMap();
  function translate(text) {
    let output = text;
    if (language === "en") {
      for (const [ar, en] of entries) output = output.split(ar).join(en);
    } else if (!/[\u0600-\u06ff]/.test(output)) {
      for (const [ar, en] of reverse) output = output.split(en).join(ar);
    }
    return output;
  }
  function excluded(node) {
    const e = node.nodeType === 1 ? node : node.parentElement;
    return !e || !!e.closest("script,style,[data-provider]");
  }
  function updateText(node) {
    if (excluded(node)) return;
    const record = original.get(node);
    const source =
      record && node.nodeValue === record.last ? record.source : node.nodeValue;
    const value = translate(source);
    original.set(node, { source, last: value });
    if (node.nodeValue !== value) node.nodeValue = value;
  }
  function updateAttributes(e) {
    if (e.nodeType !== 1 || e.matches("[data-open],[data-provider]")) return;
    let records = attributes.get(e) || {};
    for (const attr of ["placeholder", "aria-label", "title"]) {
      if (!e.hasAttribute(attr)) continue;
      const current = e.getAttribute(attr),
        record = records[attr];
      const source =
        record && current === record.last ? record.source : current;
      const value = translate(source);
      records[attr] = { source, last: value };
      if (current !== value) e.setAttribute(attr, value);
    }
    attributes.set(e, records);
  }
  function apply(root = document.body) {
    if (!root) return;
    if (root.nodeType === 3) {
      updateText(root);
      return;
    }
    updateAttributes(root);
    const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
    let n;
    while ((n = walker.nextNode())) updateText(n);
    root.querySelectorAll &&
      root
        .querySelectorAll("[placeholder],[aria-label],[title]")
        .forEach(updateAttributes);
  }
  function setLanguage(value) {
    language = value === "ar" ? "ar" : "en";
    document.documentElement.lang = language;
    document.documentElement.dir = language === "ar" ? "rtl" : "ltr";
    const sidebar = document.querySelector(".sidebar");
    if (sidebar) sidebar.dir = document.documentElement.dir;
    apply();
    document.documentElement.dataset.i18nReady = "true";
  }
  const observer = new MutationObserver((records) => {
    for (const record of records) {
      if (record.type === "characterData") updateText(record.target);
      else if (record.type === "attributes") updateAttributes(record.target);
      else record.addedNodes.forEach(apply);
    }
  });
  window.I18n = {
    setLanguage,
    apply,
    translate,
    get language() {
      return language;
    },
    نبذة: "Synopsis",
    "نبذة المسلسل": "Series synopsis",
    التعريف: "Details",
    "لا يوجد تعريف متاح من السيرفر.": "No synopsis available from the server.",
    "جارٍ تحميل التعريف…": "Loading synopsis…",
    "عرض أقل": "Show less",
    التقييم: "Rating",
    "تقييم IMDb": "IMDb rating",
    تحميل: "Download",
    "تحميل على الموبايل": "Download to phone",
    التحميلات: "Downloads",
    "بدأ التحميل…": "Download started…",
    "تحديث القائمة": "Refresh list",
    "لا توجد تحميلات بعد. افتح فيلمًا أو حلقة واضغط تحميل.":
      "No downloads yet. Open a movie or episode and tap Download.",
    "الأفلام والحلقات المحملة على الموبايل في مجلد Downloads/SakanIPTV.":
      "Movies and episodes downloaded to this phone in Downloads/SakanIPTV.",
    "سيتم التحميل في مجلد Downloads/SakanIPTV. الملفات كبيرة عادة، ويفضل استخدام الواي فاي.":
      "It will download to Downloads/SakanIPTV. Files are usually large; Wi-Fi is recommended.",
    مسلسل: "Series",
  };
  document.addEventListener("DOMContentLoaded", () => {
    setLanguage(language);
    observer.observe(document.body, {
      childList: true,
      subtree: true,
      characterData: true,
      attributes: true,
      attributeFilter: ["placeholder", "aria-label", "title"],
    });
  });
})();
