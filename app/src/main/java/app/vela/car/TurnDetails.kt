package app.vela.car

import android.content.Context
import android.text.SpannableStringBuilder
import android.text.Spanned
import androidx.car.app.model.Action
import androidx.car.app.model.DistanceSpan
import androidx.car.app.model.Pane
import androidx.car.app.model.Row
import androidx.car.app.navigation.model.Step
import app.vela.R
import app.vela.core.data.OfflinePhrases
import app.vela.core.i18n.NavStringsRegistry
import app.vela.core.model.Maneuver
import app.vela.core.model.ManeuverType

/** Present a short action and one target. Only an explicit tap uses the unabridged instruction. */
internal fun turnDetailPane(
    context: Context, turn: Maneuver?, meters: Double, imperial: Boolean,
    step: Step? = turn?.let { ManeuverMapper.carStep(it, lanes = false) }, hear: (String) -> Unit,
): Pane {
    val pane = Pane.Builder()
    if (turn == null) return pane.addRow(Row.Builder().setTitle(context.getString(R.string.car_no_current_turn)).build()).build()
    val words = NavStringsRegistry.current()
    val short = words.repeatShort(turn.instruction).takeIf { it.isNotBlank() && it.length <= 48 && it.none(Char::isISOControl) }
    val fallback = if (turn.type == ManeuverType.UNKNOWN || turn.type == ManeuverType.RAMP_LEFT || turn.type == ManeuverType.RAMP_RIGHT)
        context.getString(R.string.car_next_maneuver) else OfflinePhrases.phrase(turn.type, null, turn.roundaboutExit)
    val title = short ?: fallback
    val row = Row.Builder().setTitle(title)
    if (turn.type != ManeuverType.UNKNOWN) step?.maneuver?.icon?.let { row.setImage(it, Row.IMAGE_TYPE_ICON) }
    val target = (turn.ref?.takeIf { it.isNotBlank() } ?: step?.road?.toCharSequence() ?: words.signParts(turn.instruction).singleOrNull())
        ?.takeIf { it.isNotBlank() && !title.contains(it) }
    val line = SpannableStringBuilder()
    if (meters.isFinite() && meters >= 0.0) {
        line.append(' ')
        line.setSpan(DistanceSpan.create(ManeuverMapper.carDistance(meters, imperial)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    if (target != null) {
        if (line.isNotEmpty()) line.append("  · ")
        line.append(target)
    }
    if (line.isNotEmpty()) row.addText(line)
    val warning = if (turn.mayBeBanned) context.getString(R.string.nav_turn_may_be_banned) else null
    warning?.let(row::addText)
    pane.addRow(row.build())
    val full = turn.instruction.trim()
    if (full.isNotEmpty()) pane.addAction(Action.Builder().setTitle(context.getString(R.string.car_hear_instruction))
        .setOnClickListener { hear(if (warning == null) full else "$warning $full") }.build())
    return pane.build()
}
