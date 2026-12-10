package com.duoc.cappucare.ui.screens

import android.widget.Toast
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
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.duoc.cappucare.model.UserSession
import com.duoc.cappucare.ui.theme.BackgroundGray
import com.duoc.cappucare.ui.theme.TealPrimary
import com.duoc.cappucare.viewmodel.AuthViewModel

@Composable
fun EditProfileScreen(
    viewModel: AuthViewModel,
    onBack: () -> Unit
) {
    val profileState by viewModel.profileState.collectAsState()
    val passwordState by viewModel.passwordState.collectAsState()
    val context = LocalContext.current
    val user = UserSession.currentUser

    var name by remember { mutableStateOf(user?.name.orEmpty()) }
    var phone by remember { mutableStateOf(user?.phone.orEmpty()) }
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.clearProfileErrors()
        viewModel.clearPasswordErrors()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundGray)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Text("Editar perfil", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }

        // ---------- Datos personales ----------
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Datos personales", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(8.dp))

                // El correo identifica la cuenta: se muestra pero no se edita
                OutlinedTextField(
                    value = user?.email.orEmpty(),
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = { Text("Correo electrónico (no editable)") },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                AuthField(
                    label = "Nombre completo", value = name,
                    onValueChange = { name = it; viewModel.clearProfileErrors() },
                    error = profileState.errors.name, icon = Icons.Default.Person
                )
                AuthField(
                    label = "Teléfono (opcional)", value = phone,
                    onValueChange = { phone = it; viewModel.clearProfileErrors() },
                    error = profileState.errors.phone, icon = Icons.Default.Phone,
                    keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done
                )
                profileState.authError?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                }
                Spacer(modifier = Modifier.height(8.dp))
                FormButton(
                    text = "Guardar cambios",
                    loading = profileState.loading,
                    onClick = {
                        viewModel.updateProfile(name, phone) {
                            Toast.makeText(context, "Perfil actualizado", Toast.LENGTH_SHORT).show()
                            onBack()
                        }
                    }
                )
            }
        }

        // ---------- Cambiar contraseña ----------
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Cambiar contraseña", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(8.dp))

                AuthField(
                    label = "Contraseña actual", value = currentPassword,
                    onValueChange = { currentPassword = it; viewModel.clearPasswordErrors() },
                    error = passwordState.errors.current, icon = Icons.Default.Lock,
                    isPassword = true
                )
                AuthField(
                    label = "Nueva contraseña", value = newPassword,
                    onValueChange = { newPassword = it; viewModel.clearPasswordErrors() },
                    error = passwordState.errors.password, icon = Icons.Default.Lock,
                    isPassword = true
                )
                AuthField(
                    label = "Confirmar nueva contraseña", value = confirm,
                    onValueChange = { confirm = it; viewModel.clearPasswordErrors() },
                    error = passwordState.errors.confirm, icon = Icons.Default.Lock,
                    isPassword = true, imeAction = ImeAction.Done
                )
                passwordState.authError?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                }
                Spacer(modifier = Modifier.height(8.dp))
                FormButton(
                    text = "Cambiar contraseña",
                    loading = passwordState.loading,
                    onClick = {
                        viewModel.changePassword(currentPassword, newPassword, confirm) {
                            Toast.makeText(context, "Contraseña actualizada", Toast.LENGTH_SHORT).show()
                            currentPassword = ""
                            newPassword = ""
                            confirm = ""
                        }
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun FormButton(text: String, loading: Boolean, onClick: () -> Unit) {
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