package top.netgozar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.core.Api
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang

/**
 * صفحهٔ کامل اطلاعات حقوقی: دربارهٔ ما، حریم خصوصی، شرایط استفاده و امنیت.
 * متن‌ها از پنل مدیریت سایت می‌آیند و اگر خالی باشند، متن پیش‌فرض برنامه
 * نمایش داده می‌شود. این صفحه همان چیزی است که فروشگاه‌ها (بازار/مایکت)
 * برای انتشار برنامه لازم دارند.
 */
@Composable
fun LegalScreen(ui: AppState.Ui) {
    val info: Api.SiteInfo = ui.siteInfo
    val en = Lang.isEn()
    var tab by remember { mutableStateOf("about") }

    val tabs = listOf(
        "about" to tr("دربارهٔ ما", "About us"),
        "privacy" to tr("حریم خصوصی", "Privacy"),
        "terms" to tr("شرایط استفاده", "Terms"),
        "security" to tr("امنیت", "Security")
    )

    fun body(kind: String): String = when (kind) {
        "privacy" -> if (en) info.privacyEn.ifBlank { LegalTexts.PRIVACY_EN }
                     else info.privacyFa.ifBlank { LegalTexts.PRIVACY_FA }
        "terms" -> if (en) info.termsEn.ifBlank { LegalTexts.TERMS_EN }
                   else info.termsFa.ifBlank { LegalTexts.TERMS_FA }
        "security" -> if (en) info.securityEn.ifBlank { LegalTexts.SECURITY_EN }
                      else info.securityFa.ifBlank { LegalTexts.SECURITY_FA }
        else -> if (en) info.aboutEn.ifBlank { LegalTexts.ABOUT_EN }
                else info.aboutFa.ifBlank { LegalTexts.ABOUT_FA }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(4.dp))

        // انتخاب بخش
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            tabs.forEach { (id, label) ->
                val active = tab == id
                Box(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) NG.Teal.copy(alpha = 0.16f) else NG.Surface2)
                        .border(1.dp, if (active) NG.Teal.copy(alpha = 0.55f) else NG.Line2, RoundedCornerShape(10.dp))
                        .clickable { tab = id }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label, fontSize = 10.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) NG.Teal else NG.Muted, maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        NgCard(
            title = tabs.first { it.first == tab }.second,
            icon = when (tab) {
                "privacy" -> Icons.Filled.PrivacyTip
                "terms" -> Icons.Filled.Gavel
                "security" -> Icons.Filled.Lock
                else -> Icons.Filled.Info
            }
        ) {
            Text(
                body(tab),
                fontSize = 12.5.sp, color = NG.Text,
                lineHeight = 21.sp
            )
        }

        if (info.contact.isNotBlank()) {
            NgCard(title = tr("پشتیبانی", "Support")) {
                Text(info.contact, fontSize = 12.sp, color = NG.Text)
                Spacer(Modifier.height(4.dp))
                Text(
                    tr("برای حذف داده‌ها یا هر پرسش حقوقی، از همین راه ارتباط بگیر.",
                        "For data deletion or any legal question, contact us here."),
                    fontSize = 10.5.sp, color = NG.Faint
                )
            }
        }

        Text(
            tr("آخرین بروزرسانی از سرور: ${if (info.brand.isBlank()) "—" else info.brand}",
                "Content served by: ${if (info.brand.isBlank()) "—" else info.brand}"),
            fontSize = 10.sp, color = NG.Faint, modifier = Modifier.padding(vertical = 4.dp)
        )
        Spacer(Modifier.height(18.dp))
    }
}
