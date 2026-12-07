package com.music.nikamp.ui.replay.year

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.music.nikamp.R
import com.music.nikamp.data.settings.AppSettings
import com.music.nikamp.ui.haptics.Haptic
import com.music.nikamp.ui.haptics.rememberHaptics
import com.music.nikamp.ui.icons.NikAmpIcons
import com.music.nikamp.ui.player.MeshGradientBackground
import com.music.nikamp.ui.player.rememberArtworkColors
import com.music.nikamp.ui.replay.HeadlineRun
import com.music.nikamp.ui.replay.grouped
import com.music.nikamp.ui.replay.rotated

/**
 * Full-screen December 20 Recap landing experience on Home, announcing
 * "Your 2026 Recap is here." in the kinetic Replay Year style.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecapLandingScreen(
    year: ReplayYear,
    onStartRecap: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)

    val reduceMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val leadUrl = year.data.summary.songs.firstOrNull()?.song?.thumbnailUrl
    val extracted = rememberArtworkColors(leadUrl)
    val palette = remember(extracted, year.year) {
        extracted.rotated(YearSlide.OPENER.hue)
    }
    val accent = remember(palette) { accentOf(palette) }
    val confetti = remember(palette) { confettiOf(palette) }

    val beats = remember(year.year) { HapticBeats() }
    var elapsedMs by remember(year.year) { mutableFloatStateOf(0f) }
    val clock = remember(year.year, reduceMotion) {
        SlideClock({ elapsedMs }, reduceMotion, beats)
    }

    val haptics = rememberHaptics()
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(year.year, reduceMotion, lifecycle) {
        if (reduceMotion) {
            elapsedMs = 3_000f
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastFrame = withFrameMillis { it }
            while (true) {
                val now = withFrameMillis { it }
                val delta = (now - lastFrame).coerceIn(0L, 64L).toFloat()
                lastFrame = now
                val prev = elapsedMs
                val next = prev + delta
                elapsedMs = next
                beats.strongestBetween(prev, next)?.let { haptic ->
                    haptics.play(haptic)
                }
            }
        }
    }

    val summary = year.data.summary
    val minutes = summary.totalMs / 60_000L
    val topArtist = summary.artists.firstOrNull()?.title

    CompositionLocalProvider(LocalSlideClock provides clock) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            MeshGradientBackground(
                palette = palette,
                trackKey = "recap-landing-${year.year}",
                animated = !reduceMotion,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.28f),
                            0.55f to Color.Black.copy(alpha = 0.22f),
                            1f to Color.Black.copy(alpha = 0.62f),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top brand header + Close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.nikamp_mark),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                        Text(
                            text = stringResource(R.string.recap_landing_brand),
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.2).sp,
                        )
                    }
                    IconButton(
                        onClick = {
                            haptics.play(Haptic.Tick)
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close_replay),
                            tint = Color.White,
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Centerpiece CoverWall + OrbitRings + YearDigits + Burst
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    CoverWall(year, start = 60L, modifier = Modifier.matchParentSize())
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                Brush.radialGradient(
                                    0f to Color.Black.copy(alpha = 0.72f),
                                    0.68f to Color.Black.copy(alpha = 0.34f),
                                    1f to Color.Transparent,
                                ),
                            ),
                    )
                    OrbitRings(start = 180L, color = accent, modifier = Modifier.matchParentSize())
                    Burst(at = RECAP_REVEAL_AT_MS, colors = confetti, modifier = Modifier.matchParentSize())
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .shake(clock, RECAP_REVEAL_AT_MS)
                            .breathe(clock, 1_550L, amount = 0.02f),
                    ) {
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(PineApplePurple.copy(alpha = 0.9f))
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                                .enter(clock, 160L, fromY = 18.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.replay_library_year_badge,
                                    (year.year % 100).toString().padStart(2, '0'),
                                ),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.W900,
                                letterSpacing = 1.2.sp,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row {
                            year.year.toString().forEachIndexed { index, digit ->
                                Text(
                                    text = digit.toString(),
                                    style = huge(104.sp).copy(
                                        fontFamily = YearDigits,
                                        shadow = Shadow(Color.Black.copy(alpha = 0.65f), Offset(0f, 6f), blurRadius = 28f),
                                    ),
                                    color = Color.White,
                                    modifier = Modifier.slam(clock, start = 260L + index * 170L, from = 3.1f),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Headline ("Your 2026 Recap is here.")
                KineticText(
                    runs = listOf(
                        HeadlineRun(stringResource(R.string.recap_landing_headline_start, year.year), bold = true),
                        HeadlineRun(stringResource(R.string.recap_landing_headline_end), bold = true),
                    ),
                    start = 760L,
                    style = TextStyle(
                        fontSize = 36.sp,
                        lineHeight = 40.sp,
                        letterSpacing = (-1.1).sp,
                    ),
                    center = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.recap_landing_subtitle),
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .enter(clock, start = 1_050L, fromY = 20.dp),
                )

                if (minutes > 0 || topArtist != null) {
                    Spacer(Modifier.height(16.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .enter(clock, start = 1_160L, fromY = 18.dp),
                    ) {
                        if (minutes > 0) {
                            RecapStatChip(stringResource(R.string.recap_landing_minutes_chip, grouped(minutes)))
                        }
                        if (!topArtist.isNullOrBlank()) {
                            RecapStatChip(stringResource(R.string.recap_landing_top_artist_chip, topArtist))
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Primary Dive-In CTA + Maybe Later
                Button(
                    onClick = {
                        haptics.play(Haptic.Tap)
                        onStartRecap()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PineApplePurple,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .enter(clock, start = 1_260L, fromY = 24.dp),
                ) {
                    Icon(
                        imageVector = NikAmpIcons.Play,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.recap_landing_dive_in),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(Modifier.height(6.dp))

                TextButton(
                    onClick = {
                        haptics.play(Haptic.Tick)
                        onDismiss()
                    },
                    modifier = Modifier.enter(clock, start = 1_360L, fromY = 16.dp, haptic = null),
                ) {
                    Text(
                        text = stringResource(R.string.recap_landing_maybe_later),
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun RecapStatChip(label: String) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

private val PineApplePurple = Color(0xFFA855F7)
private const val RECAP_REVEAL_AT_MS = 1_100L
