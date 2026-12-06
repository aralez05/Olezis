package com.example.olezis

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Paleta oficial NERV / MAGI-01 (idéntica a eva_theme.rs)
object EvaColors {
    val VoidBg      = Color(0xFF07080B) // Fondo abismo
    val PanelBg     = Color(0xFF0C0F16) // Panel lateral / barras
    val CardBg      = Color(0xFF10141D) // Módulos tácticos
    val InputBg     = Color(0xFF161C28) // Entradas de terminal
    val EvaAmber    = Color(0xFFFF9800) // Ámbar MAGI principal
    val EvaOrange   = Color(0xFFFF5500) // Naranja NERV intenso
    val EvaRed      = Color(0xFFFF2A2A) // Alerta crítica
    val EvaCyan     = Color(0xFF00E5FF) // Telemetría / Red
    val EvaGreen    = Color(0xFF00FF66) // Sincronización OK
    val EvaViolet   = Color(0xFFBA68FF) // Unidad-01 / RAM
    val TextMain    = Color(0xFFF2ECE0) // Blanco cálido HUD
    val TextDim     = Color(0xFF8E94A0) // Etiquetas secundarias
    val GridBorder  = Color(0xFF30261C) // Borde estructural
    val ActiveFill  = Color(0xFF38200A) // Selección activa
    val InBubble    = Color(0xFF121924) // Burbuja entrante chat
    val OutBubble   = Color(0xFF361E0A) // Burbuja saliente chat
}

private val MagiColorScheme = darkColorScheme(
    primary = EvaColors.EvaAmber,
    onPrimary = EvaColors.VoidBg,
    secondary = EvaColors.EvaOrange,
    onSecondary = EvaColors.VoidBg,
    tertiary = EvaColors.EvaCyan,
    background = EvaColors.VoidBg,
    onBackground = EvaColors.TextMain,
    surface = EvaColors.CardBg,
    onSurface = EvaColors.TextMain,
    surfaceVariant = EvaColors.PanelBg,
    onSurfaceVariant = EvaColors.TextDim,
    error = EvaColors.EvaRed,
    outline = EvaColors.GridBorder
)

private val MagiTypography = Typography(
    titleLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 18.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
)

@Composable
fun EvaMagiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MagiColorScheme,
        typography = MagiTypography,
        content = content
    )
}

/** Modificador que dibuja las 4 miras angulares en las esquinas (draw_corner_brackets) */
fun Modifier.magiBrackets(
    color: Color = EvaColors.EvaAmber,
    bracketLength: Dp = 8.dp,
    strokeWidth: Dp = 1.6.dp
): Modifier = this.drawWithContent {
    drawContent()
    val len = bracketLength.toPx()
    val sw = strokeWidth.toPx()
    val w = size.width
    val h = size.height

    // Superior izquierda
    drawLine(color, Offset(0f, 0f), Offset(len, 0f), sw)
    drawLine(color, Offset(0f, 0f), Offset(0f, len), sw)
    // Superior derecha
    drawLine(color, Offset(w, 0f), Offset(w - len, 0f), sw)
    drawLine(color, Offset(w, 0f), Offset(w, len), sw)
    // Inferior izquierda
    drawLine(color, Offset(0f, h), Offset(len, h), sw)
    drawLine(color, Offset(0f, h), Offset(0f, h - len), sw)
    // Inferior derecha
    drawLine(color, Offset(w, h), Offset(w - len, h), sw)
    drawLine(color, Offset(w, h), Offset(w, h - len), sw)
}

/** Barra superior MAGI-01 // NERV con chips de MELCHIOR y BALTHASAR */
@Composable
fun MagiTopBanner(
    username: String,
    baseOnline: Boolean,
    torreOnline: Boolean,
    hasError: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EvaColors.PanelBg)
            .border(1.dp, EvaColors.EvaAmber)
            .magiBrackets(color = EvaColors.EvaOrange, bracketLength = 7.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .background(if (hasError) EvaColors.EvaRed else EvaColors.EvaAmber)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "MAGI-01 // NERV",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = EvaColors.VoidBg
                )
            }

            Text(
                text = if (hasError) "ALERTA: ENLACE" else "OPERADOR: ${username.uppercase()}",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (hasError) EvaColors.EvaRed else EvaColors.EvaGreen
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MagiStatusChip("MELCHIOR [BASE]", baseOnline, Modifier.weight(1f))
            MagiStatusChip("BALTHASAR [ARCH-2]", torreOnline, Modifier.weight(1f))
        }
    }
}

@Composable
fun MagiStatusChip(label: String, online: Boolean, modifier: Modifier = Modifier) {
    val accent = if (online) EvaColors.EvaGreen else EvaColors.EvaRed
    Row(
        modifier = modifier
            .background(EvaColors.CardBg)
            .border(1.dp, accent)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = EvaColors.TextMain,
            maxLines = 1
        )
        Text(
            text = if (online) "ON" else "OFF",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = accent
        )
    }
}

