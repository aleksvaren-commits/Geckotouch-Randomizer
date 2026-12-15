package ru.geckotouch.randomizer

import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import ru.geckotouch.randomizer.data.GeneratedNumber
import ru.geckotouch.randomizer.data.RandomizerDatabase
import ru.geckotouch.randomizer.ui.theme.*
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import ru.geckotouch.randomizer.tts.MultiLanguageOfflineTts
import kotlin.random.Random

private const val PREFS = "geckotouch_randomizer"
private data class Words(
    val title:String, val generator:String, val history:String, val settings:String,
    val range:String, val from:String, val to:String, val generate:String, val noRepeat:String,
    val reset:String, val historyTitle:String, val clearHistory:String, val empty:String,
    val settingsTitle:String, val speechLanguage:String, val sound:String, val animation:String,
    val invalid:String, val tooWide:String, val exhausted:String, val restart:String,
    val cancel:String, val clear:String, val result:String, val ready:String, val used:String
)
private val words = mapOf(
    "ru" to Words("Генератор случайных чисел","ГЕНЕРАТОР","ИСТОРИЯ","НАСТРОЙКИ","Диапазон чисел","ОТ","ДО","СГЕНЕРИРОВАТЬ","Не повторять числа в текущем цикле","СБРОСИТЬ ЦИКЛ","История результатов","ОЧИСТИТЬ ИСТОРИЮ","Пока нет результатов","Настройки","Язык озвучивания","Озвучивание результата","Анимация маскота","Укажите целые числа: минимум 1, максимум не меньше минимума","Диапазон не должен превышать 1 000 000 значений","Все числа этого диапазона уже использованы.","Начать новый цикл?","Отмена","Очистить","РЕЗУЛЬТАТ","Готов к генерации","Использовано"),
    "en" to Words("Random number generator","GENERATOR","HISTORY","SETTINGS","Number range","FROM","TO","GENERATE","Do not repeat numbers in this cycle","RESET CYCLE","Results history","CLEAR HISTORY","No results yet","Settings","Speech language","Speak result","Mascot animation","Enter whole numbers: minimum 1, maximum must be at least the minimum","The range must not exceed 1,000,000 values","All numbers in this range have been used.","Start a new cycle?","Cancel","Clear","RESULT","Ready to generate","Used"),
    "de" to Words("Zufallszahlengenerator","GENERATOR","VERLAUF","EINSTELLUNGEN","Zahlenbereich","VON","BIS","GENERIEREN","Zahlen in diesem Durchlauf nicht wiederholen","DURCHLAUF ZURÜCKSETZEN","Ergebnisverlauf","VERLAUF LÖSCHEN","Noch keine Ergebnisse","Einstellungen","Sprache der Sprachausgabe","Ergebnis vorlesen","Maskottchen-Animation","Ganze Zahlen eingeben: Minimum 1, Maximum mindestens gleich Minimum","Der Bereich darf höchstens 1.000.000 Werte enthalten","Alle Zahlen in diesem Bereich wurden verwendet.","Neuen Durchlauf starten?","Abbrechen","Löschen","ERGEBNIS","Bereit","Verwendet"),
    "fr" to Words("Générateur de nombres aléatoires","GÉNÉRATEUR","HISTORIQUE","PARAMÈTRES","Plage de nombres","DE","À","GÉNÉRER","Ne pas répéter les nombres pendant ce cycle","RÉINITIALISER LE CYCLE","Historique des résultats","EFFACER L’HISTORIQUE","Aucun résultat","Paramètres","Langue de lecture","Lire le résultat","Animation de la mascotte","Saisissez des entiers : minimum 1, maximum supérieur ou égal au minimum","La plage ne doit pas dépasser 1 000 000 valeurs","Tous les nombres de cette plage ont été utilisés.","Démarrer un nouveau cycle ?","Annuler","Effacer","RÉSULTAT","Prêt","Utilisés"),
    "zh" to Words("随机数生成器","生成器","历史记录","设置","数字范围","从","到","生成","本轮不重复数字","重置本轮","结果历史","清空历史","暂无结果","设置","语音语言","朗读结果","吉祥物动画","请输入整数：最小值为 1，最大值必须大于或等于最小值","数字范围不能超过 1,000,000 个值","此范围内的数字已全部使用。","开始新一轮？","取消","清空","结果","准备就绪","已使用")
)
private fun localeFor(code:String) = when(code) { "en"->Locale.US; "de"->Locale.GERMANY; "fr"->Locale.FRANCE; "zh"->Locale.SIMPLIFIED_CHINESE; else->Locale("ru","RU") }

