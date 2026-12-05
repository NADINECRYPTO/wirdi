package com.purenica.wirdi

import android.content.Context
import android.media.MediaExtractor
import android.os.StatFs
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object Downloads {
    fun directory(context: Context)=File(context.filesDir,"audio").apply { mkdirs() }
    fun name(c: Collection,s: Int)="${c.collectionId}-$s.mp3"
    fun file(context: Context,c: Collection,s: Int)=File(directory(context),name(c,s))
    fun usable(file: File): Boolean {
        if(!file.isFile || file.length()<1024) return false
        val extractor=MediaExtractor()
        return try { extractor.setDataSource(file.absolutePath)
            val track=(0 until extractor.trackCount).firstOrNull {extractor.getTrackFormat(it).getString("mime")?.startsWith("audio/")==true} ?: return false
            extractor.selectTrack(track)
            extractor.readSampleData(java.nio.ByteBuffer.allocate(256*1024),0)>0
        } catch (_: Exception) { false } finally { extractor.release() }
    }
    fun enqueue(context: Context,c: Collection,s: Int,wifi: Boolean) {
        require(c.downloadAllowed && s in c.surahs)
        val request=OneTimeWorkRequestBuilder<AudioDownload>()
            .setInputData(workDataOf("collection" to c.id,"surah" to s,"wifi" to wifi))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(if(wifi) NetworkType.UNMETERED else NetworkType.CONNECTED).setRequiresStorageNotLow(true).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS)
            .addTag("audio").build()
        WorkManager.getInstance(context).enqueueUniqueWork(name(c,s),ExistingWorkPolicy.KEEP,request)
    }
}
class AudioDownload(context: Context,params: WorkerParameters): CoroutineWorker(context,params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) { download() }
    private fun wifiAvailable():Boolean {
        val manager=applicationContext.getSystemService(ConnectivityManager::class.java)
        return manager.getNetworkCapabilities(manager.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true
    }
    private suspend fun download():Result {
        val c=Assets.catalog(applicationContext).find { it.id==inputData.getString("collection") } ?: return Result.failure()
        val surah=inputData.getInt("surah",0)
        if(!c.downloadAllowed || surah !in c.surahs) return Result.failure()
        if(inputData.getBoolean("wifi",true) && !wifiAvailable()) return Result.retry()
        val destination=Downloads.file(applicationContext,c,surah)
        val partial=File(destination.absolutePath+".part")
        var connection: HttpURLConnection?=null
        try {
            // Never accept an arbitrary remote URL from a caller: resolve it from the audited catalogue.
            val uri=URI(c.url(surah)); require(uri.scheme=="https" && (uri.host=="mp3quran.net" || uri.host.endsWith(".mp3quran.net")))
            connection=uri.toURL().openConnection() as HttpURLConnection
            connection.connectTimeout=20000; connection.readTimeout=20000; connection.instanceFollowRedirects=false
            connection.connect()
            if(connection.responseCode!=200) return if(connection.responseCode>=500 && runAttemptCount<3) Result.retry() else Result.failure(workDataOf("error" to "HTTP ${connection.responseCode}"))
            val total=connection.contentLengthLong
            val available=StatFs(destination.parent!!).availableBytes
            if(available<maxOf(total,20_000_000)+10_000_000) return Result.failure(workDataOf("error" to "Espace insuffisant / مساحة غير كافية"))
            var size=0L
            connection.inputStream.use { input -> partial.outputStream().use { output ->
                val buffer=ByteArray(64*1024); var last=0L
                while(true) {
                    if(isStopped) return Result.failure()
                    if(inputData.getBoolean("wifi",true) && !wifiAvailable()) return Result.retry()
                    val count=input.read(buffer); if(count<0)break
                    output.write(buffer,0,count);size+=count
                    if(size>600_000_000 || StatFs(destination.parent!!).availableBytes<5_000_000) throw java.io.IOException("storage")
                    if(size-last>512*1024) { setProgress(workDataOf("bytes" to size,"total" to total));last=size }
                }
            } }
            if(total>0 && size!=total) throw java.io.IOException("incomplete")
            if(!Downloads.usable(partial)) return Result.failure(workDataOf("error" to "Audio invalide / ملف غير صالح"))
            if(!partial.renameTo(destination)) throw java.io.IOException("rename")
            return Result.success()
        } catch (_: Exception) {
            return if(runAttemptCount<3 && !isStopped) Result.retry() else Result.failure(workDataOf("error" to "Téléchargement interrompu / انقطع التنزيل"))
        } finally { connection?.disconnect(); partial.delete() }
    }
}
