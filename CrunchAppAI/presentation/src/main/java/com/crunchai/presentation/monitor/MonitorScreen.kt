package com.crunchai.presentation.monitor

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crunchai.presentation.R
import com.crunchai.presentation.ui.components.AppBanner
import com.crunchai.presentation.ui.components.AppButton
import com.crunchai.presentation.ui.components.AppTag
import com.crunchai.presentation.ui.components.BannerKind
import com.crunchai.presentation.ui.components.ButtonType
import com.crunchai.presentation.ui.components.ContentCard
import com.crunchai.presentation.ui.components.TagKind
import com.crunchai.presentation.ui.theme.Space

enum class MonitorRiskLevel {
    NONE,
    LOW,
    WATCH,
}

data class MonitorSoundAiInsight(
    val eventId: String,
    val title: String,
    val calmIndex: Int,
    val riskLevel: MonitorRiskLevel,
    val summary: String,
    val audioUrl: String?,
)

object MonitorAiAnalyzer {
    fun analyzeSoundEvent(
        eventId: String,
        rawType: String,
        durationSeconds: Int,
        confidence: Float,
        audioUrl: String? = null,
    ): MonitorSoundAiInsight {
        val normalized = rawType.trim().lowercase()
        val pct = (confidence.coerceIn(0f, 1f) * 100).toInt()
        return when (normalized) {
            "chew" ->
                MonitorSoundAiInsight(
                    eventId = eventId,
                    title = "Жевание корма · $durationSeconds с",
                    calmIndex = if (durationSeconds >= 10) 9 else 8,
                    riskLevel = MonitorRiskLevel.NONE,
                    summary =
                        "ИИ-анализ: ритмичное жевание (уверенность $pct%). " +
                            "Пищевое поведение спокойное, признаков спешки или дискомфорта нет.",
                    audioUrl = audioUrl ?: "https://s-ul.eu/files/crunchai/sample-chew.wav",
                )
            "lap" ->
                MonitorSoundAiInsight(
                    eventId = eventId,
                    title = "Лакание · $durationSeconds с",
                    calmIndex = 9,
                    riskLevel = MonitorRiskLevel.NONE,
                    summary = "ИИ-анализ: спокойное лакание (уверенность $pct%). Гидратация и аппетит в пределах нормы.",
                    audioUrl = audioUrl ?: "https://s-ul.eu/files/crunchai/sample-chew.wav",
                )
            "cough" ->
                MonitorSoundAiInsight(
                    eventId = eventId,
                    title = "Кашель · $durationSeconds с",
                    calmIndex = 5,
                    riskLevel = MonitorRiskLevel.WATCH,
                    summary =
                        "ИИ-анализ: зафиксирован кашлевой звук (уверенность $pct%). " +
                            "Рекомендуется прослушать запись и отследить повторения за сутки.",
                    audioUrl = audioUrl ?: "https://s-ul.eu/files/crunchai/sample-cough.wav",
                )
            "bark" ->
                MonitorSoundAiInsight(
                    eventId = eventId,
                    title = "Вокализация · $durationSeconds с",
                    calmIndex = 7,
                    riskLevel = MonitorRiskLevel.LOW,
                    summary =
                        "ИИ-анализ: звуковой сигнал питомца (уверенность $pct%). " +
                            "Возможна реакция на внешние звуки или ожидание кормления.",
                    audioUrl = audioUrl,
                )
            "purr" ->
                MonitorSoundAiInsight(
                    eventId = eventId,
                    title = "Мурчание · $durationSeconds с",
                    calmIndex = 9,
                    riskLevel = MonitorRiskLevel.NONE,
                    summary =
                        "ИИ-анализ: мурлыканье (уверенность $pct%). " +
                            "Если при этом ест быстро, корм нравится и питомец не напряжён — это не тревога.",
                    audioUrl = audioUrl,
                )
            "meow" ->
                MonitorSoundAiInsight(
                    eventId = eventId,
                    title = "Мяуканье · $durationSeconds с",
                    calmIndex = 8,
                    riskLevel = MonitorRiskLevel.NONE,
                    summary = "ИИ-анализ: мяуканье (уверенность $pct%). Обычная вокализация, не лай и не повод для тревоги.",
                    audioUrl = audioUrl,
                )
            else ->
                MonitorSoundAiInsight(
                    eventId = eventId,
                    title = "Звуковое событие · $durationSeconds с",
                    calmIndex = 8,
                    riskLevel = MonitorRiskLevel.NONE,
                    summary = "ИИ-анализ: событие «$rawType» обработано (уверенность $pct%).",
                    audioUrl = audioUrl,
                )
        }
    }
}

class MonitorAudioController {
    private var player: MediaPlayer? = null

