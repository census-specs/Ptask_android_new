package com.example.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.launch

private data class OnbSlide(val icon: ImageVector, val titleRes: Int, val descRes: Int)

private val SLIDES = listOf(
    OnbSlide(Icons.Rounded.CheckCircle, R.string.onb_slide_1_title, R.string.onb_slide_1_desc),
    OnbSlide(Icons.Rounded.Repeat, R.string.onb_slide_2_title, R.string.onb_slide_2_desc),
    OnbSlide(Icons.Rounded.TrackChanges, R.string.onb_slide_3_title, R.string.onb_slide_3_desc),
    OnbSlide(Icons.Rounded.AutoFixHigh, R.string.onb_slide_4_title, R.string.onb_slide_4_desc)
)

@Composable
fun OnboardingOverlay(
    supabaseConfigured: Boolean,
    onContinueLocal: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenRegister: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val pager = rememberPagerState(pageCount = { SLIDES.size })
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onContinueLocal) { Text(stringResource(R.string.action_skip)) }
            }

            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                val sl = SLIDES[page]
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(32.dp),
                        color = cs.primaryContainer,
                        shadowElevation = 2.dp,
                        modifier = Modifier.size(116.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(sl.icon, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(56.dp))
                        }
                    }
                    Spacer(Modifier.height(28.dp))
                    Text(stringResource(sl.titleRes), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(sl.descRes), style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }

            // Dots
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(SLIDES.size) { i ->
                    val active = pager.currentPage == i
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(if (active) 24.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (active) cs.primary else cs.outlineVariant)
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            if (pager.currentPage < SLIDES.lastIndex) {
                Button(
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("onboarding_next")
                ) {
                    Text(stringResource(R.string.action_next), style = MaterialTheme.typography.titleMedium)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onContinueLocal,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("onboarding_start")
                    ) {
                        Text(
                            stringResource(if (supabaseConfigured) R.string.action_continue_local else R.string.action_start),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (supabaseConfigured) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onOpenLogin, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                                Text(stringResource(R.string.action_sign_in))
                            }
                            FilledTonalButton(onClick = onOpenRegister, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                                Text(stringResource(R.string.action_create_account))
                            }
                        }
                    }
                }
            }
        }
    }
}
