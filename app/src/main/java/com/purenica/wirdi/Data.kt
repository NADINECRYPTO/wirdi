package com.purenica.wirdi

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import kotlinx.coroutines.flow.*
import org.json.*
import java.time.*

val Context.settings by preferencesDataStore("settings")
class WirdiApp : Application() {
    val db by lazy { Room.databaseBuilder(this, WirdiDb::class.java, "wirdi.db").build() }
}
@Entity data class Entry(@PrimaryKey val day: String, val mode: String, val surah: Int, val target: Int, val confirmedAt: Long)
@Entity data class Bookmark(@PrimaryKey val key: String, val surah: Int, val verse: Int)
@Dao interface JournalDao {
    @Query("SELECT * FROM Entry ORDER BY day DESC") fun history(): Flow<List<Entry>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun confirm(entry: Entry)
    @Query("SELECT * FROM Bookmark ORDER BY surah, verse") fun bookmarks(): Flow<List<Bookmark>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun bookmark(mark: Bookmark)
    @Query("DELETE FROM Bookmark WHERE `key` = :key") suspend fun removeBookmark(key: String)
}
@Database(entities = [Entry::class, Bookmark::class], version = 1, exportSchema = true)
abstract class WirdiDb : RoomDatabase() { abstract fun journal(): JournalDao }
data class Verse(val number: Int, val text: String, val marker: String)
data class Surah(val id: Int, val name: String, val verses: List<Verse>)
data class Collection(val id: String, val name: String, val arabic: String, val collectionId: Int, val riwaya: Int, val tariqa: String, val server: String, val surahs: List<Int>, val rights: String, val downloadAllowed: Boolean) {
    fun url(surah: Int): String { require(surah in surahs); return server.trimEnd('/') + "/" + surah.toString().padStart(3, '0') + ".mp3" }
}
data class Quran(val bismillah: String, val surahs: List<Surah>)
object Assets {
    fun quran(context: Context): Quran {
        // Android's asset merger expands the source .gz to warsh.json without changing JSON bytes.
        val root = JSONObject(context.assets.open("warsh.json").bufferedReader().use { it.readText() }).getJSONObject("data")
        require(root.getInt("id") == 4 && root.getJSONObject("rawi").getInt("id") == 2)
        val s = root.getJSONArray("surahs")
        return Quran(root.getString("bismillah"), List(s.length()) { i ->
            val row = s.getJSONObject(i); val a = row.getJSONArray("ayahs")
            Surah(row.getInt("id"), row.getString("name"), List(a.length()) { n ->
                val v = a.getJSONObject(n); Verse(v.getInt("number"), v.getString("text"), v.getString("marker"))
            })
        }).also { require(it.surahs.size == 114) }
    }
    fun catalog(context: Context): List<Collection> {
        val arr = JSONArray(context.assets.open("catalog.json").bufferedReader().use { it.readText() })
        return List(arr.length()) { i -> val r=arr.getJSONObject(i); val s=r.getJSONArray("surahs")
            require(r.getInt("riwaya") in setOf(2,10,18))
            Collection(r.getString("id"),r.getString("name"),r.getString("arabic"),r.getInt("collectionId"),r.getInt("riwaya"),r.getString("tariqa"),r.getString("server"),List(s.length()){s.getInt(it)},r.getString("rights"),r.getBoolean("downloadAllowed"))
        }
    }
}
object Keys {
    val language=stringPreferencesKey("language"); val theme=stringPreferencesKey("theme")
    val size=floatPreferencesKey("fontSize"); val mode=stringPreferencesKey("mode")
    val goal=intPreferencesKey("goal"); val surah=intPreferencesKey("surah")
    val reciter=stringPreferencesKey("reciter"); val favorites=stringSetPreferencesKey("favorites")
    val selected=stringSetPreferencesKey("selectedApps"); val suspended=booleanPreferencesKey("suspended")
    val urgentUntil=longPreferencesKey("urgentUntil"); val urgentDay=stringPreferencesKey("urgentDay")
    val position=intPreferencesKey("verse"); val onboarded=booleanPreferencesKey("onboarded")
    val wifi=booleanPreferencesKey("wifi"); val reminder=intPreferencesKey("reminder")
}
object WirdPolicy {
    fun today(clock: Clock = Clock.systemDefaultZone()): String = LocalDate.now(clock).toString()
    fun allowed(today: String, completed: String?, suspended: Boolean, urgentDay: String?, urgentUntil: Long, now: Long): Boolean =
        suspended || completed == today || (urgentDay == today && now < urgentUntil)
}
