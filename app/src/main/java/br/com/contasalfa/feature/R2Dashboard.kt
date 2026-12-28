package br.com.contasalfa.feature

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import br.com.contasalfa.app.*
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.MonthlyBudget
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.mascot.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun R2Dashboard(
    look:R2, status:MonthlyBudget, mascot:MascotPresentation?, avatar:AvatarStyle,
    phrase:String?, entries:List<TransactionEntity>, add:()->Unit, report:()->Unit,
    plan:()->Unit, cards:(()->Unit)?, settings:()->Unit
){
    val coral=look==R2.Coral
    val jade=look==R2.Jade
    val cyan=look==R2.Cyan
    val colors=MaterialTheme.colorScheme
    val fg=if(coral)Color(0xff1b1719) else colors.onSurface
    val warning=if(coral)Color(0xff682021) else colors.error
    val alert=status.realBalanceCents<0
    val ratio=if(status.neutral||alert)status.label else "${kotlin.math.round(status.arc*100).toInt()}% · ${status.label}"
    @Composable fun Numbers(){
        Text(status.amountLabel,style=MaterialTheme.typography.labelMedium,color=fg)
        Text(formatMoney(status.amountCents),style=MaterialTheme.typography.headlineMedium,color=if(alert)warning else fg)
        Text("Previsto ${formatMoney(status.plannedBalanceCents)}",style=MaterialTheme.typography.bodySmall,color=fg.copy(alpha=.87f))
    }
    @Composable fun Kyu(){
        if(jade&&mascot!=null)MascotAvatar(mascot,Modifier.size(94.dp),framed=false,style=avatar)
        else BudgetDial(status,mascot,avatar)
    }
    if(!jade)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(if(coral)"Resumo mensal" else if(cyan)"Meu saldo" else "Visão geral",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
        Button(onClick=add){ Icon(ArcanumLineIcons.Plus,null,Modifier.size(18.dp)); Text(" Lançar") }
    }
    Surface(shape=look.shape,color=if(coral)look.accent else if(jade)Color(0xff173f37) else look.panel){
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                if(cyan)Box(Modifier.weight(1f)){Kyu()}
                Column(Modifier.weight(if(cyan)1f else 1.25f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    if(jade){
                        Text(if(mascot!=null)"Seu mês com Kyu" else "Seu mês",style=MaterialTheme.typography.titleMedium)
                        phrase?.let {Text(it,style=MaterialTheme.typography.bodySmall)}
                        Button(onClick=add){Icon(ArcanumLineIcons.Plus,null,Modifier.size(18.dp));Text(" Lançar")}
                    }else Numbers()
                }
                if(!cyan)Box(Modifier.weight(1f)){Kyu()}
            }
            if(!jade){
                Text(ratio,style=MaterialTheme.typography.labelMedium,color=if(alert)warning else fg)
                phrase?.let{Text(it,color=fg,style=MaterialTheme.typography.bodySmall)}
            }
            if(coral) R2Totals(status,true)
        }
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        listOf(Triple("Planejar",ArcanumLineIcons.Target,plan),Triple("Análises",ArcanumLineIcons.Chart,report),
            Triple("Ajustes",ArcanumLineIcons.Settings,settings)).plus(
                if(cards!=null)listOf(Triple("Cartões",ArcanumLineIcons.Card,cards)) else emptyList()
            ).forEachIndexed{i,(label,icon,action)->
                Surface(onClick=action,modifier=Modifier.weight(1f),shape=look.shape,
                    color=if(jade&&i==0)look.accent else look.panel){
                    Column(Modifier.padding(vertical=9.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        Icon(icon,null,Modifier.size(21.dp))
                        Text(label,style=MaterialTheme.typography.labelSmall)
                    }
                }
            }
    }
    if(jade){
        FinanceCard{
            Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
                BudgetDial(status,null)
                Column(horizontalAlignment=Alignment.CenterHorizontally){
                    Numbers()
                    Text(ratio,style=MaterialTheme.typography.labelSmall)
                }
            }
        }
    }else if(entries.isNotEmpty()) R2Activity(look,entries)
    if(!coral)R2Totals(status,false)
}

@Composable private fun R2Totals(status:MonthlyBudget,coral:Boolean) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)){
        listOf("Entradas" to status.receivedIncomeCents,"Saídas" to status.cashExpenseCents).forEachIndexed{i,(name,value)->
            Surface(Modifier.weight(1f),shape=MaterialTheme.shapes.medium,
                color=if(!coral)MaterialTheme.colorScheme.surface else if(i==0)Color(0xffafb6ff) else Color(0xffffe599),
                contentColor=if(coral)Color(0xff18171a) else MaterialTheme.colorScheme.onSurface){
                Column(Modifier.padding(10.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Icon(if(i==0)ArcanumLineIcons.Cash else ArcanumLineIcons.Cart,null,Modifier.size(16.dp))
                        Text("  "+name,style=MaterialTheme.typography.labelMedium)
                    }
                    Text(formatMoney(value),style=MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

// Count ledger events only. Cash totals, card payments and the arc come from MonthlyBudget.
@Composable internal fun R2Activity(look:R2,entries:List<TransactionEntity>){
    val counts=remember(entries){entries.groupingBy{it.dateEpochDay}.eachCount()}
    val last=counts.keys.maxOrNull()?:return
    val days=(last-6..last).map{counts[it]?:0}
    val max=days.maxOrNull()!!.coerceAtLeast(1)
    val date=DateTimeFormatter.ofPattern("dd/MM")
    FinanceCard(compact=true){
        Text("Atividade · lançamentos por dia",style=MaterialTheme.typography.labelLarge)
        Canvas(Modifier.fillMaxWidth().height(76.dp).semantics{contentDescription=days.joinToString(" · ")}){
            val step=size.width/7
            val points=days.mapIndexed{i,n->Offset(step*(i+.5f),size.height-5.dp.toPx()-(size.height-10.dp.toPx())*n/max)}
            repeat(4){val y=it*size.height/3; drawLine(Color.White.copy(alpha=.08f),Offset(0f,y),Offset(size.width,y))}
            if(look==R2.Coral||look==R2.Jade){
                points.zipWithNext().forEach{(a,b)->drawLine(look.accent,a,b,3.dp.toPx(),StrokeCap.Round)}
                points.forEach{drawCircle(look.accent,4.dp.toPx(),it)}
            }else points.forEachIndexed{i,pt->
                if(days[i]>0)drawRoundRect(Brush.verticalGradient(listOf(look.accent,look.accent.copy(alpha=.28f)),pt.y,size.height),
                    Offset(pt.x-step*.26f,pt.y),Size(step*.52f,size.height-pt.y),CornerRadius(5.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            Text(LocalDate.ofEpochDay(last-6).format(date),style=MaterialTheme.typography.labelSmall)
            Text("Pico · "+max,style=MaterialTheme.typography.labelSmall)
            Text(LocalDate.ofEpochDay(last).format(date),style=MaterialTheme.typography.labelSmall)
        }
    }
}
