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
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val shopping = LocalShoppingPalette.current || br.com.contasalfa.app.LocalR2.current!=null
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
                Modifier.fillMaxWidth().then(if (shopping) Modifier.heightIn(max = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * .76f).dp) else Modifier).imePadding()
                    .padding(start = AlfaTokens.ScreenPadding, end = AlfaTokens.ScreenPadding, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (title != null) Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Box(Modifier.align(if (shopping) Alignment.CenterStart else Alignment.Center).padding(start = if (shopping) 0.dp else 48.dp, end = 48.dp)) {
                            ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(
                                fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold,
                                textAlign = if (shopping) TextAlign.Start else TextAlign.Center,
                            )) { title() }
                        }
                        if (shopping) {
                            Surface(onClick = onDismissRequest, modifier = Modifier.align(Alignment.CenterEnd).size(32.dp),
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
                if (shopping && title != null) HorizontalDivider()
                Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    text?.invoke(this)
                }
                if (shopping && confirmButton != null) HorizontalDivider()
                confirmButton?.invoke()
                dismissButton?.invoke()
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
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (destructive) colors.error else colors.primary,
            contentColor = if (destructive) colors.onError else colors.onPrimary,
            disabledContainerColor = colors.onSurface.copy(alpha = .12f),
            disabledContentColor = colors.onSurface.copy(alpha = .45f),
        ),
        content = content,
    )
}
