package com.example.multinav.splash_screen


import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.multinav.R
import com.example.multinav.ui.theme.AppTheme

@Composable
fun IntroScreen(
    onSkip: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.White)
    ) {
        // Full screen image
        Image(
            painter = painterResource(id = R.drawable.founders), // Replace with your image
            contentDescription = "Intro",
            Modifier.padding(top = 32.dp),
            contentScale = ContentScale.FillBounds
        )

    // Skip button at top right - IMPROVED
        Button(
            onClick = onSkip,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .height(36.dp) // Smaller height
                .widthIn(min = 70.dp), // Minimum width
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF9C19C2).copy(alpha = 0.95f),
                contentColor = Color.White
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), // Tighter padding
            shape = RoundedCornerShape(18.dp) // Rounded corners
        ) {
            Text(
                text = "Skip",
                style = MaterialTheme.typography.labelLarge, // Smaller text style
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun IntroScreenPreview() {
    IntroScreen(onSkip = {})
}