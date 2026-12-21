package com.cosbeats.music.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cosbeats.music.R

/**
 * The standalone first-run screen.
 *
 * No account, no server, no sign-in. The app is usable immediately; the local
 * library is created on this device as the listener plays and saves music.
 *
 * The artwork wall is the same one onboarding draws beside it, so the two
 * first-run screens read as one continuous surface rather than a plain splash
 * followed by a different design.
 */
@Composable
fun StandaloneWelcomeScreen(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    liveArtworks: List<String> = emptyList(),
) {
    Box(modifier = modifier.fillMaxSize()) {
        ArtworkMosaicBackground(
            artworks = liveArtworks,
            modifier = Modifier.fillMaxSize(),
        )

        // Anchored to the bottom so the wall stays the subject of the screen
        // and the one action sits within thumb reach.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 28.dp)
                .padding(top = 24.dp, bottom = 26.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start,
                ) {
                    Image(
                        painter = painterResource(R.drawable.cosbeats_icon),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(44.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "CosBeats",
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.2.sp,
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "Your music,\non this device.",
                    color = Color.White,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 42.sp,
                        lineHeight = 44.sp,
                        letterSpacing = (-1.2).sp,
                    ),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "No account needed. Likes and playlists stay on this device.",
                    color = Color.White.copy(alpha = 0.68f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(Modifier.height(26.dp))
                Button(
                    onClick = onContinue,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF140D0B),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    Text(
                        text = "Start listening",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                    )
                }
            }
        }
    }
}
