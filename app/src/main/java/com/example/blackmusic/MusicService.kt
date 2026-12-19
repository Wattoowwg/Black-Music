package com.example.blackmusic

import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

class MusicService : MediaSessionService() {

    private var session: MediaSession? = null

    companion object {
        val SEEK_BACK = SessionCommand("SEEK_BACK", Bundle.EMPTY)
        val SEEK_FWD = SessionCommand("SEEK_FWD", Bundle.EMPTY)
    }

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this).build()
        session = MediaSession.Builder(this, player)
            .setCallback(Callback())
            .setCustomLayout(
                listOf(
                    CommandButton.Builder()
                        .setDisplayName("Back 30")
                        .setIconResId(android.R.drawable.ic_media_rew)
                        .setSessionCommand(SEEK_BACK)
                        .build(),
                    CommandButton.Builder()
                        .setDisplayName("Forward 30")
                        .setIconResId(android.R.drawable.ic_media_ff)
                        .setSessionCommand(SEEK_FWD)
                        .build()
                )
            )
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        session?.let {
            it.player.release()
            it.release()
        }
        session = null
        super.onDestroy()
    }

    private inner class Callback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val cmds = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                .buildUpon()
                .add(SEEK_BACK)
                .add(SEEK_FWD)
                .build()
            return MediaSession.ConnectionResult.accept(
                cmds,
                Player.Commands.Builder().addAllCommands().build()
            )
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            val p = session.player
            when (customCommand.customAction) {
                "SEEK_BACK" -> p.seekTo((p.currentPosition - 30_000L).coerceAtLeast(0L))
                "SEEK_FWD" -> p.seekTo(p.currentPosition + 30_000L)
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }
}
