CamPip - تطبيق كاميرات دهوة مع PiP لشاشة Android TV

البناء (على كمبيوتر):
1. نزّل Android Studio وافتح مجلد CamPip.
2. انتظر Gradle Sync، ثم Build > Build APK(s).
3. الملف: app/build/outputs/apk/debug/app-debug.apk

التثبيت على شاشة TCL:
- نزّل "Send Files to TV" على الشاشة والجوال، وأرسل الـ APK.
- فعّل "مصادر غير معروفة" للتطبيق اللي تفتح منه الملف.
- أو: خيارات المطوّر > USB/Network debugging ثم adb install app-debug.apk

الاستخدام:
- أول مرة يطلب IP الـ DVR (192.168.0.129) واسم المستخدم viewer والباسورد النصي.
- الأسهم: اختيار كاميرا. OK: تكبير/تصغير. ☰ أو زر المعلومات: الإعدادات. أرقام 1-4: اختيار مباشر.
- زر Home: الكاميرا المختارة تصير نافذة PiP فوق اليوتيوب.