class MainActivity : ComponentActivity() {
    private lateinit var offlineTts: MultiLanguageOfflineTts
    private var voiceReady by mutableStateOf(false)
    private var voiceBusy by mutableStateOf(false)
    private var voiceProgress by mutableIntStateOf(0)
    private var voiceStatus by mutableStateOf("Голос ещё не загружен")
    private var voiceError by mutableStateOf<String?>(null)
    private var language="ru"
    private val prefs by lazy { getSharedPreferences(PREFS, MODE_PRIVATE) }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        immersive()
        offlineTts = MultiLanguageOfflineTts(applicationContext)
        val dao=RandomizerDatabase.get(this).historyDao()
        val lang=prefs.getString("language", "ru")?.takeIf { it in setOf("ru", "en", "de", "fr", "zh") } ?: "ru"
        language=lang
        voiceReady = offlineTts.isDownloaded(lang)
        voiceStatus = if (voiceReady) "Голос готов · доступен офлайн" else "Голос ещё не загружен"
        val used=prefs.getString("used","").orEmpty().split(",").mapNotNull{it.toIntOrNull()}.toSet()
        setContent {
            MaterialTheme(colorScheme=lightColorScheme(primary=OfficeGreen,secondary=SGBusGreen,background=BrandWhite,surface=BrandWhite,onSurface=OuterSpace)) {
                RandomizerApp(
                    history=dao.observeAll(), initialLanguage=lang,
                    initialSound=prefs.getBoolean("sound",true), initialAnimation=prefs.getBoolean("animation",true),
                    initialNoRepeat=prefs.getBoolean("no_repeat",false), initialUsed=used,
                    onGenerate={value->lifecycleScope.launch{dao.add(GeneratedNumber(value=value))}},
                    onSpeak={value,code,enabled->
                        // Stop the previous sentence at the moment a new result is generated,
                        // even when sound has just been switched off.
                        val speechRequestId = offlineTts.cancelSpeech()
                        if (enabled) lifecycleScope.launch {
                            try {
                                voiceBusy = true; voiceError = null
                                if (!offlineTts.isDownloaded(code)) {
                                    offlineTts.downloadModel(code) { message, percent -> runOnUiThread {
                                        voiceStatus = message; voiceProgress = percent
                                    } }
                                    voiceReady = true
                                }
                                voiceStatus = "Подготовка голосового движка…"
                                offlineTts.prepare(code)
                                voiceStatus = "Озвучивание результата…"
                                // 'value' is the immutable number snapshot from this tap.
                                offlineTts.speak(code, value.toString(), speechRequestId)
                                voiceStatus = "Голос готов · доступен офлайн"
                            } catch (e: Exception) {
                                if (e.message != "Озвучивание отменено") {
                                    voiceError = e.localizedMessage ?: "Не удалось запустить озвучивание"
                                    voiceStatus = "Ошибка голосового движка"
                                }
                            } finally { voiceBusy = false }
                        }
                    },
                    onVoiceLanguageSelected={code ->
                        language = code
                        voiceReady = offlineTts.isDownloaded(code)
                        voiceError = null
                        voiceProgress = 0
                        voiceStatus = if (voiceReady) "Голос готов · доступен офлайн" else "Голос ещё не загружен"
                    },
                    voiceReady=voiceReady, voiceBusy=voiceBusy, voiceProgress=voiceProgress,
                    voiceStatus=voiceStatus, voiceError=voiceError,
                    onDownloadVoice={
                        val code = language
                        if (!voiceBusy) lifecycleScope.launch {
                            voiceBusy = true; voiceError = null; voiceProgress = 0
                            try {
                                offlineTts.downloadModel(code) { message, percent -> runOnUiThread {
                                    voiceStatus = message; voiceProgress = percent
                                } }
                                voiceReady = true
                                voiceStatus = "Подготовка голосового движка…"
                                offlineTts.prepare(code)
                                voiceStatus = "Голос загружен · готов к работе офлайн"
                            } catch (e: Exception) {
                                voiceError = e.localizedMessage ?: "Не удалось загрузить голос"
                                voiceStatus = "Ошибка загрузки"
                            } finally { voiceBusy = false }
                        }
                    },
                    onTestVoice={
                        val code = language
                        val speechRequestId = offlineTts.cancelSpeech()
                        if (!voiceBusy) lifecycleScope.launch {
                            voiceBusy = true; voiceError = null
                            try {
                                if (!offlineTts.isDownloaded(code)) {
                                    offlineTts.downloadModel(code) { message, percent -> runOnUiThread {
                                        voiceStatus = message; voiceProgress = percent
                                    } }
                                    voiceReady = true
                                }
                                voiceStatus = "Подготовка голосового движка…"
                                offlineTts.prepare(code)
                                voiceStatus = "Проверка воспроизведения…"
                                val phrase = when(code) {
                                    "en" -> "Testing the voice. Geckotouch is ready."
                                    "de" -> "Sprachtest. Geckotouch ist bereit."
                                    "fr" -> "Test de la voix. Geckotouch est prêt."
                                    "zh" -> "语音测试。Geckotouch 已准备就绪。"
                                    else -> "Проверка озвучивания. Голос готов к работе."
                                }
                                offlineTts.speak(code, phrase, speechRequestId)
                                voiceStatus = "Проверка завершена успешно · офлайн"
                            } catch (e: Exception) {
                                voiceError = e.localizedMessage ?: "Не удалось воспроизвести тестовую фразу"
                                voiceStatus = "Ошибка воспроизведения"
                            } finally { voiceBusy = false }
                        }
                    },
                    onClear={lifecycleScope.launch{dao.clear()}},
                    onSave={code,sound,animation,noRepeat,seen->
                        prefs.edit().putString("language",code).putBoolean("sound",sound).putBoolean("animation",animation)
                            .putBoolean("no_repeat",noRepeat).putString("used",seen.joinToString(",")).apply()
                    }
                )
            }
        }
        // Warm the already-downloaded voice in the background on app launch.
        if (voiceReady) lifecycleScope.launch {
            try { offlineTts.prepare(lang) } catch (_: Exception) { /* surfaced on next playback */ }
        }
    }
    private fun immersive(){ @Suppress("DEPRECATION") window.decorView.systemUiVisibility=(View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN) }
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(hasFocus)immersive()}
    override fun onDestroy(){offlineTts.cancelSpeech();offlineTts.close();super.onDestroy()}
}

