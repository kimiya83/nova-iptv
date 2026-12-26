package com.novaiptv.app.ui.settings

import androidx.compose.runtime.LaunchedEffect
import com.novaiptv.app.ui.components.tvFocusHighlight
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.data.SportsProvidersPrefs
import com.novaiptv.app.data.SportsProvidersPrefs.Mode
import com.novaiptv.app.data.SportsProvidersPrefs.Provider
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaCyanBright
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary

@Composable
fun SportsProvidersSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(SportsProvidersPrefs.mode(context)) }
    var enabled by remember { mutableStateOf(SportsProvidersPrefs.enabledProviders(context)) }
    var refresh by remember { mutableIntStateOf(SportsProvidersPrefs.refreshSeconds(context)) }
    var selectedSports by remember { mutableStateOf(SportsProvidersPrefs.selectedSports(context)) }
    var selectedLeagues by remember { mutableStateOf(SportsProvidersPrefs.selectedLeagues(context)) }
    val backFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) { runCatching { backFocus.requestFocus() } }

    Column(Modifier.fillMaxSize().background(NovaBackground).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NovaPillButton(icon = Icons.AutoMirrored.Outlined.ArrowBack, text = "بازگشت", onClick = onBack, modifier = Modifier.focusRequester(backFocus))
            Text("تنظیمات ورزش و منابع داده", color = NovaTextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        }
        Text("روش استفاده از ارائه‌دهنده‌ها", color = NovaTextPrimary, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Mode.values().forEach { option ->
                Button(onClick = { mode = option; SportsProvidersPrefs.setMode(context, option) }, colors = ButtonDefaults.buttonColors(containerColor = if (mode == option) NovaCyanBright else NovaBackgroundElevated, contentColor = if (mode == option) Color.Black else NovaTextPrimary), shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).tvFocusHighlight(RoundedCornerShape(12.dp))) {
                    Text(when (option) { Mode.AUTOMATIC -> "خودکار"; Mode.ALL_PROVIDERS -> "همه منابع"; Mode.MANUAL -> "دستی" }, fontSize = 12.sp)
                }
            }
        }
        Text(when (mode) { Mode.AUTOMATIC -> "Nova منبع مناسب هر داده را انتخاب می‌کند و در صورت خطا سراغ منبع بعدی می‌رود."; Mode.ALL_PROVIDERS -> "داده‌های منابع فعال ترکیب می‌شوند؛ مسابقات تکراری باید با شناسه و تیم‌ها تطبیق داده شوند."; Mode.MANUAL -> "فقط منابعی که در فهرست زیر روشن کرده‌اید استفاده می‌شوند." }, color = NovaTextSecondary, fontSize = 13.sp)
        Text("ارائه‌دهنده‌ها", color = NovaTextPrimary, fontWeight = FontWeight.Bold)
        Provider.values().forEach { provider ->
            val checked = provider in enabled
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(NovaBackgroundElevated).tvFocusHighlight().padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(provider.title, color = NovaTextPrimary, fontWeight = FontWeight.SemiBold)
                        Text(when { !provider.implemented -> "اتصال در مرحله بعد؛ فعلاً غیرفعال"; provider == Provider.OPEN_LIGA_DB -> "منبع رایگان؛ در حال حاضر فوتبال Bundesliga"; else -> "منبع رایگان؛ نمایش attribution در برنامه الزامی است" }, color = NovaTextSecondary, fontSize = 11.sp)
                    }
                    Switch(checked = checked, enabled = provider.implemented, onCheckedChange = {
                        SportsProvidersPrefs.setProviderEnabled(context, provider, it)
                        enabled = SportsProvidersPrefs.enabledProviders(context)
                    })
                }
            }
        }
        Text("رشته‌های ورزشی", color = NovaTextPrimary, fontWeight = FontWeight.Bold)
        listOf("football" to "فوتبال", "basketball" to "بسکتبال", "cricket" to "کریکت", "tennis" to "تنیس").forEach { (id, label) ->
            Row(Modifier.fillMaxWidth().tvFocusHighlight().padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = NovaTextPrimary, modifier = Modifier.weight(1f))
                Switch(checked = id in selectedSports, onCheckedChange = { checked ->
                    selectedSports = if (checked) selectedSports + id else selectedSports - id
                    SportsProvidersPrefs.setSelectedSports(context, selectedSports)
                })
            }
        }
        Text("لیگ‌های فوتبال", color = NovaTextPrimary, fontWeight = FontWeight.Bold)
        Text("اگر هیچ لیگی انتخاب نشود، همه لیگ‌های در دسترس نمایش داده می‌شوند.", color = NovaTextSecondary, fontSize = 11.sp)
        listOf("eng.1" to "Premier League", "esp.1" to "La Liga", "ger.1" to "Bundesliga", "ita.1" to "Serie A", "fra.1" to "Ligue 1", "uefa.champions" to "UEFA Champions League").forEach { (id, label) ->
            Row(Modifier.fillMaxWidth().tvFocusHighlight().padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = NovaTextPrimary, modifier = Modifier.weight(1f))
                Switch(checked = id in selectedLeagues, onCheckedChange = { checked ->
                    selectedLeagues = if (checked) selectedLeagues + id else selectedLeagues - id
                    SportsProvidersPrefs.setSelectedLeagues(context, selectedLeagues)
                })
            }
        }
        Text("به‌روزرسانی", color = NovaTextPrimary, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { refresh = (refresh - 30).coerceAtLeast(30); SportsProvidersPrefs.setRefreshSeconds(context, refresh) }, colors = ButtonDefaults.buttonColors(containerColor = NovaBackgroundElevated), modifier = Modifier.tvFocusHighlight(RoundedCornerShape(24.dp))) { Text("−", color = NovaTextPrimary) }
            Text("هر $refresh ثانیه", color = NovaTextPrimary, fontWeight = FontWeight.Bold)
            Button(onClick = { refresh = (refresh + 30).coerceAtMost(600); SportsProvidersPrefs.setRefreshSeconds(context, refresh) }, colors = ButtonDefaults.buttonColors(containerColor = NovaBackgroundElevated), modifier = Modifier.tvFocusHighlight(RoundedCornerShape(24.dp))) { Text("+", color = NovaTextPrimary) }
        }
        Spacer(Modifier.height(2.dp))
        Text("ورزش‌ها: همه رشته‌های پشتیبانی‌شده | طرح سرویس: رایگان", color = NovaTextSecondary, fontSize = 12.sp)
        Text("توجه: روشن‌کردن یک ارائه‌دهنده به‌تنهایی به معنی فعال‌شدن API آن نیست؛ اتصال و کلیدهای موردنیاز باید در مرحله اتصال هر سرویس تنظیم شوند.", color = NovaTextSecondary, fontSize = 11.sp)
    }
}
