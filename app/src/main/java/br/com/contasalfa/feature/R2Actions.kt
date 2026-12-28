package br.com.contasalfa.feature

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.*

@Composable
internal fun ContextAction(
    onClick:()->Unit,
    modifier:Modifier=Modifier,
    enabled:Boolean=true,
    shape:Shape=MaterialTheme.shapes.small,
    colors:ButtonColors?=null,
    elevation:ButtonElevation?=null,
    border:BorderStroke?=null,
    contentPadding:PaddingValues=PaddingValues(horizontal=10.dp,vertical=6.dp),
    interactionSource:MutableInteractionSource?=null,
    content:@Composable RowScope.()->Unit
){
    val look=LocalR2.current
    if(look==null) TextButton(onClick,modifier,enabled,shape,colors?:ButtonDefaults.textButtonColors(),
        elevation,border,contentPadding,interactionSource,content)
    else FilledTonalButton(onClick=onClick,modifier=modifier.heightIn(min=44.dp),enabled=enabled,shape=shape,
        colors=colors?:ButtonDefaults.filledTonalButtonColors(containerColor=MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor=MaterialTheme.colorScheme.onSurface),
        elevation=elevation,border=border?:BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),
        contentPadding=contentPadding,interactionSource=interactionSource,content=content)
}
