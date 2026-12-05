package com.purenica.wirdi

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest

@RunWith(AndroidJUnit4::class)
class DeviceSmokeTest {
    private val context:Context get()=InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun warshAssetsAreCompleteAndSourceIsUnchanged() {
        val q=Assets.quran(context)
        assertEquals(114,q.surahs.size);assertEquals(6214,q.surahs.sumOf {it.verses.size})
        val bytes=context.assets.open("warsh.json.gz").use {it.readBytes()}
        assertEquals("cfbc5fa19d88f4b362620a4db39929a1c71a0d63b3faea6193f73980764b54c1",MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)})
        q.surahs.forEach {s->assertEquals((1..s.verses.size).toList(),s.verses.map {it.number})}
    }
    @Test fun catalogContainsOnlyDocumentedWarshCollections() {
        val c=Assets.catalog(context);assertEquals(17,c.size)
        assertEquals(5,c.count {it.surahs.size<114})
        c.forEach {assertTrue(it.riwaya in setOf(2,10,18));assertTrue(it.surahs.all {s->s in 1..114});assertTrue(it.url(it.surahs.first()).startsWith("https://"))}
    }
    @Test fun absentAndCorruptFilesAreRejected() {
        assertFalse(Downloads.usable(File(context.cacheDir,"missing.mp3")))
        val file=File(context.cacheDir,"broken.mp3");try{file.writeBytes(ByteArray(8192){65});assertFalse(Downloads.usable(file))}finally{file.delete()}
    }
    @Test fun journalPersistsDeclarationsAndBookmarks()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(context,WirdiDb::class.java).build()
        try {
            db.journal().confirm(Entry("2026-12-05","listen",1,1,123))
            assertEquals("listen",db.journal().history().first().single().mode)
            db.journal().bookmark(Bookmark("1:2",1,2));assertEquals(2,db.journal().bookmarks().first().single().verse)
            db.journal().removeBookmark("1:2");assertTrue(db.journal().bookmarks().first().isEmpty())
        }finally{db.close()}
    }
}
