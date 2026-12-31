package com.m.netkhodro.feature.profile.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.m.netkhodro.core.designsystem.components.NkCard
import com.m.netkhodro.core.designsystem.components.NkTopBar
import com.m.netkhodro.core.designsystem.theme.NkColors

private val faqs = listOf(
    "چطور خودرو اضافه کنم؟" to
        "از داشبورد یا انتخابگر بالای صفحه‌ها، گزینه «افزودن خودرو» را بزنید. بعد از ثبت مشخصات، همان خودرو فعال می‌شود و همه صفحه‌ها روی آن کار می‌کنند. می‌توانید چند خودرو داشته باشید و از بالای صفحه بین آن‌ها جابه‌جا شوید.",
    "چطور سرویس یا تعمیر ثبت کنم؟" to
        "از داشبورد در بخش «دسترسی سریع» روی «ثبت سرویس» یا «ثبت تعمیر» بزنید، یا از تب «نگهداری» استفاده کنید. اگر هزینه‌ای وارد کنید، در گزارش هزینه‌ها هم لحاظ می‌شود. اگر همان کار ایراد داشته باشد، گزینه «ایراد» را روشن کنید تا در شاخص‌ها و دستیار دیده شود.",
    "چطور کیلومتر را ثبت کنم؟" to
        "از داشبورد روی «ثبت کیلومتر» بزنید. کیلومتر کمتر از کیلومتر قبلی پذیرفته نمی‌شود. اگر عدد جدید نسبت به فاصله زمانی، غیرعادی بزرگ باشد، برنامه هشدار می‌دهد و فقط با تأیید شما ثبتش می‌کند.",
    "موعد سرویس چطور محاسبه می‌شود؟" to
        "برای هر برنامه نگهداری، فاصله کیلومتری، فاصله زمانی، یا هر دو را تعیین می‌کنید. برنامه آخرین انجام را با فاصله‌ها مقایسه می‌کند و هر کدام زودتر برسد، مبنای وضعیت «نزدیک موعد» یا «عقب‌افتاده» است. تعداد روز و کیلومتر هشدار را در تنظیمات تغییر دهید.",
    "شاخص سلامت و آماده‌به‌کاری یعنی چه؟" to
        "این دو شاخص از روی اطلاعات ثبت‌شده شما ساخته می‌شوند: سرویس‌های عقب‌افتاده، ایرادهای باز، وضعیت بازرسی و کیلومتر. شاخص سلامت وضعیت کلی نگهداری را نشان می‌دهد و شاخص آماده‌به‌کاری به این پرسش جواب می‌دهد که بر اساس اطلاعات موجود، خودرو برای استفاده روزمره چطور است. هیچ‌کدام جای بازدید فنی و نظر مکانیک را نمی‌گیرند.",
    "یادآوری‌ها کجا تنظیم می‌شوند؟" to
        "از پروفایل به «تنظیمات» بروید. آن‌جا می‌توانید اعلان یادآوری‌ها را روشن یا خاموش کنید و تعیین کنید چند روز یا چند کیلومتر قبل از موعد هشدار ببینید. تقویم یادآوری‌ها هم از پروفایل در بخش «تقویم و یادآوری‌ها» در دسترس است.",
    "نتی، دستیار برنامه، از کجا نکته می‌گوید؟" to
        "نتی فقط از روی اطلاعات واقعی خودروی شما نکته می‌سازد: سرویس‌های عقب‌افتاده، ایرادهای باز، هزینه‌های غیرعادی، موعد بیمه و معاینه فنی و کم‌کاری ثبت کیلومتر. هر نکته‌ای که با «متوجه شدم» تأیید کنید دیگر تکرار نمی‌شود. دستیار را هم می‌توانید در تنظیمات خاموش کنید.",
    "اطلاعات من کجاست و همگام‌سازی چطور کار می‌کند؟" to
        "همه اطلاعات روی دستگاه شما ذخیره می‌شود و برنامه برای کار کردن به اینترنت نیاز ندارد. اگر سرویس آریانت تنظیم شده باشد، تغییرات در صف همگام‌سازی قرار می‌گیرند و با اینترنت ارسال می‌شوند. وضعیت اتصال، تعداد موارد در انتظار و دکمه همگام‌سازی دستی در تنظیمات است. در حالت محلی، هیچ اطلاعاتی به سرور فرستاده نمی‌شود.",
    "چرا ورود با کد ۱۲۳۴۵ انجام می‌شود؟" to
        "اگر سرور آریانت تنظیم نشده باشد، برنامه در حالت محلی است و پیامکی ارسال نمی‌شود. در این حالت فقط برای آزمایش برنامه، کد ۱۲۳۴۵ پذیرفته می‌شود. این حالت احراز هویت واقعی نیست و برای استفاده واقعی باید اتصال آریانت تنظیم شود."
)

@Composable
fun HelpScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(title = "راهنما", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            faqs.forEach { (question, answer) ->
                NkCard(contentPadding = 14) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(question, style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                        Text(answer, style = MaterialTheme.typography.bodyMedium, color = NkColors.TextSecondary)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
