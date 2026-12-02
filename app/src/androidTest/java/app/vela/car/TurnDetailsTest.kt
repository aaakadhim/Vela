package app.vela.car

import android.text.Spanned
import androidx.car.app.OnDoneCallback
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.DistanceSpan
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.vela.R
import app.vela.core.model.LatLng
import app.vela.core.model.Maneuver
import app.vela.core.model.ManeuverType
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TurnDetailsTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val full = "Keep left toward I-5 N: Davis, Woodland, International Exhibition Pavilion Boulevard Northeast"
    private val turn = Maneuver(ManeuverType.KEEP_LEFT, full, LatLng(38.55, -121.74), 600.0, 60.0, ref = "I-5 N")

    @Test fun paneIsSilentUntilOrdinaryClickAndKeepsTheWarningAndDriveControls() {
        val heard = mutableListOf<String>()
        val pane = turnDetailPane(context, turn.copy(mayBeBanned = true), 430.0, false) { heard += it }
        val warning = context.getString(R.string.nav_turn_may_be_banned)
        val row = pane.rows.single()
        assertTrue(row.title!!.toString().length < full.length)
        assertNull(row.onClickDelegate)
        assertEquals(warning, row.texts.last().toString())
        val line = row.texts.first().toCharSequence() as Spanned
        assertTrue(line.toString().contains("I-5 N"))
        assertEquals(ManeuverMapper.carDistance(430.0, false), line.getSpans(0, line.length, DistanceSpan::class.java).single().distance)
        fun icon() = Action.Builder().setIcon(CarIcon.ALERT).setOnClickListener {}.build()
        val strip = ActionStrip.Builder().addAction(icon()).addAction(icon()).addAction(icon()).build()
        val map = ActionStrip.Builder().addAction(icon()).addAction(icon()).build()
        val template = turnMap(context.getString(R.string.car_next_turn_details), strip, map).setPane(pane).build()
        assertEquals(Action.BACK, template.header!!.startHeaderAction)
        assertEquals(strip, template.actionStrip)
        assertEquals(map, template.mapController!!.mapActionStrip)
        assertNull(template.itemList)
        assertTrue(heard.isEmpty())
        val button = template.pane!!.actions.single()
        assertEquals(context.getString(R.string.car_hear_instruction), button.title.toString())
        assertFalse(button.onClickDelegate!!.isParkedOnly)
        instrumentation.runOnMainSync { button.onClickDelegate!!.sendClick(object : OnDoneCallback {}) }
        assertEquals(listOf("$warning $full"), heard)
    }

    @Test fun aMissingInstructionKeepsTheKnownTargetWithoutOfferingInventedSpeech() {
        val blank = turn.copy(type = ManeuverType.UNKNOWN, instruction = " ")
        val pane = turnDetailPane(context, blank, Double.NaN, false) { fail("Unexpected speech") }
        assertEquals(context.getString(R.string.car_next_maneuver), pane.rows.single().title.toString())
        assertEquals("I-5 N", pane.rows.single().texts.single().toString())
        assertNull(pane.rows.single().image)
        assertTrue(pane.actions.isEmpty())
        val stale = turnDetailPane(context, null, 90.0, false) { fail("Stale speech") }
        assertEquals(context.getString(R.string.car_no_current_turn), stale.rows.single().title.toString())
        assertTrue(stale.actions.isEmpty())
    }
}
