package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.BrandSecondary

// Renderer de markdown liviano compartido por dos consumidores: la burbuja de mensaje
// de SignageChatScreen.kt (chat) y el bloque "fragmento citado" de PdfViewerDialog.kt
// (aún en el sistema Glass) — por eso vive en su propio archivo en vez de junto a la UI
// del chat, que si se migrara/borrara entera dejaría a PdfViewerDialog.kt sin compilar.

@Composable
// Antes cada segmento de un renglón con **negrita** embebida se armaba como un Text
// separado dentro de un Row sin peso (Modifier.weight) — un Row no hace wrap de línea
// entre sus hijos, así que cada Text individual quedaba con un ancho disponible casi nulo
// y terminaba envolviendo carácter por carácter (la respuesta se veía en columna vertical,
// una "letra" por línea). Se arma un solo AnnotatedString con los tramos en negrita como
// spans, para que sea un único bloque de texto que hace wrap normalmente.
private fun boldAnnotatedString(line: String, baseColor: Color, boldColor: Color): AnnotatedString {
    val parts = line.split("**")
    return buildAnnotatedString {
        parts.forEachIndexed { idx, part ->
            if (idx % 2 == 1) {
                withStyle(SpanStyle(color = boldColor, fontWeight = FontWeight.Bold)) {
                    append(part)
                }
            } else {
                withStyle(SpanStyle(color = baseColor)) {
                    append(part)
                }
            }
        }
    }
}

@Composable
fun RichTextRenderer(text: String, isUser: Boolean, isDark: Boolean) {
    val lines = text.split("\n")
    val textColor = if (isUser) {
        Color.White
    } else {
        if (isDark) Color(0xFFE4E1ED) else Color(0xFF001159)
    }

    val headerColor = if (isUser) {
        Color.White
    } else {
        if (isDark) Color.White else Color(0xFF001159)
    }

    val highlightColor = if (isDark) BrandSecondary else BrandPrimary

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { line ->
            when {
                line.trim().startsWith("-") || line.trim().startsWith("*") -> {
                    // Bullet list item — el contenido también puede traer **negrita** embebida.
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Text(text = "•", color = highlightColor, fontSize = 15.sp, modifier = Modifier.padding(end = 8.dp))
                        Text(
                            text = boldAnnotatedString(line.trim().substring(1).trim(), textColor, highlightColor),
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                line.startsWith("**") && line.endsWith("**") -> {
                    // Bold Header
                    Text(
                        text = line.replace("**", ""),
                        color = headerColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                line.contains("**") -> {
                    // Embedded bold highlight
                    Text(
                        text = boldAnnotatedString(line, textColor, highlightColor),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                else -> {
                    // Standard Body Row
                    Text(
                        text = line,
                        color = textColor,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}
