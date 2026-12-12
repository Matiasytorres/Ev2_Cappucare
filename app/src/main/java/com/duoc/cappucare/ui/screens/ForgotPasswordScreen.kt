package com.duoc.cappucare.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duoc.cappucare.ui.theme.BackgroundGray
import com.duoc.cappucare.ui.theme.TealDark
import com.duoc.cappucare.ui.theme.TealLight
import com.duoc.cappucare.ui.theme.TealPrimary
import com.duoc.cappucare.viewmodel.AuthViewModel
import com.duoc.cappucare.viewmodel.RecoverStep

@Composable
fun ForgotPasswordScreen(
    viewModel: AuthViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.recoverState.collectAsState()
    val context = LocalContext.current

    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { viewModel.resetRecovery() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundGray)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Text("Recuperar contraseña", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }

        AnimatedContent(targetState = state.step, label = "recoverStep") { step ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                when (step) {
                    RecoverStep.EMAIL -> {
                        Text(
                            text = "Ingresa el correo de tu cuenta y te enviaremos un código de verificación.",
                            fontSize = 13.sp,
                            color = Color.Gray,
                            modifier = Modifier.padding(start = 12.dp, bottom = 12.dp)
                        )
                        AuthField(
                            label = "Correo electrónico", value = email,
                            onValueChange = { email = it; viewModel.clearRecoverErrors() },
                            error = state.errors.email, icon = Icons.Default.Email,
                            keyboardType = KeyboardType.Email, imeAction = ImeAction.Done
                        )
                        state.authError?.let {
                            Text(text = it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        PrimaryButton(
                            text = "Enviar código",
                            loading = state.loading,
                            onClick = { viewModel.requestRecoveryCode(email) }
                        )
                    }

                    RecoverStep.RESET -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = TealLight),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Código de verificación (simulado)", fontSize = 12.sp, color = TealDark)
                                Text(
                                    text = state.demoCode.orEmpty(),
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TealDark
                                )
                                Text(
                                    text = "Modo demo: en una app real este código llegaría por correo.",
                                    fontSize = 12.sp,
                                    color = Color.DarkGray
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        AuthField(
                            label = "Código de 6 dígitos", value = code,
                            onValueChange = {
                                code = it.filter(Char::isDigit).take(6)
                                viewModel.clearRecoverErrors()
                            },
                            error = state.errors.code, icon = Icons.Default.Lock,
                            keyboardType = KeyboardType.Number
                        )
                        AuthField(
                            label = "Nueva contraseña", value = password,
                            onValueChange = { password = it; viewModel.clearRecoverErrors() },
                            error = state.errors.password, icon = Icons.Default.Lock,
                            isPassword = true
                        )
                        AuthField(
                            label = "Confirmar nueva contraseña", value = confirm,
                            onValueChange = { confirm = it; viewModel.clearRecoverErrors() },
                            error = state.errors.confirm, icon = Icons.Default.Lock,
                            isPassword = true, imeAction = ImeAction.Done
                        )
                        state.authError?.let {
                            Text(text = it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        PrimaryButton(
                            text = "Cambiar contraseña",
                            loading = state.loading,
                            onClick = {
                                viewModel.resetPassword(code, password, confirm) {
                                    Toast.makeText(
                                        context,
                                        "Contraseña actualizada. Inicia sesión con la nueva",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    onDone()
                                }
                            }
                        )
                        TextButton(
                            onClick = { viewModel.resetRecovery() },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Usar otro correo", color = TealPrimary, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrimaryButton(text: String, loading: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !loading,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
        shape = RoundedCornerShape(12.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = Color.White,
                strokeWidth = 2.dp
            )
        } else {
            Text(text, fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}