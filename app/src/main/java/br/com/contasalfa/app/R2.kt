package br.com.contasalfa.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*

internal enum class R2(val title:String, val canvas:Color, val panel:Color, val accent:Color, val other:Color, val signal:Color) {
    Amber("Âmbar",Color(0xff1d0e08),Color(0xff302019),Color(0xffff873e),Color(0xffffb07f),Color(0xff80dda6)),
    Coral("Coral",Color(0xff151517),Color(0xff242426),Color(0xffffa48e),Color(0xffafb6ff),Color(0xff96e5ca)),
    Jade("Jade",Color(0xff101b1d),Color(0xff1c2b2e),Color(0xff00f2a2),Color(0xff58cfbc),Color(0xff93ffbc)),
    Cyan("Ciano",Color(0xff10272d),Color(0xff17363e),Color(0xff1fddcd),Color(0xffff855c),Color(0xff6ab8ff));
    val radius get() = if(this==Coral) 13.dp else 17.dp
    val shape get() = RoundedCornerShape(radius)
    fun fill(base:Color=panel) = Brush.linearGradient(listOf(
        lerp(base,accent,when(this){Amber -> .054f; Cyan -> .085f; Jade -> .04f; Coral -> 0f}),base))
    fun scheme():ColorScheme {
        val dark=Color(0xff17171b)
        val raised=lerp(panel,Color.White,.065f)
        return darkColorScheme(background=canvas,onBackground=Color(0xfffaf9fa),
            surface=panel,onSurface=Color(0xfffaf9fa),onSurfaceVariant=lerp(panel,Color.White,.71f),
            primary=accent,onPrimary=dark,secondary=other,onSecondary=dark,tertiary=signal,onTertiary=dark,
            surfaceTint=panel,surfaceContainerLowest=canvas,surfaceContainerLow=panel,
            surfaceContainer=panel,surfaceContainerHigh=raised,surfaceContainerHighest=lerp(raised,Color.White,.06f),
            primaryContainer=lerp(panel,accent,.18f),onPrimaryContainer=Color.White,
            secondaryContainer=raised,onSecondaryContainer=Color.White,tertiaryContainer=lerp(panel,signal,.15f),onTertiaryContainer=Color.White,
            surfaceVariant=raised,outline=lerp(panel,Color.White,.36f),outlineVariant=lerp(panel,Color.White,.105f))
    }
}
internal val LocalR2=staticCompositionLocalOf<R2?> { null }
internal val LocalR2Select=staticCompositionLocalOf<((R2?)->Unit)?> { null }
@Composable
internal fun PreviewRoot(content:@Composable ()->Unit) {
    val context=LocalContext.current
    if(context.packageName!="br.com.contasalfa.preview") { content();return }
    val prefs=remember(context){context.getSharedPreferences(if(br.com.contasalfa.DemoEnvironment.active) "r2-demo" else "r2",0)}
    var name by remember { mutableStateOf(prefs.getString("look",R2.Amber.name)) }
    val select:(R2?)->Unit={value->
        name=value?.name?:"custom"
        prefs.edit().putString("look",name).apply()
    }
    CompositionLocalProvider(LocalR2 provides R2.entries.firstOrNull{it.name==name},LocalR2Select provides select,content=content)
}

@Composable
internal fun LookPicker(all:Boolean=false){
    val select=LocalR2Select.current?:return
    val current=LocalR2.current
    Column(Modifier.fillMaxWidth().padding(vertical=4.dp)){
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xff101114)).padding(3.dp)){
            R2.entries.forEach{style->
                val active=style==current
                Column(Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                    .background(if(active) Color(0xff333238) else Color.Transparent)
                    .testTag("look-"+style.name).selectable(active,role=Role.RadioButton){select(style)}
                    .heightIn(min=44.dp),horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.Center){
                    Text(style.title,color=if(active) Color.White else Color(0xffc7c7ce),fontSize=12.sp)
                    Spacer(Modifier.padding(top=3.dp).width(if(active) 41.dp else 8.dp).height(3.dp).background(style.accent,CircleShape))
                }
            }
        }
        if(all) OutlinedButton({select(null)},Modifier.fillMaxWidth()){Text("Usar minhas paletas e tema")}
    }
}

@Composable
internal fun LookNavigation(active:AppTab, options:NavigationOptions, cards:Boolean,
    onCards:()->Unit,onAdd:()->Unit,onSelect:(AppTab)->Unit){
    val look=LocalR2.current?:return
    val standard=options.tabs==NavigationOptions().tabs
    val jade=look==R2.Jade
    val amber=look==R2.Amber
    val tabs=if(standard) listOf(AppTab.HOME,AppTab.SHOPPING,AppTab.PLANNING,AppTab.EXTRACT,AppTab.ANALYSIS) else options.tabs
    val capsule=amber&&options.floating
    Row(Modifier.fillMaxWidth().navigationBarsPadding()
        .padding(horizontal=if(capsule) 16.dp else 0.dp,vertical=if(capsule) 6.dp else 0.dp)
        .background(look.panel,if(capsule) CircleShape else RectangleShape)
        .padding(horizontal=6.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
        tabs.forEach{tab->
            val special=standard&&tab==AppTab.PLANNING
            val add=special&&jade
            val label=if(add)"Novo lançamento" else if(special)"Cartões" else tab.label
            val icon=if(add) ArcanumLineIcons.Plus else if(special) ArcanumLineIcons.Card else tab.icon
            val selected=if(special) cards&&!add else active==tab&&!cards
            val solid=add||amber&&selected
            val tint=if(solid) Color(0xff101416) else if(selected) look.accent else MaterialTheme.colorScheme.onSurfaceVariant
            Column(Modifier.weight(1f).heightIn(min=52.dp)
                .testTag("tab-"+if(special) if(add)"new" else "cards" else tab.route)
                .semantics{contentDescription=label}
                .selectable(selected,role=if(add)Role.Button else Role.Tab){
                    when {add->onAdd();special->onCards();else->onSelect(tab)}
                },horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                Box(Modifier.size(if(add||amber)48.dp else 26.dp)
                    .background(if(solid)look.accent else if(amber)Color.White.copy(alpha=.05f) else Color.Transparent,CircleShape),contentAlignment=Alignment.Center){
                    Icon(icon,null,Modifier.size(if(add)28.dp else 21.dp),tint=tint)
                }
                if(!amber&&!add&&options.labels)Text(label,Modifier.clearAndSetSemantics{},fontSize=10.sp,color=tint,maxLines=1)
            }
        }
    }
}
