package com.usloop.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.usloop.app.R
import com.usloop.app.data.remote.AuthRepository
import com.usloop.app.ui.theme.HandDrawnChipShape
import com.usloop.app.ui.theme.JournalCard
import com.usloop.app.ui.theme.JournalTextButton
import com.usloop.app.ui.theme.SquiggleUnderline
import com.usloop.app.ui.theme.UsloopColors
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    authRepository: AuthRepository,
    onAuthenticated: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var isSignUp by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UsloopColors.Paper)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.usloop_logo),
            contentDescription = "USLOOP",
            modifier = Modifier.size(110.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(text = "USLOOP", style = MaterialTheme.typography.displayLarge)
        Spacer(Modifier.height(2.dp))
        SquiggleUnderline(modifier = Modifier.width(120.dp).height(8.dp))
        Spacer(Modifier.height(24.dp))

        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = UsloopColors.Ink,
            unfocusedBorderColor = UsloopColors.Ink,
            focusedContainerColor = UsloopColors.Paper,
            unfocusedContainerColor = UsloopColors.Paper,
            focusedLabelColor = UsloopColors.Ink,
            unfocusedLabelColor = UsloopColors.InkSoft,
            cursorColor = UsloopColors.Ink
        )

        OutlinedTextField(
            value = username,
            onValueChange = {
                username = it.lowercase().filter { ch -> ch in 'a'..'z' || ch in '0'..'9' || ch == '_' }.take(20)
                errorMessage = null
            },
            label = { Text("Username", style = MaterialTheme.typography.labelMedium) },
            supportingText = {
                Text(
                    text = "3-20 characters: a-z, 0-9, _",
                    style = MaterialTheme.typography.labelSmall,
                    color = UsloopColors.InkSoft
                )
            },
            singleLine = true,
            shape = HandDrawnChipShape,
            colors = fieldColors,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                errorMessage = null
            },
            label = { Text("Password", style = MaterialTheme.typography.labelMedium) },
            singleLine = true,
            shape = HandDrawnChipShape,
            colors = fieldColors,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (showPassword) "Hide password" else "Show password",
                        tint = UsloopColors.Ink
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        if (isSignUp) {
            Spacer(Modifier.height(10.dp))
            JournalCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = UsloopColors.Butter.copy(alpha = 0.4f),
                contentPadding = 12.dp
            ) {
                Text(
                    text = "No email or password reset. Remember your password.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        if (errorMessage != null) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(UsloopColors.Rose.copy(alpha = 0.45f), HandDrawnChipShape)
                    .border(2.dp, UsloopColors.Ink, HandDrawnChipShape)
                    .padding(12.dp)
            ) {
                Text(text = errorMessage!!, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(Modifier.height(20.dp))

        JournalTextButton(
            text = when {
                isLoading && isSignUp -> "Creating account..."
                isLoading -> "Logging in..."
                isSignUp -> "Sign up"
                else -> "Log in"
            },
            enabled = !isLoading,
            containerColor = UsloopColors.Peach,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                isLoading = true
                errorMessage = null
                scope.launch {
                    val result = if (isSignUp) {
                        authRepository.signUp(username, password)
                    } else {
                        authRepository.logIn(username, password)
                    }
                    isLoading = false
                    result.onSuccess {
                        onAuthenticated()
                    }.onFailure { err ->
                        errorMessage = err.message ?: "Something went wrong. Try again."
                    }
                }
            }
        )

        Spacer(Modifier.height(16.dp))

        Text(
            text = if (isSignUp) {
                "Already have an account? Log in"
            } else {
                "New here? Sign up"
            },
            style = MaterialTheme.typography.bodyLarge.copy(
                textDecoration = TextDecoration.Underline
            ),
            modifier = Modifier
                .clickable(enabled = !isLoading) {
                    isSignUp = !isSignUp
                    errorMessage = null
                }
                .padding(12.dp)
        )
    }
}
