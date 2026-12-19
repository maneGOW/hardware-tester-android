package com.manegow.hardwaretester.feature.sensors

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuidedSensorRunnerScreen(
    item: GuidedSensorItem,
    onBackToSensorsList: () -> Unit,
    onRestartSensors: () -> Unit,
    onMarkFailed: () -> Unit,
    onClearOverride: () -> Unit,
    modifier: Modifier = Modifier,
    isStalled: Boolean = false
) {
    val isPassed = item.status == IndividualSensorStatus.PASSED
    val isFailed = item.status == IndividualSensorStatus.FAILED
    val isUnavailable = item.status == IndividualSensorStatus.UNAVAILABLE
    val showTimeoutHint = isStalled && !isPassed && !isFailed && !isUnavailable

    val targetProgress = if (isPassed) 1f else item.progressFraction.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "sensorProgress"
    )
    val progressPercent = (animatedProgress * 100f).roundToInt().coerceIn(0, 100)

    val sensorTitle = stringResource(item.type.titleRes)
    val actionPrompt = when (item.type) {
        SensorTestType.GYROSCOPE -> stringResource(R.string.sensor_prompt_gyroscope)
        SensorTestType.ACCELEROMETER -> stringResource(R.string.sensor_prompt_accelerometer)
        SensorTestType.LIGHT -> stringResource(R.string.sensor_prompt_light)
        SensorTestType.PROXIMITY -> stringResource(R.string.sensor_prompt_proximity)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = {
                    Text(
                        text = sensorTitle,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackToSensorsList) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.common_nav_back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRestartSensors) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.sensor_runner_cd_restart)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SensorTutorialIllustration(
                    type = item.type,
                    isPassed = isPassed,
                    modifier = Modifier.size(184.dp)
                )

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isPassed) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    Text(
                        text = when {
                            isPassed -> stringResource(R.string.sensor_runner_status_completed)
                            isFailed -> stringResource(R.string.status_failed)
                            isUnavailable -> stringResource(R.string.status_unavailable)
                            else -> actionPrompt
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isPassed) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                Text(
                    text = when {
                        isPassed -> stringResource(R.string.sensor_runner_heading_passed, sensorTitle)
                        isFailed -> stringResource(R.string.sensor_runner_heading_failed, sensorTitle)
                        isUnavailable -> stringResource(R.string.sensor_runner_heading_unavailable, sensorTitle)
                        else -> stringResource(
                            R.string.sensor_runner_heading_intro,
                            sensorTitle.lowercase()
                        )
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = stringResource(item.type.instructionRes),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.sensor_runner_progress_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!isUnavailable) {
                            Text(
                                text = stringResource(R.string.sensor_runner_progress_percent, progressPercent),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (!isUnavailable) {
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    }

                    Text(
                        text = if (item.latestReadingText.isNotBlank()) {
                            stringResource(R.string.sensor_runner_reading_current, item.latestReadingText)
                        } else {
                            stringResource(R.string.sensor_runner_reading_waiting)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (item.thresholdDescription.isNotBlank()) {
                        Text(
                            text = item.thresholdDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (showTimeoutHint) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.sensor_runner_timeout_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    when {
                        isPassed -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.sensor_runner_auto_passed),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        isFailed -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.sensor_runner_manual_failed),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onBackToSensorsList,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        if (isPassed) {
                            stringResource(R.string.sensor_runner_done_back)
                        } else {
                            stringResource(R.string.sensor_runner_back_list)
                        }
                    )
                }

                if (!isUnavailable) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRestartSensors,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.common_retry))
                        }

                        if (isFailed) {
                            OutlinedButton(
                                onClick = onClearOverride,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(stringResource(R.string.sensor_runner_use_auto))
                            }
                        } else {
                            OutlinedButton(
                                onClick = onMarkFailed,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(stringResource(R.string.common_mark_failed))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SensorTutorialIllustration(
    type: SensorTestType,
    isPassed: Boolean,
    modifier: Modifier = Modifier
) {
    val activeColor by animateColorAsState(
        targetValue = if (isPassed) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.primary
        },
        label = "activeColor"
    )
    val accentColor = MaterialTheme.colorScheme.tertiary
    val surfaceContainer = MaterialTheme.colorScheme.surfaceContainerHigh
    val outlineColor = MaterialTheme.colorScheme.outline

    val infiniteTransition = rememberInfiniteTransition(label = "polishedSensorAnim")

    val gyroAngle by infiniteTransition.animateFloat(
        initialValue = -26f,
        targetValue = 26f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gyroAngle"
    )
    val orbitSweep by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitSweep"
    )
    val accelOffsetX by infiniteTransition.animateFloat(
        initialValue = -12f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "accelOffsetX"
    )
    val lightPulse by infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lightPulse"
    )
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.5f, h * 0.52f)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    activeColor.copy(alpha = if (isPassed) 0.24f else 0.14f),
                    Color.Transparent
                ),
                center = center,
                radius = w * 0.48f
            ),
            radius = w * 0.48f,
            center = center
        )

        when (type) {
            SensorTestType.GYROSCOPE -> {
                val angle = if (isPassed) 0f else gyroAngle

                rotate(degrees = if (isPassed) 0f else orbitSweep * 0.5f, pivot = center) {
                    drawArc(
                        color = accentColor.copy(alpha = if (isPassed) 0.35f else 0.75f),
                        startAngle = 0f,
                        sweepAngle = 260f,
                        useCenter = false,
                        topLeft = Offset(w * 0.12f, h * 0.14f),
                        size = Size(w * 0.76f, h * 0.76f),
                        style = Stroke(
                            width = 4.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
                        )
                    )
                    if (!isPassed) {
                        drawArrowHead(
                            tip = Offset(w * 0.88f, h * 0.52f),
                            angleDeg = 90f,
                            color = accentColor,
                            length = 8.dp.toPx()
                        )
                    }
                }

                rotate(degrees = angle, pivot = center) {
                    drawSleekPhone(
                        center = center,
                        width = w * 0.34f,
                        height = h * 0.56f,
                        bodyColor = surfaceContainer,
                        borderColor = outlineColor,
                        screenTint = activeColor.copy(alpha = 0.14f)
                    )
                }
            }

            SensorTestType.ACCELEROMETER -> {
                val dx = if (isPassed) 0f else accelOffsetX
                val phoneCenter = Offset(center.x + dx, center.y)

                drawSleekPhone(
                    center = phoneCenter,
                    width = w * 0.34f,
                    height = h * 0.56f,
                    bodyColor = surfaceContainer,
                    borderColor = outlineColor,
                    screenTint = activeColor.copy(alpha = 0.14f)
                )

                if (!isPassed) {
                    val alpha = (0.4f + 0.6f * ((dx + 12f) / 24f)).coerceIn(0.3f, 1f)
                    drawMotionArcs(
                        anchorX = phoneCenter.x - w * 0.23f,
                        centerY = center.y,
                        direction = -1f,
                        color = accentColor.copy(alpha = alpha)
                    )
                    drawMotionArcs(
                        anchorX = phoneCenter.x + w * 0.23f,
                        centerY = center.y,
                        direction = 1f,
                        color = accentColor.copy(alpha = 1.3f - alpha)
                    )
                }
            }

            SensorTestType.LIGHT -> {
                val phoneCenter = Offset(center.x - w * 0.04f, center.y + h * 0.04f)
                drawSleekPhone(
                    center = phoneCenter,
                    width = w * 0.34f,
                    height = h * 0.56f,
                    bodyColor = surfaceContainer,
                    borderColor = outlineColor,
                    screenTint = activeColor.copy(alpha = 0.12f * lightPulse)
                )

                val sunCenter = Offset(w * 0.80f, h * 0.22f)
                val sunRadius = (13.dp.toPx()) * (0.9f + 0.15f * lightPulse)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.35f * lightPulse),
                            Color.Transparent
                        ),
                        center = sunCenter,
                        radius = sunRadius * 2.4f
                    ),
                    radius = sunRadius * 2.4f,
                    center = sunCenter
                )
                drawCircle(
                    color = accentColor,
                    radius = sunRadius,
                    center = sunCenter
                )

                val sensorTarget = Offset(phoneCenter.x, phoneCenter.y - h * 0.22f)
                for (i in -1..1) {
                    val spread = i * 11.dp.toPx()
                    drawLine(
                        color = accentColor.copy(alpha = 0.85f * lightPulse),
                        start = Offset(sunCenter.x - 10.dp.toPx(), sunCenter.y + 8.dp.toPx() + spread * 0.3f),
                        end = Offset(sensorTarget.x + spread * 0.5f, sensorTarget.y),
                        strokeWidth = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), -wavePhase * 22f)
                    )
                }
            }

            SensorTestType.PROXIMITY -> {
                val phoneCenter = Offset(center.x - w * 0.10f, center.y + h * 0.03f)
                drawSleekPhone(
                    center = phoneCenter,
                    width = w * 0.34f,
                    height = h * 0.56f,
                    bodyColor = surfaceContainer,
                    borderColor = outlineColor,
                    screenTint = activeColor.copy(alpha = 0.14f)
                )

                val topSensor = Offset(phoneCenter.x, phoneCenter.y - h * 0.22f)
                for (ring in 0..2) {
                    val p = ((wavePhase + ring * 0.33f) % 1f)
                    val radius = (8.dp.toPx()) + p * (22.dp.toPx())
                    val ringAlpha = ((1f - p) * 0.65f).coerceIn(0f, 0.7f)
                    drawCircle(
                        color = activeColor.copy(alpha = ringAlpha),
                        radius = radius,
                        center = topSensor,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }

                val approachShift = if (isPassed) {
                    12.dp.toPx()
                } else {
                    sin(wavePhase * 2.0 * PI).toFloat().let { kotlin.math.abs(it) } * 14.dp.toPx()
                }
                val handTopLeft = Offset(w * 0.66f - approachShift, h * 0.24f)
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.9f),
                    topLeft = handTopLeft,
                    size = Size(w * 0.22f, h * 0.15f),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                )
            }
        }

        if (isPassed) {
            val badgeRadius = 18.dp.toPx()
            val badgeCenter = Offset(w * 0.78f, h * 0.78f)
            drawCircle(
                color = activeColor,
                radius = badgeRadius,
                center = badgeCenter
            )
            val checkPath = Path().apply {
                moveTo(badgeCenter.x - 7.dp.toPx(), badgeCenter.y)
                lineTo(badgeCenter.x - 2.dp.toPx(), badgeCenter.y + 5.dp.toPx())
                lineTo(badgeCenter.x + 8.dp.toPx(), badgeCenter.y - 5.dp.toPx())
            }
            drawPath(
                path = checkPath,
                color = Color.White,
                style = Stroke(
                    width = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

private fun DrawScope.drawSleekPhone(
    center: Offset,
    width: Float,
    height: Float,
    bodyColor: Color,
    borderColor: Color,
    screenTint: Color
) {
    val corner = 16.dp.toPx()
    val topLeft = Offset(center.x - width / 2f, center.y - height / 2f)

    drawOval(
        color = Color.Black.copy(alpha = 0.12f),
        topLeft = Offset(center.x - width * 0.42f, topLeft.y + height + 6.dp.toPx()),
        size = Size(width * 0.84f, 8.dp.toPx())
    )

    drawRoundRect(
        color = bodyColor,
        topLeft = topLeft,
        size = Size(width, height),
        cornerRadius = CornerRadius(corner, corner)
    )

    val inset = 4.dp.toPx()
    drawRoundRect(
        color = screenTint,
        topLeft = Offset(topLeft.x + inset, topLeft.y + inset),
        size = Size(width - inset * 2f, height - inset * 2f),
        cornerRadius = CornerRadius((corner - inset).coerceAtLeast(4f), (corner - inset).coerceAtLeast(4f))
    )

    drawRoundRect(
        color = borderColor,
        topLeft = topLeft,
        size = Size(width, height),
        cornerRadius = CornerRadius(corner, corner),
        style = Stroke(width = 2.dp.toPx())
    )

    drawCircle(
        color = borderColor,
        radius = 2.5.dp.toPx(),
        center = Offset(center.x, topLeft.y + 10.dp.toPx())
    )
}

private fun DrawScope.drawMotionArcs(
    anchorX: Float,
    centerY: Float,
    direction: Float,
    color: Color
) {
    for (i in 0..1) {
        val x = anchorX + direction * (i * 8.dp.toPx())
        val arcPath = Path().apply {
            moveTo(x, centerY - 14.dp.toPx())
            quadraticTo(
                x + direction * 7.dp.toPx(),
                centerY,
                x,
                centerY + 14.dp.toPx()
            )
        }
        drawPath(
            path = arcPath,
            color = color.copy(alpha = if (i == 0) 0.9f else 0.5f),
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawArrowHead(
    tip: Offset,
    angleDeg: Float,
    color: Color,
    length: Float
) {
    val rad = angleDeg * PI / 180.0
    val spread = 0.55
    val p1 = Offset(
        x = (tip.x - length * cos(rad - spread)).toFloat(),
        y = (tip.y - length * sin(rad - spread)).toFloat()
    )
    val p2 = Offset(
        x = (tip.x - length * cos(rad + spread)).toFloat(),
        y = (tip.y - length * sin(rad + spread)).toFloat()
    )
    val path = Path().apply {
        moveTo(p1.x, p1.y)
        lineTo(tip.x, tip.y)
        lineTo(p2.x, p2.y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

@Preview(showBackground = true, name = "Pasarela - Giroscopio")
@Composable
private fun GuidedSensorRunnerGyroPreview() {
    HardwareTesterTheme {
        GuidedSensorRunnerScreen(
            item = GuidedSensorItem(
                type = SensorTestType.GYROSCOPE,
                isAvailable = true,
                latestReadingText = stringResource(R.string.sensor_preview_gyro_reading),
                progressFraction = 0.55f,
                thresholdDescription = stringResource(R.string.sensor_preview_gyro_threshold),
                status = IndividualSensorStatus.PENDING,
                lastEventTimestampMs = null
            ),
            onBackToSensorsList = {},
            onRestartSensors = {},
            onMarkFailed = {},
            onClearOverride = {}
        )
    }
}

@Preview(showBackground = true, name = "Pasarela - Luz ambiental")
@Composable
private fun GuidedSensorRunnerLightPreview() {
    HardwareTesterTheme {
        GuidedSensorRunnerScreen(
            item = GuidedSensorItem(
                type = SensorTestType.LIGHT,
                isAvailable = true,
                latestReadingText = stringResource(R.string.sensor_preview_light_reading),
                progressFraction = 0.6f,
                thresholdDescription = stringResource(R.string.sensor_preview_light_threshold),
                status = IndividualSensorStatus.PENDING,
                lastEventTimestampMs = null
            ),
            onBackToSensorsList = {},
            onRestartSensors = {},
            onMarkFailed = {},
            onClearOverride = {}
        )
    }
}
