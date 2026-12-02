package app.vela.car

import android.media.AudioManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.vela.core.voice.NeuralSynth
import app.vela.core.voice.VoiceGuide
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class TurnReadoutTest {
    @Test fun lossDropsOnlyTheColdReadoutAndDoesNotReviveItWhenFocusReturns() {
        val instrument = InstrumentationRegistry.getInstrumentation()
        val voice = VoiceGuide(instrument.targetContext)
        val old = { true }
        val next = { true }
        instrument.runOnMainSync {
            try {
                assertTrue(voice.readInstruction("First turn", old))
                voice.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
                voice.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
                assertTrue(voice.readInstruction("Second turn", next))
                voice.cancelReadout(old)
                assertFalse(voice.readInstruction("Duplicate tap", next))
                voice.cancelReadout(next)
            } finally { voice.shutdown() }
        }
    }

    @Test fun coldReadoutCannotReplaceGuidanceWhenTheVoiceAttaches() {
        val instrument = InstrumentationRegistry.getInstrumentation()
        val voice = VoiceGuide(instrument.targetContext)
        val lines = mutableListOf<String>()
        val delivered = CountDownLatch(1)
        val owner = { true }
        try {
            instrument.runOnMainSync {
                voice.neural = object : NeuralSynth {
                    override val ready = true
                    override fun warmUp() {}
                    override fun stop() {}
                    override fun release() {}
                    override fun speak(text: String, interrupt: Boolean, onDone: () -> Unit) {
                        lines.add(text)
                        onDone()
                        delivered.countDown()
                    }
                }
                assertTrue(voice.readInstruction("Old turn", owner))
                assertFalse(voice.readInstruction("Duplicate tap", owner))
                voice.speak("New guidance", interrupt = true)
                voice.cancelReadout(owner)
                assertFalse(voice.readInstruction("Cannot displace queued guidance", owner))
                voice.init("vela.test")
            }
            assertTrue("The selected recording voice received no guidance", delivered.await(3, TimeUnit.SECONDS))
            assertEquals(listOf("New guidance"), lines)
        } finally { instrument.runOnMainSync { voice.stop(); voice.shutdown() } }
    }
}
