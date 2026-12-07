package com.music.bitchord.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.PlayerDock
import com.music.bitchord.ui.theme.AccentRed
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlin.math.roundToInt

/**
 * The nav bar, rebuilt: one frosted pill for every tab (Search included, no
 * detached circle), a sliding Apple-red selection indicator, and the standard
 * [MiniPlayer] docked above it — the same mini player on every tab, Search
 * included. Replaces the old glass/floating pair behind [NavBarSwitch].
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun SoraNavBar(
    tabs: List<BottomTab>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    onActiveTabTap: () -> Unit,
    song: Song?,
    isPlaying: Boolean,
    isLoading: Boolean,
    animationsActive: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpand: () -> Unit,
    controlsLocked: Boolean,
    onBlockedControl: () -> Unit,
    dock: PlayerDock?,
    pull: MiniPlayerPull?,
    autoMixArtwork: (@Composable (String?, Modifier) -> Unit)?,
    hazeState: HazeState,
    useGlass: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val container = MaterialTheme.colorScheme.surface
    val pillShape = RoundedCornerShape(percent = 50)

    val surface = when {
        reduceDynamicBlur -> Modifier.background(container, pillShape)
        useGlass -> Modifier.liquidGlass(shape = pillShape)
        else -> Modifier.optimizedHazeEffect(
            state = hazeState,
            style = HazeMaterials.regular(container),
        )
    }

    Column(
        modifier = modifier
            .windowInsetsPadding(floatingBarInsets)
            .padding(horizontal = NAV_BAR_GUTTER)
            .padding(bottom = NAV_BAR_LIFT)
            .fillMaxWidth(),
    ) {
        if (song != null) {
            MiniPlayer(
                song = song,
                isPlaying = isPlaying,
                isLoading = isLoading,
                hazeState = hazeState,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onPrevious = onPrevious,
                onExpand = onExpand,
                controlsLocked = controlsLocked,
                onBlockedControl = onBlockedControl,
                dock = dock,
                pull = pull,
                animationsActive = animationsActive,
                modifier = Modifier.fillMaxWidth(),
                autoMixArtwork = autoMixArtwork,
                useGlass = useGlass,
            )
            Spacer(Modifier.height(10.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(12.dp, pillShape)
                .clip(pillShape)
                .then(surface)
                .border(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), pillShape),
        ) {
            SoraNavTabs(
                tabs = tabs,
                selectedIndex = selectedIndex,
                onTabSelected = onTabSelected,
                onActiveTabTap = onActiveTabTap,
                reduceAnimation = reduceAnimation,
            )
        }
    }
}

@Composable
private fun SoraNavTabs(
    tabs: List<BottomTab>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    onActiveTabTap: () -> Unit,
    reduceAnimation: Boolean,
) {
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    var rowWidthPx by remember { mutableIntStateOf(0) }
    val count = tabs.size.coerceAtLeast(1)
    val tabWidthPx = if (rowWidthPx > 0) rowWidthPx.toFloat() / count else 0f
    val selected = selectedIndex.coerceIn(0, count - 1)

    val indicatorSpec = if (reduceAnimation) {
        snap<Float>()
    } else {
        spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
    }
    val indicatorX by animateFloatAsState(
        targetValue = tabWidthPx * selected,
        animationSpec = indicatorSpec,
        label = "soraNavIndicator",
    )
    val iconSpec = if (reduceAnimation) {
        snap<Float>()
    } else {
        spring<Float>(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .onSizeChanged { rowWidthPx = it.width },
    ) {
        // The sliding red selection pill.
        if (tabWidthPx > 0f) {
            Box(
                Modifier
                    .offset { IntOffset(indicatorX.roundToInt(), 0) }
                    .width(with(density) { tabWidthPx.toDp() })
                    .height(62.dp)
                    .padding(horizontal = 5.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(AccentRed),
            )
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, tab ->
                val isSelected = index == selectedIndex
                val interaction = remember(index) { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val iconScale by animateFloatAsState(
                    targetValue = when {
                        pressed && !reduceAnimation -> 0.82f
                        isSelected -> 1.12f
                        else -> 1f
                    },
                    animationSpec = iconSpec,
                    label = "soraNavIconScale",
                )
                val tint = if (isSelected) {
                    Color.White
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(62.dp)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                        ) {
                            if (index == selectedIndex) {
                                onActiveTabTap()
                            } else {
                                haptics.play(Haptic.Select)
                                onTabSelected(index)
                            }
                        }
                        .padding(top = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier
                            .size(23.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            },
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = tint,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }
        }
    }
}