/** Módulo contenedor estilo consola Evangelion (magi_module) */
@Composable
fun MagiModule(
    sysCode: String,
    title: String,
    subtitle: String,
    bigVal: String,
    accent: Color = EvaColors.EvaAmber,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(EvaColors.CardBg)
            .border(1.dp, EvaColors.GridBorder)
            .magiBrackets(color = accent, bracketLength = 8.dp)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .background(accent)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = sysCode,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = EvaColors.VoidBg
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = title.uppercase(),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = EvaColors.TextMain
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = EvaColors.TextDim
                )
            }

            if (bigVal.isNotEmpty()) {
                Text(
                    text = bigVal,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = accent
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = EvaColors.GridBorder, thickness = 1.dp)
        Spacer(modifier = Modifier.height(8.dp))

        content()
    }
}

/** Barra de progreso industrial segmentada (magi_progress_bar) */
@Composable
fun MagiProgressBar(
    fraction: Float,
    accent: Color = EvaColors.EvaAmber,
    modifier: Modifier = Modifier
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(11.dp)
            .background(EvaColors.VoidBg)
            .border(1.dp, EvaColors.GridBorder)
    ) {
        val fillW = (size.width - 2.dp.toPx()) * clamped
        if (fillW > 0f) {
            drawRect(
                color = accent,
                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                size = Size(fillW, size.height - 2.dp.toPx())
            )
        }
        val step = 14.dp.toPx()
        var x = step
        while (x < size.width) {
            drawLine(
                color = EvaColors.VoidBg,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1.dp.toPx()
            )
            x += step
        }
    }
}

/** Botón táctico rectangular con bordes NERV */
@Composable
fun MagiTacticalButton(
    text: String,
    onClick: () -> Unit,
    accent: Color = EvaColors.EvaAmber,
    filled: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val bg = when {
        !enabled -> EvaColors.InputBg
        filled -> accent
        else -> EvaColors.ActiveFill
    }
    val fg = when {
        !enabled -> EvaColors.TextDim
        filled -> EvaColors.VoidBg
        else -> accent
    }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(2.dp),
        border = BorderStroke(1.dp, if (enabled) accent else EvaColors.GridBorder),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = bg, contentColor = fg),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = modifier
    ) {
        Text(
            text = text.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp
        )
    }
}

/** Barra inferior de navegación con códigos [01]..[06] */
@Composable
fun MagiBottomNavBar(
    tabs: List<String>,
    selectedTab: String,
    onSelect: (String) -> Unit
) {
    val codeMap = mapOf(
        "monitor" to "[01]",
        "servicios" to "[02]",
        "consola" to "[03]",
        "vnc" to "[04]",
        "kavita" to "[05]",
        "chat" to "[06]"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(EvaColors.PanelBg)
            .border(1.dp, EvaColors.GridBorder)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tabs.forEach { tab ->
            val active = tab == selectedTab
            val code = codeMap[tab] ?: "[00]"
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(if (active) EvaColors.ActiveFill else EvaColors.CardBg)
                    .border(1.dp, if (active) EvaColors.EvaAmber else EvaColors.GridBorder)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 6.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = code,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = if (active) EvaColors.EvaOrange else EvaColors.TextDim
                )
                Text(
                    text = tab.uppercase(),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = if (active) EvaColors.EvaAmber else EvaColors.TextMain,
                    maxLines = 1
                )
            }
        }
    }
}

/** Avatar hexagonal estilo nodo MAGI (draw_hex_avatar) */
@Composable
fun MagiHexAvatar(title: String, isOnline: Boolean = false, size: Dp = 38.dp) {
    val palette = listOf(
        EvaColors.EvaAmber,
        EvaColors.EvaCyan,
        EvaColors.EvaGreen,
        EvaColors.EvaViolet,
        EvaColors.EvaOrange
    )
    val accent = palette[title.fold(0) { acc, c -> acc + c.code } % palette.size]
    val initials = title.split(" ")
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .take(2)
        .joinToString("")
        .ifEmpty { "?" }

    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val path = Path()
            for (i in 0 until 6) {
                val angle = (PI / 3.0 * i - PI / 6.0).toFloat()
                val x = cx + r * cos(angle)
                val y = cy + r * sin(angle)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color = Color(0xFF161A24))
            drawPath(path, color = accent, style = Stroke(width = 1.5.dp.toPx()))

            if (isOnline) {
                drawCircle(EvaColors.VoidBg, radius = 5.dp.toPx(), center = Offset(this.size.width - 4.dp.toPx(), this.size.height - 4.dp.toPx()))
                drawCircle(EvaColors.EvaGreen, radius = 3.5.dp.toPx(), center = Offset(this.size.width - 4.dp.toPx(), this.size.height - 4.dp.toPx()))
            }
        }
        Text(
            text = initials,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = accent
        )
    }
}