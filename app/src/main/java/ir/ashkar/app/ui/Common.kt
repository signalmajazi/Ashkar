package ir.ashkar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

fun bytesText(v: Long): String {
    if (v <= 0) return "0"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var x = v.toDouble()
    var i = 0
    while (x >= 1024 && i < units.size - 1) { x /= 1024; i++ }
    return String.format(Locale.US, if (x >= 100 || i == 0) "%.0f %s" else "%.1f %s", x, units[i])
}

fun speedText(perSec: Long): String = if (perSec <= 0) "—" else bytesText(perSec) + "/s"

private val CardShape = RoundedCornerShape(18.dp)
private val BigCardShape = RoundedCornerShape(24.dp)

/** پس‌زمینهٔ «aurora + mesh» */
@Composable
fun AuroraBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .background(NG.Bg)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(NG.Cyan.copy(alpha = 0.13f), NG.Violet.copy(alpha = 0.07f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.04f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.12f, size.height * 0.04f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(NG.Teal.copy(alpha = 0.10f), NG.Blue.copy(alpha = 0.06f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.92f),
                        radius = size.width * 0.7f
                    ),
                    radius = size.width * 0.7f,
                    center = Offset(size.width * 0.92f, size.height * 0.92f)
                )
            }
    )
}

/** کارت شیشه‌ای پایه: گرادیان سطح، قاب نازک، درخشش لبهٔ بالا */
@Composable
fun NgCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    big: Boolean = false,
    action: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = if (big) BigCardShape else CardShape
    Column(
        modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .shadow(if (big) 18.dp else 12.dp, shape, ambientColor = NG.Shadow, spotColor = NG.Shadow)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(NG.Surface2.copy(alpha = 0.94f), NG.Surface.copy(alpha = 0.88f)),
                    start = Offset(0f, 0f), end = Offset(0f, 900f)
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(listOf(NG.Line3.copy(alpha = 0.55f), NG.Line, NG.Line)),
                shape
            )
            .drawBehind {
                // درخشش شیشه‌ای در لبهٔ بالا
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(NG.Glass2, Color.Transparent),
                        startY = 0f, endY = 52.dp.toPx()
                    ),
                    size = Size(size.width, 52.dp.toPx())
                )
            }
            .padding(if (big) 20.dp else 16.dp)
    ) {
        if (title != null || action != null) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (title != null) {
                    Box(
                        Modifier
                            .size(width = 4.dp, height = 17.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.verticalGradient(listOf(NG.Teal, NG.Cyan)))
                    )
                    Spacer(Modifier.width(9.dp))
                    if (icon != null) {
                        Icon(icon, contentDescription = null, tint = NG.Teal, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(7.dp))
                    }
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        color = NG.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                action?.invoke(this)
            }
        }
        content()
    }
}

/** دکمهٔ اصلی شیشه‌ای: گرادیان فیروزه‌ای + درخشش رویی + قاب روشن */
@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .height(48.dp)
            .then(
                if (enabled) Modifier.shadow(
                    16.dp, shape,
                    ambientColor = NG.Cyan.copy(alpha = 0.45f),
                    spotColor = NG.Cyan.copy(alpha = 0.45f)
                ) else Modifier
            )
            .clip(shape)
            .background(
                if (enabled) Brush.linearGradient(NG.TealGradient)
                else Brush.linearGradient(listOf(NG.Surface3, NG.Surface3))
            )
            .drawBehind {
                // لایهٔ شیشه‌ای: نیمهٔ بالا روشن‌تر
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.02f)),
                        startY = 0f, endY = size.height * 0.55f
                    ),
                    size = Size(size.width, size.height * 0.55f)
                )
            }
            .border(
                1.dp,
                if (enabled) Color.White.copy(alpha = 0.42f) else NG.Line2,
                shape
            )
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    icon, contentDescription = null,
                    tint = if (enabled) NG.OnAccent else NG.Faint,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) NG.OnAccent else NG.Faint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** دکمهٔ ثانویهٔ شیشه‌ای: سطح نیمه‌شفاف، درخشش لبه، قاب روشن */
@Composable
fun GhostButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    val fg = when {
        !enabled -> NG.Faint
        danger -> NG.Danger
        else -> NG.Text
    }
    val bg = when {
        danger -> Brush.linearGradient(
            listOf(NG.Danger.copy(alpha = 0.20f), NG.Danger.copy(alpha = 0.08f))
        )
        else -> Brush.linearGradient(listOf(NG.Glass3, NG.Glass))
    }
    val border = when {
        danger -> NG.Danger.copy(alpha = 0.42f)
        else -> NG.Line3.copy(alpha = 0.72f)
    }
    Box(
        modifier
            .height(46.dp)
            .clip(shape)
            .background(bg)
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
                        startY = 0f, endY = size.height * 0.5f
                    ),
                    size = Size(size.width, size.height * 0.5f)
                )
            }
            .border(1.dp, border, shape)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text, style = MaterialTheme.typography.labelLarge, color = fg,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** دکمهٔ ریز شیشه‌ای */