@Composable private fun RandomizerApp(
    history:Flow<List<GeneratedNumber>>, initialLanguage:String, initialSound:Boolean, initialAnimation:Boolean,
    initialNoRepeat:Boolean, initialUsed:Set<Int>, onGenerate:(Int)->Unit, onSpeak:(Int,String,Boolean)->Unit,
    onVoiceLanguageSelected:(String)->Unit, onClear:()->Unit, onSave:(String,Boolean,Boolean,Boolean,Set<Int>)->Unit,
    voiceReady:Boolean, voiceBusy:Boolean, voiceProgress:Int, voiceStatus:String, voiceError:String?,
    onDownloadVoice:()->Unit, onTestVoice:()->Unit
){
    var minText by remember{mutableStateOf("1")}; var maxText by remember{mutableStateOf("100")}
    var result by remember{mutableIntStateOf(0)}; var hasResult by remember{mutableStateOf(false)}
    var noRepeat by remember{mutableStateOf(initialNoRepeat)}; var used by remember{mutableStateOf(initialUsed)}
    var language by remember{mutableStateOf(initialLanguage)}; var sound by remember{mutableStateOf(initialSound)}
    var animation by remember{mutableStateOf(initialAnimation)}; var screen by remember{mutableStateOf("generator")}
    var error by remember{mutableStateOf<String?>(null)}; var animating by remember{mutableStateOf(false)}
    var clearDialog by remember{mutableStateOf(false)}; var cycleDialog by remember{mutableStateOf(false)}
    val records by history.collectAsState(initial=emptyList()); val w=words[language]?:words.getValue("ru"); val scope= rememberCoroutineScope()
    fun save(){onSave(language,sound,animation,noRepeat,used)}
    fun reset(){used=emptySet();error=null;save()}
    BackHandler(screen!="generator"){screen="generator"}
    Surface(Modifier.fillMaxSize(),color=BrandWhite){
        Column(Modifier.fillMaxSize().padding(horizontal=42.dp,vertical=22.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                Column{Text("Geckotouch",color=OfficeGreen,fontSize=34.sp,fontWeight=FontWeight.ExtraBold);Text(w.title,color=OuterSpace,fontSize=15.sp)}
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Nav(w.generator,screen=="generator"){screen="generator"};Nav("${w.history} (${records.size})",screen=="history"){screen="history"};Nav(w.settings,screen=="settings"){screen="settings"}
                }
            }
            when(screen){
                "history"->HistoryScreen(records,w){clearDialog=true}
                "settings"->SettingsScreen(w,language,{language=it;onVoiceLanguageSelected(it);save()},sound,{sound=it;save()},animation,{animation=it;save()},
                    voiceReady,voiceBusy,voiceProgress,voiceStatus,voiceError,onDownloadVoice,onTestVoice)
                else->GeneratorScreen(w,minText,{minText=it.filter(Char::isDigit).take(10)},maxText,{maxText=it.filter(Char::isDigit).take(10)},result,hasResult,noRepeat,{noRepeat=it;used=emptySet();save()},used.size,error,animating,animation,{
                    val min=minText.toLongOrNull();val max=maxText.toLongOrNull()
                    error=when{min==null||max==null||min<1||max<min||max>Int.MAX_VALUE.toLong()->w.invalid;max-min+1>1_000_000L->w.tooWide;else->null}
                    if(error==null&&min!=null&&max!=null){
                        if(noRepeat&&used.size.toLong()>=max-min+1){cycleDialog=true}
                        else{
                            val next=if(noRepeat){var n:Int;do{n=Random.nextLong(min,max+1).toInt()}while(n in used);n}else Random.nextLong(min,max+1).toInt()
                            result=next;hasResult=true;if(noRepeat)used=used+next;save();onGenerate(next)
                            onSpeak(next,language,sound)
                            animating=animation;scope.launch{if(animation)delay(950);animating=false}
                        }
                    }
                },::reset)
            }
        }
    }
    if(clearDialog)AlertDialog(onDismissRequest={clearDialog=false},title={Text(w.clearHistory)},text={Text("${w.clearHistory}?")},confirmButton={TextButton(onClick={onClear();clearDialog=false}){Text(w.clear)}},dismissButton={TextButton(onClick={clearDialog=false}){Text(w.cancel)}})
    if(cycleDialog)AlertDialog(onDismissRequest={cycleDialog=false},title={Text(w.exhausted)},text={Text(w.restart)},confirmButton={TextButton(onClick={reset();cycleDialog=false}){Text(w.reset)}},dismissButton={TextButton(onClick={cycleDialog=false}){Text(w.cancel)}})
}

