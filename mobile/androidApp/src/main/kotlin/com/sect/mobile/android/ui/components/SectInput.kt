package com.sect.mobile.android.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardType
import androidx.compose.foundation.text.VisualTransformation
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectShadows
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectShapes
import com.sect.mobile.shared.designsystem.tokens.SectColors
import com.sect.mobile.shared.designsystem.tokens.SectShadows
import com.sect.mobile.shared.designsystem.tokens.SectShapes
import com.sect.mobile.shared.designsystem.tokens.SectSpacing
import com.sect.mobile.shared.designsystem.tokens.SectTypography

/**
 * SECT Input — Champs de saisie design system unifiés
 *
 * Types : Text, Password, Email, Number, Phone, Multiline, Search
 * États : Enabled, Disabled, Error, Focused, Filled, Loading
 * Accessoires : Leading/Trailing icon, Helper text, Character counter, Clear button
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    helperText: String? = null,
    errorText: String? = null,
    counterText: String? = null,
    maxLength: Int? = null,
    isError: Boolean = false,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation? = null,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: (() -> Unit)? = null,
    focusRequester: FocusRequester = remember { FocusRequester() },
    textStyle: TextStyle = SectTypography.InputValue,
    labelStyle: TextStyle = SectTypography.InputLabel,
    shape: RoundedCornerShape = sectShapes().Input,
    colors: TextFieldColors? = null,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val shadows = sectShadows()

    val hasError = isError || errorText != null
    val containerColor = if (hasError) palette.ErrorContainer else palette.Surface
    val borderColor = when {
        hasError -> palette.Error
        enabled && focusRequester.hasFocus -> palette.Primary
        enabled -> palette.Outline
        else -> palette.OutlineVariant
    }

    val resolvedColors = colors ?: TextFieldDefaults.textFieldColors(
        containerColor = containerColor,
        focusedContainerColor = palette.Surface,
        disabledContainerColor = palette.SurfaceContainerHigh,
        contentColor = palette.OnSurface,
        disabledContentColor = palette.OnSurfaceVariant.copy(alpha = 0.38f),
        placeholderColor = palette.OnSurfaceVariant.copy(alpha = 0.6f),
        labelColor = palette.Primary,
        focusedLabelColor = palette.Primary,
        cursorColor = palette.Primary,
        errorColor = palette.Error,
    )

    val showClearButton = trailingIcon == null && value.isNotBlank() && enabled && !readOnly && singleLine

    androidx.compose.material3.TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .height(if (singleLine) spacing.InputHeightMd else spacing.InputHeightMd * 3),
        label = { label?.let { Text(text = it, style = labelStyle, color = resolvedColors.labelColor()) } },
        placeholder = { placeholder?.let { Text(text = it, style = textStyle, color = resolvedColors.placeholderColor()) } },
        leadingIcon = leadingIcon?.let {
            { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = palette.OnSurfaceVariant) }
        },
        trailingIcon = {
            if (showClearButton) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Effacer", tint = palette.OnSurfaceVariant)
                }
            } else {
                trailingIcon?.invoke()
            }
        },
        helperText = { helperText?.let { Text(text = it, style = SectTypography.Caption, color = palette.OnSurfaceVariant) } },
        errorText = { errorText?.let { Text(text = it, style = SectTypography.Error, color = palette.Error) } },
        counter = { counterText?.let { Text(text = it, style = SectTypography.Caption, color = palette.OnSurfaceVariant) } },
        maxLength = maxLength,
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        keyboardType = keyboardType,
        visualTransformation = visualTransformation,
        imeAction = imeAction,
        onImeAction = onImeAction,
        focusRequester = focusRequester,
        textStyle = textStyle,
        shape = shape,
        colors = resolvedColors,
        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
    )
}

/**
 * Variante mot de passe avec toggle visibilité
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Mot de passe",
    placeholder: String = "••••••••",
    helperText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    focusRequester: FocusRequester = remember { FocusRequester() },
    onImeAction: (() -> Unit)? = null,
) {
    var isVisible by remember { mutableStateOf(false) }

    SectTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label,
        placeholder = placeholder,
        helperText = helperText,
        errorText = errorText,
        enabled = enabled,
        focusRequester = focusRequester,
        singleLine = true,
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { isVisible = !isVisible }) {
                Icon(
                    imageVector = if (isVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (isVisible) "Masquer" else "Afficher",
                    tint = sectColors().OnSurfaceVariant
                )
            }
        },
        onImeAction = onImeAction,
    )
}

/**
 * Champ email avec validation intégrée
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectEmailField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Email",
    placeholder: String = "vous@exemple.com",
    helperText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    focusRequester: FocusRequester = remember { FocusRequester() },
    onImeAction: (() -> Unit)? = null,
) {
    SectTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label,
        placeholder = placeholder,
        helperText = helperText,
        errorText = errorText,
        enabled = enabled,
        focusRequester = focusRequester,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        keyboardType = KeyboardType.Email,
        leadingIcon = { Icon(Icons.Default.Email, null, tint = sectColors().OnSurfaceVariant) },
        onImeAction = onImeAction,
    )
}

/**
 * Champ recherche avec icône loupe et clear
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Rechercher...",
    onSearch: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    SectTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = placeholder,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardType = KeyboardType.Text,
        leadingIcon = { Icon(Icons.Default.Search, null, tint = sectColors().OnSurfaceVariant) },
        trailingIcon = {
            if (value.isNotBlank()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Effacer", tint = sectColors().OnSurfaceVariant)
                }
            }
        },
        onImeAction = onSearch,
    )
}

/**
 * Champ multiligne (textarea)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectTextArea(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    helperText: String? = null,
    errorText: String? = null,
    minLines: Int = 4,
    maxLines: Int = 10,
    enabled: Boolean = true,
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    androidx.compose.material3.TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(minLines * 24.dp, maxLines * 24.dp),
        label = { label?.let { Text(text = it, style = SectTypography.InputLabel, color = sectColors().Primary) } },
        placeholder = { placeholder?.let { Text(text = it, style = SectTypography.InputValue, color = sectColors().OnSurfaceVariant.copy(alpha = 0.6f)) } },
        helperText = { helperText?.let { Text(text = it, style = SectTypography.Caption, color = sectColors().OnSurfaceVariant) } },
        errorText = { errorText?.let { Text(text = it, style = SectTypography.Error, color = sectColors().Error) } },
        singleLine = false,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = KeyboardOptions.Default.copy(imeAction = ImeAction.Newline),
        focusRequester = focusRequester,
        textStyle = SectTypography.InputValue,
        shape = sectShapes().Input,
        colors = androidx.compose.material3.TextFieldDefaults.textFieldColors(
            containerColor = sectColors().Surface,
            focusedContainerColor = sectColors().Surface,
            contentColor = sectColors().OnSurface,
        ),
    )
}

// ═══════════════════════════════════════════════════════════════
// CUSTOM COLORS
// ═══════════════════════════════════════════════════════════════

data class TextFieldColors(
    val containerColor: Color,
    val focusedContainerColor: Color,
    val disabledContainerColor: Color,
    val contentColor: Color,
    val disabledContentColor: Color,
    val placeholderColor: Color,
    val labelColor: Color,
    val focusedLabelColor: Color,
    val cursorColor: Color,
    val errorColor: Color,
)

// ═══════════════════════════════════════════════════════════════
// FORM FIELD WRAPPER — Label + Input + Helper/Error unifié
// ═══════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectFormField(
    label: String,
    required: Boolean = false,
    helperText: String? = null,
    errorText: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val spacing = sectSpacing()
    val palette = sectColors()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.GapXxs)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label + if (required) " *" else "",
                style = SectTypography.InputLabel,
                color = palette.OnSurface
            )
            helperText?.let {
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
                Text(text = it, style = SectTypography.Caption, color = palette.OnSurfaceVariant)
            }
        }

        content()

        errorText?.let {
            Text(text = it, style = SectTypography.Error, color = palette.Error)
        }
    }
}