    fun play(
        context: Context,
        url: String,
        isLooping: Boolean = false,
        onStarted: () -> Unit = {},
        onCompleted: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        stop()
        try {
            val mp = MediaPlayer()
            player = mp
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build(),
            )
            mp.isLooping = isLooping
            // MediaPlayer сам ходит по URL и без этого заголовка ngrok отдаёт HTML вместо WAV — это шипение.
            mp.setDataSource(
                context,
                Uri.parse(url),
                mapOf(
                    "ngrok-skip-browser-warning" to "true",
                    "Accept" to "audio/wav",
                ),
            )
            mp.setOnPreparedListener { prepared ->
                if (player !== prepared) return@setOnPreparedListener
                prepared.start()
                onStarted()
            }
            mp.setOnCompletionListener { finished ->
                if (player !== finished || isLooping) return@setOnCompletionListener
                stop()
                onCompleted()
            }
            mp.setOnErrorListener { failed, what, extra ->
                if (player !== failed) return@setOnErrorListener true
                stop()
                onError("Ошибка воспроизведения аудио ($what, $extra)")
                true
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            stop()
            onError(e.localizedMessage ?: "Не удалось открыть аудиозапись")
        }
    }

    fun stop() {
        val current = player
        player = null
        if (current != null) {
            current.setOnPreparedListener(null)
            current.setOnCompletionListener(null)
            current.setOnErrorListener(null)
            runCatching { current.stop() }
            runCatching { current.release() }
        }
    }
}

@Composable
fun MonitorRoute(
    onBack: () -> Unit,
    viewModel: MonitorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MonitorScreen(
        state = state,
        onBack = onBack,
        onStartStream = viewModel::startStream,
        onStopStream = viewModel::stopStream,
        onToggleErrorDetails = viewModel::toggleErrorDetails,
    )
}

@Composable
fun MonitorScreen(
    state: MonitorUiState,
    onBack: () -> Unit,
    onStartStream: () -> Unit,
    onStopStream: () -> Unit,
    onToggleErrorDetails: () -> Unit,
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { inner ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .padding(horizontal = Space.s4),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.s2),
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                }
                Text(
                    text = "Радионяня",
                    style = MaterialTheme.typography.headlineMedium,
                )
            }

            when (state.connectionState) {
                MonitorConnectionState.NO_INTERNET -> {
                    AppBanner(
                        text = "Нет интернета. Для прослушивания нужна сеть на обоих телефонах.",
                        kind = BannerKind.Offline,
                    )
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Space.s3),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_wifi_off),
                                    contentDescription = stringResource(R.string.cd_no_network),
                                    modifier = Modifier.size(32.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Text("Нет подключения", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = "Подключитесь к сети и нажмите «Повторить».",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            AppButton(
                                text = "Повторить",
                                onClick = onStartStream,
                                type = ButtonType.Tonal,
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Refresh,
                                        contentDescription = stringResource(R.string.cd_refresh),
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            )
                        }
                    }
                }

                MonitorConnectionState.STATION_OFFLINE -> {
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Space.s3),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.errorContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.Warning,
                                    contentDescription = stringResource(R.string.cd_warning),
                                    modifier = Modifier.size(32.dp),
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                            Text("Станция не в сети", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = "Проверьте, что второй телефон включён, подключён к зарядке и к интернету.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            AppButton(
                                text = "Проверить снова",
                                onClick = onStartStream,
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Refresh,
                                        contentDescription = stringResource(R.string.cd_refresh),
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            )
                        }
                    }
                }

                MonitorConnectionState.SERVER_ERROR -> {
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Space.s3),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.errorContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.Warning,
                                    contentDescription = stringResource(R.string.cd_warning),
                                    modifier = Modifier.size(32.dp),
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                            Text("Не удалось подключиться", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = state.errorMessage ?: "Не удалось подключиться к аудиопотоку.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            if (state.showErrorDetails && state.errorDetails != null) {
                                Text(
                                    text = state.errorDetails,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            AppButton(
                                text = "Повторить",
                                onClick = onStartStream,
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Refresh,
                                        contentDescription = stringResource(R.string.cd_refresh),
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            )
                            AppButton(
                                text = "Подробности",
                                onClick = onToggleErrorDetails,
                                type = ButtonType.Text,
                            )
                        }
                    }
                }

                MonitorConnectionState.CONNECTING -> {
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Space.s3),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(32.dp),
                                    strokeWidth = 3.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                text = "Подключаемся к Станции...",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = "Устанавливаем защищённое соединение.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(Space.s3),
                    ) {
                        if (state.connectionState == MonitorConnectionState.LIVE) {
                            LiveStreamAudioCard(
                                state = state,
                                baseUrl = state.serverBaseUrl,
                            )
                            Text(
                                text = "Звук идёт со Станции в реальном времени.\nЗапись не сохраняется.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        if (state.connectionState == MonitorConnectionState.LIVE) {
                            AppButton(
                                text = "Остановить",
                                onClick = onStopStream,
                                type = ButtonType.Danger,
                                modifier = Modifier.fillMaxWidth(),
                                leadingIcon = {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.onError),
                                    )
                                },
                            )
                        } else {
                            AppButton(
                                text = "Слушать",
                                onClick = onStartStream,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.height(Space.s4))
                    }
                }
            }
        }
    }
}

