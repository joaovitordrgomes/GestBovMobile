
package br.com.alura.gestbov.ui.theme

import br.com.alura.gestbov.R
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Rubik = FontFamily(
    Font(R.font.rubik)
)

val Inter = FontFamily(
    Font(R.font.inter)
)

val Esteban = FontFamily(
    Font(R.font.esteban)
)

val Typography = Typography(

    headlineLarge = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp
    ),

    titleLarge = TextStyle(
        fontFamily = Esteban,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp
    ),

    titleMedium = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp
    ),

    bodyLarge = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),

    bodyMedium = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp
    ),

    labelLarge = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp
    ),

    labelMedium = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp
    ),

    labelSmall = TextStyle(
        fontFamily = Rubik,
        fontSize = 14.sp,
        letterSpacing = 0.4.sp
    )
)
