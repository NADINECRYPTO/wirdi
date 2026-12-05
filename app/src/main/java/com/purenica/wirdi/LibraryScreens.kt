package com.purenica.wirdi

import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable fun AppsScreen(vm:WirdiViewModel,ar:Boolean,allowed:Boolean,open:(String)->Unit) {
    val context=LocalContext.current
    val p by vm.preferences.collectAsState()
    val apps by produceState<List<Pair<String,String>>>(emptyList()) {value=withContext(Dispatchers.IO) {
        val pm=context.packageManager
        val phone=pm.resolveActivity(Intent(Intent.ACTION_DIAL),PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        val settings=pm.resolveActivity(Intent(Settings.ACTION_SETTINGS),PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
            .filter { it.activityInfo.packageName !in setOf(context.packageName,phone,settings,"com.android.settings","com.android.phone","com.google.android.dialer","com.android.dialer") && !it.activityInfo.packageName.contains("emergency") }
            .map {it.activityInfo.packageName to it.loadLabel(pm).toString()}.distinctBy {it.first}.sortedBy {it.second}
    } }
    LazyColumn(contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {Text(if(ar)"تطبيقاتي" else "Mes applications",style=MaterialTheme.typography.headlineLarge)
            Text(if(ar)"تذكير اختياري قبل الفتح من وردي فقط. يمكنك دائماً فتح التطبيقات مباشرة. لا نراقب التطبيقات ولا نحجب الهاتف أو الإعدادات." else "Rappel volontaire avant une ouverture depuis Wirdi uniquement. L’ouverture directe des applications reste possible. Aucune surveillance des applications. Téléphone et réglages exclus.")
            Text(if(allowed)if(ar)"الدخول مسموح في وردي" else "Accès autorisé dans Wirdi" else if(ar)"التذكير الاختياري نشط" else "Rappel volontaire actif")
            Row {Switch(p[Keys.suspended]?:false,{vm.set(Keys.suspended,it)});Text(if(ar)"تعليق التذكير" else "Suspendre le rappel",Modifier.padding(12.dp))}
        }
        items(apps,key={it.first}) {(pkg,label)->Card {Row(Modifier.fillMaxWidth().padding(12.dp)) {
            Checkbox(pkg in p[Keys.selected].orEmpty(),{vm.selectApp(pkg)})
            Text(label,Modifier.weight(1f).padding(12.dp))
            TextButton(onClick={if(pkg in p[Keys.selected].orEmpty())open(pkg) else context.packageManager.getLaunchIntentForPackage(pkg)?.let {context.startActivity(it)}}){Text(if(ar)"فتح" else "Ouvrir")}
        }}}
    }
}
@Composable fun DownloadsScreen(catalog:List<Collection>,q:Quran?,ar:Boolean,refresh:Int,play:(Collection,Int)->Unit,message:(String)->Unit) {
    val context=LocalContext.current
    val wm=remember {WorkManager.getInstance(context)}
    val works by wm.getWorkInfosByTagFlow("audio").collectAsState(emptyList())
    val files by produceState<List<File>>(emptyList(),refresh) { value=withContext(Dispatchers.IO) {Downloads.directory(context).listFiles()?.filter {it.extension=="mp3"}.orEmpty()} }
    var selected by remember {mutableStateOf(setOf<String>())}
    val prefs by context.settings.data.collectAsState(initial=androidx.datastore.preferences.core.emptyPreferences())
    val c=catalog.find {it.id==prefs[Keys.reciter]}?:catalog.firstOrNull()
    LazyColumn(contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item {Text(if(ar)"التنزيلات" else "Téléchargements",style=MaterialTheme.typography.headlineLarge);Text("${files.sumOf {it.length()}/1_048_576} Mo")}
        items(works.filter {!it.state.isFinished},key={it.id}) {w->Card {Column(Modifier.padding(16.dp)) {
            Text(if(ar)"تنزيل مجدول / جارٍ" else "Téléchargement planifié / en cours")
            val total=w.progress.getLong("total",0);val bytes=w.progress.getLong("bytes",0)
            if(total>0)LinearProgressIndicator(progress={(bytes.toFloat()/total).coerceIn(0f,1f)}) else LinearProgressIndicator()
            Text("${bytes/1024} Ko");TextButton(onClick={wm.cancelWorkById(w.id)}){Text(if(ar)"إلغاء" else "Annuler")}
        }}}
        items(works.filter {it.state==androidx.work.WorkInfo.State.FAILED},key={it.id}) {w->Text(w.outputData.getString("error")?:if(ar)"فشل التنزيل، أعد اختيار السورة للمحاولة" else "Échec : sélectionnez de nouveau la sourate pour réessayer.")}
        items(files,key={it.name}) {f->
            val parts=f.nameWithoutExtension.split('-');val collection=catalog.find {it.collectionId==parts.firstOrNull()?.toIntOrNull()};val s=parts.getOrNull(1)?.toIntOrNull()
            Card {Column(Modifier.padding(16.dp)) {Text((q?.surahs?.find {it.id==s}?.name?:f.name)+" · "+collection?.name.orEmpty());Text("${f.length()/1024} Ko")
                Row {TextButton(onClick={if(collection!=null && s!=null)play(collection,s)}){Text(if(ar)"تشغيل" else "Écouter")};TextButton(onClick={f.delete()}){Text(if(ar)"حذف" else "Supprimer")}}
            }}
        }
        item {Text(if(ar)"اختر سوراً للتنزيل" else "Sélectionner des sourates à télécharger");Text(c?.name.orEmpty());Button(onClick={c?.let {collection->selected.forEach {Downloads.enqueue(context,collection,it.toInt(),prefs[Keys.wifi]?:true)};selected=emptySet();message(if(ar)"تمت جدولة التنزيلات" else "Téléchargements planifiés")}},enabled=selected.isNotEmpty()){Text(if(ar)"تنزيل الاختيار" else "Télécharger la sélection")}}
        items(c?.surahs.orEmpty(),key={it}) {s->Row {Checkbox(s.toString() in selected,{selected=if(it)selected+s.toString() else selected-s.toString()});Text(q?.surahs?.find {it.id==s}?.name?:"$s",Modifier.padding(12.dp))}}
    }
}
