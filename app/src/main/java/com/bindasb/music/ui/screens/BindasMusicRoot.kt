package com.bindasb.music.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.bindasb.music.model.AudioDspState
import com.bindasb.music.model.AudioTrackItem
import com.bindasb.music.model.SourcePlatform
import com.bindasb.music.ui.BindasMusicViewModel
import com.bindasb.music.ui.components.LiquidAudioBars
import com.bindasb.music.ui.components.LiquidGlassBackdrop
import com.bindasb.music.ui.components.LiquidGlassCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BindasMusicRoot(viewModel: BindasMusicViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val dspState by viewModel.dspState.collectAsState()
    val context = LocalContext.current

    var showNowPlayingSheet by remember { mutableStateOf(false) }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.scanLocalMusic()
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, audioPermission) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.scanLocalMusic()
        }
    }

    LiquidGlassBackdrop(isPlaying = uiState.isPlaying) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp)
            ) {
                TopBrandHeader(
                    hiResActive = dspState.hiResFloatPcmEnabled,
                    spatialActive = dspState.spatialAudioEnabled
                )

                AnimatedVisibility(
                    visible = uiState.statusMessage != null,
                    enter = fadeIn(tween(220)) + slideInVertically { -it / 2 },
                    exit = fadeOut(tween(180)) + slideOutVertically { -it / 2 }
                ) {
                    uiState.statusMessage?.let { msg ->
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            shape = RoundedCornerShape(24.dp),
                            contentPadding = 12.dp,
                            onClick = { viewModel.clearStatusMessage() }
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = uiState.selectedTab,
                    transitionSpec = {
                        val direction = if (targetState > initialState) 1 else -1
                        (fadeIn(tween(260)) + slideInHorizontally(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) { direction * it / 5 }) togetherWith
                            (fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { -direction * it / 6 })
                    },
                    modifier = Modifier.weight(1f),
                    label = "tab_content"
                ) { tab ->
                    when (tab) {
                        1 -> LocalLibraryScreen(
                            tracks = uiState.localTracks,
                            currentTrackId = uiState.currentTrack?.id,
                            isPlaying = uiState.isPlaying,
                            isScanning = uiState.isScanningLocal,
                            onRequestPermissionAndScan = {
                                val granted = ContextCompat.checkSelfPermission(context, audioPermission) ==
                                    PackageManager.PERMISSION_GRANTED
                                if (granted) viewModel.scanLocalMusic()
                                else permissionLauncher.launch(audioPermission)
                            },
                            onTrackClick = { track ->
                                viewModel.playTrack(track, uiState.localTracks)
                            }
                        )

                        0 -> OpenStreamingScreen(
                            selectedPlatform = uiState.selectedPlatform,
                            selectedRadioMood = uiState.selectedRadioMood,
                            streamTracks = uiState.streamTracks,
                            currentTrackId = uiState.currentTrack?.id,
                            isPlaying = uiState.isPlaying,
                            isLoading = uiState.isLoadingStreams,
                            onSelectPlatform = viewModel::selectStreamingPlatform,
                            onSelectRadioMood = viewModel::selectRadioMood,
                            onSearch = viewModel::searchOpenStreams,
                            onAddDirectUrl = viewModel::addAndPlayDirectUrl,
                            onTrackClick = { track ->
                                viewModel.playTrack(track, uiState.streamTracks)
                            }
                        )

                        2 -> AudioDspScreen(
                            dspState = dspState,
                            onToggleEq = viewModel.audioEngine::setEqEnabled,
                            onSelectPreset = viewModel.audioEngine::applyPreset,
                            onBandChange = viewModel.audioEngine::setBandLevel,
                            onBassBoostChange = viewModel.audioEngine::setBassBoost,
                            onSurroundChange = viewModel.audioEngine::setSurroundStrength,
                            onReverbChange = viewModel.audioEngine::setReverbPreset,
                            onSpatialToggle = viewModel.audioEngine::setSpatialAudioEnabled,
                            onHiResToggle = viewModel.audioEngine::setHiResFloatPcm,
                            onOffloadToggle = viewModel.audioEngine::setAudioOffload
                        )

                        else -> SettingsScreen(
                            useMonet = uiState.useMonetDynamicColor,
                            onToggleMonet = viewModel::toggleMonetDynamicColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(146.dp))
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(
                    visible = uiState.currentTrack != null,
                    enter = slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    ) { it } + fadeIn(tween(260)),
                    exit = slideOutVertically { it } + fadeOut(tween(180))
                ) {
                    uiState.currentTrack?.let { track ->
                        MiniPlayerGlassBar(
                            track = track,
                            isPlaying = uiState.isPlaying,
                            onPlayPause = viewModel::togglePlayPause,
                            onNext = viewModel::skipNext,
                            onExpand = { showNowPlayingSheet = true }
                        )
                    }
                }

                LiquidGlassNavBar(
                    selectedTab = uiState.selectedTab,
                    onSelectTab = viewModel::selectTab
                )
            }
        }
    }

    if (showNowPlayingSheet && uiState.currentTrack != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showNowPlayingSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
            tonalElevation = 0.dp,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            NowPlayingSheetContent(
                track = uiState.currentTrack!!,
                isPlaying = uiState.isPlaying,
                positionMs = uiState.positionMs,
                durationMs = uiState.durationMs,
                dspState = dspState,
                onSeek = viewModel::seekTo,
                onPlayPause = viewModel::togglePlayPause,
                onPrev = viewModel::skipPrevious,
                onNext = viewModel::skipNext,
                onOpenDsp = {
                    showNowPlayingSheet = false
                    viewModel.selectTab(2)
                }
            )
        }
    }
}

