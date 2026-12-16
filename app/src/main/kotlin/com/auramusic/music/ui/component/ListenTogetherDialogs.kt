package com.auramusic.music.ui.component

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.auramusic.music.R

@Composable
fun CreateRoomDialog(
    initialUsername: String,
    onCreate: (username: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var createUsername by rememberSaveable { mutableStateOf(initialUsername) }

    DefaultDialog(
        onDismiss = onDismiss,
        icon = { Icon(painterResource(R.drawable.add), contentDescription = null) },
        title = { Text(stringResource(R.string.listen_together_create_room)) },
        buttons = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    val finalUsername = createUsername.trim()
                    if (finalUsername.isNotBlank()) {
                        onCreate(finalUsername)
                    } else {
                        Toast.makeText(context, R.string.error_username_empty, Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = createUsername.trim().isNotBlank(),
            ) {
                Text(stringResource(R.string.create))
            }
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.listen_together_create_room_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = createUsername,
                onValueChange = { createUsername = it },
                label = { Text(stringResource(R.string.listen_together_username)) },
                leadingIcon = {
                    Icon(painterResource(R.drawable.person), contentDescription = null)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun JoinRoomDialog(
    initialUsername: String,
    initialRoomCode: String = "",
    onJoin: (roomCode: String, username: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var joinUsername by rememberSaveable { mutableStateOf(initialUsername) }
    var roomCodeInput by rememberSaveable { mutableStateOf(initialRoomCode) }

    DefaultDialog(
        onDismiss = onDismiss,
        icon = { Icon(painterResource(R.drawable.group_add), contentDescription = null) },
        title = { Text(stringResource(R.string.listen_together_join_room)) },
        buttons = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    val finalUsername = joinUsername.trim()
                    if (finalUsername.isNotBlank() && roomCodeInput.length == 8) {
                        onJoin(roomCodeInput, finalUsername)
                    } else {
                        Toast.makeText(context, R.string.error_username_empty, Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = joinUsername.trim().isNotBlank() && roomCodeInput.length == 8,
            ) {
                Text(stringResource(R.string.join))
            }
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = joinUsername,
                onValueChange = { joinUsername = it },
                label = { Text(stringResource(R.string.listen_together_username)) },
                leadingIcon = {
                    Icon(painterResource(R.drawable.person), contentDescription = null)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = roomCodeInput,
                onValueChange = { roomCodeInput = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) },
                label = { Text(stringResource(R.string.listen_together_room_code)) },
                leadingIcon = {
                    Icon(painterResource(R.drawable.key), contentDescription = null)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
