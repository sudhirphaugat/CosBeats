package com.cosbeats.music.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cosbeats.music.sharedui.resources.Res
import com.cosbeats.music.ui.theme.pageTitle
import com.cosbeats.music.sharedui.resources.ic_logo
import org.jetbrains.compose.resources.painterResource
import java.util.Calendar

enum class TimeOfDay {
    MORNING,
    AFTERNOON,
    EVENING,
    NIGHT;

    companion object {
        fun current(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): TimeOfDay = when (hour) {
            in 5..11 -> MORNING
            in 12..15 -> AFTERNOON
            in 16..21 -> EVENING
            else -> NIGHT
        }
    }
}

private val MorningGreetings = listOf(
    "Rise and shine", "Morning melodies", "Wake up to music", "A fresh start", "Hello, sunshine",
    "Early bird beats", "Sunrise symphony", "Greet the day", "Fresh dawn vibes", "Morning flow",
    "Coffee and chords", "Daybreak jams", "Start on a high note", "Morning momentum", "Awaken to audio",
    "Golden hour grooves", "Bright and early",
)

private val AfternoonGreetings = listOf(
    "Afternoon groove", "Midday rhythm", "Sun's up, volume up", "Keep the beats flowing", "Afternoon acoustic",
    "Afternoon anthems", "Sunshine and songs", "Midday masterpiece", "Keep the energy up", "Afternoon drive",
    "Daytime disco", "Afternoon chill", "Peak hours play", "Lunch break beats", "Sipping on sounds",
    "Afternoon uplift", "Sun-drenched tracks",
)

private val EveningGreetings = listOf(
    "Evening unwind", "Sunset serenades", "Twilight tunes", "Relax and listen", "Evening vibes",
    "Golden hour glow", "Dusk till dawn", "Evening echoes", "Sundown sessions", "Nightfall notes",
    "Evening elegance", "Twilight tranquility", "Sunset soundtracks", "Dim the lights", "Evening escape",
    "Settle into the sound", "Evening reverie",
)

private val NightGreetings = listOf(
    "Midnight musings", "Night owl vibes", "Late night listening", "Moonlight melodies", "Sweet dreams, sweet beats",
    "Late night loops", "Midnight magic", "Starry night sounds", "Dreamy drops", "Nocturnal notes",
    "After hours audio", "Sleep tight tracks", "Night sky serenades", "Quiet hours", "Darkness and decibels",
    "Slumber sessions", "Midnight symphony",
)

fun randomGreeting(timeOfDay: TimeOfDay): String = when (timeOfDay) {
    TimeOfDay.MORNING -> MorningGreetings.random()
    TimeOfDay.AFTERNOON -> AfternoonGreetings.random()
    TimeOfDay.EVENING -> EveningGreetings.random()
    TimeOfDay.NIGHT -> NightGreetings.random()
}

/**
 * Editorial homepage header replacing the static "Play" title.
 * Renders clean, poetic time-of-day phrases matching the Apple Music typography scale.
 * Has an optional slot for the festive golden wordmark if active.
 */
@Composable
fun GreetingHeader(
    modifier: Modifier = Modifier,
    refreshKey: Any? = null,
) {
    val timeOfDay = rememberSaveable { TimeOfDay.current().name }
    val greeting = rememberSaveable(refreshKey, timeOfDay) {
        randomGreeting(TimeOfDay.valueOf(timeOfDay))
    }

    Column(modifier = modifier) {

        Text(
            text = greeting,
            style = MaterialTheme.typography.pageTitle,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
