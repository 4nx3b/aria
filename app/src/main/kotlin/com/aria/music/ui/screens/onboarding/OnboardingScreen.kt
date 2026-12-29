package com.aria.music.ui.screens.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aria.music.constants.AppFont
import com.aria.music.models.AriaSettings
import com.aria.music.models.CuratedSeedPalette
import com.aria.music.nativecore.RustCore
import com.aria.music.ui.components.AriaBrandEmblem
import com.aria.music.ui.components.M3EBadgeIconTile
import com.aria.music.ui.components.M3EShapes
import com.aria.music.ui.motion.m3eFloatIdle
import com.aria.music.ui.theme.AriaMotion

/**
 * First-run Material 3 Expressive Onboarding flow (ArchiveTune #24):
 * 3 calm pages: Welcome & Font/Palette -> Rust Audio DSP -> Sign in or Continue as Guest.
 */
@Composable
fun OnboardingScreen(
    settings: AriaSettings,
    onSelectFont: (AppFont) -> Unit,
    onSelectSeedColor: (Int) -> Unit,
    onToggleAmoled: (Boolean) -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onToggleSponsorBlock: (Boolean) -> Unit,
    onToggleAiFilter: (Boolean) -> Unit,
    onOpenSignIn: () -> Unit,
    onComplete: () -> Unit,
) {
    var page by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Step progress pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { idx ->
                    val pillW by animateDpAsState(
                        targetValue = if (idx == page) 28.dp else 8.dp,
                        animationSpec = AriaMotion.spatialFast(),
                        label = "onboardPillW",
                    )
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(pillW)
                            .clip(CircleShape)
                            .background(
                                if (idx <= page) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                            ),
                    )
                }
            }
            TextButton(onClick = onComplete) { Text("Skip") }
        }

        AnimatedContent(
            targetState = page,
            transitionSpec = {
                (slideInHorizontally { if (targetState > initialState) it / 4 else -it / 4 } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (targetState > initialState) -it / 4 else it / 4 } + fadeOut())
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "onboardingPage",
        ) { step ->
            when (step) {
                0 -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .m3eFloatIdle(amplitudeDp = 4.5f)
                            .size(86.dp)
                            .clip(M3EShapes.cookie9)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        AriaBrandEmblem(modifier = Modifier.size(46.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Welcome to Aria", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Material 3 Expressive YouTube Music client with native Rust DSP & audiophile tools.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(28.dp))
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (settings.uiPreset.lockedFont == null) {
                                Text("Typography", style = MaterialTheme.typography.titleSmall)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(AppFont.entries) { font ->
                                        val sel = settings.appFont == font
                                        Surface(
                                            shape = if (sel) RoundedCornerShape(12.dp) else CircleShape,
                                            color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                            onClick = { onSelectFont(font) },
                                        ) {
                                            Text(font.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        "${settings.uiPreset.label} · ${settings.uiPreset.lockedFont.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                            Text("Accent color", style = MaterialTheme.typography.titleSmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(CuratedSeedPalette.all, key = { it.name }) { pal ->
                                    val sel = settings.seedColorArgb == pal.colorArgb && !settings.dynamicColor
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color(pal.colorArgb))
                                            .then(if (sel) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                            .clickable { onSelectSeedColor(pal.colorArgb) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (sel) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("AMOLED pure black dark mode", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = settings.amoledDark, onCheckedChange = onToggleAmoled)
                            }
                        }
                    }
                }

                1 -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    M3EBadgeIconTile(Icons.Rounded.GraphicEq, M3EShapes.softBurst, size = 82.dp, iconSize = 38.dp, modifier = Modifier.m3eFloatIdle(amplitudeDp = 4.5f))
                    Spacer(Modifier.height(14.dp))
                    Text("Studio Sound Engine", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (RustCore.isAvailable) "Native Rust DSP active · 10-band EQ, BS.2B crossfeed, reverb & Spek spectrogram."
                        else "Hardware audio effects ready with smart loudness & transitions.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(24.dp))
                    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OnboardingToggle("Enable Rust EQ & FX", "You can switch to Bit-Perfect bypass anytime", settings.eqEnabled, onToggleEq)
                            OnboardingToggle("SponsorBlock auto-skip", "Jump over non-music intros & segments", settings.sponsorBlockEnabled, onToggleSponsorBlock)
                            OnboardingToggle("Hide AI & sped-up spam", "Filter nightcore, karaoke & AI cover clutter", settings.aiContentFilter, onToggleAiFilter)
                        }
                    }
                }

                else -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    M3EBadgeIconTile(Icons.Rounded.Person, M3EShapes.verySunny, size = 82.dp, iconSize = 38.dp, modifier = Modifier.m3eFloatIdle(amplitudeDp = 4.5f))
                    Spacer(Modifier.height(14.dp))
                    Text("Sync Your Library", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Sign in with YouTube Music to access liked tracks, playlists & personalized mixes — or jump straight in as a guest.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(28.dp))
                    Button(
                        onClick = {
                            onComplete()
                            onOpenSignIn()
                        },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign in with YouTube Music")
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onComplete,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Text("Continue as Guest")
                    }
                }
            }
        }

        if (page < 2) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (page > 0) {
                    OutlinedButton(onClick = { page-- }, shape = CircleShape, modifier = Modifier.weight(1f).height(50.dp)) {
                        Text("Back")
                    }
                }
                Button(onClick = { page++ }, shape = CircleShape, modifier = Modifier.weight(1f).height(50.dp)) {
                    Text("Next")
                }
            }
        }
    }
}

@Composable
private fun OnboardingToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
