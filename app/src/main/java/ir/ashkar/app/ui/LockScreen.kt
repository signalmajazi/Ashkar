package ir.ashkar.app.ui

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ir.ashkar.app.R
import ir.ashkar.app.core.Prefs
import kotlinx.coroutines.delay
import java.security.MessageDigest

/** طول رمز عددی قفل برنامه */
const val LOCK_PIN_LEN = 4

/** هش امن رمز عددی؛ خود رمز هرگز ذخیره نمی‌شود */
fun hashPin(pin: String): String {
    val md = MessageDigest.getInstance("SHA-256")
    val bytes = md.digest(("ashkar-lock-v1:$pin").toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}

fun verifyPin(pin: String): Boolean {
    val stored = Prefs.lockPinHash
    return stored.isNotEmpty() && stored == hashPin(pin)
}

fun biometricAvailable(ctx: Context): Boolean = try {
    BiometricManager.from(ctx)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
} catch (_: Exception) {
    false
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

/** پنجرهٔ اثر انگشت؛ با مهلت زمانی شمارش می‌شود تا اگر نتیجه‌اش برنگشت هرگز «گیر» نکند */
object BioGate {
    private const val TTL_MS = 120_000L

    @Volatile
    private var startedAt: Long = 0L

    fun begin() {
        startedAt = android.os.SystemClock.elapsedRealtime()
    }

    fun end() {
        startedAt = 0L
    }

    fun busy(): Boolean {
        val t = startedAt
        return t > 0L && android.os.SystemClock.elapsedRealtime() - t < TTL_MS
    }
}

private fun launchBiometric(
    activity: FragmentActivity,
    negativeText: String,
    onCreated: (BiometricPrompt) -> Unit = {},
    onSuccess: () -> Unit,
    onFail: (Int) -> Unit
) {
    try {
        if (activity.isFinishing || activity.isDestroyed) {
            BioGate.end()
            onFail(-1)
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    BioGate.end()
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    BioGate.end()
                    onFail(errorCode)
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("باز کردن آشکار")
            .setSubtitle("برای ورود، هویت خود را تأیید کنید")
            .setNegativeButtonText(negativeText)
            .setConfirmationRequired(false)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build()
        BioGate.begin()
        onCreated(prompt)
        prompt.authenticate(info)
    } catch (_: Exception) {
        BioGate.end()
        onFail(-1)
    }
}

/** صفحهٔ قفل برنامه؛ برای ورود یا اثر انگشت یا رمز عددی لازم است */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    val ctx = LocalContext.current
    val activity = remember(ctx) { ctx.findFragmentActivity() }
    val hasPin = remember { Prefs.lockPinHash.isNotEmpty() }
    val bioUsable = remember { Prefs.lockBiometric && biometricAvailable(ctx) && activity != null }

    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var hint by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var unlocked by remember { mutableStateOf(false) }
    var autoTick by remember { mutableIntStateOf(0) }
    var promptAt by remember { mutableLongStateOf(0L) }
    var promptDoneAt by remember { mutableLongStateOf(0L) }
    var stoppedAt by remember { mutableLongStateOf(0L) }

    // اجازهٔ باز شدن خودکار پنجرهٔ اثر انگشت؛ با انصراف کاربر یا خطای سخت‌افزار بسته می‌شود
    // تا پنجره بی‌پایان تکرار نشود و با هر بار برگشت به برنامه دوباره باز می‌شود.
    var autoAllowed by remember { mutableStateOf(true) }
    var cancelStrikes by remember { mutableIntStateOf(0) }

    // شمارهٔ نسل پنجرهٔ اثر انگشت؛ نتیجهٔ پنجره‌های قدیمی نادیده گرفته می‌شود
    val gen = remember { intArrayOf(0) }
    val holder = remember { arrayOfNulls<BiometricPrompt>(1) }

    fun finishUnlock() {
        if (unlocked) return
        unlocked = true
        gen[0]++
        val p = holder[0]
        holder[0] = null
        try { p?.cancelAuthentication() } catch (_: Exception) {}
        promptAt = 0L
        checking = false
        onUnlock()
    }

    // از صفحهٔ قفل با دکمهٔ Back خارج نشو
    BackHandler(enabled = true) {}

    // «در حال باز بودن پنجرهٔ اثر انگشت» فقط تا مهلت معتبر است؛ اگر نتیجه‌اش برنگشت
    // خودش باطل می‌شود تا هرگز جلوی پنجرهٔ بعدی را نگیرد.
    fun promptStillRunning(): Boolean {
        val t = promptAt
        return t > 0L && android.os.SystemClock.elapsedRealtime() - t < 90_000L
    }

    /** بستن حالت پنجرهٔ قبلی (بدون انتظار برای پاسخ سیستم) */
    fun abortPrompt() {
        gen[0]++
        val p = holder[0]
        holder[0] = null
        try { p?.cancelAuthentication() } catch (_: Exception) {}
        promptAt = 0L
        checking = false
        BioGate.end()
    }

    fun tryBiometric() {
        val act = activity ?: return
        if (!bioUsable || unlocked || promptStillRunning() || BioGate.busy()) return
        if (act.isFinishing || act.isDestroyed) return
        val id = ++gen[0]
        promptAt = android.os.SystemClock.elapsedRealtime()
        checking = true
        hint = null
        launchBiometric(
            activity = act,
            negativeText = if (hasPin) "ورود با رمز" else "انصراف",
            onCreated = { p -> if (id == gen[0]) holder[0] = p },
            onSuccess = success@{
                if (id != gen[0]) return@success
                holder[0] = null
                promptAt = 0L
                checking = false
                promptDoneAt = android.os.SystemClock.elapsedRealtime()
                finishUnlock()
            },
            onFail = fail@{ code ->
                if (id != gen[0]) return@fail
                holder[0] = null
                promptAt = 0L
                checking = false
                promptDoneAt = android.os.SystemClock.elapsedRealtime()
                when (code) {
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON -> {
                        autoAllowed = false
                        if (hasPin) hint = "رمز عددی را وارد کنید"
                    }
                    // قفل موقت یا دائمی اثر انگشت در اثر تلاش‌های زیاد
                    7, 9 -> {
                        autoAllowed = false
                        hint = "اثر انگشت موقتاً قفل شد؛ از رمز عددی استفاده کنید"
                    }
                    // اثر انگشتی ثبت نشده یا سخت‌افزار در دسترس نیست
                    1, 11, 12 -> {
                        autoAllowed = false
                        hint = "اثر انگشت در دسترس نیست؛ از رمز عددی استفاده کنید"
                    }
                    // انصراف سیستم (مثلاً هنگام رفتن به پس‌زمینه)؛ اگر چند بار پشت‌سرهم شد، بس کن
                    5 -> {
                        cancelStrikes++
                        if (cancelStrikes > 2) autoAllowed = false
                    }
                    // انصراف کاربر: دیگر خودکار باز نشود تا رمز را بزند
                    10 -> {
                        autoAllowed = false
                        if (hasPin) hint = "رمز عددی را وارد کنید"
                    }
                    else -> {
                        autoAllowed = false
                        hint = "ورود با اثر انگشت ناموفق بود؛ دوباره تلاش کنید یا رمز بزنید"
                    }
                }
            }
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    // اولین نمایش صفحهٔ قفل: پنجرهٔ اثر انگشت خودکار باز شود
    LaunchedEffect(Unit) {
        if (bioUsable && !unlocked) {
            delay(420)
            if (!unlocked) autoTick++
        }
    }

    // هر بار بازگشت واقعی از پس‌زمینه (نه STOP کوتاه ناشی از خود پنجره)، پنجرهٔ اثر انگشت
    // دوباره خودکار باز می‌شود. اگر پنجرهٔ قبلی گم شده باشد، حالتش پاک می‌شود تا تازه باز شود.
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    stoppedAt = android.os.SystemClock.elapsedRealtime()
                }
                Lifecycle.Event.ON_RESUME -> {
                    val t0 = stoppedAt
                    stoppedAt = 0L
                    if (t0 > 0L && bioUsable && !unlocked) {
                        val now = android.os.SystemClock.elapsedRealtime()
                        val away = now - t0
                        val recentResult = now - promptDoneAt < 2500L
                        // پنجره‌ای که همین چند لحظه پیش باز شده و هنوز باز است دست‌نخورده بماند
                        val stillFresh = checking && promptAt > 0L && now - promptAt < 1500L
                        if (away >= 300L) {
                            // برگشت واقعی به برنامه: اجازهٔ تلاش خودکار دوباره داده می‌شود
                            autoAllowed = true
                            cancelStrikes = 0
                            if (!recentResult && !stillFresh) {
                                if (checking) abortPrompt()
                                BioGate.end()
                                promptAt = 0L
                                checking = false
                                autoTick++
                            }
                        }
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(autoTick) {
        if (autoTick <= 0) return@LaunchedEffect
        // صبر تا Activity واقعاً به RESUMED برسد و صفحهٔ قفل مستقر شود
        var waited = 0
        while (waited < 2400 &&
            !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            delay(120)
            waited += 120
        }
        delay(260)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && !unlocked) {
            tryBiometric()
        }
    }

    // نگهبان: تا وقتی صفحهٔ قفل باز است، اگر پنجرهٔ اثر انگشت به هر دلیلی (انصراف سیستم،
    // تأخیر OEM، برگشت از پس‌زمینه) باز نشده باشد، همان‌جا خودکار بازش می‌کند.
    // با انصراف کاربر یا خطای سخت‌افزار (autoAllowed=false) یا قفل موقت، دیگر اصرار نمی‌کند.
    LaunchedEffect(bioUsable) {
        if (!bioUsable) return@LaunchedEffect
        while (!unlocked) {
            delay(900)
            if (unlocked || !autoAllowed) continue
            val act = activity ?: continue
            if (act.isFinishing || act.isDestroyed) continue
            if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) continue
            if (checking || promptStillRunning() || BioGate.busy()) continue
            val now = android.os.SystemClock.elapsedRealtime()
            if (promptDoneAt > 0L && now - promptDoneAt < 1300L) continue
            tryBiometric()
        }
    }

    // اگر پنجرهٔ اثر انگشت پیگیری‌شده باز نشد، کاربر با دکمهٔ «ورود با اثر انگشت» دوباره امتحان می‌کند؛
    // بازگشت از پس‌زمینه هم خودکار دوباره تلاش می‌کند. تلاش پشت‌سرهم بی‌پایان انجام نمی‌شود.

    // اگر نه رمزی هست و نه اثر انگشتی، صفحهٔ قفل به بن‌بست تبدیل می‌شود؛ برای خروج از بن‌بست باز کن
    LaunchedEffect(bioUsable, hasPin) {
        if (!bioUsable && !hasPin) {
            delay(350)
            finishUnlock()
        }
    }

    fun submitPin(digits: String) {
        if (unlocked) return
        if (verifyPin(digits)) {
            pin = ""
            error = null
            finishUnlock()
        } else {
            pin = ""
            error = "رمز اشتباه است؛ دوباره تلاش کنید"
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(NG.Bg)
            .systemBarsPadding()
    ) {
        AuroraBackdrop()
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White)
                    .border(1.dp, NG.Line2, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painterResource(R.drawable.ic_brand),
                    contentDescription = "نشان آشکار",
                    modifier = Modifier.fillMaxSize().padding(4.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text("آشکار قفل است", fontSize = 20.sp, fontWeight = FontWeight.Black, color = NG.Text)
            Spacer(Modifier.height(4.dp))
            Text(
                if (bioUsable) "با اثر انگشت یا رمز عددی وارد شوید"
                else if (hasPin) "برای ورود رمز عددی را بزنید"
                else "برای ورود هویت خود را تأیید کنید",
                fontSize = 12.sp, color = NG.Muted, textAlign = TextAlign.Center
            )

            if (bioUsable) {
                Spacer(Modifier.height(20.dp))
                val shape = RoundedCornerShape(18.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(
                            Brush.horizontalGradient(listOf(NG.Teal.copy(alpha = 0.22f), NG.Cyan.copy(alpha = 0.12f)))
                        )
                        .border(1.dp, NG.Teal.copy(alpha = 0.4f), shape)
                        .clickable(enabled = unlocked.not()) {
                            // لمس دستی باید همیشه کار کند، حتی اگر پنجرهٔ قبلی نیمه‌کاره مانده باشد
                            abortPrompt()
                            autoAllowed = true
                            cancelStrikes = 0
                            autoTick = 0
                            promptDoneAt = 0L
                            tryBiometric()
                        }
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Fingerprint, null, tint = NG.Teal, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("ورود با اثر انگشت", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NG.Text)
                }
            }

            if (hasPin) {
                Spacer(Modifier.height(22.dp))
                // نقطه‌های رمز از چپ به راست پر می‌شوند
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        repeat(LOCK_PIN_LEN) { i ->
                            val filled = i < pin.length
                            Box(
                                Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (filled) NG.Teal else NG.Glass2)
                                    .border(1.dp, if (filled) NG.Teal else NG.Line2, CircleShape)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    error ?: hint ?: " ",
                    fontSize = 11.5.sp,
                    color = if (error != null) NG.Danger else NG.Muted,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                PinKeypad(
                    onDigit = { d ->
                        // رمز عددی هرگز نباید با باز بودن پنجرهٔ اثر انگشت قفل شود
                        error = null
                        val next = (pin + d).take(LOCK_PIN_LEN)
                        pin = next
                        if (next.length == LOCK_PIN_LEN) submitPin(next)
                    },
                    onBack = {
                        error = null
                        pin = pin.dropLast(1)
                    }
                )
            }
        }
    }
}

@Composable
private fun PinKeypad(onDigit: (String) -> Unit, onBack: () -> Unit) {
    // چیدمان ریاضی از چپ به راست: 1 2 3 / 4 5 6 / 7 8 9 / 0 و پاک‌کردن گوشهٔ راست
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", "⌫")
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        rows.forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                row.forEach { key ->
                    if (key.isEmpty()) {
                        Spacer(Modifier.weight(1f).height(56.dp))
                    } else {
                        val shape = RoundedCornerShape(18.dp)
                        Box(
                            Modifier
                                .weight(1f)
                                .height(56.dp)
                                .clip(shape)
                                .background(NG.Surface.copy(alpha = 0.95f))
                                .border(1.dp, NG.Line2, shape)
                                .clickable {
                                    if (key == "⌫") onBack() else onDigit(key)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (key == "⌫") {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = "پاک کردن",
                                    tint = NG.Muted,
                                    modifier = Modifier.size(21.dp)
                                )
                            } else {
                                Text(
                                    key,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NG.Text
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

/** دیالوگ تعیین/تغییر رمز عددی ۴ رقمی */
@Composable
fun PinSetupDialog(
    title: String,
    onDismiss: () -> Unit,
    onDone: (String) -> Unit
) {
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun digitsOnly(v: String, onSet: (String) -> Unit) {
        onSet(v.filter { it.isDigit() }.take(LOCK_PIN_LEN))
        error = null
    }

    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(NG.Surface)
                .border(1.dp, NG.Line2, shape)
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = NG.Text)
            Spacer(Modifier.height(6.dp))
            Text(
                "یک رمز عددی $LOCK_PIN_LEN رقمی انتخاب کنید. رمز به‌صورت هش امن روی خود گوشی ذخیره می‌شود.",
                fontSize = 11.5.sp, color = NG.Muted, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            PinField("رمز جدید", first) { digitsOnly(it) { v -> first = v } }
            Spacer(Modifier.height(10.dp))
            PinField("تکرار رمز", second) { digitsOnly(it) { v -> second = v } }
            Spacer(Modifier.height(6.dp))
            Text(
                error ?: " ",
                fontSize = 11.5.sp,
                color = if (error != null) NG.Danger else NG.Muted
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton(
                    text = "انصراف",
                    modifier = Modifier.weight(1f)
                ) { onDismiss() }
                PrimaryButton(
                    text = "ذخیره",
                    icon = Icons.Rounded.Lock,
                    modifier = Modifier.weight(1f)
                ) {
                    when {
                        first.length != LOCK_PIN_LEN -> error = "رمز باید $LOCK_PIN_LEN رقم باشد"
                        first != second -> error = "دو رمز یکسان نیستند"
                        else -> onDone(first)
                    }
                }
            }
        }
    }
}

@Composable
private fun PinField(placeholder: String, value: String, onChange: (String) -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(NG.Glass2, NG.Glass)))
            .border(1.dp, NG.Line2, shape)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                if (value.isEmpty()) {
                    Text(placeholder, fontSize = 12.5.sp, color = NG.Faint, maxLines = 1)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword
                    ),
                    textStyle = TextStyle(color = NG.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(NG.Teal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Suppress("unused")
private fun sdkInt(): Int = Build.VERSION.SDK_INT
