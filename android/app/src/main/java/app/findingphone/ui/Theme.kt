package app.findingphone.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes

object Palette {
    val background = Color(0xFF1E1E1E)
    val card = Color(0xFF242424)
    val border = Color(0xFF3A3A3A)
    val primary = Color(0xFFE95420)
    val onPrimary = Color(0xFF1A0802)
    val text = Color(0xFFF2F2F2)
    val textSecondary = Color(0xFFC5C5C5)
    val success = Color(0xFF8AE234)
    val warning = Color(0xFFFCE94F)
    val error = Color(0xFFEF2929)
}

@Composable
fun FinderTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.primary,
            onPrimary = Palette.onPrimary,
            background = Palette.background,
            onBackground = Palette.text,
            surface = Palette.card,
            onSurface = Palette.text,
        ),
        shapes = Shapes(
            small = RoundedCornerShape(3.dp),
            medium = RoundedCornerShape(3.dp),
            large = RoundedCornerShape(3.dp),
        ),
        content = content,
    )
}
