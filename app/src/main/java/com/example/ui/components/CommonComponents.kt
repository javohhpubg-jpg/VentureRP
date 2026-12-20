package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.WordLimits
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkBorderSubtle
import com.example.ui.theme.DarkOnWhite
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.DarkSurfaceHighest
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import java.io.File

@Composable
fun AvatarImage(
    photoPath: String,
    name: String,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val hasValidFile = photoPath.isNotBlank() && File(photoPath).exists()
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(DarkSurfaceHighest)
            .border(1.dp, DarkBorder, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (hasValidFile) {
            AsyncImage(
                model = File(photoPath),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (name.isNotBlank()) {
            Text(
                text = name.trim().first().uppercaseChar().toString(),
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite,
                fontWeight = FontWeight.SemiBold
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = null,
                tint = MutedGray,
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}

@Composable
fun VentureTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    maxWords: Int? = null,
    minLines: Int = 1,
    maxLines: Int = 6,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val wordCount = WordLimits.countWords(value)
    val isOverLimit = maxWords != null && wordCount > maxWords

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = SoftWhite
            )
            if (maxWords != null) {
                Text(
                    text = "$wordCount / $maxWords so'z",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOverLimit) PureWhite else MutedGray,
                    fontWeight = if (isOverLimit) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = { updated ->
                if (maxWords != null && WordLimits.countWords(updated) > maxWords) {
                    onValueChange(WordLimits.truncateToWordLimit(updated, maxWords))
                } else {
                    onValueChange(updated)
                }
            },
            placeholder = {
                Text(
                    text = placeholder,
                    color = MutedGray,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            minLines = minLines,
            maxLines = maxLines,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = DarkSurfaceElevated,
                unfocusedContainerColor = DarkSurface,
                focusedBorderColor = PureWhite,
                unfocusedBorderColor = DarkBorder,
                cursorColor = PureWhite,
                focusedTextColor = PureWhite,
                unfocusedTextColor = SoftWhite
            ),
            textStyle = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        )
    }
}

@Composable
fun GoogleAuthCard(
    displayName: String?,
    email: String?,
    photoUrl: String?,
    isSignedIn: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = DarkSurface,
        border = BorderStroke(1.dp, DarkBorderSubtle)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(DarkSurfaceHighest)
                            .border(1.dp, DarkBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSignedIn && !photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = photoUrl,
                                contentDescription = displayName ?: "Google hisob",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = (displayName?.firstOrNull() ?: email?.firstOrNull() ?: 'G')
                                    .uppercaseChar().toString(),
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isSignedIn) {
                                displayName?.takeIf { it.isNotBlank() } ?: "Google foydalanuvchi"
                            } else {
                                "Google hisob ulanmagan"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isSignedIn) {
                                email ?: "Hisob faol • Chatlar mahalliy saqlanadi"
                            } else {
                                "Chatlar qurilma xotirasida saqlanadi"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftWhite
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            if (isSignedIn) {
                OutlinedButton(
                    onClick = onSignOutClick,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DarkBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("google_sign_out_button")
                ) {
                    Text("Google hisobdan chiqish", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Button(
                    onClick = onSignInClick,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PureWhite,
                        contentColor = DarkOnWhite,
                        disabledContainerColor = DarkSurfaceHighest,
                        disabledContentColor = MutedGray
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = DarkOnWhite,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Google orqali kirish", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
