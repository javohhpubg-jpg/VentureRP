package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CharacterEntity
import com.example.data.RoleplayTags
import com.example.data.SpeechPresets
import com.example.data.WordLimits
import com.example.ui.components.AvatarImage
import com.example.ui.components.VentureTextField
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkBorderSubtle
import com.example.ui.theme.DarkOnWhite
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.DarkSurfaceHighest
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterEditorScreen(
    characterId: Long?,
    loadCharacter: suspend (Long) -> CharacterEntity?,
    persistPickedImage: suspend (android.content.Context, android.net.Uri) -> String,
    onSave: (CharacterEntity) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loadedEntity by remember { mutableStateOf<CharacterEntity?>(null) }
    var photoUri by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var greeting by remember { mutableStateOf("") }
    var personality by remember { mutableStateOf("") }
    var scenario by remember { mutableStateOf("") }
    var exampleDialogues by remember { mutableStateOf("") }
    var systemPrompt by remember { mutableStateOf("") }
    var selectedTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var speechStyle by remember { mutableStateOf(SpeechPresets.STYLES.first()) }
    var tone by remember { mutableStateOf(SpeechPresets.TONES.first()) }
    var temperature by remember { mutableFloatStateOf(0.85f) }
    var fastMode by remember { mutableStateOf(true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(characterId) {
        if (characterId != null && characterId > 0L) {
            loadCharacter(characterId)?.let { entity ->
                loadedEntity = entity
                photoUri = entity.photoUri
                name = entity.name
                bio = entity.bio
                greeting = entity.greeting
                personality = entity.personality
                scenario = entity.scenario
                exampleDialogues = entity.exampleDialogues
                systemPrompt = entity.systemPrompt
                selectedTags = entity.tags.toSet()
                speechStyle = entity.speechStyle
                tone = entity.tone
                temperature = entity.temperature
                fastMode = entity.fastMode
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    photoUri = persistPickedImage(context, uri)
                } catch (_: Exception) {
                    validationError = "Rasmni saqlashda xatolik yuz berdi."
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Ortga",
                        tint = PureWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (characterId != null && characterId > 0L) "Personajni tahrirlash" else "Personaj yaratish",
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite
                )
            }

            Button(
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isEmpty()) {
                        validationError = "Personaj ismini kiriting."
                        return@Button
                    }
                    val entity = (loadedEntity ?: CharacterEntity(name = trimmedName)).copy(
                        photoUri = photoUri,
                        name = trimmedName,
                        bio = bio.trim(),
                        greeting = greeting.trim(),
                        personality = personality.trim(),
                        scenario = scenario.trim(),
                        exampleDialogues = exampleDialogues.trim(),
                        systemPrompt = systemPrompt.trim(),
                        tagsCsv = selectedTags.joinToString(","),
                        speechStyle = speechStyle.trim(),
                        tone = tone.trim(),
                        temperature = temperature,
                        fastMode = fastMode
                    )
                    onSave(entity)
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PureWhite,
                    contentColor = DarkOnWhite
                ),
                modifier = Modifier
                    .height(48.dp)
                    .padding(end = 8.dp)
                    .testTag("save_character_button")
            ) {
                Text("Saqlash", style = MaterialTheme.typography.labelLarge)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!validationError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DarkSurfaceElevated,
                    border = BorderStroke(1.dp, PureWhite),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureWhite,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // 1. Character Photo
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DarkSurface,
                border = BorderStroke(1.dp, DarkBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AvatarImage(
                        photoPath = photoUri,
                        name = name.ifBlank { "V" },
                        size = 64.dp
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Character Photo",
                            style = MaterialTheme.typography.labelLarge,
                            color = PureWhite
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, DarkBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Rasm tanlash")
                            }
                            if (photoUri.isNotBlank()) {
                                IconButton(onClick = { photoUri = "" }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Rasmni olib tashlash",
                                        tint = MutedGray,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Name
            VentureTextField(
                value = name,
                onValueChange = {
                    name = it
                    validationError = null
                },
                label = "Name (Personaj ismi)",
                placeholder = "Masalan: Leyla, Amir...",
                minLines = 1,
                maxLines = 2,
                testTag = "character_name_input"
            )

            // 3. Bio (50 words)
            VentureTextField(
                value = bio,
                onValueChange = { bio = it },
                label = "Bio",
                placeholder = "Qisqacha ta'rif (50 so'zgacha)",
                maxWords = WordLimits.BIO,
                minLines = 2,
                maxLines = 4,
                testTag = "character_bio_input"
            )

            // 4. Greeting (300 words)
            VentureTextField(
                value = greeting,
                onValueChange = { greeting = it },
                label = "Greeting (Birinchi xabar)",
                placeholder = "Suhbat boshlanganda personajning birinchi gapi va harakati...",
                maxWords = WordLimits.GREETING,
                minLines = 3,
                maxLines = 8,
                testTag = "character_greeting_input"
            )

            // 5. Tags
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Teglar",
                    style = MaterialTheme.typography.labelLarge,
                    color = SoftWhite
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RoleplayTags.ALL.forEach { tag ->
                        val isSelected = tag in selectedTags
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) PureWhite else DarkSurface,
                            border = BorderStroke(1.dp, if (isSelected) PureWhite else DarkBorder),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    selectedTags = if (isSelected) selectedTags - tag else selectedTags + tag
                                }
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) DarkOnWhite else SoftWhite,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // 6. Character Personality (5000 words)
            VentureTextField(
                value = personality,
                onValueChange = { personality = it },
                label = "Character Personality",
                placeholder = "Xarakter, odatlar, qadriyatlar, his-tuyg'ular va munosabat uslubi...",
                maxWords = WordLimits.PERSONALITY,
                minLines = 5,
                maxLines = 14,
                testTag = "character_personality_input"
            )

            // 7. Scenario (3000 words)
            VentureTextField(
                value = scenario,
                onValueChange = { scenario = it },
                label = "Scenario",
                placeholder = "Voqea joyi, vaqti, personaj va foydalanuvchi o'rtasidagi vaziyat...",
                maxWords = WordLimits.SCENARIO,
                minLines = 4,
                maxLines = 12,
                testTag = "character_scenario_input"
            )

            // 8. Example Dialogues (3000 words)
            VentureTextField(
                value = exampleDialogues,
                onValueChange = { exampleDialogues = it },
                label = "Example Dialogues",
                placeholder = "Masalan:\n{{user}}: Bugun qanday o'tdi?\n{{char}}: *sekin tabassum qilib* Seni ko'rguncha oddiy, endi esa ancha yaxshi.",
                maxWords = WordLimits.EXAMPLE_DIALOGUES,
                minLines = 4,
                maxLines = 12,
                testTag = "character_dialogues_input"
            )

            // 9. Strict System Prompt (5000 words)
            VentureTextField(
                value = systemPrompt,
                onValueChange = { systemPrompt = it },
                label = "AI uchun Qat'iy Qoidalar (System Prompt)",
                placeholder = "AI so'zsiz amal qilishi shart bo'lgan qat'iy ko'rsatmalar...",
                maxWords = WordLimits.SYSTEM_PROMPT,
                minLines = 5,
                maxLines = 14,
                testTag = "character_system_prompt_input"
            )

            // 10. Gaplashish uslubi & Tone
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Gaplashish uslubi",
                    style = MaterialTheme.typography.labelLarge,
                    color = SoftWhite
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpeechPresets.STYLES.forEach { preset ->
                        val active = speechStyle == preset
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) PureWhite else DarkSurface,
                            border = BorderStroke(1.dp, if (active) PureWhite else DarkBorderSubtle),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { speechStyle = preset }
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) DarkOnWhite else SoftWhite,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                VentureTextField(
                    value = speechStyle,
                    onValueChange = { speechStyle = it },
                    label = "Maxsus gaplashish uslubi",
                    placeholder = "Yoki o'zingiz yozing...",
                    minLines = 1,
                    maxLines = 2
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Tone (Ohang)",
                    style = MaterialTheme.typography.labelLarge,
                    color = SoftWhite
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpeechPresets.TONES.forEach { preset ->
                        val active = tone == preset
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) PureWhite else DarkSurface,
                            border = BorderStroke(1.dp, if (active) PureWhite else DarkBorderSubtle),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { tone = preset }
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) DarkOnWhite else SoftWhite,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                VentureTextField(
                    value = tone,
                    onValueChange = { tone = it },
                    label = "Maxsus ohang (Tone)",
                    placeholder = "Yoki o'zingiz yozing...",
                    minLines = 1,
                    maxLines = 2
                )
            }

            // 11. Temperature & Fast Mode
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DarkSurface,
                border = BorderStroke(1.dp, DarkBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Temperature",
                            style = MaterialTheme.typography.labelLarge,
                            color = PureWhite
                        )
                        Text(
                            text = String.format("%.2f", (temperature * 100).roundToInt() / 100f),
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite
                        )
                    }
                    Slider(
                        value = temperature,
                        onValueChange = { temperature = it },
                        valueRange = 0.0f..2.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = PureWhite,
                            activeTrackColor = PureWhite,
                            inactiveTrackColor = DarkSurfaceHighest
                        )
                    )
                    Text(
                        text = "Past qiymat (0.2–0.6) qat'iyroq va mantiqiyroq, yuqori qiymat (0.8–1.4) ijodiy va hissiyotliroq javob beradi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedGray
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ultra-tezkor javob (Flash-Lite)",
                                style = MaterialTheme.typography.labelLarge,
                                color = PureWhite
                            )
                            Text(
                                text = "2-3 soniyada tezkor oqimli javoblar uchun minimal fikrlash rejimi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedGray
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = fastMode,
                            onCheckedChange = { fastMode = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = DarkOnWhite,
                                checkedTrackColor = PureWhite,
                                uncheckedThumbColor = MutedGray,
                                uncheckedTrackColor = DarkSurfaceHighest,
                                uncheckedBorderColor = DarkBorder
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
