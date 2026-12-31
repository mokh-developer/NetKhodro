package com.m.netkhodro.feature.profile.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.m.netkhodro.BuildConfig
import com.m.netkhodro.core.designsystem.character.CharacterMood
import com.m.netkhodro.core.designsystem.character.NatiCharacter
import com.m.netkhodro.core.designsystem.components.NkCard
import com.m.netkhodro.core.designsystem.components.NkTopBar
import com.m.netkhodro.core.designsystem.theme.NkColors

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(title = "درباره نت خودرو", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                NatiCharacter(mood = CharacterMood.HAPPY, size = 110)
                Spacer(Modifier.height(6.dp))
                Text("نت خودرو", style = MaterialTheme.typography.headlineSmall, color = NkColors.Primary, fontWeight = FontWeight.Bold)
                Text(
                    "نسخه ${com.m.netkhodro.core.utils.PersianUtils.toPersianDigits(BuildConfig.VERSION_NAME)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = NkColors.TextSecondary
                )
            }

            AboutCard(
                title = "نت خودرو چیست؟",
                body = "نت خودرو همراه هوشمند مراقبت از خودروی شماست. سرویس‌ها، تعمیرها، قطعات، بازرسی‌ها، هزینه‌ها، یادآوری‌ها و شاخص‌های خودرو را یک‌جا نگه می‌دارد و نتی، دستیار برنامه، از روی اطلاعات واقعی شما نکته می‌گوید."
            )
            AboutCard(
                title = "درباره شاخص‌ها",
                body = "شاخص سلامت نگهداری و شاخص آماده‌به‌کاری فقط از اطلاعات ثبت‌شده توسط شما ساخته می‌شوند و جای بازدید فنی و تشخیص مکانیک را نمی‌گیرند. پیش‌بینی هزینه هم بر اساس میانگین هزینه‌های واقعی است و تخمینی است، نه قطعی."
            )
            AboutCard(
                title = "درباره داده‌ها",
                body = "اطلاعات روی دستگاه شما ذخیره می‌شود و برنامه بدون اینترنت هم کار می‌کند. اگر سرور آریانت هنگام ساخت برنامه تنظیم شده باشد، تغییرات با سرور همگام می‌شود؛ در غیر این صورت برنامه در حالت محلی کار می‌کند."
            )
            AboutCard(
                title = "حالت محلی",
                body = "در حالت محلی، ورود با کد آزمایشی ۱۲۳۴۵ انجام می‌شود و هیچ پیامکی ارسال نمی‌شود. این حالت احراز هویت واقعی نیست و فقط برای آزمایش برنامه است."
            )
            AboutCard(
                title = "تصاویر و فاکتورها",
                body = "تصویر خودرو و فاکتورها به‌صورت پیوند به فایل انتخاب‌شده ذخیره می‌شوند. اگر فایل از دستگاه حذف شود، تصویر دیگر نمایش داده نمی‌شود."
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun AboutCard(title: String, body: String) {
    NkCard(contentPadding = 14) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = NkColors.TextSecondary)
        }
    }
}
