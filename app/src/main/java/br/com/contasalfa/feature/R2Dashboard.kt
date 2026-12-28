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
    phrase:String?, entries:List<TransactionEntity>, period:br.com.contasalfa.finance.FinancialMonth, add:()->Unit, report:()->Unit,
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
        Button(onClick=add){ Icon(ArcanumLineIcons.Plus,null,Modifier.size(18.dp)); Spacer(Modifier.width(4.dp));Text("Lançar") }
    }
    Surface(shape=look.shape,color=if(coral)look.accent else if(jade)Color(0xff173f37) else look.panel){
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                if(cyan)Box(Modifier.weight(1f)){Kyu()}
                Column(Modifier.weight(if(cyan)1f else 1.25f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    if(jade){
                        Text(if(mascot!=null)"Seu mês com Kyu" else "Seu mês",style=MaterialTheme.typography.titleMedium)
                        phrase?.let {Text(it,style=MaterialTheme.typography.bodySmall)}
                        Button(onClick=add){Icon(ArcanumLineIcons.Plus,null,Modifier.size(18.dp));Spacer(Modifier.width(4.dp));Text("Lançar")}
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
    }else if(entries.isNotEmpty()) R2Activity(look,entries,period)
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


@Composable internal fun R2Activity(look:R2,entries:List<TransactionEntity>,period:br.com.contasalfa.finance.FinancialMonth){
    val days=remember(entries,period){
        val calendar=br.com.contasalfa.finance.ledgerCalendar(period,entries).flatten().filterNotNull()
        calendar.take(calendar.indexOfLast{it.entries.isNotEmpty()}+1)
    }
    if(days.isEmpty())return
    val date=DateTimeFormatter.ofPattern("dd/MM")
    val balance=remember(days){ledgerSeriesValues(days)}
    val amber=look==R2.Amber
    val cyan=look==R2.Cyan
    val accent=if(cyan)look.other else look.accent
    val high=maxOf(1.0,if(amber)0.0 else balance.max().toDouble(),if(amber||cyan)days.maxOf{maxOf(if(amber)it.incomeCents else 0L,it.expenseCents)}.toDouble() else 0.0)
    val low=if(amber)0.0 else minOf(0.0,balance.min().toDouble())
    FinanceCard(compact=true){
        Text(when(look){R2.Amber->"Entradas e saídas";R2.Cyan->"Saídas e saldo";else->"Evolução do saldo"},style=MaterialTheme.typography.titleSmall)
        Canvas(Modifier.fillMaxWidth().height(96.dp).semantics{
            contentDescription=days.mapIndexed{i,day->day.date.format(date)+" · "+if(amber) "Entradas "+formatMoney(day.incomeCents)+" saídas "+formatMoney(day.expenseCents) else "Saldo "+formatMoney(balance[i])}.joinToString()
        }){
            val step=size.width/days.size
            fun y(value:Long)=size.height-5.dp.toPx()-(size.height-10.dp.toPx())*((value-low)/(high-low)).toFloat()
            val zero=y(0L)
            repeat(4){val level=it*size.height/3; drawLine(Color.White.copy(alpha=.08f),Offset(0f,level),Offset(size.width,level))}
            drawLine(Color.White.copy(alpha=.24f),Offset(0f,zero),Offset(size.width,zero))
            fun bar(x:Float,v:Long,tint:Color){
                if(v<=0)return
                val height=(zero-y(v)).coerceAtLeast(1f)
                val width=minOf(step*(if(amber).37f else .61f),24.dp.toPx())
                drawRoundRect(Brush.verticalGradient(listOf(tint,tint.copy(alpha=.28f)),zero-height,zero),
                    Offset(x-width/2,zero-height),Size(width,height),CornerRadius(minOf(4.dp.toPx(),height/2)))
            }
            if(amber||cyan)days.forEachIndexed{i,day->
                if(amber)bar(step*(i+.28f),day.incomeCents,look.signal)
                bar(step*(i+if(amber).72f else .5f),day.expenseCents,look.accent)
            }
            if(!amber){
                val points=balance.mapIndexed{i,value->Offset(step*(i+.5f),y(value))}
                points.zipWithNext().forEach{(a,b)->drawLine(accent,a,b,2.5.dp.toPx(),StrokeCap.Round)}
                points.forEachIndexed{i,pt->if(days[i].entries.isNotEmpty())drawCircle(accent,3.dp.toPx(),pt)}
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            Text(days.first().date.format(date),style=MaterialTheme.typography.labelSmall)
            if(amber||cyan){
                Text("● Saídas",color=look.accent,style=MaterialTheme.typography.labelSmall)
                Text(if(amber)"● Entradas" else "● Saldo",color=if(amber)look.signal else look.other,style=MaterialTheme.typography.labelSmall)
            }
            Text(days.last().date.format(date),style=MaterialTheme.typography.labelSmall)
        }
    }
}
internal fun ledgerSeriesValues(days:List<br.com.contasalfa.finance.CalendarDay>)=
    days.runningFold(0L){sum,day->sum+day.incomeCents-day.expenseCents}.drop(1)
