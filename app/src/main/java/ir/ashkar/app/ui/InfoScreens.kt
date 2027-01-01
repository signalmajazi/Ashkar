package ir.ashkar.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.ashkar.app.core.DnsLog
import ir.ashkar.app.core.Prefs
import ir.ashkar.app.core.SnapshotStore
import kotlinx.coroutines.CoroutineScope

@Composable
fun HistoryScreen(state: AppState, scope: CoroutineScope) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "تاریخچه و تغییرها",
                subtitle = "چه چیزی از اسکن قبلی عوض شده",
                onBack = { state.sub = MoreSub.None }
            ) {
                MiniButton("ثبت وضعیت", Icons.Rounded.Save, NG.Teal) {
                    state.scanAll(scope, record = true)
                }
            }
        }

        item {
            NgCard(title = "وضعیت هفته", icon = Icons.Rounded.EventNote) {
                Text(
                    SnapshotStore.weeklySummary(),
                    fontSize = 12.5.sp, color = NG.Text
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "آشکار هر بار که وضعیت را ثبت می‌کنید یک عکس از مجوزها و برنامه‌ها روی همین گوشی نگه می‌دارد و تفاوت‌ها را نشان می‌دهد.",
                    fontSize = 11.sp, color = NG.Muted
                )
            }
        }

        item {
            NgCard(title = "تغییرات آخرین اسکن", icon = Icons.Rounded.CompareArrows) {
                val ch = state.changes
                if (ch.isEmpty()) {
                    Text(
                        "در آخرین اسکن تغییر تازه‌ای نسبت به وضعیت ثبت‌شده پیدا نشد.",
                        fontSize = 12.sp, color = NG.Muted
                    )
                } else {
                    ch.forEach { ChangeRow(it) }
                }
            }
        }

        item {
            NgCard(title = "تغییرات هفت روز گذشته", icon = Icons.Rounded.History) {
                val wk = state.weekly
                if (wk.isEmpty()) {
                    Text(
                        "برای دیدن تغییرهای هفته، دست‌کم دو وضعیت ثبت‌شده در این بازه لازم است.",
                        fontSize = 12.sp, color = NG.Muted
                    )
                } else {
                    wk.take(60).forEach { ChangeRow(it) }
                    if (wk.size > 60) {
                        Text(
                            "و ${wk.size - 60} تغییر قدیمی‌تر",
                            fontSize = 10.5.sp, color = NG.Faint, modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(state: AppState, scope: CoroutineScope) {
    var theme by remember { mutableStateOf(ThemeState.mode) }
    var blockTrackers by remember { mutableStateOf(Prefs.blockTrackers) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        item {
            AshkarHeader(
                title = "تنظیمات",
                subtitle = "تم، قفل، حریم خصوصی و دادهٔ محلی",
                onBack = { state.sub = MoreSub.None }
            )
        }

        item {
            NgCard(title = "تم و ظاهر", icon = Icons.Rounded.Palette) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    listOf("dark" to "تیره", "light" to "روشن", "system" to "هماهنگ با گوشی")
                        .forEach { (mode, label) ->
                            SelectChip(label, theme == mode) {
                                theme = mode
                                ThemeState.mode = mode
                                Prefs.themeMode = mode
                                state.message = "تم برنامه عوض شد"
                            }
                        }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "ظاهر شیشه‌ای روشن پیش‌فرض است؛ می‌توانید ظاهر تیره یا هماهنگ با گوشی را هم انتخاب کنید.",
                    fontSize = 11.sp, color = NG.Muted
                )
            }
        }

        item {
            NgCard(title = "مسدودکردن ردیاب‌ها", icon = Icons.Rounded.VpnLock) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("مسدودکردن دامنه‌های ردیاب", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                        Text("پرس‌وجوهای DNS این دامنه‌ها رد می‌شوند", fontSize = 10.5.sp, color = NG.Faint)
                    }
                    GlassSwitch(checked = blockTrackers) {
                        blockTrackers = it
                        Prefs.blockTrackers = it
                    }
                }
            }
        }

        item {
            NgCard(title = "دادهٔ محلی", icon = Icons.Rounded.Storage) {
                Text(
                    "تنظیمات، گزارش پرس‌وجوهای DNS و عکس‌های وضعیت فقط در حافظهٔ خصوصی همین برنامه ذخیره می‌شوند.",
                    fontSize = 11.5.sp, color = NG.Muted
                )
                Spacer(Modifier.height(10.dp))
                GhostButton(
                    text = "پاک‌کردن گزارش DNS",
                    icon = Icons.Rounded.DeleteSweep,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DnsLog.clear()
                    state.refreshDns()
                    state.message = "گزارش DNS پاک شد"
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (state.message != null) "پیام: ${state.message}" else "آخرین کار: —",
                    fontSize = 11.sp, color = NG.Faint
                )
            }
        }

        item {
            NgCard(title = "حریم خصوصی و امنیت", icon = Icons.Rounded.Security) {
                Text(
                    "کنترل کامل داده‌های محلی و میان‌برهای امنیتی آشکار",
                    fontSize = 11.5.sp, color = NG.Muted
                )
                Spacer(Modifier.height(10.dp))
                GhostButton(
                    text = "حریم خصوصی",
                    icon = Icons.Rounded.Lock,
                    modifier = Modifier.fillMaxWidth()
                ) { state.sub = MoreSub.Privacy }
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = "اسکن بدافزار و باج‌افزار",
                    icon = Icons.Rounded.Security,
                    modifier = Modifier.fillMaxWidth()
                ) { state.sub = MoreSub.Threat }
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = "حذف برنامه‌ها",
                    icon = Icons.Rounded.Delete,
                    modifier = Modifier.fillMaxWidth()
                ) { state.sub = MoreSub.Uninstall }
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = "فایل‌های APK",
                    icon = Icons.Rounded.Android,
                    modifier = Modifier.fillMaxWidth()
                ) { state.sub = MoreSub.ApkFiles }
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = "سلامت دستگاه",
                    icon = Icons.Rounded.HealthAndSafety,
                    modifier = Modifier.fillMaxWidth()
                ) { state.sub = MoreSub.Integrity }
            }
        }

        item {
            LockSettingsCard(state)
        }
    }
}

