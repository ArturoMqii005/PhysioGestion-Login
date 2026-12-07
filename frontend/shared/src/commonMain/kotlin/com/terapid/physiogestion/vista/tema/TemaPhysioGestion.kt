package com.terapid.physiogestion.vista.tema

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font
import physiogestion.shared.generated.resources.Res
import physiogestion.shared.generated.resources.bricolage_bold
import physiogestion.shared.generated.resources.bricolage_extrabold
import physiogestion.shared.generated.resources.inter_bold
import physiogestion.shared.generated.resources.inter_medium
import physiogestion.shared.generated.resources.inter_regular
import physiogestion.shared.generated.resources.inter_semibold

/**
 * Identidad visual de PhysioGestion (v1.9): modo claro en tonos azules, la paleta que pidió
 * la clínica (misma guía de la web: claros y suaves, solo cambia el tono).
 *
 *  Fondo #F0F5FA · Líneas y bordes #D4E0EC · Agua (bloques) #9EC5EF · Acento #40719D ·
 *  Texto suave #415A70 · Tinta (texto y botones) #1B3349.
 *
 *  Los nombres de siempre se conservan para no mover cada pantalla: [Violeta] es ahora el
 *  azul de acento (rellenos con texto blanco) y [Lila] el mismo azul para texto e íconos.
 *  El coral ([Alerta]) sigue reservado para el dolor alto y los errores.
 */
object ColoresPhysio {
    val Fondo = Color(0xFFF0F5FA)
    val Superficie = Color(0xFFFFFFFF)
    val SuperficieAlta = Color(0xFFE6EEF6)
    val Elevada = Color(0xFFDCE7F2)
    val Borde = Color(0xFFD4E0EC)
    val BordeFuerte = Color(0xFFB8CADC)

    /** Tinta: el azul marino de los textos y los botones principales. */
    val Tinta = Color(0xFF1B3349)
    /** Agua: azul claro para bloques e ilustraciones. */
    val Agua = Color(0xFF9EC5EF)

    val Violeta = Color(0xFF40719D)
    val Lila = Color(0xFF40719D)
    val TinteVioleta = Color(0xFFDCE9F7)

    val Texto = Tinta
    val TextoSecundario = Color(0xFF415A70)
    val TextoTenue = Color(0xFF5E7489)

    val Alerta = Color(0xFFC13B44)
    val AlertaRelleno = Color(0xFFD64550)
    val FondoAlerta = Color(0xFFFCE8E9)
    val Exito = Color(0xFF1C7550)
    val FondoExito = Color(0xFFE1F2E9)
    val Pendiente = Color(0xFF8A5E00)
    val FondoPendiente = Color(0xFFFBEFD2)
    val AzulClaro = Color(0xFF2E6AA6)
    val FondoAzul = Color(0xFFE1ECF8)
    val Durazno = Color(0xFFA4522B)
    val FondoDurazno = Color(0xFFFBEADF)
    /** Índigo legible (antes lavanda): administradores, puntos y datos secundarios. */
    val Lavanda = Color(0xFF4F5BA6)

    /** Botón secundario redondo y fondos de íconos. */
    val AzulProfundo = SuperficieAlta
}

private val esquema = lightColorScheme(
    primary = ColoresPhysio.Violeta,
    onPrimary = Color.White,
    primaryContainer = ColoresPhysio.TinteVioleta,
    onPrimaryContainer = ColoresPhysio.Tinta,
    secondary = ColoresPhysio.Lila,
    onSecondary = Color.White,
    secondaryContainer = ColoresPhysio.Elevada,
    onSecondaryContainer = ColoresPhysio.Texto,
    tertiary = ColoresPhysio.Exito,
    background = ColoresPhysio.Fondo,
    onBackground = ColoresPhysio.Texto,
    surface = ColoresPhysio.Superficie,
    onSurface = ColoresPhysio.Texto,
    surfaceVariant = ColoresPhysio.SuperficieAlta,
    onSurfaceVariant = ColoresPhysio.TextoSecundario,
    surfaceContainerLowest = ColoresPhysio.Superficie,
    surfaceContainerLow = ColoresPhysio.Superficie,
    surfaceContainer = ColoresPhysio.Superficie,
    surfaceContainerHigh = ColoresPhysio.Superficie,
    surfaceContainerHighest = ColoresPhysio.SuperficieAlta,
    inverseSurface = ColoresPhysio.Tinta,
    inverseOnSurface = Color.White,
    outline = ColoresPhysio.BordeFuerte,
    outlineVariant = ColoresPhysio.Borde,
    error = ColoresPhysio.Alerta,
    onError = Color.White,
)

private val formas = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Inter para el texto y Bricolage Grotesque para los títulos (ambas con licencia OFL). */
@Composable
private fun tipografia(): Typography {
    val inter = FontFamily(
        Font(Res.font.inter_regular, FontWeight.Normal),
        Font(Res.font.inter_medium, FontWeight.Medium),
        Font(Res.font.inter_semibold, FontWeight.SemiBold),
        Font(Res.font.inter_bold, FontWeight.Bold),
    )
    val titulos = FontFamily(
        Font(Res.font.bricolage_bold, FontWeight.Bold),
        Font(Res.font.bricolage_extrabold, FontWeight.ExtraBold),
    )
    return remember(inter, titulos) {
        val base = Typography()
        fun TextStyle.texto() = copy(fontFamily = inter)
        fun TextStyle.titulo(tam: Int, interlineado: Int, espaciado: Double) = copy(
            fontFamily = titulos,
            fontWeight = FontWeight.ExtraBold,
            fontSize = tam.sp,
            lineHeight = interlineado.sp,
            letterSpacing = espaciado.em,
        )
        Typography(
            displayLarge = base.displayLarge.titulo(56, 56, -0.035),
            displayMedium = base.displayMedium.titulo(46, 46, -0.035),
            displaySmall = base.displaySmall.titulo(38, 40, -0.03),
            headlineLarge = base.headlineLarge.titulo(34, 38, -0.02),
            headlineMedium = base.headlineMedium.titulo(28, 32, -0.02),
            headlineSmall = base.headlineSmall.titulo(24, 28, -0.015),
            titleLarge = base.titleLarge.titulo(21, 26, -0.01),
            titleMedium = base.titleMedium.texto().copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
            titleSmall = base.titleSmall.texto().copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
            bodyLarge = base.bodyLarge.texto(),
            bodyMedium = base.bodyMedium.texto(),
            bodySmall = base.bodySmall.texto().copy(fontSize = 13.sp, lineHeight = 18.sp),
            labelLarge = base.labelLarge.texto().copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
            labelMedium = base.labelMedium.texto().copy(fontWeight = FontWeight.SemiBold),
            labelSmall = base.labelSmall.texto().copy(fontWeight = FontWeight.SemiBold),
        )
    }
}

@Composable
fun TemaPhysioGestion(contenido: @Composable () -> Unit) {
    MaterialTheme(colorScheme = esquema, typography = tipografia(), shapes = formas, content = contenido)
}
