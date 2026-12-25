package it.federicoraponi.yatzo.designsystem

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import it.federicoraponi.yatzo.designsystem.resources.Res
import it.federicoraponi.yatzo.designsystem.resources.google_sans_flex
import org.jetbrains.compose.resources.Font

/**
 * Google Sans Flex, rounded, with Latin characters only and weights 400-800
 * (see licenses/GoogleSansFlex-OFL.txt).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun yatzoTypography(): Typography {
    val family = FontFamily(font(FontWeight.Normal), font(FontWeight.Medium), font(FontWeight.Bold))
    return remember(family) {
        fun TextStyle.strong() = copy(fontWeight = FontWeight.Bold)
        val base = Typography(family)
        base.copy(
            displayLargeEmphasized = base.displayLargeEmphasized.strong(),
            displayMediumEmphasized = base.displayMediumEmphasized.strong(),
            displaySmallEmphasized = base.displaySmallEmphasized.strong(),
            headlineLargeEmphasized = base.headlineLargeEmphasized.strong(),
            headlineMediumEmphasized = base.headlineMediumEmphasized.strong(),
            headlineSmallEmphasized = base.headlineSmallEmphasized.strong(),
            titleLargeEmphasized = base.titleLargeEmphasized.strong(),
            titleMediumEmphasized = base.titleMediumEmphasized.strong(),
            titleSmallEmphasized = base.titleSmallEmphasized.strong(),
            bodyLargeEmphasized = base.bodyLargeEmphasized.strong(),
            bodyMediumEmphasized = base.bodyMediumEmphasized.strong(),
            bodySmallEmphasized = base.bodySmallEmphasized.strong(),
            labelLargeEmphasized = base.labelLargeEmphasized.strong(),
            labelMediumEmphasized = base.labelMediumEmphasized.strong(),
            labelSmallEmphasized = base.labelSmallEmphasized.strong(),
        )
    }
}

@Composable
private fun font(weight: FontWeight) = Font(
    Res.font.google_sans_flex,
    weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)
