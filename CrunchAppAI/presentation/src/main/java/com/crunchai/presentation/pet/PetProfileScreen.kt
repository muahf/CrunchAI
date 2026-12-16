package com.crunchai.presentation.pet

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crunchai.presentation.R
import com.crunchai.presentation.ui.components.AppBanner
import com.crunchai.presentation.ui.components.AppBottomBar
import com.crunchai.presentation.ui.components.AppButton
import com.crunchai.presentation.ui.components.AppChip
import com.crunchai.presentation.ui.components.AppTag
import com.crunchai.presentation.ui.components.AppTextField
import com.crunchai.presentation.ui.components.BannerKind
import com.crunchai.presentation.ui.components.ButtonType
import com.crunchai.presentation.ui.components.MainTab
import com.crunchai.presentation.ui.components.TagKind
import com.crunchai.presentation.ui.theme.Space
import com.example.crunchai.domain.model.Species

@Composable
fun PetProfileRoute(
    onNavigateToHome: () -> Unit,
    onNavigateToDiary: () -> Unit,
    viewModel: PetProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val photoPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                val bytes =
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    }.getOrNull()
                if (bytes != null && bytes.isNotEmpty()) {
                    viewModel.onPhotoBytes(bytes)
                } else {
                    viewModel.onPhotoSelected(uri.toString())
                }
            }
        }
    PetProfileScreen(
        state = state,
        onAddPhotoClick = {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onNameChange = viewModel::onNameChange,
        onSpeciesChange = viewModel::onSpeciesChange,
        onAgeChange = viewModel::onAgeChange,
        onAgeUnitChange = viewModel::onAgeUnitChange,
        onWeightChange = viewModel::onWeightChange,
        onBodyScoreChange = viewModel::onBodyScoreChange,
        onSave = viewModel::save,
        onNavigateToHome = onNavigateToHome,
        onNavigateToDiary = onNavigateToDiary,
    )
}

