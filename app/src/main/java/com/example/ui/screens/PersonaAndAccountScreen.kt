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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.RoleplayTags
import com.example.data.UserPersonaEntity
import com.example.data.WordLimits
import com.example.ui.components.AvatarImage
import com.example.ui.components.GoogleAuthCard
import com.example.ui.components.VentureTextField
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkBorderSubtle
import com.example.ui.theme.DarkOnWhite
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import kotlinx.coroutines.launch

@Composable
fun PersonaAndAccountScreen(
    personas: List<UserPersonaEntity>,
    activePersona: UserPersonaEntity?,
    geminiApiKey: String,
    onSaveGeminiApiKey: (String) -> Unit,
    onClearGeminiApiKey: () -> Unit,
    googleDisplayName: String?,
    googleEmail: String?,
    googlePhotoUrl: String?,
    isGoogleSignedIn: Boolean,
    isAuthLoading: Boolean,
    authErrorMessage: String?,
    onGoogleSignInClick: () -> Unit,
    onGoogleSignOutClick: () -> Unit,
    persistPickedImage: suspend (android.content.Context, android.net.Uri) -> String,
    onSavePersona: (UserPersonaEntity) -> Unit,
    onSelectPersona: (Long) -> Unit,
    onDeletePersona: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()

    var draftApiKey by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var apiKeyStatus by remember { mutableStateOf<String?>(null) }

    var editingPersonaId by remember { mutableStateOf(0L) }
    var photoUri by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var personality by remember { mutableStateOf("") }
    var selectedTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activePersona) {
        if (activePersona != null && editingPersonaId != activePersona.id) {
            editingPersonaId = activePersona.id
            photoUri = activePersona.photoUri
            name = activePersona.name
            personality = activePersona.personality
            selectedTags = activePersona.tags.toSet()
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
                    statusMessage = "Rasmni saqlashda xatolik yuz berdi."
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Persona va Hisob",
            style = MaterialTheme.typography.headlineSmall,
            color = PureWhite
        )

        // Gemini API Key Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = DarkSurface,
            border = BorderStroke(1.dp, DarkBorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Gemini API Kalit",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (geminiApiKey.isNotBlank()) PureWhite else DarkSurfaceElevated,
                        border = BorderStroke(1.dp, if (geminiApiKey.isNotBlank()) PureWhite else DarkBorder)
                    ) {
                        Text(
                            text = if (geminiApiKey.isNotBlank()) "Faol" else "Kiritilmagan",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (geminiApiKey.isNotBlank()) DarkOnWhite else MutedGray,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = "Telefoningizda App Check xatosisiz ishlashi uchun aistudio.google.com saytidan olingan Gemini API kalitingizni kiriting.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray
                )

                OutlinedTextField(
                    value = draftApiKey,
                    onValueChange = {
                        draftApiKey = it
                        apiKeyStatus = null
                    },
                    singleLine = true,
                    label = { Text("Gemini API Kalit") },
                    placeholder = { Text("AIza...") },
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showApiKey) "Yashirish" else "Ko'rsatish",
                                tint = MutedGray
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = DarkSurfaceElevated,
                        unfocusedContainerColor = DarkSurfaceElevated,
                        focusedBorderColor = PureWhite,
                        unfocusedBorderColor = DarkBorder,
                        cursorColor = PureWhite,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = SoftWhite,
                        focusedLabelColor = PureWhite,
                        unfocusedLabelColor = MutedGray
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("persona_api_key_input")
                )

                if (!apiKeyStatus.isNullOrBlank()) {
                    Text(
                        text = apiKeyStatus!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { uriHandler.openUri("https://aistudio.google.com/apikey") },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DarkBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Kalit olish")
                    }
                    Button(
                        onClick = {
                            val trimmed = draftApiKey.trim()
                            if (trimmed.isEmpty()) {
                                apiKeyStatus = "Avval API kalitni kiriting."
                            } else {
                                onSaveGeminiApiKey(trimmed)
                                apiKeyStatus = "API kalit saqlandi."
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PureWhite,
                            contentColor = DarkOnWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("persona_save_api_key_button")
                    ) {
                        Text("Saqlash")
                    }
                    if (geminiApiKey.isNotBlank()) {
                        IconButton(
                            onClick = {
                                onClearGeminiApiKey()
                                draftApiKey = ""
                                apiKeyStatus = "API kalit o'chirildi."
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Kalitni o'chirish",
                                tint = MutedGray,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Google Sign-In Section
        GoogleAuthCard(
            displayName = googleDisplayName,
            email = googleEmail,
            photoUrl = googlePhotoUrl,
            isSignedIn = isGoogleSignedIn,
            isLoading = isAuthLoading,
            errorMessage = authErrorMessage,
            onSignInClick = onGoogleSignInClick,
            onSignOutClick = onGoogleSignOutClick
        )

        // Saved User Personas Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "User Persona",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                Text(
                    text = "AI sizni shu ism va shaxsiyat asosida taniydi",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray
                )
            }
            OutlinedButton(
                onClick = {
                    editingPersonaId = 0L
                    photoUri = ""
                    name = ""
                    personality = ""
                    selectedTags = emptySet()
                    statusMessage = null
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, DarkBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Yangi")
            }
        }

        if (personas.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(personas, key = { it.id }) { p ->
                    val isSelected = p.isActive
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) PureWhite else DarkSurface,
                        border = BorderStroke(1.dp, if (isSelected) PureWhite else DarkBorderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                editingPersonaId = p.id
                                photoUri = p.photoUri
                                name = p.name
                                personality = p.personality
                                selectedTags = p.tags.toSet()
                                statusMessage = null
                                onSelectPersona(p.id)
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            AvatarImage(photoPath = p.photoUri, name = p.name, size = 26.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = p.name.ifBlank { "Persona" },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) DarkOnWhite else SoftWhite
                            )
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Faol",
                                    tint = DarkOnWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // User Persona Editor Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = DarkSurface,
            border = BorderStroke(1.dp, DarkBorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AvatarImage(
                        photoPath = photoUri,
                        name = name.ifBlank { "U" },
                        size = 58.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "User Photo",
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
                    if (editingPersonaId > 0L) {
                        IconButton(onClick = {
                            onDeletePersona(editingPersonaId)
                            editingPersonaId = 0L
                            photoUri = ""
                            name = ""
                            personality = ""
                            selectedTags = emptySet()
                        }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Personani o'chirish",
                                tint = MutedGray,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                VentureTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        statusMessage = null
                    },
                    label = "Name (Sizning ismingiz)",
                    placeholder = "Roleplaydagi ismingiz...",
                    minLines = 1,
                    maxLines = 2,
                    testTag = "persona_name_input"
                )

                // User Persona Tags
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Teglar",
                        style = MaterialTheme.typography.labelLarge,
                        color = SoftWhite
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RoleplayTags.USER_PERSONA_TAGS.forEach { tag ->
                            val isSelected = tag in selectedTags
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) PureWhite else DarkSurfaceElevated,
                                border = BorderStroke(1.dp, if (isSelected) PureWhite else DarkBorder),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        selectedTags = if (isSelected) selectedTags - tag else selectedTags + tag
                                        statusMessage = null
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

                VentureTextField(
                    value = personality,
                    onValueChange = {
                        personality = it
                        statusMessage = null
                    },
                    label = "User Character Personality",
                    placeholder = "O'zingizning ko'rinishingiz, xarakteringiz, odatlaringiz (3000 so'zgacha)...",
                    maxWords = WordLimits.USER_PERSONA_PERSONALITY,
                    minLines = 5,
                    maxLines = 14,
                    testTag = "persona_personality_input"
                )

                if (!statusMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DarkSurfaceElevated,
                        border = BorderStroke(1.dp, DarkBorder)
                    ) {
                        Text(
                            text = statusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        val trimmedName = name.trim()
                        if (trimmedName.isEmpty()) {
                            statusMessage = "User Persona ismini kiriting."
                            return@Button
                        }
                        onSavePersona(
                            UserPersonaEntity(
                                id = editingPersonaId,
                                photoUri = photoUri,
                                name = trimmedName,
                                personality = personality.trim(),
                                tagsCsv = selectedTags.joinToString(","),
                                isActive = true
                            )
                        )
                        statusMessage = "User Persona saqlandi va faollashtirildi."
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PureWhite,
                        contentColor = DarkOnWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_persona_button")
                ) {
                    Text("User Personani Saqlash", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