@Composable private fun Nav(label:String,selected:Boolean,onClick:()->Unit){TextButton(onClick=onClick){Text(label,color=if(selected)OfficeGreen else OuterSpace,fontWeight=if(selected)FontWeight.Bold else FontWeight.Medium,fontSize=15.sp)}}

@Composable private fun GeneratorScreen(
    w:Words,minText:String,onMin:(String)->Unit,maxText:String,onMax:(String)->Unit,result:Int,hasResult:Boolean,
    noRepeat:Boolean,onNoRepeat:(Boolean)->Unit,usedCount:Int,error:String?,animating:Boolean,animation:Boolean,
    onGenerate:()->Unit,onReset:()->Unit
){
    val scale by animateFloatAsState(if(animating&&animation)1.055f else 1f,tween(450),label="gecko-scale")
    val tilt by animateFloatAsState(if(animating&&animation)-2.5f else 0f,tween(450),label="gecko-tilt")
    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(28.dp),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1.3f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(16.dp),horizontalAlignment=Alignment.CenterHorizontally){
            Text(w.range,color=OuterSpace,fontSize=23.sp,fontWeight=FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(16.dp)){NumberField(w.from,minText,onMin,Modifier.weight(1f));NumberField(w.to,maxText,onMax,Modifier.weight(1f))}
            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(34.dp)).background(SoftGreen),contentAlignment=Alignment.Center){
                Column(horizontalAlignment=Alignment.CenterHorizontally){Text(w.result,color=OfficeGreen,fontSize=20.sp,fontWeight=FontWeight.Bold);AnimatedContent(targetState=if(hasResult)result.toString() else "—",transitionSpec={ (fadeIn(tween(300))+scaleIn(initialScale=.8f, animationSpec=tween(300))) togetherWith fadeOut(tween(160)) },label="number"){Text(it,color=OfficeGreen,fontSize=112.sp,fontWeight=FontWeight.Black,textAlign=TextAlign.Center)};if(animating)Text("●  ●  ●",color=SGBusGreen,fontSize=24.sp) else if(!hasResult)Text(w.ready,color=OuterSpace,fontSize=17.sp)}
            }
            Button(onClick=onGenerate,modifier=Modifier.fillMaxWidth().height(82.dp),shape=RoundedCornerShape(20.dp),colors=ButtonDefaults.buttonColors(containerColor=SGBusGreen,contentColor=Color(0xFF173400))){Text(w.generate,fontSize=25.sp,fontWeight=FontWeight.ExtraBold)}
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Checkbox(noRepeat,onNoRepeat,colors=CheckboxDefaults.colors(checkedColor=OfficeGreen));Text(w.noRepeat,color=OuterSpace,fontSize=17.sp,modifier=Modifier.weight(1f));TextButton(onClick=onReset){Text(w.reset,color=OfficeGreen,fontWeight=FontWeight.Bold)}}
            if(noRepeat)Text("${w.used}: $usedCount",color=OuterSpace,fontSize=14.sp)
            if(error!=null)Text(error,color=MaterialTheme.colorScheme.error,fontSize=16.sp,textAlign=TextAlign.Center)
        }
        Box(Modifier.weight(.85f).fillMaxHeight().padding(8.dp),contentAlignment=Alignment.Center){
            Image(painterResource(R.drawable.gecko_mascot),"Geckotouch mascot",Modifier.fillMaxWidth().fillMaxHeight(.92f).graphicsLayer(scaleX=scale,scaleY=scale,rotationZ=tilt),contentScale=ContentScale.Fit)
        }
    }
}

