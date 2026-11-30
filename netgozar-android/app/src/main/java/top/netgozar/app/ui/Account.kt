package top.netgozar.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.netgozar.app.R
import top.netgozar.app.core.AppState
import top.netgozar.app.core.Lang
import top.netgozar.app.core.Prefs

@Composable
fun AccountScreen(ui: AppState.Ui) {
    val ctx = LocalContext.current
    val en = Lang.isEn()
    var serial by remember { mutableStateOf(Prefs.serial) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.nav_account), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))

        SectionCard(title = stringResource(R.string.serial)) {
            OutlinedTextField(
                value = serial,
                onValueChange = { serial = it.uppercase() },
                placeholder = { Text(stringResource(R.string.serial_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { AppState.activate(serial) },
                    modifier = Modifier.weight(1f),
                    enabled = !ui.loadingPlan
                ) {
                    Text(if (en) "Activate" else "فعال‌سازی", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = { AppState.refreshSub() },
                    enabled = !ui.loadingSub,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (en) "Fetch servers" else "دریافت سرورها", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        val plan = ui.plan
        SectionCard(title = if (en) "Status" else "وضعیت") {
            LabelValue(
                if (en) "State" else "وضعیت",
                when {
                    plan.active && !plan.exhausted -> if (en) "Active" else "فعال"
                    plan.active && plan.exhausted -> if (en) "Traffic finished" else "حجم تمام شده"
                    else -> if (en) "Inactive" else "غیرفعال"
                },
                if (plan.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (plan.expiresAt.isNotBlank()) {
                LabelValue(stringResource(R.string.expires), plan.expiresAt.take(10))
            }
            if (plan.active && plan.daysLeft >= 0) {
                LabelValue(stringResource(R.string.days_left), plan.daysLeft.toString())
            }
            if (plan.active) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { plan.percent / 100f },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = if (plan.percent >= 90) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                LabelValue(
                    stringResource(R.string.usage),
                    if (plan.total > 0) "${bytesText(plan.used)} / ${bytesText(plan.total)}"
                    else (if (en) "Unlimited" else "نامحدود")
                )
                LabelValue(stringResource(R.string.remaining), bytesText(plan.remain))
            }
            if (plan.reason.isNotBlank() && !plan.active) {
                Spacer(Modifier.height(4.dp))
                Text(plan.reason, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = {
                val url = ui.siteInfo.botLink.ifBlank { Prefs.siteUrl.ifBlank { "https://netgozar.top" } }
                try {
                    ctx.startActivity(
                        android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) { }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.buy), fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(12.dp))

        SectionCard(title = stringResource(R.string.device_id)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    Prefs.machineId,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { AppState.copyDeviceId(ctx) }) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.copy),
                        modifier = Modifier.size(18.dp))
                }
            }
            Text(
                if (en) "Give this ID to support only if asked."
                else "این شناسه را فقط اگر پشتیبانی خواست بفرست.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}
