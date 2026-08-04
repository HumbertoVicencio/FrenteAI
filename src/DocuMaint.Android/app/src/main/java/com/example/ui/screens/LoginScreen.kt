package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*
import com.example.viewmodels.LoginViewModel

@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    onLoginSuccess: () -> Unit
) {
    val email by viewModel.email.collectAsState()
    val contrasena by viewModel.contrasena.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val loginSuccess by viewModel.loginSuccess.collectAsState()

    val keyboardController = LocalSoftwareKeyboardController.current
    val isDark = MaterialTheme.colorScheme.surface == DarkSurface
    val c = if (isDark) SignageDark else SignageLight
    var showPassword by remember { mutableStateOf(false) }

    LaunchedEffect(loginSuccess) {
        if (loginSuccess) {
            onLoginSuccess()
            viewModel.resetState()
        }
    }

    SignageBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            // Remate superior tipo cinta de seguridad — motivo de señalética industrial.
            SignageHazardStripe(color = c.signal, modifier = Modifier.fillMaxWidth().height(5.dp))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.Center
            ) {
            // Marca: ícono + wordmark "PULSO" en el color de acento — antes era "FRENTE"+"AI"
            // a dos tonos (blanco + naranja); "Pulso" es una sola palabra sin un sufijo natural
            // que resaltar, así que el wordmark completo pasa a un solo tono (el de acento).
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_logo_frenteai_signage),
                    contentDescription = "Pulso",
                    tint = c.signal,
                    modifier = Modifier
                        .width(38.dp)
                        .height(50.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = "PULSO",
                    color = c.signal,
                    fontFamily = ArchivoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 36.sp,
                    letterSpacing = (-0.5).sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "SISTEMA COGNITIVO PARA OPERACIÓN MINERA",
                color = c.ink3,
                fontFamily = PlexMonoFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                letterSpacing = 1.4.sp,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(44.dp))

            SignageTextField(
                value = email,
                onValueChange = { viewModel.onEmailChanged(it) },
                label = "Correo electrónico",
                placeholder = "ej: administrador@minera.com",
                leadingIcon = Icons.Default.Email
            )

            Spacer(modifier = Modifier.height(20.dp))

            SignageTextField(
                value = contrasena,
                onValueChange = { viewModel.onContrasenaChanged(it) },
                label = "Contraseña",
                placeholder = "••••••••",
                leadingIcon = Icons.Default.Lock,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingContent = {
                    Text(
                        text = if (showPassword) "OCULTAR" else "VER",
                        color = c.signal,
                        fontFamily = PlexMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        modifier = Modifier
                            .clickable { showPassword = !showPassword }
                            .padding(4.dp)
                    )
                }
            )

            if (error != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.bad.copy(alpha = if (isDark) 0.16f else 0.08f), shape = RoundedCornerShape(3.dp))
                        .border(1.dp, c.bad.copy(alpha = 0.5f), shape = RoundedCornerShape(3.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, contentDescription = "Alerta", tint = c.bad, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = error ?: "",
                        color = c.bad,
                        fontFamily = PlexSansFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            SignageButton(
                text = "Acceder a la plataforma",
                onClick = {
                    keyboardController?.hide()
                    viewModel.login()
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                isLoading = isLoading
            )

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "Pulso v2.6.0 · Desarrollado para Minería Inteligente",
                color = c.ink3,
                fontFamily = PlexMonoFontFamily,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Start
            )

            Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