@Composable private fun NumberField(label:String,value:String,onValue:(String)->Unit,modifier:Modifier=Modifier){Column(modifier){Text(label,color=OuterSpace,fontSize=17.sp,fontWeight=FontWeight.Bold);OutlinedTextField(value,onValue,singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth(),textStyle=LocalTextStyle.current.copy(fontSize=24.sp),shape=RoundedCornerShape(16.dp))}}

@Composable private fun HistoryScreen(records:List<GeneratedNumber>,w:Words,onClear:()->Unit){Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(14.dp)){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text(w.historyTitle,color=OuterSpace,fontSize=30.sp,fontWeight=FontWeight.Bold);TextButton(onClick=onClear){Text(w.clearHistory,color=OfficeGreen,fontWeight=FontWeight.Bold)}};if(records.isEmpty())Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text(w.empty,color=OuterSpace,fontSize=24.sp)}else LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)){items(records,key={it.id}){item->Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SoftGreen).padding(horizontal=24.dp,vertical=14.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text(item.value.toString(),color=OfficeGreen,fontSize=28.sp,fontWeight=FontWeight.Bold);Text(DateFormat.getDateTimeInstance().format(Date(item.createdAt)),color=OuterSpace,fontSize=16.sp)}}}}}

@Composable private fun SettingsScreen(
    w:Words, language:String, onLanguage:(String)->Unit, sound:Boolean, onSound:(Boolean)->Unit,
    animation:Boolean, onAnimation:(Boolean)->Unit, voiceReady:Boolean, voiceBusy:Boolean,
    voiceProgress:Int, voiceStatus:String, voiceError:String?, onDownloadVoice:()->Unit, onTestVoice:()->Unit
){
    Column(Modifier.fillMaxSize().padding(end=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(w.settingsTitle,color=OuterSpace,fontSize=30.sp,fontWeight=FontWeight.Bold)
        Text(w.speechLanguage,color=OuterSpace,fontSize=20.sp,fontWeight=FontWeight.SemiBold)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("ru" to "Русский","en" to "English","de" to "Deutsch","fr" to "Français","zh" to "中文").forEach { (code,label) ->
                FilterChip(selected=language==code,onClick={onLanguage(code)},enabled=true,label={Text(label,fontSize=16.sp)})
            }
        }
        Setting(w.sound,sound,onSound)
        Setting(w.animation,animation,onAnimation)
        HorizontalDivider(color=SoftGreen)
        Text("Голосовая модель · " + when(language) { "en" -> "Kristin · English"; "de" -> "Kerstin · Deutsch"; "fr" -> "Siwis · Français"; "zh" -> "Kokoro · 中文"; else -> "Sveta · Русский" },color=OuterSpace,fontSize=21.sp,fontWeight=FontWeight.Bold)
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(if(voiceReady) "●" else "○",color=if(voiceReady) OfficeGreen else OuterSpace,fontSize=20.sp)
            Text(voiceStatus,color=OuterSpace,fontSize=16.sp)
        }
        if (voiceBusy) LinearProgressIndicator(progress={voiceProgress.coerceIn(0,100)/100f},modifier=Modifier.fillMaxWidth(),color=OfficeGreen)
        if (voiceBusy && voiceProgress>0) Text("$voiceProgress%",color=OuterSpace,fontSize=14.sp)
        if (voiceError!=null) Text("Ошибка: $voiceError",color=MaterialTheme.colorScheme.error,fontSize=15.sp)
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Button(onClick=onDownloadVoice,enabled=!voiceBusy && !voiceReady,colors=ButtonDefaults.buttonColors(containerColor=SGBusGreen,contentColor=Color(0xFF173400))) {
                Text(if(voiceReady) "Голос загружен" else "Скачать голос")
            }
            OutlinedButton(onClick=onTestVoice,enabled=!voiceBusy && voiceReady) { Text("Проверить голос") }
        }
        Text("Голосовая модель загружается отдельно для выбранного языка. После загрузки синтез работает без интернета. Размер моделей зависит от языка; для китайского требуется больше свободного места.",color=OuterSpace.copy(alpha=.78f),fontSize=14.sp)
        Text("Выбранные голоса: Sveta (RU), Kristin (EN), Kerstin (DE), Siwis (FR), Kokoro zf_001 (ZH). Все модели работают локально после загрузки.",color=OuterSpace.copy(alpha=.78f),fontSize=14.sp)
        Text("Версия 0.3.5 · пять офлайн-языков озвучивания",color=OuterSpace.copy(alpha=.65f),fontSize=13.sp)
    }
}
@Composable private fun Setting(label:String,checked:Boolean,onChange:(Boolean)->Unit){Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){Text(label,color=OuterSpace,fontSize=21.sp,modifier=Modifier.weight(1f));Switch(checked,onChange,colors=SwitchDefaults.colors(checkedThumbColor=BrandWhite,checkedTrackColor=OfficeGreen))}}