@Composable
fun PetProfileScreen(
    state: PetProfileUiState,
    onAddPhotoClick: () -> Unit,
    onNameChange: (String) -> Unit,
    onSpeciesChange: (Species) -> Unit,
    onAgeChange: (String) -> Unit,
    onAgeUnitChange: (AgeUnit) -> Unit,
    onWeightChange: (String) -> Unit,
    onBodyScoreChange: (Int) -> Unit,
    onSave: () -> Unit,
    onNavigateToHome: () -> Unit,
    onNavigateToDiary: () -> Unit,
) {
    val enabled = !state.isSaving
    val context = LocalContext.current
    val petImageBitmap =
        remember(state.photoUri) {
            state.photoUri?.let { uriStr ->
                runCatching {
                    val bitmap =
                        if (uriStr.startsWith("content:") || uriStr.startsWith("file:")) {
                            context.contentResolver.openInputStream(android.net.Uri.parse(uriStr))?.use {
                                android.graphics.BitmapFactory.decodeStream(it)
                            }
                        } else {
                            android.graphics.BitmapFactory.decodeFile(uriStr)
                        }
                    bitmap?.asImageBitmap()
                }.getOrNull()
            }
        }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            AppBottomBar(
                selected = MainTab.Pet,
                onHome = onNavigateToHome,
                onDiary = onNavigateToDiary,
                onPet = {},
            )
        },
    ) { inner ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .padding(horizontal = Space.s4),
        ) {
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Space.s4),
            ) {
                Spacer(Modifier.height(Space.s2))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Питомец",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    state.userEmail?.takeIf { it.isNotBlank() }?.let { email ->
                        AppTag(
                            text = "Аккаунт: $email",
                            kind = TagKind.Info,
                            showDefaultIcon = false,
                        )
                    }
                }

                // Баннер ошибки сервера (состояние 4)
                state.serverError?.let { errorText ->
                    AppBanner(
                        text = errorText,
                        kind = BannerKind.Error,
                        actionText = "Повторить",
                        onAction = onSave,
                    )
                }
                // Баннер отсутствия интернета (состояние 5)
                if (state.isOffline) {
                    AppBanner(
                        text = "Нет интернета. Профиль сохранится на телефоне и отправится позже.",
                        kind = BannerKind.Offline,
                    )
                }
                // Аватар с фото питомца + кнопка «Добавить фото»
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.s4),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (petImageBitmap != null) {
                            Image(
                                bitmap = petImageBitmap,
                                contentDescription = "Фото питомца",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.paw),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    AppButton(
                        text = if (state.photoUri != null) "Изменить фото" else "Добавить фото",
                        onClick = onAddPhotoClick,
                        type = ButtonType.Outline,
                        enabled = enabled,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.camera),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
                // Поле «Имя»
                AppTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    label = "Имя",
                    placeholder = "Например, Рекс",
                    enabled = enabled,
                    errorText = state.fieldErrors["name"],
                    modifier = Modifier.fillMaxWidth(),
                )
                // Секция «Вид»
                Column(verticalArrangement = Arrangement.spacedBy(Space.s2)) {
                    Text(
                        text = "Вид",
                        style = MaterialTheme.typography.bodySmall,
                        color =
                            if (state.fieldErrors["species"] != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                        AppChip(
                            text = "Кошка",
                            selected = state.species == Species.CAT,
                            onClick = { if (enabled) onSpeciesChange(Species.CAT) },
                        )
                        AppChip(
                            text = "Собака",
                            selected = state.species == Species.DOG,
                            onClick = { if (enabled) onSpeciesChange(Species.DOG) },
                        )
                        AppChip(
                            text = "Другое",
                            selected = state.species == Species.OTHER,
                            onClick = { if (enabled) onSpeciesChange(Species.OTHER) },
                        )
                    }
                    state.fieldErrors["species"]?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                // Переключатель «Лет» / «Мес» + поля «Возраст» и «Вес»
                Column(verticalArrangement = Arrangement.spacedBy(Space.s2)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                        AppChip(
                            text = "Лет",
                            selected = state.ageUnit == AgeUnit.YEARS,
                            onClick = { if (enabled) onAgeUnitChange(AgeUnit.YEARS) },
                        )
                        AppChip(
                            text = "Мес",
                            selected = state.ageUnit == AgeUnit.MONTHS,
                            onClick = { if (enabled) onAgeUnitChange(AgeUnit.MONTHS) },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Space.s3),
                    ) {
                        AppTextField(
                            value = state.ageInput,
                            onValueChange = onAgeChange,
                            label = "Возраст",
                            placeholder = if (state.ageUnit == AgeUnit.MONTHS) "Месяцев" else "Лет",
                            enabled = enabled,
                            errorText = state.fieldErrors["ageMonths"],
                            modifier = Modifier.weight(1f),
                        )
                        AppTextField(
                            value = state.weightKgInput,
                            onValueChange = onWeightChange,
                            label = "Вес",
                            placeholder = "кг",
                            enabled = enabled,
                            errorText = state.fieldErrors["weightKg"],
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                // Секция «Упитанность (1–9)»
                Column(verticalArrangement = Arrangement.spacedBy(Space.s2)) {
                    Text(
                        text = "Упитанность (1–9)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Space.s1),
                    ) {
                        (1..9).forEach { score ->
                            BodyScoreButton(
                                score = score,
                                selected = state.bodyScore == score,
                                enabled = enabled,
                                onClick = { onBodyScoreChange(score) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    state.bodyScoreDescription?.let { hint ->
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (state.saveSuccess) {
                    Text(
                        text = "Профиль сохранён",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(Space.s2))
            }
            // Кнопка «Сохранить» / «Сохраняем...» над нижней навигацией
            AppButton(
                text = if (state.isSaving) "Сохраняем..." else "Сохранить",
                onClick = onSave,
                loading = state.isSaving,
                modifier = Modifier.fillMaxWidth().padding(vertical = Space.s3),
            )
        }
    }
}

@Composable
private fun BodyScoreButton(
    score: Int,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val container = if (selected) colors.primaryContainer else Color.Transparent
    val content =
        when {
            !enabled -> colors.onSurface.copy(alpha = 0.38f)
            selected -> colors.onPrimaryContainer
            else -> colors.onSurface
        }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(36.dp),
        shape = MaterialTheme.shapes.small,
        color = container,
        border = if (selected) null else BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = score.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = content,
            )
        }
    }
}
