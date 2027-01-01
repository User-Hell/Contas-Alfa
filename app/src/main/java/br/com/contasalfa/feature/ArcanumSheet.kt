package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.contasalfa.app.AlfaTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ArcanumSheet(
    onDismissRequest: () -> Unit,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable ColumnScope.() -> Unit)? = null,
    confirmButton: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null,
    scrollKey: Any? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val shopping = LocalShoppingPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = if (shopping) RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp) else AlfaTokens.Sheet,
        dragHandle = {
            if (shopping) Surface(Modifier.padding(top = 10.dp, bottom = 4.dp).size(36.dp, 4.dp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .20f), shape = RoundedCornerShape(2.dp)) {}
            else BottomSheetDefaults.DragHandle()
        },
        containerColor = if (shopping) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        if (content != null) {
            content()
        } else {
            Column(
                Modifier.fillMaxWidth().heightIn(max = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * .88f).dp).navigationBarsPadding().imePadding()
                    .padding(start = AlfaTokens.ScreenPadding, end = AlfaTokens.ScreenPadding, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (title != null) Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Box(Modifier.align(Alignment.CenterStart).padding(end = 54.dp).semantics { heading() }) {
                            ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(
                                fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Start,
                            )) { title() }
                        }
                        if (shopping) {
                            Surface(onClick = onDismissRequest, modifier = Modifier.align(Alignment.CenterEnd).size(48.dp),
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Close, "Fechar painel", Modifier.size(17.dp))
                                }
                            }
                        } else IconButton(onClick = onDismissRequest, modifier = Modifier.align(Alignment.CenterEnd)) {
                            Icon(Icons.Default.Close, "Fechar painel")
                        }
                    }
                if (title != null) HorizontalDivider()
                val scroll = rememberScrollState()
                androidx.compose.runtime.LaunchedEffect(scrollKey) {
                    if (scrollKey != null) scroll.scrollTo(0)
                }
                Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val scope=this
                    androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium) { text?.invoke(scope) }
                    }
                }
                if (confirmButton != null) HorizontalDivider()
                if (confirmButton != null && dismissButton != null && !compactTextSpace()) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
                        Box(Modifier.weight(1f),contentAlignment=Alignment.Center){dismissButton()}
                        Box(Modifier.weight(1.25f)){confirmButton()}
                    }
                } else {
                    confirmButton?.invoke()
                    dismissButton?.invoke()
                }
            }
        }
    }
}

@Composable
internal fun SheetButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (destructive) colors.error else colors.primary,
            contentColor = if (destructive) br.com.contasalfa.app.readableOn(colors.error) else colors.onPrimary,
            disabledContainerColor = colors.onSurface.copy(alpha = .12f),
            disabledContentColor = colors.onSurface.copy(alpha = .45f),
        ),
        content = content,
    )
}
