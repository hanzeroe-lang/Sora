package com.music.bitchord

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.ui.replay.ReplayShareSheet
import com.music.bitchord.ui.replay.ReplayStoryPage
import com.music.bitchord.ui.replay.rememberReplayState
import kotlinx.coroutines.delay

class FarewellActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val context = LocalContext.current
                val prefs = remember { context.getSharedPreferences("musik_farewell", Context.MODE_PRIVATE) }
                var showLine2 by remember { mutableStateOf(false) }
                var showButton by remember { mutableStateOf(false) }
                var showShare by remember { mutableStateOf(false) }
                val (state, _) = rememberReplayState(active = true, pageOpen = true)

                BackHandler { /* permanent goodbye screen */ }

                LaunchedEffect(Unit) {
                    delay(1400)
                    showLine2 = true
                    delay(1200)
                    showButton = true
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {},
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 32.dp),
                    ) {
                        AnimatedVisibility(visible = true, enter = fadeIn()) {
                            Text(
                                text = "Goodbye.",
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                            )
                        }
                        AnimatedVisibility(visible = showLine2, enter = fadeIn()) {
                            Text(
                                text = "It was nice knowing you all, but it's my time out.",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 14.dp),
                            )
                        }
                        AnimatedVisibility(visible = showButton, enter = fadeIn()) {
                            Button(
                                onClick = { showShare = true },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFFA243C),
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier.padding(top = 28.dp),
                            ) {
                                Text("Share Wrapped", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                if (showShare) {
                    val summary = state.summary
                    if (summary != null) {
                        ModalBottomSheet(
                            onDismissRequest = { showShare = false },
                            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            ReplayShareSheet(
                                summary = summary,
                                holder = "you",
                                memberSince = state.memberSince,
                                page = null as ReplayStoryPage?,
                                onDismiss = { showShare = false },
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Loading Wrapped...", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
                        }
                        LaunchedEffect(showShare, state.loading, state.summary) {
                            if (!state.loading && state.summary == null) {
                                showShare = false
                            }
                        }
                    }
                }
            }
        }
    }
}