@Composable
private fun TopBrandHeader(hiResActive: Boolean, spatialActive: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "Bindas Music",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "By Bhupati Sahu (Bindas B) · Open Source",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (hiResActive) {
                StatusPill(text = "HI-RES", color = MaterialTheme.colorScheme.primary)
            }
            if (spatialActive) {
                StatusPill(text = "3D", color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.22f))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

@Composable
private fun LocalLibraryScreen(
    tracks: List<AudioTrackItem>,
    currentTrackId: String?,
    isPlaying: Boolean,
    isScanning: Boolean,
    onRequestPermissionAndScan: () -> Unit,
    onTrackClick: (AudioTrackItem) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            shape = RoundedCornerShape(32.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Phone & SD Card",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${tracks.size} lossless tracks · synced to Android Auto",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilledIconButton(
                    onClick = onRequestPermissionAndScan,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Scan storage")
                }
            }
        }

        if (tracks.isEmpty()) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(32.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isScanning) "Scanning Phone & SD Card..." else "Grant Audio Permission to Load Library",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Button(
                        onClick = onRequestPermissionAndScan,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text("Scan Local & SD Card")
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(tracks, key = { it.id }) { track ->
                    TrackGlassRow(
                        track = track,
                        isActive = track.id == currentTrackId,
                        isPlaying = isPlaying,
                        onClick = { onTrackClick(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun OpenStreamingScreen(
    selectedPlatform: SourcePlatform,
    selectedRadioMood: String,
    streamTracks: List<AudioTrackItem>,
    currentTrackId: String?,
    isPlaying: Boolean,
    isLoading: Boolean,
    onSelectPlatform: (SourcePlatform) -> Unit,
    onSelectRadioMood: (String) -> Unit,
    onSearch: (String) -> Unit,
    onAddDirectUrl: (String, String) -> Unit,
    onTrackClick: (AudioTrackItem) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var customTitle by remember { mutableStateOf("") }
    var customUrl by remember { mutableStateOf("") }

    val platforms = listOf(
        SourcePlatform.AUDIUS,
        SourcePlatform.OPEN_RADIO,
        SourcePlatform.ARCHIVE_FLAC,
        SourcePlatform.DIRECT_URL
    )

    val radioMoods = listOf(
        "india" to "India Top",
        "bollywood" to "Bollywood",
        "hindi" to "Hindi",
        "flac" to "Hi-Res FLAC",
        "lofi" to "Lo-Fi Chill"
    )

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // Open-Source Platform Selector Pills (Zero API Key Needed)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                platforms.forEach { platform ->
                    val active = platform == selectedPlatform
                    val pillBg by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.26f),
                        animationSpec = tween(220),
                        label = "platform_pill"
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(pillBg)
                            .clickable { onSelectPlatform(platform) }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = platform.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (selectedPlatform == SourcePlatform.DIRECT_URL) {
            item {
                LiquidGlassCard(shape = RoundedCornerShape(30.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Direct Open Stream URL",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        GlassTextField(
                            value = customTitle,
                            onValueChange = { customTitle = it },
                            placeholder = "Track or Station Name"
                        )
                        GlassTextField(
                            value = customUrl,
                            onValueChange = { customUrl = it },
                            placeholder = "https://... (.flac, .mp3, .m3u8, .mpd)"
                        )
                        Button(
                            onClick = {
                                onAddDirectUrl(customTitle, customUrl)
                                customTitle = ""
                                customUrl = ""
                            },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.CloudQueue, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Stream Now in Hi-Res")
                        }
                    }
                }
            }
        } else {
            item {
                LiquidGlassCard(shape = RoundedCornerShape(30.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val subtitle = when (selectedPlatform) {
                            SourcePlatform.AUDIUS -> "Direct decentralized streaming · No API key · Ad-free"
                            SourcePlatform.OPEN_RADIO -> "45,000+ live stations worldwide · No API key"
                            else -> "Lossless FLAC & MP3 open catalog · No API key"
                        }
                        Text(
                            text = selectedPlatform.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        GlassTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = "Search songs, artists, or stations..."
                        )
                        Button(
                            onClick = { onSearch(query) },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (isLoading) "Loading..." else "Search ${selectedPlatform.label}")
                        }
                    }
                }
            }

            if (selectedPlatform == SourcePlatform.OPEN_RADIO) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        radioMoods.forEach { (key, label) ->
                            val active = selectedRadioMood == key
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (active) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)
                                        else MaterialTheme.colorScheme.surface.copy(alpha = 0.26f)
                                    )
                                    .clickable { onSelectRadioMood(key) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else {
            item {
                Text(
                    text = "Online Music (${streamTracks.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(streamTracks, key = { it.id }) { track ->
                TrackGlassRow(
                    track = track,
                    isActive = track.id == currentTrackId,
                    isPlaying = isPlaying,
                    onClick = { onTrackClick(track) }
                )
            }
        }
    }
}

@Composable
private fun AudioDspScreen(
    dspState: AudioDspState,
    onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (String) -> Unit,
    onBandChange: (Short, Short) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onSurroundChange: (Int) -> Unit,
    onReverbChange: (Short) -> Unit,
    onSpatialToggle: (Boolean) -> Unit,
    onHiResToggle: (Boolean) -> Unit,
    onOffloadToggle: (Boolean) -> Unit
) {
    val reverbLabels = listOf("Off", "Small Room", "Med Room", "Large Room", "Med Hall", "Large Hall", "Plate")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiquidGlassCard(shape = RoundedCornerShape(32.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.HighQuality, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Hi-Res 32-bit Float PCM", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Direct high-dynamic-range output to DAC & Car Audio",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(checked = dspState.hiResFloatPcmEnabled, onCheckedChange = onHiResToggle)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SurroundSound, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("3D Spatial & Surround Sound", style = MaterialTheme.typography.titleMedium)
                            val hwNote = when {
                                dspState.deviceSpatializerAvailable && dspState.headTrackingAvailable ->
                                    "Hardware Spatializer + Head Tracking Active"
                                dspState.deviceSpatializerAvailable ->
                                    "Hardware Spatializer Ready"
                                else -> "Software Virtualizer + 3D Stage Active"
                            }
                            Text(
                                hwNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(checked = dspState.spatialAudioEnabled, onCheckedChange = onSpatialToggle)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Hardware Audio Offload", style = MaterialTheme.typography.titleMedium)
                    Switch(checked = dspState.audioOffloadEnabled, onCheckedChange = onOffloadToggle)
                }
            }
        }

        LiquidGlassCard(shape = RoundedCornerShape(32.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("3D Soundstage & Bass Engine", style = MaterialTheme.typography.titleMedium)

                DspSliderRow(
                    label = "3D Surround Width",
                    valueText = "${dspState.surroundStrength / 10}%",
                    value = dspState.surroundStrength / 1000f,
                    onValueChange = { onSurroundChange((it * 1000).toInt()) }
                )

                DspSliderRow(
                    label = "Sub-Bass Boost",
                    valueText = "${dspState.bassBoostStrength / 10}%",
                    value = dspState.bassBoostStrength / 1000f,
                    onValueChange = { onBassBoostChange((it * 1000).toInt()) }
                )

                Text(
                    text = "3D Acoustic Room Reverb",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    reverbLabels.forEachIndexed { idx, label ->
                        val active = dspState.reverbPreset.toInt() == idx
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)
                                    else MaterialTheme.colorScheme.surface.copy(alpha = 0.30f)
                                )
                                .clickable { onReverbChange(idx.toShort()) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        LiquidGlassCard(shape = RoundedCornerShape(32.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text("Graphic Equalizer", style = MaterialTheme.typography.titleMedium)
                    }
                    Switch(checked = dspState.eqEnabled, onCheckedChange = onToggleEq)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dspState.presets.forEach { preset ->
                        val active = dspState.selectedPreset == preset
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                                    else MaterialTheme.colorScheme.surface.copy(alpha = 0.28f)
                                )
                                .clickable { onSelectPreset(preset) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (dspState.bands.isEmpty()) {
                    Text(
                        text = "Start playing any track to bind the live hardware Equalizer bands.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    dspState.bands.forEach { band ->
                        val freqLabel = if (band.centerFreqHz >= 1000) {
                            "${band.centerFreqHz / 1000} kHz"
                        } else {
                            "${band.centerFreqHz} Hz"
                        }
                        val db = band.levelMb / 100f
                        val normalized = (band.levelMb - band.minLevelMb).toFloat() /
                            (band.maxLevelMb - band.minLevelMb).coerceAtLeast(1)

                        DspSliderRow(
                            label = freqLabel,
                            valueText = "${if (db >= 0) "+" else ""}${"%.1f".format(db)} dB",
                            value = normalized.coerceIn(0f, 1f),
                            onValueChange = { ratio ->
                                val mb = (band.minLevelMb + ratio * (band.maxLevelMb - band.minLevelMb)).toInt().toShort()
                                onBandChange(band.index, mb)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    useMonet: Boolean,
    onToggleMonet: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiquidGlassCard(shape = RoundedCornerShape(32.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Material 3 Expressive + Monet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Dynamic wallpaper color extraction (Android 12+)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = useMonet, onCheckedChange = onToggleMonet)
            }
        }

        LiquidGlassCard(shape = RoundedCornerShape(32.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("100% Open-Source · Zero API Keys", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Streams directly from Audius Open Network, Radio Browser (45,000+ live stations), and Internet Archive Lossless FLAC with zero login, zero API keys, and zero ads.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        LiquidGlassCard(shape = RoundedCornerShape(32.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DirectionsCar,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Android Auto Unified Sync", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Phone UI & Android Auto share the exact same live queue, Hi-Res engine, and Equalizer. For sideloaded APKs, enable Unknown Sources once in Android Auto Developer Settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        LiquidGlassCard(shape = RoundedCornerShape(32.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Bindas Music v1.2.1 · MIT Open Source", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Created by Bhupati Sahu (Bindas B) · Liquid Glass · Android Auto · Material 3 Expressive",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TrackGlassRow(
    track: AudioTrackItem,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        tintAlpha = if (isActive) 0.36f else 0.18f,
        contentPadding = 12.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                if (track.artworkUri != null) {
                    AsyncImage(
                        model = track.artworkUri,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} · ${track.source.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.qualityBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (track.isHiRes) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
                )
            }

            if (isActive) {
                LiquidAudioBars(
                    isPlaying = isPlaying,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerGlassBar(
    track: AudioTrackItem,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit
) {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        tintAlpha = 0.38f,
        contentPadding = 12.dp,
        onClick = onExpand
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Crossfade(targetState = track.artworkUri, label = "mini_art") { art ->
                    if (art != null) {
                        AsyncImage(
                            model = art,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Rounded.Album, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LiquidAudioBars(
                        isPlaying = isPlaying,
                        color = MaterialTheme.colorScheme.primary,
                        barCount = 3,
                        maxHeight = 12.dp
                    )
                    Text(
                        text = "${track.artist} · ${track.qualityBadge}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FilledIconButton(
                onClick = onPlayPause,
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play or Pause"
                )
            }

            IconButton(onClick = onNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next")
            }
        }
    }
}

@Composable
private fun LiquidGlassNavBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val items: List<Pair<String, ImageVector>> = listOf(
        "Home" to Icons.Rounded.CloudQueue,
        "Local" to Icons.Rounded.LibraryMusic,
        "DSP 3D" to Icons.Rounded.Tune,
        "Settings" to Icons.Rounded.Settings
    )

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        tintAlpha = 0.36f,
        contentPadding = 8.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, (label, icon) ->
                val active = selectedTab == idx
                val pillColor by animateColorAsState(
                    targetValue = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                    else Color.Transparent,
                    animationSpec = tween(240),
                    label = "nav_pill"
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pillColor)
                        .clickable { onSelectTab(idx) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            modifier = Modifier.size(20.dp),
                            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AnimatedVisibility(visible = active) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingSheetContent(
    track: AudioTrackItem,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    dspState: AudioDspState,
    onSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenDsp: () -> Unit
) {
    val artScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.90f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "art_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(255.dp)
                    .blur(45.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isPlaying) 0.42f else 0.20f))
            )

            Box(
                modifier = Modifier
                    .size(240.dp)
                    .graphicsLayer {
                        scaleX = artScale
                        scaleY = artScale
                    }
                    .clip(RoundedCornerShape(42.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Crossfade(targetState = track.artworkUri, label = "full_art") { art ->
                    if (art != null) {
                        AsyncImage(
                            model = art,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            modifier = Modifier.size(88.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${track.artist} · ${track.album}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(text = track.qualityBadge, color = MaterialTheme.colorScheme.primary)
            if (dspState.spatialAudioEnabled) {
                StatusPill(text = "3D SURROUND", color = MaterialTheme.colorScheme.tertiary)
            }
            LiquidAudioBars(
                isPlaying = isPlaying,
                color = MaterialTheme.colorScheme.secondary,
                barCount = 4,
                maxHeight = 16.dp
            )
        }

        val safeDuration = durationMs.coerceAtLeast(1L)
        Slider(
            value = (positionMs.toFloat() / safeDuration).coerceIn(0f, 1f),
            onValueChange = { ratio -> onSeek((ratio * safeDuration).toLong()) },
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatTime(positionMs), style = MaterialTheme.typography.labelSmall)
            Text(if (durationMs > 0L) formatTime(durationMs) else "LIVE", style = MaterialTheme.typography.labelSmall)
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            IconButton(onClick = onPrev, modifier = Modifier.size(54.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(34.dp))
            }

            FilledIconButton(
                onClick = onPlayPause,
                shape = CircleShape,
                modifier = Modifier.size(76.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play Pause",
                    modifier = Modifier.size(38.dp)
                )
            }

            IconButton(onClick = onNext, modifier = Modifier.size(54.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(34.dp))
            }
        }

        Button(
            onClick = onOpenDsp,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        ) {
            Icon(Icons.Rounded.Equalizer, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Equalizer · Surround · 3D Sound")
        }
    }
}

@Composable
private fun DspSliderRow(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(
                valueText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        shape = RoundedCornerShape(22.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.24f),
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
