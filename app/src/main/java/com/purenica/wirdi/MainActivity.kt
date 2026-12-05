package com.purenica.wirdi

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.os.*
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.*
import androidx.media3.session.*
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import kotlinx.coroutines.*
import java.time.LocalDate
import java.util.Locale

class MainActivity: ComponentActivity() {
    override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState);setContent { WirdiScreen() } }
}
private val Green=Color(0xFF123F35)
private val Gold=Color(0xFFD3B974)

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun WirdiScreen(vm:WirdiViewModel=viewModel()) {
    val context=LocalContext.current
    val p by vm.preferences.collectAsState(); val q by vm.quran.collectAsState(); val catalog by vm.catalog.collectAsState()
    val history by vm.history.collectAsState(); val bookmarks by vm.bookmarks.collectAsState(); val error by vm.error.collectAsState()
    val ar=p[Keys.language]=="ar"
    fun tr(fr:String,arabic:String)=if(ar)arabic else fr
    val dark=when(p[Keys.theme]) { "dark"->true;"light"->false;else->isSystemInDarkTheme() }
    var page by rememberSaveable { mutableStateOf("home") }
    var readId by rememberSaveable { mutableIntStateOf(0) }
    var verse by rememberSaveable { mutableIntStateOf(1) }
    var query by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var gate by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var playing by remember { mutableStateOf(false) }; var position by remember { mutableLongStateOf(0) };var duration by remember { mutableLongStateOf(0) }
    var title by remember { mutableStateOf("") };var loading by remember { mutableStateOf(false) }
    var downloadRefresh by remember { mutableIntStateOf(0) }
    val scope=rememberCoroutineScope()
    val notificationPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> message=if(granted)tr("Rappels autorisés","تم السماح بالتذكيرات") else tr("Notifications refusées ; Wirdi reste utilisable.","رُفضت الإشعارات؛ يمكنك متابعة استخدام وردي") }
    val chosen=catalog.find { it.id==p[Keys.reciter] } ?: catalog.firstOrNull { it.collectionId==120 } ?: catalog.firstOrNull()
    val selectedSurah=p[Keys.surah]?:1
    val today=WirdPolicy.today()
    val completed=history.any { it.day==today }
    val allowed=WirdPolicy.allowed(today,history.firstOrNull {it.day==today}?.day,p[Keys.suspended]?:false,p[Keys.urgentDay],p[Keys.urgentUntil]?:0,now)
    LaunchedEffect(readId,verse,q) {
        q?.surahs?.find {it.id==readId}?.let {s->
            val valid=verse.coerceIn(1,s.verses.size)
            if(valid!=verse)verse=valid
            vm.set(Keys.surah,s.id);vm.set(Keys.position,valid)
        }
    }
    DisposableEffect(context) {
        val future=MediaController.Builder(context,SessionToken(context,ComponentName(context,PlaybackService::class.java))).buildAsync()
        future.addListener({ try { controller=future.get() } catch(_:Exception) {message=tr("Lecteur indisponible","المشغل غير متاح")} },ContextCompat.getMainExecutor(context))
        onDispose { MediaController.releaseFuture(future) }
    }
    LaunchedEffect(controller) { while(true) {
        controller?.let { playing=it.isPlaying;position=it.currentPosition;duration=it.duration.coerceAtLeast(0);title=it.mediaMetadata.title?.toString().orEmpty();loading=it.playbackState==Player.STATE_BUFFERING
            if(it.playerError!=null) message=tr("Lecture interrompue. Vérifiez la connexion puis réessayez.","انقطعت التلاوة. تحقق من الاتصال ثم أعد المحاولة")
        };now=System.currentTimeMillis();downloadRefresh++;delay(1000)
    } }
    LaunchedEffect(p[Keys.reminder]) { p[Keys.reminder]?.let { Reminders.schedule(context,it) } }
    fun play(c:Collection,s:Int,preview:Boolean=false) {
        val player=controller ?: run {message=tr("Le lecteur démarre…","جار تشغيل المشغل…");return}
        scope.launch {
            val file=Downloads.file(context,c,s)
            val local=withContext(Dispatchers.IO) { file.takeIf { Downloads.usable(it) } }
            if(file.exists() && local==null) {message=tr("Fichier audio corrompu. Supprimez-le dans Téléchargements puis téléchargez-le de nouveau.","ملف صوتي تالف. احذفه من التنزيلات ثم نزله مجدداً.");return@launch}
            val id="${c.id}/$s"
            val saved=context.getSharedPreferences("playback",Context.MODE_PRIVATE)
            val resume=if(!preview && saved.getString("id",null)==id) saved.getLong("position",0) else 0
            val builder=MediaItem.Builder().setMediaId(id).setUri(local?.toURI()?.toString()?:c.url(s))
                .setMediaMetadata(MediaMetadata.Builder().setTitle(q?.surahs?.find {it.id==s}?.name?:"$s").setArtist(c.arabic+" · Warsh").build())
            if(preview){builder.setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setEndPositionMs(20000).build());player.repeatMode=Player.REPEAT_MODE_OFF}
            val item=builder.build()
            player.setMediaItem(item,resume);player.prepare();player.play()
            if(!preview)page="player"
        }
    }
    fun openApp(pkg:String) { try { context.packageManager.getLaunchIntentForPackage(pkg)?.let { context.startActivity(it) } ?: run { message=tr("Application indisponible","التطبيق غير متاح") } }catch(_:Exception){message=tr("Ouverture impossible","تعذر فتح التطبيق")} }
    val colors=if(dark) darkColorScheme(primary=Gold,secondary=Gold,background=Color(0xFF0D211D),surface=Color(0xFF142D27)) else lightColorScheme(primary=Green,secondary=Color(0xFF78602D),background=Color(0xFFFAF7EE),surface=Color(0xFFFFFDF6))
    MaterialTheme(colorScheme=colors) {
      CompositionLocalProvider(LocalLayoutDirection provides if(ar)LayoutDirection.Rtl else LayoutDirection.Ltr) {
       Scaffold(topBar={TopAppBar(title={Column { Text("وِردي",fontWeight=FontWeight.Bold);Text(tr("Par PureNica","من PureNica"),style=MaterialTheme.typography.labelSmall) }},actions={TextButton(onClick={page="settings"}){Text(tr("Réglages","الإعدادات"))}})},bottomBar={
        Column {
            if(title.isNotEmpty()) Surface(tonalElevation=4.dp,onClick={page="player"}) { Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),horizontalArrangement=Arrangement.SpaceBetween) {Text(title,Modifier.weight(1f).padding(12.dp),maxLines=1);TextButton(onClick={controller?.let {if(it.isPlaying)it.pause() else it.play()}}){Text(if(playing)"Ⅱ" else "▶")} } }
            NavigationBar { listOf("home" to tr("Accueil","الرئيسية"),"quran" to tr("Coran","القرآن"),"reciters" to tr("Voix","القراء"),"more" to tr("Plus","المزيد")).forEach { (id,label) -> NavigationBarItem(selected=page==id,onClick={page=id;query=""},icon={Text(when(id){"home"->"⌂";"quran"->"▤";"reciters"->"♫";else->"•••"})},label={Text(label)}) } }
        }
       }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
         if(message!=null || error!=null) Surface(color=MaterialTheme.colorScheme.errorContainer) { Row(Modifier.fillMaxWidth().padding(12.dp)) { Text(message?:error.orEmpty(),Modifier.weight(1f));TextButton(onClick={message=null;vm.error.value=null}){Text("×")} } }
         if(p[Keys.onboarded]!=true) {
          Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Text("وِردي · Wirdi",style=MaterialTheme.typography.headlineLarge,color=MaterialTheme.colorScheme.primary)
            Text(tr("Un moment pour le Coran, chaque jour.","لحظة مع القرآن كل يوم"),style=MaterialTheme.typography.headlineSmall)
            Row { TextButton(onClick={vm.set(Keys.language,"fr")}){Text("Français")};TextButton(onClick={vm.set(Keys.language,"ar")}){Text("العربية")} }
            Text(tr("Warsh ‘an Nafi‘ · lecture hors ligne · sans compte","ورش عن نافع · قراءة دون إنترنت · دون حساب"))
            GoalSettings(vm,ar)
            Text(tr("Votre récitant","قارئك المفضل")); Choice(chosen?.name.orEmpty(),catalog.map {it.id to if(ar)it.arabic else it.name}){vm.set(Keys.reciter,it)}
            Text(tr("Les applications choisies s’ouvrent depuis Wirdi avec un rappel préalable. Leur ouverture directe reste possible. Aucune permission spéciale.","تفتح التطبيقات المختارة من وردي بعد تذكير. يظل فتحها مباشرة ممكناً. لا أذونات خاصة."))
            Button(onClick={vm.set(Keys.onboarded,true);page="apps"},modifier=Modifier.fillMaxWidth()){Text(tr("Commencer et choisir mes applications","ابدأ واختر تطبيقاتك"))}
          }
         } else when(page) {
          "home" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Text(tr("Votre rendez-vous du jour","وردك اليومي"),style=MaterialTheme.typography.headlineMedium)
            Text(LocalDate.now().toString(),color=MaterialTheme.colorScheme.secondary)
            Card(colors=CardDefaults.cardColors(containerColor=if(dark)Color(0xFF204A3F) else Green)) { Column(Modifier.fillMaxWidth().padding(24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(tr("MON WIRD","وردي"),color=Gold,style=MaterialTheme.typography.labelLarge)
                Text(if(completed)tr("Wird accompli 🌿","أتممت وردك 🌿") else tr("${p[Keys.goal]?:1} sourate(s) · "+if(p[Keys.mode]=="listen")"écoute" else "lecture","${p[Keys.goal]?:1} سورة · "+if(p[Keys.mode]=="listen")"استماع" else "قراءة"),color=Color.White,style=MaterialTheme.typography.headlineSmall)
                LinearProgressIndicator(progress={if(completed)1f else 0f},modifier=Modifier.fillMaxWidth(),color=Gold)
                Text(tr("Validation personnelle, sur votre déclaration.","الإتمام بإقرارك الشخصي"),color=Color.White)
            } }
            Button(onClick={readId=p[Keys.surah]?:1;verse=p[Keys.position]?:1;page="quran"},modifier=Modifier.fillMaxWidth()){Text(tr("Lire mon Wird","اقرأ وردي"))}
            OutlinedButton(onClick={chosen?.let {if(selectedSurah in it.surahs)play(it,selectedSurah) else {page="reciters";message=tr("Sourate absente de cette collection","السورة غير متاحة في هذه المجموعة")}}},modifier=Modifier.fillMaxWidth()){Text(tr("Écouter mon Wird","استمع إلى وردي"))}
            Button(onClick={confirm=true},enabled=!completed,modifier=Modifier.fillMaxWidth()){Text(tr("J’ai terminé mon Wird","أتممت وردي"))}
            Text(tr("Applications : ","التطبيقات: ")+if(allowed)tr("accès autorisé dans Wirdi","الدخول مسموح في وردي") else tr("rappel volontaire actif dans Wirdi","التذكير الاختياري نشط في وردي"))
            TextButton(onClick={page="history"}){Text(tr("Voir mon historique","سجل أورادي"))}
          }
          "quran" -> {
            val surah=q?.surahs?.find {it.id==readId}
            if(q==null) Box(Modifier.padding(24.dp)){CircularProgressIndicator()}
            else if(surah==null) LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                item {Text(tr("Coran · Warsh ‘an Nafi‘","القرآن · ورش عن نافع"),style=MaterialTheme.typography.headlineSmall);Text(tr("Quranpedia · édition 2026-12-01","الموسوعة القرآنية · إصدار 2026-12-01"));OutlinedTextField(query,{query=it},label={Text(tr("Nom ou numéro","الاسم أو الرقم"))},modifier=Modifier.fillMaxWidth())}
                if(bookmarks.isNotEmpty())item {Text(tr("Marque-pages","العلامات"));bookmarks.forEach { b -> Row { TextButton(onClick={readId=b.surah;verse=b.verse}) {Text("${q!!.surahs[b.surah-1].name} · ${b.verse}")};TextButton(onClick={vm.removeBookmark(b.key)}){Text("×")} } } }
                items(q!!.surahs.filter {query.isBlank() || it.name.contains(query) || it.id.toString()==query},key={it.id}) { s -> Card(onClick={readId=s.id;verse=1;vm.set(Keys.surah,s.id)}){Row(Modifier.fillMaxWidth().padding(16.dp),horizontalArrangement=Arrangement.SpaceBetween){Text("${s.id}  ${s.name}");Text("${s.verses.size}")}} }
            } else Column(Modifier.fillMaxSize()) {
                Row { TextButton(onClick={readId=0}){Text(tr("Sourates","السور"))};Text(surah.name,Modifier.padding(12.dp)) }
                Choice(tr("Verset $verse","الآية $verse"),surah.verses.map {it.number.toString() to it.number.toString()}) {verse=it.toInt();vm.set(Keys.position,verse);vm.set(Keys.surah,surah.id)}
                Row { TextButton(onClick={vm.bookmark(surah.id,verse)}){Text(tr("Marquer ce verset","حفظ علامة"))};TextButton(onClick={chosen?.let {if(surah.id in it.surahs)play(it,surah.id) else message=tr("Sourate indisponible","السورة غير متاحة")}}){Text(tr("Écouter la sourate","استمع للسورة"))} }
                QuranView(q!!,surah,verse,p[Keys.size]?:30f,dark,Modifier.weight(1f))
            }
          }
          "reciters" -> LazyColumn(contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            item {Text(tr("Les voix de votre Wird","أصوات وردك"),style=MaterialTheme.typography.headlineMedium);Text(tr("17 récitateurs · collections Warsh vérifiées dans le catalogue MP3Quran","17 قارئاً · مجموعات ورش موثقة في دليل MP3Quran"));OutlinedTextField(query,{query=it},label={Text(tr("Rechercher un récitant","ابحث عن قارئ"))},modifier=Modifier.fillMaxWidth());FilterChip(selected=favoritesOnly,onClick={favoritesOnly=!favoritesOnly},label={Text(tr("Favoris","المفضلة"))})}
            items(catalog.filter {(!favoritesOnly || it.id in p[Keys.favorites].orEmpty()) && (it.name.contains(query,true)||it.arabic.contains(query))},key={it.id}) { c -> Card {Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(if(ar)c.arabic else c.name,style=MaterialTheme.typography.titleLarge);Text(c.arabic)
                Text("Warsh ‘an Nafi‘ · ${c.tariqa}");Text("${c.surahs.size}/114 · MP3Quran · #${c.collectionId}")
                Row { TextButton(onClick={vm.favorite(c.id)}){Text(if(c.id in p[Keys.favorites].orEmpty())"★" else "☆")};TextButton(onClick={vm.set(Keys.reciter,c.id)}){Text(if(chosen?.id==c.id)tr("Par défaut ✓","الافتراضي ✓") else tr("Choisir","اختيار"))};TextButton(onClick={play(c,c.surahs.first(),true)}){Text(tr("Extrait 20 s","عينة 20 ث"))} }
                TextButton(onClick={vm.set(Keys.reciter,c.id);page="player"}){Text(tr("Sourates disponibles","السور المتاحة"))}
            }} }
          }
          "player" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
            Text(tr("Écouter","استماع"),style=MaterialTheme.typography.headlineLarge)
            Text(chosen?.let {if(ar)it.arabic else it.name}.orEmpty(),style=MaterialTheme.typography.titleLarge)
            TextButton(onClick={page="reciters"}){Text(tr("Changer de récitant","تغيير القارئ"))}
            Choice(q?.surahs?.find {it.id==selectedSurah}?.name?:"",chosen?.surahs.orEmpty().map {it.toString() to (q?.surahs?.find {s->s.id==it}?.name?:"$it")}){vm.set(Keys.surah,it.toInt())}
            Text(title.ifEmpty {tr("Choisissez une sourate","اختر سورة")},style=MaterialTheme.typography.headlineSmall)
            if(loading)LinearProgressIndicator(Modifier.fillMaxWidth())
            Slider(value=position.toFloat().coerceIn(0f,duration.toFloat().coerceAtLeast(1f)),onValueChange={controller?.seekTo(it.toLong())},valueRange=0f..duration.toFloat().coerceAtLeast(1f))
            Text("${time(position)} / ${time(duration)}")
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) { OutlinedButton(onClick={controller?.seekBack()}){Text("−10 s")};Button(onClick={controller?.let {if(it.isPlaying)it.pause() else if(it.mediaItemCount>0){it.prepare();it.play()}else chosen?.let {c->if(selectedSurah in c.surahs)play(c,selectedSurah)}}}){Text(if(playing)tr("Pause","إيقاف مؤقت") else tr("Lecture","تشغيل"))};OutlinedButton(onClick={controller?.seekForward()}){Text("+10 s")} }
            Button(onClick={chosen?.let {if(selectedSurah in it.surahs)play(it,selectedSurah)}},modifier=Modifier.fillMaxWidth()){Text(tr("Lire cette sélection / Réessayer","تشغيل الاختيار / إعادة المحاولة"))}
            Row { Checkbox(checked=controller?.repeatMode==Player.REPEAT_MODE_ONE,onCheckedChange={controller?.repeatMode=if(it)Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF});Text(tr("Répéter la sourate","تكرار السورة"),Modifier.padding(12.dp)) }
            Choice(tr("Minuterie d’arrêt","مؤقت الإيقاف"),listOf("0" to tr("Désactivée","إيقاف"),"15" to "15 min","30" to "30 min","60" to "60 min")){minutes -> context.startService(Intent(context,PlaybackService::class.java).setAction("timer").putExtra("minutes",minutes.toInt()));message=tr("Minuterie mise à jour","تم تحديث المؤقت")}
            OutlinedButton(onClick={chosen?.let {if(selectedSurah in it.surahs) {Downloads.enqueue(context,it,selectedSurah,p[Keys.wifi]?:true);message=tr("Téléchargement planifié","تمت جدولة التنزيل")}}}){Text(tr("Télécharger la sourate","تنزيل السورة"))}
            Text(tr("Audio par sourate. Pas de synchronisation ni de boucle par verset. Source : MP3Quran.","تلاوة حسب السورة دون مزامنة أو تكرار آية. المصدر: MP3Quran."),style=MaterialTheme.typography.bodySmall)
          }
          "downloads" -> DownloadsScreen(catalog,q,ar,downloadRefresh,{c,s->play(c,s)},{message=it})
          "apps" -> AppsScreen(vm,ar,allowed,{pkg->if(allowed)openApp(pkg) else gate=pkg})
          "history" -> LazyColumn(contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            item {Text(tr("Historique","السجل"),style=MaterialTheme.typography.headlineLarge);Text(tr("Déclarations personnelles · lecture et écoute distinguées","إقرارات شخصية · القراءة والاستماع منفصلان"))}
            item { FlowCalendar(history.map {it.day}.toSet()) }
            if(history.isEmpty())item {Text(tr("Votre premier Wird vous attend.","وردك الأول ينتظرك"))}
            items(history,key={it.day}) {e->Card {Column(Modifier.fillMaxWidth().padding(16.dp)){Text(e.day);Text(if(e.mode=="listen")tr("Écoute","استماع") else tr("Lecture","قراءة"));Text("${e.target} · ${q?.surahs?.find {it.id==e.surah}?.name.orEmpty()}")}}}
          }
          "settings" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(tr("Paramètres","الإعدادات"),style=MaterialTheme.typography.headlineLarge)
            Choice(tr("Langue","اللغة"),listOf("fr" to "Français","ar" to "العربية")){vm.set(Keys.language,it)}
            Choice(tr("Apparence","المظهر"),listOf("system" to tr("Système","النظام"),"light" to tr("Clair","فاتح"),"dark" to tr("Sombre","داكن"))){vm.set(Keys.theme,it)}
            Text(tr("Taille du texte arabe : ${(p[Keys.size]?:30f).toInt()}","حجم الخط العربي: ${(p[Keys.size]?:30f).toInt()}"));Slider(p[Keys.size]?:30f,{vm.set(Keys.size,it)},valueRange=22f..52f)
            GoalSettings(vm,ar)
            Choice(tr("Rappel : ","التذكير: ")+(p[Keys.reminder]?.let {"$it:00"}?:tr("désactivé","متوقف")),listOf("-1" to tr("Désactiver","إيقاف"))+(0..23).map {it.toString() to "$it:00"}) {hour -> val h=hour.toInt();vm.set(Keys.reminder,h);Reminders.schedule(context,h);if(h>=0 && Build.VERSION.SDK_INT>=33)notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)}
            Text(tr("Rappel approximatif selon les économies d’énergie Android.","موعد تقريبي حسب توفير الطاقة في أندرويد"))
            Row {Switch(p[Keys.wifi]?:true,{vm.set(Keys.wifi,it)});Text(tr("Wi-Fi non facturé uniquement","واي فاي غير محسوب فقط"),Modifier.padding(12.dp))}
            TextButton(onClick={page="downloads"}){Text(tr("Gérer le stockage","إدارة التخزين"))}
            Text(tr("Confidentialité : aucun compte, publicité ou mesure d’audience. Historique et réglages conservés sur cet appareil. Les requêtes audio transmettent votre adresse IP à MP3Quran. Effacer les données Android supprime les données locales.","الخصوصية: دون حساب أو إعلانات أو تحليلات. السجل والإعدادات محلية. طلبات الصوت تكشف عنوان IP لموقع MP3Quran. مسح بيانات التطبيق يحذف البيانات المحلية."))
            TextButton(onClick={page="sources"}){Text(tr("Sources et attributions","المصادر والنسب"))}
          }
          "sources" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Text(tr("Sources et attributions","المصادر والنسب"),style=MaterialTheme.typography.headlineMedium)
            Text(tr("Texte : Quranpedia.net (الموسوعة القرآنية), centre Osoul. Dump officiel mushaf 4, version 2026-12-01. Warsh ‘an Nafi‘, numérotation Madani dernier. Édition du Complexe du Roi Fahd selon le fournisseur. Tariqa non explicitée. Aucun texte généré par IA.","النص: الموسوعة القرآنية quranpedia.net، مركز أصول. المصحف 4، إصدار 2026-12-01. ورش عن نافع، العد المدني الأخير. إصدار مجمع الملك فهد حسب المصدر. الطريق غير موثق في الملف. لم يولد النص بالذكاء الاصطناعي."))
            Text("https://api.quranpedia.net/dumps\nhttps://api.quranpedia.net/dumps/LICENSE.md")
            Text(tr("Police : UthmanicWarsh v3.0, fournie par Quranpedia. Texte et marqueurs conservés sans transformation. Relecture éditoriale indépendante à effectuer.","الخط: UthmanicWarsh v3.0 من الموسوعة القرآنية. النص والعلامات دون تغيير. المراجعة المستقلة ما زالت مطلوبة."))
            Text(tr("17 récitateurs, 17 collections Warsh MP3Quran, dont 5 incomplètes. Vérification du catalogue : 2026-12-05. Les droits de copie et liens sont autorisés dans la rubrique Copyrights du fournisseur.","17 قارئاً و17 مجموعة ورش من MP3Quran، منها 5 غير مكتملة. تحقق الدليل: 2026-12-05. سياسة المصدر تسمح بالنسخ واستخدام الروابط."))
            Text("https://www.mp3quran.net/eng/privacy\nhttps://www.mp3quran.net/api/v3/riwayat?language=eng")
            Text(tr("Chaque collection indique les sourates réellement listées et sa tariqa lorsqu’elle est documentée. Aucun alignement par verset n’est revendiqué.","لكل مجموعة قائمة سورها وطريقها إن كان موثقاً. لا توجد مزامنة مع الآيات."))
          }
          else -> Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            listOf("downloads" to tr("Téléchargements","التنزيلات"),"apps" to tr("Mes applications","تطبيقاتي"),"history" to tr("Historique et calendrier","السجل والتقويم"),"settings" to tr("Paramètres","الإعدادات"),"sources" to tr("Sources et attributions","المصادر والنسب")).forEach {(id,label)->OutlinedButton(onClick={page=id},modifier=Modifier.fillMaxWidth()){Text(label)}}
          }
         }
        }
       }
       if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(tr("Confirmer mon Wird","تأكيد إتمام الورد"))},text={Text(tr("Je déclare avoir accompli mon objectif. Cette validation autorise mes applications dans Wirdi jusqu’au prochain jour local.","أقر بإتمام هدفي. يسمح هذا بفتح تطبيقاتي من وردي حتى اليوم المحلي التالي."))},confirmButton={TextButton(onClick={vm.confirm();confirm=false}){Text(tr("Confirmer","تأكيد"))}},dismissButton={TextButton(onClick={confirm=false}){Text(tr("Annuler","إلغاء"))}})
       if(gate!=null)AlertDialog(onDismissRequest={gate=null},title={Text(tr("Prenez un moment pour votre Wird 🌿","خذ لحظة لوردك 🌿"))},text={Text(tr("Ce rappel concerne uniquement l’ouverture depuis Wirdi. L’accès urgent ne valide pas le Wird.","هذا التذكير للفتح من وردي فقط. الدخول العاجل لا يؤكد إتمام الورد."))},confirmButton={Column {
        TextButton(onClick={gate=null;readId=selectedSurah;page="quran"}){Text(tr("Lire mon Wird","قراءة وردي"))}
        TextButton(onClick={gate=null;chosen?.let {if(selectedSurah in it.surahs)play(it,selectedSurah)}}){Text(tr("Écouter mon Wird","استماع وردي"))}
        TextButton(onClick={val pkg=gate;gate=null;vm.urgent();pkg?.let {openApp(it)}}){Text(tr("Accès urgent · 15 minutes","دخول عاجل · 15 دقيقة"))}
        TextButton(onClick={val pkg=gate;gate=null;vm.set(Keys.suspended,true);pkg?.let {openApp(it)}}){Text(tr("Suspendre le rappel","تعليق التذكير"))}
       }},dismissButton={TextButton(onClick={gate=null}){Text(tr("Fermer","إغلاق"))}})
      }
    }
}

