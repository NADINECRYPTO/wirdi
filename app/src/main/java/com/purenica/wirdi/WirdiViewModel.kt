package com.purenica.wirdi

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class WirdiViewModel(app: Application) : AndroidViewModel(app) {
    val context = app as WirdiApp
    val preferences = context.settings.data.catch { emit(emptyPreferences()) }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyPreferences())
    val history = context.db.journal().history().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val bookmarks = context.db.journal().bookmarks().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val quran = MutableStateFlow<Quran?>(null)
    val catalog = MutableStateFlow<List<Collection>>(emptyList())
    val error = MutableStateFlow<String?>(null)
    init { viewModelScope.launch(Dispatchers.IO) { try { quran.value=Assets.quran(context); catalog.value=Assets.catalog(context) } catch (_: Exception) { error.value="Chargement impossible / تعذر التحميل" } } }
    fun <T> set(key: Preferences.Key<T>, value: T) { viewModelScope.launch { context.settings.edit { it[key]=value } } }
    fun favorite(id: String) { viewModelScope.launch { context.settings.edit { p -> val old=p[Keys.favorites].orEmpty(); p[Keys.favorites]=if(id in old) old-id else old+id } } }
    fun selectApp(id: String) { viewModelScope.launch { context.settings.edit { p -> val old=p[Keys.selected].orEmpty(); p[Keys.selected]=if(id in old) old-id else old+id } } }
    fun bookmark(surah: Int, verse: Int) { viewModelScope.launch { context.db.journal().bookmark(Bookmark("$surah:$verse",surah,verse)) } }
    fun removeBookmark(key: String) { viewModelScope.launch { context.db.journal().removeBookmark(key) } }
    fun confirm() { viewModelScope.launch { val p=preferences.value; context.db.journal().confirm(Entry(WirdPolicy.today(),p[Keys.mode]?:"read",p[Keys.surah]?:1,p[Keys.goal]?:1,System.currentTimeMillis())) } }
    fun urgent() { viewModelScope.launch { context.settings.edit { it[Keys.urgentDay]=WirdPolicy.today(); it[Keys.urgentUntil]=System.currentTimeMillis()+15*60_000 } } }
}
