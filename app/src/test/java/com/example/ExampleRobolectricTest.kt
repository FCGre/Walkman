package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Walkman", appName)
  }

  @Test
  fun `cue sheet parser extracts chapters and timestamps`() {
    val cue = """
      PERFORMER "REPLACED OST"
      TITLE "PHOENIX CITY"
      FILE "album.flac" WAVE
        TRACK 01 AUDIO
          TITLE "NEON DAWN"
          INDEX 01 00:00:00
        TRACK 02 AUDIO
          TITLE "CHROMATIC RAIN"
          INDEX 01 02:30:00
    """.trimIndent()
    val parsed = com.example.data.CueSheetParser.parse(cue)
    assertEquals("PHOENIX CITY", parsed.albumTitle)
    assertEquals(2, parsed.chapters.size)
    assertEquals("NEON DAWN", parsed.chapters[0].title)
    assertEquals(150_000L, parsed.chapters[1].startMs)
  }

  @Test
  fun `lrc parser parses synced timestamps and finds active line`() {
    val lrc = """
      [00:05.00]First line
      [00:12.50]Second line
      [00:25.00]Third line
    """.trimIndent()
    val lines = com.example.data.LrcLyricsParser.parse(lrc)
    assertEquals(3, lines.size)
    assertEquals(1, com.example.data.LrcLyricsParser.findActiveLineIndex(lines, 15_000L))
  }

  @Test
  fun `flac metadata cache stores and flushes header info`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val key = com.example.data.FlacMetadataCache.buildKey("content://audio/99", 1700000000L, 42000000L)
    val info = com.example.data.LosslessHeaderInfo(
      format = "FLAC",
      sampleRateHz = 96000,
      bitDepth = 24,
      channels = 2,
      totalSamples = 12345678L,
      replayGainDb = -4.2f,
      embeddedLyrics = "[00:01.00]TEST LINE"
    )
    com.example.data.FlacMetadataCache.put(key, info)
    com.example.data.FlacMetadataCache.flushIfDirty(context)
    val cached = com.example.data.FlacMetadataCache.get(key)
    assertEquals(96000, cached?.sampleRateHz)
    assertEquals(24, cached?.bitDepth)
    assertEquals(-4.2f, cached?.replayGainDb)
  }

  @Test
  fun `cyber playback service initializes media session without throwing`() {
    val controller = org.robolectric.Robolectric.buildService(
      com.example.audio.CyberPlaybackService::class.java
    ).create()
    val service = controller.get()
    org.junit.Assert.assertNotNull(service)
    controller.destroy()
  }

  @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
  @Test
  fun `walkman bitmap loader resolves default cover uri`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val loader = com.example.audio.WalkmanBitmapLoader(context)
    val bitmap = loader.loadBitmap(com.example.audio.WalkmanBitmapLoader.DEFAULT_COVER_URI).get()
    org.junit.Assert.assertNotNull(bitmap)
    org.junit.Assert.assertTrue(bitmap.width > 0 && bitmap.height > 0)
  }

  @Test
  fun `default equalizer preset is standard flat`() {
    val defaultConfig = com.example.model.DspConfig()
    assertEquals("flat", defaultConfig.eqPresetId)
    assertEquals(List(10) { 0f }, defaultConfig.bandGainsDb)
    assertEquals(0f, defaultConfig.preampDb, 0.001f)
    val standardPreset = com.example.model.DspConfig.PRESETS.first { it.id == "flat" }
    assertEquals("STANDARD", standardPreset.name)
  }

  @Test
  fun `track index cache persists extended metadata fields`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val track = com.example.model.AudioTrack(
      id = "ms_777",
      title = "Neon Drift",
      artist = "Cyber Artist",
      album = "Midnight Tape",
      uri = "content://media/external/audio/media/777",
      durationMs = 210_000L,
      formatLabel = "FLAC",
      sampleRateHz = 96000,
      bitDepth = 24,
      bitrateKbps = 2400,
      isLossless = true,
      albumArtist = "Various",
      genre = "SYNTHWAVE",
      year = "2026",
      trackNumber = "4",
      composer = "FCGRE",
      comment = "Remastered tape"
    )
    com.example.data.TrackIndexCache.saveCachedTracks(context, listOf(track))
    val restored = com.example.data.TrackIndexCache.loadCachedTracks(context)
    assertEquals(1, restored.size)
    assertEquals("SYNTHWAVE", restored[0].genre)
    assertEquals("2026", restored[0].year)
    assertEquals("4", restored[0].trackNumber)
    assertEquals("FCGRE", restored[0].composer)
    assertEquals("Remastered tape", restored[0].comment)
    assertEquals("Various", restored[0].albumArtist)
  }

  @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
  @Test
  fun `media3 ipc stripped media item uri is restored by cyber playback service`() {
    val track = com.example.model.AudioTrack(
      id = "ms_404",
      title = "Your Painted Death",
      artist = "Lorien Testard",
      album = "Expedition 33",
      uri = "content://media/external/audio/media/404",
      durationMs = 258_000L,
      formatLabel = "FLAC",
      sampleRateHz = 44100,
      bitDepth = 16,
      bitrateKbps = 920,
      isLossless = true
    )
    val manager = com.example.viewmodel.PlaybackQueueWindowManager()
    val built = manager.buildMediaItem(track)
    // Simulate Media3 MediaController -> MediaSession Binder IPC serialization, which strips localConfiguration!
    @Suppress("DEPRECATION")
    val ipcRoundTripped = androidx.media3.common.MediaItem.fromBundle(built.toBundle())
    org.junit.Assert.assertNull(ipcRoundTripped.localConfiguration)
    val resolved = com.example.audio.CyberPlaybackService.resolveMediaItem(ipcRoundTripped)
    org.junit.Assert.assertNotNull(resolved.localConfiguration)
    assertEquals(track.uri, resolved.localConfiguration?.uri?.toString())
  }

  @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
  @Test
  fun `cyber dsp processor resamples 44100hz pcm16 stereo to 48000hz cleanly`() {
    val dsp = com.example.audio.CyberDspAudioProcessor(
      preferFloatOutput = false,
      targetOutputSampleRateHz = 48000,
      preferredBlockFrames = 1024
    )
    val outFmt = dsp.configure(
      androidx.media3.common.audio.AudioProcessor.AudioFormat(
        44100,
        2,
        androidx.media3.common.C.ENCODING_PCM_16BIT
      )
    )
    assertEquals(48000, outFmt.sampleRate)
    assertEquals(2, outFmt.channelCount)
    dsp.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)

    val frames = 512
    val inBuf = java.nio.ByteBuffer.allocateDirect(frames * 4).order(java.nio.ByteOrder.nativeOrder())
    for (i in 0 until frames) {
      val s = (kotlin.math.sin(2.0 * Math.PI * 440.0 * i / 44100.0) * 16000.0).toInt().toShort()
      inBuf.putShort(s)
      inBuf.putShort(s)
    }
    inBuf.flip()
    dsp.queueInput(inBuf)
    val outBuf = dsp.output
    org.junit.Assert.assertTrue("Expected non-empty resampled output", outBuf.remaining() > frames * 4)
  }

  @Test
  fun `walkman sfx engine synthesizes non-empty bounded mechanical pcm waveforms`() {
    for (type in com.example.audio.WalkmanSfxEngine.SfxType.entries) {
      val pcm = com.example.audio.WalkmanSfxEngine.synthesizePcm(type)
      org.junit.Assert.assertTrue("Expected samples for $type", pcm.size >= 1000)
      val peak = pcm.maxOf { kotlin.math.abs(it.toInt()) }
      org.junit.Assert.assertTrue("Expected audible transient for $type", peak in 1000..32767)
    }
  }

  @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
  @Test
  fun `media controller connects to cyber playback service and accepts playlist and transport commands`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val serviceController = org.robolectric.Robolectric.buildService(
      com.example.audio.CyberPlaybackService::class.java
    ).create()
    val service = serviceController.get()

    val mediaSessionField = com.example.audio.CyberPlaybackService::class.java.getDeclaredField("mediaSession")
    mediaSessionField.isAccessible = true
    val session = mediaSessionField.get(service) as androidx.media3.session.MediaSession

    val exoField = com.example.audio.CyberPlaybackService::class.java.getDeclaredField("exoPlayer")
    exoField.isAccessible = true
    val exoPlayer = exoField.get(service) as androidx.media3.exoplayer.ExoPlayer

    val controllerFuture = androidx.media3.session.MediaController.Builder(context, session.token)
      .buildAsync()

    // Pump main looper so MediaController finishes async handshake with MediaSession
    repeat(10) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    org.junit.Assert.assertTrue("Controller future should complete", controllerFuture.isDone)
    val controller = controllerFuture.get()
    org.junit.Assert.assertTrue("Controller should be connected", controller.isConnected)
    org.junit.Assert.assertTrue(
      "COMMAND_SET_MEDIA_ITEM must be available",
      controller.isCommandAvailable(androidx.media3.common.Player.COMMAND_SET_MEDIA_ITEM)
    )
    org.junit.Assert.assertTrue(
      "COMMAND_CHANGE_MEDIA_ITEMS must be available",
      controller.isCommandAvailable(androidx.media3.common.Player.COMMAND_CHANGE_MEDIA_ITEMS)
    )
    org.junit.Assert.assertTrue(
      "COMMAND_PLAY_PAUSE must be available",
      controller.isCommandAvailable(androidx.media3.common.Player.COMMAND_PLAY_PAUSE)
    )

    val tracks = listOf(
      com.example.model.AudioTrack(
        id = "ms_1",
        title = "Track One",
        artist = "Artist A",
        album = "Album A",
        uri = "content://media/external/audio/media/1",
        durationMs = 180_000L,
        formatLabel = "FLAC",
        sampleRateHz = 44100,
        bitDepth = 16,
        bitrateKbps = 900,
        isLossless = true
      ),
      com.example.model.AudioTrack(
        id = "ms_2",
        title = "Track Two",
        artist = "Artist B",
        album = "Album B",
        uri = "content://media/external/audio/media/2",
        durationMs = 200_000L,
        formatLabel = "MP3",
        sampleRateHz = 44100,
        bitDepth = 16,
        bitrateKbps = 320,
        isLossless = false
      )
    )

    val manager = com.example.viewmodel.PlaybackQueueWindowManager()
    manager.syncWindow(controller, tracks, startTrackId = "ms_1", autoPlay = true, forceReset = true)
    repeat(10) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    assertEquals("ExoPlayer should have 2 items", 2, exoPlayer.mediaItemCount)
    assertEquals("ExoPlayer current item should be ms_1", "ms_1", exoPlayer.currentMediaItem?.mediaId)
    org.junit.Assert.assertNotNull(
      "ExoPlayer current item must have non-null localConfiguration URI",
      exoPlayer.currentMediaItem?.localConfiguration?.uri
    )
    assertEquals("content://media/external/audio/media/1", exoPlayer.currentMediaItem?.localConfiguration?.uri?.toString())
    org.junit.Assert.assertTrue("ExoPlayer playWhenReady should be true", exoPlayer.playWhenReady)
    org.junit.Assert.assertTrue(
      "COMMAND_SEEK_TO_NEXT_MEDIA_ITEM must be available after loading playlist",
      controller.isCommandAvailable(androidx.media3.common.Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
    )

    controller.seekToNextMediaItem()
    repeat(10) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }
    assertEquals("ExoPlayer should advance to ms_2", "ms_2", exoPlayer.currentMediaItem?.mediaId)
    assertEquals("content://media/external/audio/media/2", exoPlayer.currentMediaItem?.localConfiguration?.uri?.toString())

    controller.seekToPreviousMediaItem()
    repeat(10) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }
    assertEquals("ExoPlayer should return to ms_1", "ms_1", exoPlayer.currentMediaItem?.mediaId)

    controller.pause()
    repeat(10) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }
    org.junit.Assert.assertFalse("ExoPlayer playWhenReady should be false after pause", exoPlayer.playWhenReady)

    androidx.media3.session.MediaController.releaseFuture(controllerFuture)
    serviceController.destroy()
  }
}
