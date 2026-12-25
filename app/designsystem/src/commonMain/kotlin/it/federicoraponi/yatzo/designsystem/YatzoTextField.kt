package it.federicoraponi.yatzo.designsystem

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Single-line field in the Expressive style. Material keeps the old squared
 * shape as the default even inside MaterialExpressiveTheme, so use this one.
 * The outline is needed: the tonal container alone fades into our background.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YatzoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val scheme = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.border(
            if (focused) 3.dp else 1.5.dp,
            if (focused) scheme.primary else scheme.outline,
            TextFieldDefaults.roundedShape,
        ),
        label = { Text(label) },
        keyboardOptions = keyboardOptions,
        singleLine = true,
        shape = TextFieldDefaults.roundedShape,
        colors = TextFieldDefaults.tonalColors().copy(
            focusedContainerColor = scheme.surfaceBright,
            unfocusedContainerColor = scheme.surfaceBright,
        ),
        interactionSource = interactions,
    )
}
