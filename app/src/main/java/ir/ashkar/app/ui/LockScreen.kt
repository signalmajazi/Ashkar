package ir.ashkar.app.ui

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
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
import ir.ashkar.app.R
import ir.ashkar.app.core.Prefs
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

private fun launchBiometric(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
    onFail: (String?) -> Unit
) {
    try {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onFail(errString.toString())
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("باز کردن آشکار")
            .setSubtitle("برای ورود، هویت خود را تأیید کنید")
            .setNegativeButtonText("ورود با رمز")
            .setConfirmationRequired(false)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build()
        prompt.authenticate(info)
    } catch (_: Exception) {
        onFail(null)
    }
}

/** صفحهٔ قفل برنامه؛ برای ورود یا اثر انگشت یا رمز عددی لازم است */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    val ctx = LocalContext.current
    val activity = remember(ctx) { ctx.findFragmentActivity() }
    val hasPin = Prefs.lockPinHash.isNotEmpty()
    val bioAllowed = remember { Prefs.lockBiometric && biometricAvailable(ctx) }
    val bioUsable = bioAllowed && activity != null

    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var bioTried by remember { mutableStateOf(false) }

    fun tryBiometric() {
        val act = activity ?: return
        if (!bioUsable || checking) return
        checking = true
        launchBiometric(
            activity = act,
            onSuccess = {
                checking = false
                onUnlock()
            },
            onFail = { msg ->
                checking = false
                // لغو کاربر یا خطای موقت؛ رمز عددی همیشه در دسترس است
                if (msg != null && msg.isNotBlank()) error = null
            }
        )
    }

    LaunchedEffect(Unit) {
        if (bioUsable && !bioTried) {
            bioTried = true
            tryBiometric()
        }
    }

    fun submitPin(digits: String) {
        if (verifyPin(digits)) {
            pin = ""
            error = null
            onUnlock()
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
                        .clickable(enabled = !checking) { tryBiometric() }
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
                Spacer(Modifier.height(8.dp))
                Text(
                    error ?: " ",
                    fontSize = 11.5.sp,
                    color = if (error != null) NG.Danger else NG.Muted,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                PinKeypad(
                    onDigit = { d ->
                        if (!checking) {
                            error = null
                            val next = (pin + d).take(LOCK_PIN_LEN)
                            pin = next
                            if (next.length == LOCK_PIN_LEN) submitPin(next)
                        }
                    },
                    onBack = {
                        if (!checking) {
                            error = null
                            pin = pin.dropLast(1)
                        }
                    }
                )
            }
            if (!bioUsable && !hasPin) {
                Spacer(Modifier.height(18.dp))
                PrimaryButton(
                    text = "تلاش دوباره",
                    icon = Icons.Rounded.Lock,
                    modifier = Modifier.fillMaxWidth()
                ) { tryBiometric() }
            }
        }
    }
}

@Composable
private fun PinKeypad(onDigit: (String) -> Unit, onBack: () -> Unit) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", "⌫")
    )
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

@Suppress("unused")
private fun sdkInt(): Int = Build.VERSION.SDK_INT
