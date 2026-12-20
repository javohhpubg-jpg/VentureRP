package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.material3.OutlinedButton
import com.example.data.ChatMessageEntity
import com.example.ui.components.AvatarImage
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
import com.example.viewmodel.ChatUiState
import com.example.viewmodel.GenerationState

@Composable
fun ChatScreen(
    uiState: ChatUiState,
    onSendMessage: (String) -> Unit,
    onRegenerate: (Long) -> Unit,
    onContinue: (Long) -> Unit,
    onResetChat: () -> Unit,
    onDeleteMessage: (Long) -> Unit,
    onDismissError: () -> Unit,
    onRetryError: () -> Unit,
    onOpenApiKeyPrompt: () -> Unit,
    onDismissApiKeyPrompt: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onEditCharacter: (Long) -> Unit,
    onBack: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var inputText by remember { mutableStateOf("") }
    var showResetDialog by remember { mutableStateOf(false) }
    var messageToDelete by remember { mutableStateOf<ChatMessageEntity?>(null) }
    val listState = rememberLazyListState()

    val character = uiState.character
    val messages = uiState.messages
    val genState = uiState.generationState
    val isBusy = genState is GenerationState.Loading || genState is GenerationState.Streaming

    val streamingPreview = (genState as? GenerationState.Streaming)
    LaunchedEffect(messages.size, streamingPreview?.text?.length, genState) {
        val totalItems = messages.size +
            (if (genState is GenerationState.Loading || (streamingPreview != null && streamingPreview.replacingMessageId == null)) 1 else 0)
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .imePadding()
    ) {
        // Minimalist Chat Header
        Surface(
            color = DarkSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Ortga",
                            tint = PureWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    AvatarImage(
                        photoPath = character?.photoUri.orEmpty(),
                        name = character?.name.orEmpty(),
                        size = 38.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = character?.name ?: "Yuklanmoqda...",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val personaName = uiState.activePersona?.name?.takeIf { it.isNotBlank() }
                        Text(
                            text = if (personaName != null) "Tezkor oqim • Persona: $personaName" else "Tezkor oqim",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onOpenApiKeyPrompt) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = "Gemini API Kalit",
                            tint = if (uiState.apiKey.isNotBlank()) PureWhite else MutedGray,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (character != null) {
                        IconButton(onClick = { onEditCharacter(character.id) }) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Personajni tahrirlash",
                                tint = SoftWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(onClick = { showResetDialog = true }) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = "Yangi chat",
                            tint = SoftWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                HorizontalDivider(color = DarkBorderSubtle, thickness = 1.dp)
            }
        }

        // Messages Area
        Box(modifier = Modifier.weight(1f)) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(messages, key = { it.id }) { msg ->
                    val displayContent = if (streamingPreview != null && streamingPreview.replacingMessageId == msg.id) {
                        streamingPreview.text
                    } else {
                        msg.content
                    }
                    ChatBubble(
                        message = msg,
                        displayContent = displayContent,
                        characterName = character?.name ?: "Personaj",
                        characterPhoto = character?.photoUri.orEmpty(),
                        personaName = uiState.activePersona?.name ?: "Siz",
                        personaPhoto = uiState.activePersona?.photoUri.orEmpty(),
                        isBusy = isBusy,
                        isStreamingThis = streamingPreview?.replacingMessageId == msg.id,
                        onRegenerate = { onRegenerate(msg.id) },
                        onContinue = { onContinue(msg.id) },
                        onLongPress = {
                            if (!isBusy) messageToDelete = msg
                        }
                    )
                }

                if (streamingPreview != null && streamingPreview.replacingMessageId == null) {
                    item(key = "streaming_new") {
                        ChatBubble(
                            message = ChatMessageEntity(
                                id = -1L,
                                sessionId = 0L,
                                role = "model",
                                content = streamingPreview.text
                            ),
                            displayContent = streamingPreview.text,
                            characterName = character?.name ?: "Personaj",
                            characterPhoto = character?.photoUri.orEmpty(),
                            personaName = uiState.activePersona?.name ?: "Siz",
                            personaPhoto = uiState.activePersona?.photoUri.orEmpty(),
                            isBusy = true,
                            isStreamingThis = true,
                            onRegenerate = {},
                            onContinue = {},
                            onLongPress = {}
                        )
                    }
                } else if (genState is GenerationState.Loading) {
                    item(key = "loading_indicator") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = DarkSurface,
                            border = BorderStroke(1.dp, DarkBorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = PureWhite,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "${character?.name ?: "AI"} yozmoqda...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedGray
                                )
                            }
                        }
                    }
                }
            }
        }

        // Error Banner (Transparent error propagation)
        if (genState is GenerationState.Error) {
            Surface(
                color = DarkSurfaceElevated,
                border = BorderStroke(1.dp, PureWhite),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = genState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite,
                        modifier = Modifier.weight(1f)
                    )
                    if ("API" in genState.message || "kalit" in genState.message.lowercase()) {
                        TextButton(
                            onClick = onOpenApiKeyPrompt,
                            colors = ButtonDefaults.textButtonColors(contentColor = PureWhite)
                        ) {
                            Text("Kalit")
                        }
                    } else if (messages.isNotEmpty()) {
                        TextButton(
                            onClick = onRetryError,
                            colors = ButtonDefaults.textButtonColors(contentColor = PureWhite)
                        ) {
                            Text("Qayta")
                        }
                    }
                    TextButton(
                        onClick = onDismissError,
                        colors = ButtonDefaults.textButtonColors(contentColor = PureWhite)
                    ) {
                        Text("Yopish")
                    }
                }
            }
        }

        // Message Input Bar
        Surface(
            color = DarkSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(color = DarkBorderSubtle, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = "Xabar yozing...",
                                color = MutedGray,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        maxLines = 5,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = DarkSurfaceElevated,
                            unfocusedContainerColor = DarkSurfaceElevated,
                            focusedBorderColor = PureWhite,
                            unfocusedBorderColor = DarkBorder,
                            cursorColor = PureWhite,
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = SoftWhite
                        ),
                        textStyle = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    val canSend = inputText.isNotBlank() && !isBusy
                    Surface(
                        onClick = {
                            if (canSend) {
                                val textToSend = inputText
                                inputText = ""
                                onSendMessage(textToSend)
                            }
                        },
                        enabled = canSend,
                        shape = CircleShape,
                        color = if (canSend) PureWhite else DarkSurfaceHighest,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("send_message_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Yuborish",
                                tint = if (canSend) DarkOnWhite else MutedGray,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = DarkSurfaceElevated,
            titleContentColor = PureWhite,
            textContentColor = SoftWhite,
            title = { Text("Yangi chat boshlash") },
            text = { Text("Joriy xabarlar tozalanib, personajning birinchi salomlashishidan qayta boshlanadi.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetChat()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PureWhite,
                        contentColor = DarkOnWhite
                    )
                ) {
                    Text("Boshlash")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = MutedGray)
                ) {
                    Text("Bekor qilish")
                }
            }
        )
    }

    messageToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { messageToDelete = null },
            containerColor = DarkSurfaceElevated,
            titleContentColor = PureWhite,
            textContentColor = SoftWhite,
            title = { Text("Xabarni o'chirish") },
            text = { Text("Ushbu xabar suhbatdan olib tashlansinmi?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMessage(target.id)
                        messageToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PureWhite,
                        contentColor = DarkOnWhite
                    )
                ) {
                    Text("O'chirish")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { messageToDelete = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = MutedGray)
                ) {
                    Text("Bekor qilish")
                }
            }
        )
    }

    if (uiState.needsApiKeyPrompt) {
        var draftKey by remember(uiState.apiKey) { mutableStateOf(uiState.apiKey) }
        var showKey by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = onDismissApiKeyPrompt,
            containerColor = DarkSurfaceElevated,
            titleContentColor = PureWhite,
            textContentColor = SoftWhite,
            title = { Text("Gemini API Kaliti") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Telefonda bevosita ishlashi uchun aistudio.google.com saytidan olingan Gemini API kalitingizni kiriting. Kalit faqat telefoningiz xotirasida saqlanadi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftWhite
                    )
                    OutlinedTextField(
                        value = draftKey,
                        onValueChange = { draftKey = it },
                        singleLine = true,
                        label = { Text("API Kalit") },
                        placeholder = { Text("AIza...") },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showKey) "Yashirish" else "Ko'rsatish",
                                    tint = MutedGray
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = DarkSurface,
                            unfocusedContainerColor = DarkSurface,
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
                            .testTag("chat_api_key_input")
                    )
                    OutlinedButton(
                        onClick = { uriHandler.openUri("https://aistudio.google.com/apikey") },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DarkBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Kalit olish (aistudio.google.com)")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onSaveApiKey(draftKey) },
                    enabled = draftKey.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PureWhite,
                        contentColor = DarkOnWhite
                    ),
                    modifier = Modifier.testTag("chat_save_api_key_button")
                ) {
                    Text("Saqlash")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissApiKeyPrompt,
                    colors = ButtonDefaults.textButtonColors(contentColor = MutedGray)
                ) {
                    Text("Bekor qilish")
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatBubble(
    message: ChatMessageEntity,
    displayContent: String,
    characterName: String,
    characterPhoto: String,
    personaName: String,
    personaPhoto: String,
    isBusy: Boolean,
    isStreamingThis: Boolean,
    onRegenerate: () -> Unit,
    onContinue: () -> Unit,
    onLongPress: () -> Unit
) {
    val isUser = message.role == "user"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            if (!isUser) {
                AvatarImage(photoPath = characterPhoto, name = characterName, size = 22.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = characterName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedGray
                )
            } else {
                Text(
                    text = personaName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedGray
                )
                Spacer(modifier = Modifier.width(6.dp))
                AvatarImage(photoPath = personaPhoto, name = personaName, size = 22.dp)
            }
        }

        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = if (isUser) DarkSurfaceHighest else DarkSurface,
            border = BorderStroke(1.dp, if (isUser) DarkBorder else DarkBorderSubtle),
            modifier = Modifier
                .padding(
                    start = if (isUser) 36.dp else 0.dp,
                    end = if (isUser) 0.dp else 16.dp
                )
                .widthIn(max = 560.dp)
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongPress
                )
        ) {
            Text(
                text = formatRoleplayText(displayContent),
                style = MaterialTheme.typography.bodyLarge,
                color = PureWhite,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }

        if (!isUser && message.id > 0L && !isStreamingThis) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                AiMessageActionChip(
                    label = "Qayta yaratish",
                    icon = Icons.Outlined.Refresh,
                    enabled = !isBusy,
                    onClick = onRegenerate,
                    testTag = "regenerate_button_${message.id}"
                )
                AiMessageActionChip(
                    label = "Davom ettirish",
                    icon = Icons.Outlined.PlayArrow,
                    enabled = !isBusy,
                    onClick = onContinue,
                    testTag = "continue_button_${message.id}"
                )
            }
        }
    }
}

@Composable
private fun AiMessageActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = DarkSurface,
        border = BorderStroke(1.dp, if (enabled) DarkBorder else DarkBorderSubtle),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) PureWhite else MutedGray,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) SoftWhite else MutedGray
            )
        }
    }
}

private fun formatRoleplayText(raw: String): AnnotatedString {
    return buildAnnotatedString {
        var index = 0
        while (index < raw.length) {
            if (raw[index] == '*') {
                val end = raw.indexOf('*', startIndex = index + 1)
                if (end != -1 && end > index + 1) {
                    withStyle(
                        SpanStyle(
                            fontStyle = FontStyle.Italic,
                            color = MutedGray
                        )
                    ) {
                        append(raw.substring(index + 1, end))
                    }
                    index = end + 1
                    continue
                }
            }
            append(raw[index])
            index++
        }
    }
}
