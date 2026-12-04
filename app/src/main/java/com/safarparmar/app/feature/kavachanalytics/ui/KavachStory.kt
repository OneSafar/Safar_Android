package com.safarparmar.app.feature.kavachanalytics.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.safarparmar.app.R
import com.safarparmar.app.feature.kavachanalytics.domain.DailyTrendPoint
import com.safarparmar.app.feature.kavachanalytics.domain.DataCoverage
import com.safarparmar.app.ui.components.sharing.SafarStory
import com.safarparmar.app.ui.components.sharing.SafarStoryPreview
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class KavachStory(
    val date: LocalDate,
    val todaySoFar: Boolean,
    val productiveSeconds: Int,
    val distractionChange: Int?,
)

internal fun buildKavachStory(
    date: LocalDate,
    today: LocalDate,
    current: DailyTrendPoint?,
    previous: DailyTrendPoint?,
): KavachStory? {
    if (date.isAfter(today) || current?.localDate != date.toString() ||
        current.coverage == DataCoverage.UNAVAILABLE
    ) return null

    val change = if (date.isBefore(today) &&
        current.coverage == DataCoverage.COMPLETE &&
        previous?.localDate == date.minusDays(1).toString() &&
        previous.coverage == DataCoverage.COMPLETE &&
        previous.allDay.distractingSeconds > 0
    ) {
        val baseline = previous.allDay.distractingSeconds.toDouble()
        ((current.allDay.distractingSeconds / baseline - 1) * 100).roundToInt()
    } else null
    return KavachStory(date, date == today, current.allDay.productiveSeconds, change?.takeIf { it != 0 })
}

@Composable
internal fun KavachStoryPreview(progress: KavachStory, onDismiss: () -> Unit) {
    val displayDate = if (progress.todaySoFar) stringResource(R.string.safar_story_today_so_far)
    else progress.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    val seconds = progress.productiveSeconds
    val duration = if (seconds in 1..59) stringResource(R.string.safar_story_seconds, seconds)
    else stringResource(R.string.safar_story_duration, seconds / 3600, seconds % 3600 / 60)

    val change = progress.distractionChange
    SafarStoryPreview(
        story = SafarStory(
            heading = stringResource(R.string.safar_story_progress_title),
            title = duration,
            subtitle = "${stringResource(R.string.safar_story_productive)} · $displayDate",
            detail = change?.let {
                stringResource(if (it < 0) R.string.safar_story_less_distraction else R.string.safar_story_more_distraction, abs(it))
            }.orEmpty(),
            footnote = if (change == null) "" else stringResource(R.string.safar_story_vs_yesterday),
            artwork = R.drawable.home_royal_ekagra,
            dark = true,
        ),
        onDismiss = onDismiss,
    )
}