@Composable
fun MiniButton(
    text: String,
    icon: ImageVector? = null,
    tint: Color = NG.Muted,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .height(32.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(NG.Glass2, NG.Glass)))
            .border(1.dp, NG.Line2, shape)
            .clickable { onClick() }
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = tint,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusChip(text: String, tone: Color = NG.Muted, icon: ImageVector? = null, compact: Boolean = false) {
    val shape = CircleShape
    Row(
        Modifier
            .height(if (compact) 25.dp else 30.dp)
            .clip(shape)
            .background(tone.copy(alpha = 0.12f))
            .border(1.dp, tone.copy(alpha = 0.38f), shape)
            .padding(horizontal = if (compact) 8.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(if (compact) 11.dp else 13.dp))
            Spacer(Modifier.width(if (compact) 4.dp else 5.dp))
        }
        Text(text, fontSize = if (compact) 10.sp else 11.5.sp, fontWeight = FontWeight.Bold, color = tone, maxLines = 1)
    }
}

@Composable
fun MetricCard(
    label: String,
    value: String,
    foot: String? = null,
    icon: ImageVector,
    tone: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(NG.Surface2, NG.Surface), start = Offset(0f, 0f), end = Offset(0f, 420f)))
            .border(1.dp, NG.Line, shape)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(tone.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(9.dp))
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NG.Muted, maxLines = 1)
        }
        Spacer(Modifier.height(7.dp))
        Text(value, style = Mono.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold), color = NG.Text, maxLines = 1)
        if (foot != null) {
            Spacer(Modifier.height(2.dp))
            Text(foot, fontSize = 10.5.sp, color = NG.Faint, maxLines = 1)
        }
    }
}

@Composable
fun NgProgress(percent: Int, height: Dp = 8.dp) {
    val p = (percent.coerceIn(0, 100)) / 100f
    val colors = when {
        percent >= 90 -> NG.BadGradient
        percent >= 75 -> NG.BusyGradient
        else -> listOf(NG.Teal, NG.Cyan)
    }
    Box(Modifier.fillMaxWidth().height(height).clip(CircleShape).background(NG.Line)) {
        Box(Modifier.fillMaxWidth(p).height(height).clip(CircleShape).background(Brush.horizontalGradient(colors)))
    }
}

@Composable
fun EmptyBox(text: String, padding: Dp = 24.dp) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(shape)
            .background(NG.Void.copy(alpha = 0.30f))
            .drawBehind {
                drawRoundRect(
                    color = NG.Line2,
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f)
                    ),
                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                    size = Size(size.width, size.height)
                )
            }
            .padding(padding),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 12.5.sp, color = NG.Faint, textAlign = TextAlign.Center)
    }
}

@Composable
fun Dot(color: Color, size: Dp = 9.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun LabelValue(label: String, value: String, valueColor: Color = NG.Text) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.5.sp, color = NG.Muted)
        Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
fun NgTag(text: String, tone: Color = NG.Muted) {
    val shape = CircleShape
    Box(
        Modifier
            .clip(shape)
            .background(tone.copy(alpha = 0.14f))
            .border(1.dp, tone.copy(alpha = 0.30f), shape)
            .padding(horizontal = 9.dp, vertical = 2.dp)
    ) {
        Text(text, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = tone, maxLines = 1)
    }
}

@Composable
fun HLine() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(NG.Line))
}

/** نوار بخش‌بندی کوچک با عنوان */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(width = 3.dp, height = 14.dp).clip(RoundedCornerShape(3.dp))
                .background(Brush.verticalGradient(listOf(NG.Teal, NG.Cyan)))
        )
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NG.Muted)
    }
}

/** کادر جست‌وجوی شیشه‌ای */
@Composable
fun NgTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(15.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(NG.Glass2, NG.Glass)))
            .border(1.dp, NG.Line2, shape)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = NG.Muted, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(placeholder, fontSize = 12.5.sp, color = NG.Faint, maxLines = 1)
            }
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = NG.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium
                ),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(NG.Teal),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                androidx.compose.material.icons.Icons.Rounded.Close,
                contentDescription = "پاک کردن",
                tint = NG.Faint,
                modifier = Modifier
                    .size(17.dp)
                    .clickable { onValueChange("") }
            )
        }
    }
}

/** کلید روشن/خاموش شیشه‌ای */
@Composable
fun GlassSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val shape = CircleShape
    Box(
        Modifier
            .size(width = 46.dp, height = 26.dp)
            .clip(shape)
            .background(
                if (checked) Brush.horizontalGradient(listOf(NG.Teal, NG.Cyan))
                else Brush.horizontalGradient(listOf(NG.Glass3, NG.Glass2))
            )
            .border(1.dp, if (checked) Color.White.copy(alpha = 0.35f) else NG.Line2, shape)
            .clickable { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (checked) NG.OnAccent else NG.Muted)
        )
    }
}

/** ردیف انتخاب‌شونده (چیپ) */
@Composable
fun SelectChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = CircleShape
    Box(
        Modifier
            .clip(shape)
            .background(
                if (selected) Brush.horizontalGradient(listOf(NG.Teal, NG.Cyan))
                else Brush.horizontalGradient(listOf(NG.Glass2, NG.Glass))
            )
            .border(1.dp, if (selected) Color.White.copy(alpha = 0.35f) else NG.Line2, shape)
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 7.dp)
    ) {
        Text(
            label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
            color = if (selected) NG.OnAccent else NG.Muted, maxLines = 1
        )
    }
}
