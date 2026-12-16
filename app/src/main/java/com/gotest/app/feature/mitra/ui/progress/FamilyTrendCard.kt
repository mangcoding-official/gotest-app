package com.gotest.app.feature.mitra.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.ruang.domain.ProgressAttempt

/** The share of correct answers per attempt, oldest on the left; a line needs two attempts. */
@Composable
internal fun TrendCard(
    attempts: List<ProgressAttempt>,
    modifier: Modifier = Modifier,
) {
    GotestCard(modifier = modifier.fillMaxWidth()) {
        PortalSectionHeader(stringResource(R.string.ruang_progress_percent_title))
        if (attempts.size < 2) {
            Body(stringResource(R.string.family_progress_chart_later))
        } else {
            TrendLine(attempts.map { it.percent })
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Body(dayText(attempts.first()))
                Body(dayText(attempts.last()))
            }
        }
    }
}

private fun dayText(attempt: ProgressAttempt): String =
    wibDay(attempt.submittedAt)?.let { GotestFormat.shortDate(it) }.orEmpty()

/** One line over guides at 0, 50, and 100%, each with its label on the left. */
@Composable
private fun TrendLine(percents: List<Int>) {
    val line = GotestTheme.colors.bgBrand
    val guide = GotestTheme.colors.borderSubtle
    val guideWidth = GotestTheme.sizes.strokeThin
    val gap = GotestTheme.spacing.sm
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = GotestTheme.colors.textSecondary)
    val labels = GUIDES.map { stringResource(R.string.progress_percent, it) }
    val measurer = rememberTextMeasurer()
    val description = stringResource(R.string.family_progress_chart_description, percents.size, percents.last())
    Canvas(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(ChartHeight)
                .semantics { contentDescription = description },
    ) {
        val measured = labels.map { measurer.measure(it, labelStyle) }
        val left = measured.maxOf { it.size.width } + gap.toPx()
        val inset = measured.maxOf { it.size.height } / 2f
        val radius = PointRadius.toPx()
        val plotHeight = size.height - inset * 2
        val step = (size.width - left - radius * 2) / (percents.size - 1)

        fun y(percent: Int) = inset + plotHeight * (1 - percent / FULL_PERCENT)

        GUIDES.forEachIndexed { index, percent ->
            drawLine(guide, Offset(left, y(percent)), Offset(size.width, y(percent)), guideWidth.toPx())
            val label = measured[index]
            drawText(
                textLayoutResult = label,
                topLeft = Offset(left - gap.toPx() - label.size.width, y(percent) - label.size.height / 2f),
            )
        }
        val points = percents.mapIndexed { index, percent -> Offset(left + radius + index * step, y(percent)) }
        val path = Path()
        points.forEachIndexed { index, point ->
            if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
        }
        drawPath(path, line, style = Stroke(width = LineWidth.toPx(), join = StrokeJoin.Round))
        points.forEach { drawCircle(line, radius = radius, center = it) }
    }
}

private val GUIDES = listOf(0, 50, 100)
private val ChartHeight = 140.dp
private val LineWidth = 2.dp
private val PointRadius = 4.dp
private const val FULL_PERCENT = 100f
