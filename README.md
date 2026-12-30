<div align="center">

<img src="docs/logo.png" width="140" alt="شعار TaroDive">

# TaroDive

**تحكّم بهاتف أندرويد بصوتك أو بالكتابة**

Control your Android phone by voice or text

</div>

<div dir="rtl">

## المزايا

- 🎙️ أوامر صوتية أو مكتوبة، بالعربية والإنجليزية
- 🤖 عدة مزوّدين: Gemini Live وOpenAI Realtime وOpenRouter وChatGPT وDeepSeek وGemini وClaude وSkydive
- ✅ طلب تأكيد قبل الإجراءات الحساسة
- 🔵 حبة عائمة تعرض حالة المساعد فوق أي تطبيق
- 🌗 زجاج أبيض ووضع داكن يتبع إعداد الهاتف
- 🧩 ‏Widget للشاشة الرئيسية

## المتطلبات

- أندرويد 11 أو أحدث
- حساب أو مفتاح API للمزوّد الذي تختاره، وقد يكون مدفوعًا. ‏Claude يحتاج إلى جسر محلي.

## التثبيت (نسخة تجريبية)

1. افتح [صفحة البناء](../../actions/workflows/build-apk.yml) واختر آخر بناء ناجح على فرع `white-glass-cleanup`.
2. نزّل `TaroDive-debug-apk` من قسم **Artifacts** وفك الضغط.
3. ثبّت ملف `.apk`.
4. فعّل خدمة الوصول (Accessibility) الخاصة بـ TaroDive.
5. اختر المزوّد وأدخل بياناته.

## الخصوصية

خدمة الوصول تتيح للتطبيق قراءة الشاشة واللمس نيابةً عنك. أثناء الجلسة قد يُرسل محتوى الشاشة وصوتك إلى المزوّد الذي اخترته. لا تستخدمه على شاشات فيها كلمات مرور أو بيانات بنكية.

## الشيفرة

أحدث شيفرة في فرع [`white-glass-cleanup`](../../tree/white-glass-cleanup/TaroDive-Android).

## شكر ونسب

‏TaroDive مشتق من [PhoneDive](https://github.com/tamtom/phonedive)، الذي استلهم تصميمه من [Freefall](https://github.com/walidboulanouar/freefall) و[Joyride](https://github.com/fundotinc/joyride) و[Mobile Dive](https://github.com/PallavAg/mobile-dive) و[skydive-ios](https://github.com/JuanQuenga/skydive-ios).

ومكونات مضمّنة: [Silero VAD](https://github.com/snakers4/silero-vad) و[openWakeWord](https://github.com/dscripka/openWakeWord) و[WebRTC](https://webrtc.org/).

</div>
