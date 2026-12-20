package com.aegis.app.ui.screens

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.aegis.app.data.repository.UserIdAvailability
import com.aegis.app.domain.model.UserProfile
import com.aegis.app.ui.theme.*
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    onRegister: (email: String, pass: String, userId: String, displayName: String) -> Unit,
    onSignIn: (email: String, pass: String) -> Unit,
    onGoogleSignIn: (idToken: String) -> Unit,
    onGoogleAccountInfo: (email: String, displayName: String, googleId: String) -> Unit,
    onCheckUserId: suspend (String) -> UserIdAvailability,
    onNavigateBack: () -> Unit
) {
    var isRegisterMode by remember { mutableStateOf(false) }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var userId by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var availabilityStatus by remember { mutableStateOf<String?>(null) }
    var isCheckingAvailability by remember { mutableStateOf(false) }
    var isUserIdAvailable by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isGoogleLoading by remember { mutableStateOf(false) }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isGoogleLoading = false
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            val idToken = account?.idToken
            val accEmail = account?.email ?: ""
            val accName = account?.displayName ?: accEmail.substringBefore("@")
            val accId = account?.id ?: "google_${System.currentTimeMillis()}"

            if (!idToken.isNullOrBlank()) {
                onGoogleSignIn(idToken)
            } else if (accEmail.isNotBlank()) {
                onGoogleAccountInfo(accEmail, accName, accId)
            } else {
                errorMessage = "Google Sign-In succeeded, but no account email was returned."
            }
        } catch (e: ApiException) {
            if (e.statusCode != 12501) { // 12501 = Canceled by user
                errorMessage = "Google Sign-In failed (Code ${e.statusCode}): ${e.message}"
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isRegisterMode) "Create Ekagra Account" else "Sign In") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground)
            )
        },
        containerColor = DarkBackground
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            Icon(
                Icons.Filled.Shield,
                contentDescription = null,
                tint = AegisPurple,
                modifier = Modifier.size(52.dp)
            )

            Text(
                if (isRegisterMode) "Join Ekagra" else "Welcome Back",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )

            Text(
                if (isRegisterMode)
                    "Choose a permanent public UserID so your trusted approvers can protect your commitments."
                else
                    "Sign in to manage your protected apps and link trusted approvers.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            if (errorMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BlockedRed.copy(alpha = 0.2f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            errorMessage!!,
                            color = BlockedRed,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // ─── Google Sign-In (Gmail) Button ───
            OutlinedButton(
                onClick = {
                    errorMessage = null
                    isGoogleLoading = true

                    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
                    val webClientId = if (resId != 0) context.getString(resId) else ""

                    val gsoBuilder = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                        .requestEmail()
                        .requestProfile()

                    if (webClientId.isNotBlank()) {
                        gsoBuilder.requestIdToken(webClientId)
                    }

                    val client = GoogleSignIn.getClient(context, gsoBuilder.build())
                    googleSignInLauncher.launch(client.signInIntent)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                enabled = !isGoogleLoading,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (isGoogleLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = AegisPurpleLight)
                    } else {
                        Icon(
                            Icons.Filled.AccountCircle,
                            contentDescription = "Google Icon",
                            tint = AllowedGreen,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Continue with Gmail (Google)",
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = TextDisabled.copy(alpha = 0.3f))
                Text(
                    " OR ",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = TextDisabled.copy(alpha = 0.3f))
            }

            // ─── Email & Password Form ───
            if (isRegisterMode) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name (e.g. Rishab)") },
                    leadingIcon = { Icon(Icons.Filled.Person, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // UserID with Availability check
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = userId,
                            onValueChange = {
                                userId = it
                                isUserIdAvailable = false
                                availabilityStatus = null
                            },
                            label = { Text("Ekagra UserID (4-20 chars)") },
                            placeholder = { Text("e.g. rishab_duhan") },
                            leadingIcon = { Icon(Icons.Filled.AlternateEmail, null) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )

                        Button(
                            onClick = {
                                if (userId.isBlank()) return@Button
                                scope.launch {
                                    isCheckingAvailability = true
                                    when (val res = onCheckUserId(userId)) {
                                        is UserIdAvailability.Available -> {
                                            availabilityStatus = "@${res.normalized} is available!"
                                            isUserIdAvailable = true
                                        }
                                        is UserIdAvailability.Taken -> {
                                            availabilityStatus = "@${UserProfile.normalizeUserId(userId)} is already taken."
                                            isUserIdAvailable = false
                                        }
                                        is UserIdAvailability.Invalid -> {
                                            availabilityStatus = res.reason
                                            isUserIdAvailable = false
                                        }
                                        is UserIdAvailability.Error -> {
                                            availabilityStatus = "Check failed: ${res.message}"
                                            isUserIdAvailable = false
                                        }
                                    }
                                    isCheckingAvailability = false
                                }
                            },
                            enabled = !isCheckingAvailability && userId.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = AegisPurple)
                        ) {
                            if (isCheckingAvailability) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Text("Check")
                            }
                        }
                    }

                    if (availabilityStatus != null) {
                        Text(
                            availabilityStatus!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isUserIdAvailable) AllowedGreen else BlockedRed,
                            modifier = Modifier.padding(start = 8.dp, top = 4.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email Address") },
                leadingIcon = { Icon(Icons.Filled.Email, null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                leadingIcon = { Icon(Icons.Filled.Lock, null) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, null)
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (isRegisterMode) {
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Confirm Password") },
                    leadingIcon = { Icon(Icons.Filled.LockReset, null) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = {
                    errorMessage = null
                    if (email.isBlank() || password.isBlank()) {
                        errorMessage = "Please fill in all credentials"
                        return@Button
                    }
                    if (isRegisterMode) {
                        if (displayName.isBlank() || userId.isBlank()) {
                            errorMessage = "Please choose a display name and UserID"
                            return@Button
                        }
                        if (password != confirmPassword) {
                            errorMessage = "Passwords do not match"
                            return@Button
                        }
                        if (password.length < 6) {
                            errorMessage = "Password must be at least 6 characters"
                            return@Button
                        }
                        onRegister(email, password, userId, displayName)
                    } else {
                        onSignIn(email, password)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AegisPurple),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    if (isRegisterMode) "Register Account" else "Sign In",
                    fontWeight = FontWeight.Bold
                )
            }

            TextButton(
                onClick = {
                    isRegisterMode = !isRegisterMode
                    errorMessage = null
                    availabilityStatus = null
                }
            ) {
                Text(
                    if (isRegisterMode)
                        "Already have an account? Sign In"
                    else
                        "Don't have an account? Register with unique UserID",
                    color = AegisPurpleLight
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