private fun time(ms:Long):String=String.format(Locale.ROOT,"%d:%02d",ms/60000,(ms/1000)%60)

@Composable fun Choice(label:String,options:List<Pair<String,String>>,onChoice:(String)->Unit) {
    var expanded by remember {mutableStateOf(false)}
    Box { OutlinedButton(onClick={expanded=true},modifier=Modifier.fillMaxWidth()){Text(label,maxLines=2)};DropdownMenu(expanded,{expanded=false}){options.forEach {(id,name)->DropdownMenuItem(text={Text(name)},onClick={expanded=false;onChoice(id)})}} }
}
@Composable fun GoalSettings(vm:WirdiViewModel,ar:Boolean) {
    val p by vm.preferences.collectAsState()
    Text(if(ar)"الهدف اليومي" else "Objectif quotidien",style=MaterialTheme.typography.titleMedium)
    Choice(if(p[Keys.mode]=="listen")if(ar)"استماع" else "Écoute" else if(ar)"قراءة" else "Lecture",listOf("read" to if(ar)"قراءة" else "Lecture","listen" to if(ar)"استماع" else "Écoute")){vm.set(Keys.mode,it)}
    Choice("${p[Keys.goal]?:1} "+if(ar)"سورة يومياً" else "sourate(s) par jour",(1..10).map {it.toString() to it.toString()}){vm.set(Keys.goal,it.toInt())}
}
@Composable fun QuranView(q:Quran,s:Surah,verse:Int,size:Float,dark:Boolean,modifier:Modifier) {
    val html=remember(s,verse,size,dark) {
        fun escape(t:String)=t.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
        """<!doctype html><html lang="ar" dir="rtl"><head><meta name="viewport" content="width=device-width, initial-scale=1"><style>@font-face{font-family:warsh;src:url('warsh.woff2')}body{font-family:warsh;font-size:${size}px;line-height:2.3;padding:20px;color:${if(dark)"#FAF7EE" else "#123F35"};background:${if(dark)"#0D211D" else "#FAF7EE"}}p{margin:12px 0;text-align:right}a{color:inherit;text-decoration:none}.active{border-right:3px solid #B39A55;padding-right:10px}</style></head><body>"""+
        (if(s.id!=9 && verse==1)"<p>${escape(q.bismillah)}</p>" else "")+s.verses.filter {it.number>=verse}.map {v->"<p id='v${v.number}' class='${if(v.number==verse)"active" else ""}'>${escape(v.text)} ${escape(v.marker)}</p>"}.joinToString("")+"</body></html>"
    }
    AndroidView(factory={c->WebView(c).apply {settings.javaScriptEnabled=false;settings.allowFileAccess=false;settings.allowContentAccess=false;settings.blockNetworkLoads=true;setBackgroundColor(if(dark)android.graphics.Color.rgb(13,33,29) else android.graphics.Color.rgb(250,247,238))}},update={it.loadDataWithBaseURL("file:///android_asset/",html,"text/html","UTF-8","file:///android_asset/#v$verse")},modifier=modifier.fillMaxWidth(),onRelease={it.destroy()})
}
@Composable fun FlowCalendar(days:Set<String>) {
    val month=LocalDate.now().withDayOfMonth(1)
    Column {Text(month.month.toString()+" "+month.year);(1..month.lengthOfMonth()).toList().chunked(7).forEach {week->Row {week.forEach {day->Surface(color=if(month.withDayOfMonth(day).toString() in days)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,modifier=Modifier.padding(2.dp).size(36.dp)){Box(Modifier.padding(8.dp)){Text(day.toString(),fontSize=12.sp)}}}}} }
}