@Composable
private fun LockSettingsCard(state: AppState) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var enabled by remember { mutableStateOf(Prefs.lockEnabled) }
    var bio by remember { mutableStateOf(Prefs.lockBiometric) }
    var hasPin by remember { mutableStateOf(Prefs.lockPinHash.isNotEmpty()) }
    var showPin by remember { mutableStateOf(false) }
    var delayMode by remember { mutableStateOf(Prefs.lockDelay) }
    var secure by remember { mutableStateOf(Prefs.lockSecure) }
    var screenOff by remember { mutableStateOf(Prefs.lockOnScreenOff) }
    val bioOk = remember { biometricAvailable(ctx) }

    NgCard(title = "قفل برنامه و اثر انگشت", icon = Icons.Rounded.Fingerprint, big = true) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("قفل آشکار", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                Text(
                    "پیش از ورود به برنامه، اثر انگشت یا رمز عددی خواسته می‌شود.",
                    fontSize = 11.sp, color = NG.Muted
                )
            }
            Spacer(Modifier.width(10.dp))
            GlassSwitch(enabled) { v ->
                if (v && !hasPin && !bioOk) {
                    state.message = "اول رمز عددی را تعیین کنید"
                } else {
                    enabled = v
                    Prefs.lockEnabled = v
                    if (v) {
                        Prefs.lockBiometric = bio && bioOk
                        if (!hasPin) bio = Prefs.lockBiometric
                        // همان لحظه قفل را نشان بده تا کاربر درستی ورود را ببیند
                        Prefs.lockBgAt = System.currentTimeMillis()
                        Prefs.lockActive = true
                        state.locked = true
                        state.message = "قفل برنامه فعال شد"
                    } else {
                        Prefs.lockActive = false
                        Prefs.lockBgAt = 0L
                        state.locked = false
                        state.message = "قفل برنامه خاموش شد"
                    }
                }
            }
        }

        if (enabled) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("باز کردن با اثر انگشت", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                    Text(
                        if (bioOk) "اثر انگشت روی این گوشی آماده است."
                        else "این گوشی اثر انگشت ثبت‌شده ندارد؛ از رمز عددی استفاده می‌شود.",
                        fontSize = 10.5.sp, color = if (bioOk) NG.Muted else NG.Amber
                    )
                }
                Spacer(Modifier.width(10.dp))
                GlassSwitch(bio && bioOk) { v ->
                    when {
                        !bioOk -> state.message = "اثر انگشت روی این گوشی در دسترس نیست"
                        !v && !hasPin -> state.message = "برای خاموش‌کردن اثر انگشت، اول رمز عددی تعیین کنید"
                        else -> {
                            bio = v
                            Prefs.lockBiometric = v
                            state.message = if (v) "باز کردن با اثر انگشت فعال شد" else "اثر انگشت خاموش شد"
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GhostButton(
                    text = if (hasPin) "تغییر رمز عددی" else "تعیین رمز عددی",
                    icon = Icons.Rounded.Password,
                    modifier = Modifier.weight(1f)
                ) { showPin = true }
                if (hasPin || bioOk) {
                    GhostButton(
                        text = "قفل کن",
                        icon = Icons.Rounded.Lock,
                        modifier = Modifier.weight(1f)
                    ) {
                        // نشانگر ماندگار تا قفل حتی بعد از بستن برنامه باقی بماند
                        Prefs.lockBgAt = System.currentTimeMillis()
                        Prefs.lockActive = true
                        state.locked = true
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            StatusChip(
                text = if (hasPin) "رمز عددی ۴ رقمی ثبت شده" else "رمز عددی ثبت نشده",
                tone = if (hasPin) NG.Ok else NG.Amber,
                icon = if (hasPin) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                compact = true
            )

            Spacer(Modifier.height(12.dp))
            Text("زمان قفل پس از رفتن به پس‌زمینه", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text)
            Text(
                "فوری: به‌محض خروج از برنامه قفل می‌شود • با تأخیر: اگر بیش از زمان انتخاب‌شده بیرون بمانید قفل می‌شود",
                fontSize = 10.5.sp, color = NG.Muted
            )
            Spacer(Modifier.height(7.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                listOf(
                    "immediate" to "فوری",
                    "1min" to "۱ دقیقه",
                    "5min" to "۵ دقیقه",
                    "15min" to "۱۵ دقیقه"
                ).forEach { (k, label) ->
                    SelectChip(label, delayMode == k) {
                        delayMode = k
                        Prefs.lockDelay = k
                        state.message = "زمان قفل پس از پس‌زمینه: $label"
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("قفل با خاموش‌شدن صفحه", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                    Text("به‌محض خاموش‌شدن صفحه یا قفل گوشی، آشکار قفل شود", fontSize = 10.5.sp, color = NG.Muted)
                }
                Spacer(Modifier.width(10.dp))
                GlassSwitch(screenOff) { v ->
                    screenOff = v
                    Prefs.lockOnScreenOff = v
                    state.message = if (v) "قفل با خاموش‌شدن صفحه فعال شد" else "قفل با خاموش‌شدن صفحه خاموش شد"
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("جلوگیری از عکس‌گرفتن صفحه", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                    Text("در فهرست برنامه‌های اخیر و اسکرین‌شات، محتوای آشکار سیاه دیده می‌شود", fontSize = 10.5.sp, color = NG.Muted)
                }
                Spacer(Modifier.width(10.dp))
                GlassSwitch(secure) { v ->
                    secure = v
                    Prefs.lockSecure = v
                    state.message = if (v) "جلوگیری از عکس‌گرفتن صفحه فعال شد" else "جلوگیری از عکس‌گرفتن صفحه خاموش شد"
                }
            }
        }
    }

    if (showPin) {
        PinSetupDialog(
            title = if (hasPin) "تغییر رمز عددی" else "تعیین رمز عددی",
            onDismiss = { showPin = false }
        ) { pin ->
            Prefs.lockPinHash = hashPin(pin)
            hasPin = true
            showPin = false
            state.message = "رمز عددی ذخیره شد"
        }
    }
}
