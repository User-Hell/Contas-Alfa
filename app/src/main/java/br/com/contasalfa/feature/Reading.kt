package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.ArcanumLineIcons

/** A section heading and its related command move together as type grows. */
@Composable
internal fun PanelTitle(title:String, icon: ImageVector, action:(@Composable ()->Unit)?=null) {
    val colors=MaterialTheme.colorScheme
    val stack=compactTextSpace()
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(34.dp).background(colors.primary.copy(alpha=.11f),RoundedCornerShape(11.dp)),contentAlignment=Alignment.Center) {
                Icon(icon,null,Modifier.size(19.dp),tint=colors.primary)
            }
            Text(title,Modifier.weight(1f).semantics { heading() },style=MaterialTheme.typography.titleMedium,color=colors.onSurface)
            if(!stack)action?.invoke()
        }
        if(stack)action?.invoke()
    }
}

@Composable
internal fun ReadingNote(text:String,warning:Boolean=false) {
    val colors=MaterialTheme.colorScheme
    val ink=if(warning)colors.error else colors.primary
    Row(Modifier.fillMaxWidth().background(ink.copy(alpha=.075f),RoundedCornerShape(12.dp)).padding(11.dp),
        horizontalArrangement=Arrangement.spacedBy(9.dp)) {
        Icon(if(warning) ArcanumLineIcons.Shield else ArcanumLineIcons.Diagnostic,null,Modifier.size(17.dp),tint=ink)
        Text(text,Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,color=if(warning)ink else colors.onSurfaceVariant)
    }
}

@Composable
internal fun StatusMark(text:String,ink:Color=MaterialTheme.colorScheme.primary) {
    Row(Modifier.background(ink.copy(alpha=.1f),RoundedCornerShape(10.dp)).padding(horizontal=9.dp,vertical=6.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(6.dp).background(ink,RoundedCornerShape(50)))
        Text(text,style=MaterialTheme.typography.labelMedium,color=ink)
    }
}

@Composable
internal fun AmountLine(label:String,value:String,detail:String="",strong:Boolean=false,
    ink:Color=MaterialTheme.colorScheme.onSurface) {
    val colors=MaterialTheme.colorScheme
    @Composable fun Caption(modifier:Modifier){
        Column(modifier,verticalArrangement=Arrangement.spacedBy(2.dp)){
            Text(label,style=if(strong)MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                color=if(strong)colors.onSurface else colors.onSurfaceVariant)
            if(detail.isNotBlank()) Text(detail,style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
        }
    }
    @Composable fun Value() {
        val font = if (strong) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall
        Text(value,style=font.copy(fontFeatureSettings = "tnum"),
            color=ink,fontWeight=FontWeight.SemiBold)
    }
    if(compactTextSpace() || value.length>18) {
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Caption(Modifier.fillMaxWidth())
            Value()
        }
    } else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
        Caption(Modifier.weight(1f))
        Value()
    }
}

@Composable
internal fun PeriodStepper(label:String,previous:String,next:String,
    canBack:Boolean,canAdvance:Boolean,back:()->Unit,advance:()->Unit) {
    val colors=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(colors.surfaceContainerHigh, RoundedCornerShape(14.dp)),
        verticalAlignment=Alignment.CenterVertically) {
        IconButton(onClick=back,enabled=canBack){
            Icon(ArcanumLineIcons.Back,previous,Modifier.size(18.dp))
        }
        Box(Modifier.weight(1f),contentAlignment=Alignment.Center) {
            Text(label,style=MaterialTheme.typography.labelLarge,color=colors.onSurface)
        }
        IconButton(onClick=advance,enabled=canAdvance){
            Icon(ArcanumLineIcons.ChevronRight,next,Modifier.size(18.dp))
        }
    }
}

// A legenda não pode consumir o espaço reservado ao valor ou ao gráfico.
@Composable
internal fun MetricGroup(
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit
) {
    if (compactTextSpace()) {
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content(Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            content(Modifier.weight(1f))
        }
    }
}

/** Transaction and product editors share one disclosure affordance. */
@Composable
internal fun DetailSwitch(
    expanded: Boolean,
    enabled: Boolean,
    closed: String = "Mais detalhes",
    opened: String = "Ocultar detalhes",
    toggle: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = toggle, enabled = enabled, shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerHigh, contentColor = colors.onSurface) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(ArcanumLineIcons.Sliders, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
            Text(if (expanded) opened else closed, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Icon(if (expanded) ArcanumLineIcons.Minus else ArcanumLineIcons.Plus, null, Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun FormLabel(label: String, icon: ImageVector) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(top = 6.dp).semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(17.dp), tint = colors.primary)
        Text(label, style = MaterialTheme.typography.labelLarge, color = colors.onSurface)
    }
}

/** Distinguish a simulated balance from the amount that will actually be posted. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MovementPanel(
    title: String, icon: ImageVector, lines: List<Pair<String, String>>,
    emphasis: Pair<String, String>, modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val ink = colors.primary
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        color = colors.surface, border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.background(colors.primaryContainer, RoundedCornerShape(10.dp)).size(32.dp),
                    contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(18.dp), tint = colors.onPrimaryContainer)
                }
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            }
            lines.forEach { (label, value) ->
                androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(label, Modifier.padding(end = 10.dp), style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant)
                    Text(value, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                Text(emphasis.first, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                Text(emphasis.second, color = ink,
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"))
            }
        }
    }
}