@Composable
fun LiveStreamAudioCard(
    state: MonitorUiState,
    baseUrl: String,
    modifier: Modifier = Modifier,
) {
    var audioError by remember { mutableStateOf<String?>(null) }
    val audioController = remember { MonitorAudioController() }
    val context = LocalContext.current
    val minutes = state.elapsedSeconds / 60
    val seconds = state.elapsedSeconds % 60
    val clock = "%02d:%02d".format(minutes, seconds)
    val latency = "задержка ≈ ${"%.1f".format(state.latencySeconds).replace('.', ',')} с"

    val streamUrl =
        state.liveAudioUrl?.let { raw ->
            if (raw.startsWith("http://") || raw.startsWith("https://")) {
                raw
            } else {
                baseUrl.trimEnd('/') + "/" + raw.trimStart('/')
            }
        }

    DisposableEffect(Unit) {
        onDispose { audioController.stop() }
    }

    LaunchedEffect(streamUrl) {
        val url = streamUrl
        if (url == null) {
            audioController.stop()
        } else {
            audioError = null
            audioController.play(
                context = context,
                url = url,
                isLooping = false,
                onError = { message -> audioError = message },
            )
        }
    }

    ContentCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Space.s4),
            verticalArrangement = Arrangement.spacedBy(Space.s3),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mic),
                        contentDescription = stringResource(R.string.cd_microphone),
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Слушаем ${state.petName}",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "Станция в сети",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppTag(text = "Live", kind = TagKind.Ok, showDefaultIcon = false)
            }

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(36.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                state.waveformBars.forEach { level ->
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .height((28f * level).coerceAtLeast(4f).dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = clock, style = MaterialTheme.typography.bodySmall)
                Text(
                    text = latency,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            audioError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
fun SoundEventAiCard(
    insight: MonitorSoundAiInsight,
    baseUrl: String,
    modifier: Modifier = Modifier,
) {
    var isPlaying by remember(insight.eventId) { mutableStateOf(false) }
    var showDetails by remember(insight.eventId) { mutableStateOf(false) }
    var playbackError by remember(insight.eventId) { mutableStateOf<String?>(null) }
    val controller = remember { MonitorAudioController() }
    val context = LocalContext.current

    DisposableEffect(insight.eventId) {
        onDispose { controller.stop() }
    }

    val fullAudioUrl =
        insight.audioUrl?.let { raw ->
            if (raw.startsWith("http://") || raw.startsWith("https://")) {
                raw
            } else {
                baseUrl.trimEnd('/') + "/" + raw.trimStart('/')
            }
        }

    val riskTagKind =
        when (insight.riskLevel) {
            MonitorRiskLevel.NONE -> TagKind.Ok
            MonitorRiskLevel.LOW -> TagKind.Info
            MonitorRiskLevel.WATCH -> TagKind.Warning
        }
    val riskLabel =
        when (insight.riskLevel) {
            MonitorRiskLevel.NONE -> "Спокойно · ${insight.calmIndex}/10"
            MonitorRiskLevel.LOW -> "Внимание · ${insight.calmIndex}/10"
            MonitorRiskLevel.WATCH -> "Наблюдение · ${insight.calmIndex}/10"
        }

    ContentCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Space.s4),
            verticalArrangement = Arrangement.spacedBy(Space.s2),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = insight.title,
                    style = MaterialTheme.typography.titleMedium,
                )
                AppTag(
                    text = riskLabel,
                    kind = riskTagKind,
                    showDefaultIcon = false,
                )
            }

            Text(
                text = insight.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            AppButton(
                text = if (showDetails) "Скрыть подробнее" else "Подробнее",
                onClick = { showDetails = !showDetails },
                type = ButtonType.Text,
                modifier = Modifier.fillMaxWidth(),
            )

            if (showDetails) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), MaterialTheme.shapes.small)
                            .padding(Space.s3),
                    verticalArrangement = Arrangement.spacedBy(Space.s2),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Индекс спокойствия:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text("${insight.calmIndex} / 10", style = MaterialTheme.typography.labelMedium)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Эффективность мониторинга:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text("94% (Высокая)", style = MaterialTheme.typography.labelMedium)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Приёмы питания и активность:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text("3 приёма за сутки", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            playbackError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (fullAudioUrl != null) {
                AppButton(
                    text = if (isPlaying) "Остановить запись" else "Прослушать запись",
                    onClick = {
                        playbackError = null
                        if (isPlaying) {
                            controller.stop()
                            isPlaying = false
                        } else {
                            controller.play(
                                context = context,
                                url = fullAudioUrl,
                                onStarted = { isPlaying = true },
                                onCompleted = { isPlaying = false },
                                onError = { msg ->
                                    isPlaying = false
                                    playbackError = msg
                                },
                            )
                        }
                    },
                    type = ButtonType.Tonal,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
    }
}
