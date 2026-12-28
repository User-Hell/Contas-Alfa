package br.com.contasalfa.feature

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import br.com.contasalfa.app.*
import br.com.contasalfa.finance.formatMoney

@Composable
internal fun R2Entry(
    look:R2, dedicated:Boolean, steps:List<RegistrationStep>, values:List<String>,
    set:(Int,String)->Unit, edit:(Int)->Unit,
    busy:Boolean, error:String?, impact:String?, alternative:Pair<String,()->Unit>?,
    close:()->Unit, save:()->Unit
) {
    val shown=steps.indices.filter{steps[it].visible(values)}
    val missing=shown.firstOrNull{!steps[it].optional&&!steps[it].answered(values[it])}
    val colors=MaterialTheme.colorScheme
    val amount=values[1].toLongOrNull()?:0L
    val income=!dedicated&&values[0]==steps[0].options[1].value
    val coral=look==R2.Coral
    val jade=look==R2.Jade
    val amber=look==R2.Amber
    val ink=if(coral) Color(0xff1c191d) else colors.onSurface
    @Composable fun KeyPad(){
        Column(Modifier.fillMaxWidth().background(if(jade)look.panel else Color.Transparent,look.shape).padding(if(jade)6.dp else 0.dp),
            verticalArrangement=Arrangement.spacedBy(6.dp)) {
            listOf("1","2","3","4","5","6","7","8","9","00","0","⌫").chunked(3).forEach{keys->
                Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
                    keys.forEach{digit->
                        Surface(onClick={
                            val raw=if(digit=="⌫")values[1].dropLast(1) else (values[1]+digit).trimStart('0')
                            if(raw.isEmpty()||raw.toLongOrNull()!=null && raw.length<=9)set(1,raw)
                        },modifier=Modifier.weight(1f),enabled=!busy,
                            color=if(jade)Color.Transparent else colors.surfaceContainerHigh,
                            shape=RoundedCornerShape(if(coral)9.dp else 14.dp)){
                            Box(Modifier.heightIn(min=if(amber)48.dp else 53.dp)
                                .then(if(look==R2.Cyan)Modifier.background(look.fill()) else Modifier),contentAlignment=Alignment.Center){
                                if(digit=="⌫")Icon(ArcanumLineIcons.Erase,"Apagar último dígito",tint=look.other)
                                else Text(digit,fontSize=20.sp,fontWeight=FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }
    @Composable fun Field(index:Int,modifier:Modifier){
        val step=steps[index]
        val icon=when(step.label){
            "Cartão","Pagamento"->ArcanumLineIcons.Card
            "Data","Outra data"->ArcanumLineIcons.Calendar
            "Categoria"->ArcanumLineIcons.Cart
            "Parcelas","Nº de parcelas"->ArcanumLineIcons.Repeat
            else->ArcanumLineIcons.Edit
        }
        val pastel=coral && index in listOf(2,5)
        val fg=if(pastel) Color(0xff211f2c) else colors.onSurface
        Surface(onClick={edit(index)},modifier=modifier,enabled=!busy,shape=look.shape,
            color=if(!pastel)look.panel else if(index==2)look.other else Color(0xffffe599)){
            Row(Modifier.heightIn(min=62.dp).padding(10.dp),horizontalArrangement=Arrangement.spacedBy(7.dp),verticalAlignment=Alignment.CenterVertically){
                Icon(icon,null,Modifier.size(18.dp),tint=if(pastel)fg else look.accent)
                Column(Modifier.weight(1f)){
                    Text(if(step.label=="Nome"&&!dedicated)"Descrição" else step.label,color=fg.copy(alpha=.78f),style=MaterialTheme.typography.labelSmall)
                    Text(step.display(values[index]).ifBlank{values[index].ifBlank{if(step.optional)"Opcional" else "Escolher"}},color=fg,style=MaterialTheme.typography.labelLarge)
                }
                Icon(ArcanumLineIcons.ChevronRight,null,Modifier.size(14.dp),tint=fg)
            }
        }
    }
    @Composable fun Kind(){
        if(!dedicated)AlfaSegments(steps[0].options.map{it.label},if(income)1 else 0,!busy){set(0,steps[0].options[it].value)}
    }
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            IconButton(onClick=close,enabled=!busy){Icon(ArcanumLineIcons.Back,"Fechar")}
            Text(if(dedicated)"Compra no cartão" else "Lançamento",Modifier.weight(1f),textAlign=TextAlign.Center,style=MaterialTheme.typography.titleMedium)
            IconButton(onClick={edit(1)},enabled=!busy){Icon(ArcanumLineIcons.Edit,"Digitar valor")}
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
            if(jade)Kind()
            Column(Modifier.fillMaxWidth().background(if(coral)look.accent else if(jade)Color(0xff164237) else look.panel,look.shape).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                if(!jade&&look!=R2.Cyan)Kind()
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f),horizontalAlignment=if(jade)Alignment.CenterHorizontally else Alignment.Start){
                        Text(if(dedicated)"Valor total" else if(income)"Valor da receita" else "Valor do gasto",color=ink.copy(alpha=.8f),style=MaterialTheme.typography.labelMedium)
                        Text(formatMoney(amount),fontSize=27.sp,lineHeight=32.sp,fontWeight=FontWeight.SemiBold,color=if(jade||look==R2.Cyan)look.accent else ink)
                    }
                    if(coral&&!dedicated)Surface(onClick={edit(3)},enabled=!busy,color=Color.Black.copy(alpha=.08f),shape=look.shape){
                        Text(steps[3].display(values[3]).ifBlank{"Data"},Modifier.padding(14.dp),color=ink)
                    }
                }
                if(look==R2.Cyan)Kind()
            }
            if(jade)KeyPad()
            val order=if(dedicated)listOf(0,2,3,4) else if(look==R2.Cyan)listOf(3,9,4,2,5,6,7,8) else listOf(2,5,3,9,4,6,7,8)
            order.filter{it in shown&&!(coral&&!dedicated&&it==3)}.chunked(2).forEach{pair->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    pair.forEach{Field(it,Modifier.weight(1f))}
                }
            }
            if(!jade)KeyPad()
            impact?.let{Text(it,style=MaterialTheme.typography.bodyMedium,color=look.other)}
            alternative?.let{OutlinedButton(it.second,Modifier.fillMaxWidth(),enabled=!busy){Text(it.first)}}
        }
        error?.let{Text(it,color=colors.error)}
        Button(onClick={if(missing!=null)edit(missing) else save()},modifier=Modifier.fillMaxWidth().padding(bottom=10.dp).heightIn(min=50.dp),
            enabled=!busy&&amount>0L,shape=if(coral)look.shape else AlfaTokens.Pill){
            Text(when{busy->"Salvando…";missing!=null->"Escolher · "+steps[missing].label;dedicated->"Salvar compra";income->"Salvar receita";else->"Salvar gasto"})
        }
    }
}
