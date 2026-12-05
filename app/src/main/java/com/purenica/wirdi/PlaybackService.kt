package com.purenica.wirdi

import android.app.PendingIntent
import android.content.Intent
import android.os.*
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.*

class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val handler=Handler(Looper.getMainLooper())
    private val stopTimer=Runnable {session?.player?.pause()}
    private val persist=object:Runnable { override fun run() { savePosition(); handler.postDelayed(this,5000) } }
    override fun onCreate() {
        super.onCreate()
        val player=ExoPlayer.Builder(this).setSeekBackIncrementMs(10_000).setSeekForwardIncrementMs(10_000).build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),true)
            setHandleAudioBecomingNoisy(true)
        }
        session=MediaSession.Builder(this,player).setSessionActivity(PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build()
        handler.post(persist)
    }
    private fun savePosition() { session?.player?.let { p ->
        if(p.currentMediaItem!=null) getSharedPreferences("playback",MODE_PRIVATE).edit().putString("id",p.currentMediaItem!!.mediaId).putLong("position",p.currentPosition).apply()
    } }
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        if(controllerInfo.packageName==packageName || controllerInfo.isTrusted) session else null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if(intent?.action=="timer") {
            handler.removeCallbacks(stopTimer)
            val minutes=intent.getIntExtra("minutes",0)
            if(minutes in 1..180)handler.postDelayed(stopTimer,minutes*60_000L)
            return START_NOT_STICKY
        }
        return super.onStartCommand(intent,flags,startId)
    }
    override fun onDestroy() { savePosition(); handler.removeCallbacksAndMessages(null); session?.run { player.release(); release() }; session=null; super.onDestroy() }
}
