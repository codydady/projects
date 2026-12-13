
package com.sd.nithyadharma.cards

import LocaleManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sd.nithyadharma.R
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import com.sd.nithyadharma.screen.NavMenuItem
import com.sd.nithyadharma.util.Constants
import com.sd.nithyadharma.util.LocalAppLanguage
import com.sd.nithyadharma.util.TTSManager
import com.sd.nithyadharma.util.WisdomQuote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate

private val cardJson = Json { ignoreUnknownKeys = true }

private val QuickActionGold = Color(0xFFD6B978)

private val QuickActionColors = listOf(
    Color(0xFF356477),
    Color(0xFF986044),
    Color(0xFF70558B),
    Color(0xFF55734D),
    Color(0xFF9A7650),
    Color(0xFF526A91)
)

@Composable
fun GreetingCardContent(
    paramsMap: Map<String, JsonElement>,
    textColor: Color,
    quickActions: List<NavMenuItem> = emptyList(),
    onQuickActionClick: (NavMenuItem) -> Unit = {},
    onReadMorningBriefing: () -> Unit = {}
) {
    val currentLang = LocalAppLanguage.current

    val name = remember(paramsMap["name"]) {
        paramsMap["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
    }

    val greeting = remember(paramsMap["greeting"]) {
        paramsMap["greeting"]?.jsonPrimitive?.contentOrNull.orEmpty()
    }

//    val motto = remember(paramsMap["motto"]) {
//        paramsMap["motto"]?.jsonPrimitive?.contentOrNull.orEmpty()
//    }

    val receivedQuote: WisdomQuote? = remember(paramsMap["quote"]) {
        paramsMap["quote"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.let { rawJson ->
                runCatching {
                    cardJson.decodeFromString<WisdomQuote>(rawJson)
                }.getOrNull()
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 6.dp, horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.Start
    ) {

        // Greeting + recipient name
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalArrangement = Arrangement.Center
        ) {
            if (greeting.isNotEmpty()) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            MaterialTheme.typography.bodyLarge.toSpanStyle().copy(
                                color = textColor.copy(alpha = 0.75f),
                                fontWeight = FontWeight.SemiBold
                            )
                        ) {
                            append(LocaleManager.getString(greeting, currentLang))
                        }

                        append("  ")

                        withStyle(
                            MaterialTheme.typography.titleLarge.toSpanStyle().copy(
                                color = Constants.DarkIvory,
                                fontWeight = FontWeight.Bold,
                                fontStyle = FontStyle.Italic
                            )
                        ) {
                            append(name)
                        }
                    },
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Video: plays only when tapped
        GreetingVideo(onPlay = onReadMorningBriefing)

        // Quote section, inside warm gold panel
        receivedQuote?.let { quote ->

            val localizedMeaning = remember(receivedQuote, currentLang) {
                quote.meaningFor(currentLang.toString())
            }

            val localizedSource = remember(receivedQuote, currentLang) {
                quote.sourceFor(currentLang.toString())
            }

            val originalText = quote.originalText

            if (localizedMeaning.isNotEmpty() || originalText.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFD6B978).copy(alpha = 0.13f))
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(QuickActionGold)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "✦  ${LocaleManager.getString("todays_quote", currentLang)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = QuickActionGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (originalText.isNotBlank()) {
                            Text(
                                text = originalText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Constants.DarkIvory,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (localizedMeaning.isNotEmpty()) {
                            Text(
                                text = localizedMeaning,
                                style = MaterialTheme.typography.bodySmall,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.Normal,
                                color = textColor.copy(alpha = 0.95f),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (localizedSource.isNotEmpty()) {
                            Text(
                                text = "— $localizedSource",
                                modifier = Modifier.align(Alignment.End),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Constants.DarkIvory.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Quick actions
        if (quickActions.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                quickActions.chunked(3).forEachIndexed { rowIndex, actionRow ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        actionRow.forEachIndexed { columnIndex, item ->
                            val actionIndex = rowIndex * 3 + columnIndex
                            val actionColor =
                                QuickActionColors[actionIndex % QuickActionColors.size]

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(actionColor)
                                    .clickable {
                                        onQuickActionClick(item)
                                    }
                                    .padding(horizontal = 5.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = QuickActionGold,
                                    modifier = Modifier.size(20.dp)
                                )

                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Constants.DarkIvory,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
    }
}

fun getWeeklyGreetingUri(context: Context, date: LocalDate = LocalDate.now()): String {
    val greetingResIds = listOf(
        R.raw.greeting_kid_pillaiyar,
        R.raw.greetiing_kid_durga,
        R.raw.greeting_kid_shiva,
        R.raw.greeting_kid_krishna,   // replace with your 2nd raw resource
        R.raw.greeting_kid_murugan  // replace with your 3rd raw resource
    )

    // dayOfYear - 1 gives a clean 0..365 index that advances once every calendar day
    val index = (date.dayOfYear - 1).mod(greetingResIds.size)
    val selectedResId = greetingResIds[index]

    return "android.resource://${context.packageName}/$selectedResId"
}

@Composable
private fun GreetingVideo(
    onPlay: () -> Unit
) {
    val context = LocalContext.current

    val videoUri = remember {
        Uri.parse( getWeeklyGreetingUri(context) )
    }

    // Extract the actual first video frame for the poster.
    val firstFrame by produceState<Bitmap?>(
        initialValue = null,
        key1 = videoUri
    ) {
        value = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, videoUri)
                retriever.getFrameAtTime(
                    1_000_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
            } catch (e: Exception) {
                null
            } finally {
                retriever.release()
            }
        }
    }

    var mediaPlayer by remember {
        mutableStateOf<MediaPlayer?>(null)
    }
    var videoSurface by remember {
        mutableStateOf<Surface?>(null)
    }
    var isReady by remember {
        mutableStateOf(false)
    }
    var isPlaying by remember {
        mutableStateOf(false)
    }
    var hasStarted by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            // Allow time for the TTS coroutine to start speaking.
            delay(2000)

            while (isPlaying) {
                if (!TTSManager.isSpeaking()) {
                    mediaPlayer?.let { player ->
                        if (player.isPlaying) {
                            player.pause()
                            player.seekTo(0)
                        }
                    }
                    isPlaying = false
                    break
                }
                delay(300)
            }
        }
    }

    fun applyCenterCrop(view: TextureView, player: MediaPlayer) {
        val viewWidth = view.width.toFloat()
        val viewHeight = view.height.toFloat()
        val videoWidth = player.videoWidth.toFloat()
        val videoHeight = player.videoHeight.toFloat()

        if (viewWidth <= 0f || viewHeight <= 0f ||
            videoWidth <= 0f || videoHeight <= 0f
        ) {
            return
        }

        // Scale the video uniformly until it covers the whole TextureView.
        val scale = maxOf(
            viewWidth / videoWidth,
            viewHeight / videoHeight
        )

        val scaledWidth = videoWidth * scale
        val scaledHeight = videoHeight * scale
        val transform = Matrix().apply {
            setScale(
                scaledWidth / viewWidth,
                scaledHeight / viewHeight,
                viewWidth / 2f,
                viewHeight / 2f
            )
        }
        view.setTransform(transform)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            val surface = Surface(surfaceTexture)
                            videoSurface = surface

                            val player = MediaPlayer()
                            mediaPlayer = player

                            try {
                                player.setDataSource(ctx, videoUri)
                                player.setSurface(surface)
                                player.isLooping = false

                                player.setOnPreparedListener { preparedPlayer ->
                                    applyCenterCrop(this@apply, preparedPlayer)
                                    isReady = true
                                    // Medium volume (50%).
//                                    player.setVolume(0.08f, 0.08f)
                                    player.setVolume(0f, 0f) // silence video
                                }

                                player.setOnVideoSizeChangedListener { changedPlayer, _, _ ->
                                    applyCenterCrop(this@apply, changedPlayer)
                                }

                                player.setOnCompletionListener {
                                    if (isPlaying && TTSManager.isSpeaking()) {
                                        // Audio is still running. Restart the video.
                                        player.seekTo(0)
                                        player.start()
                                    } else {
                                        isPlaying = false
                                    }
                                }
                                player.setOnErrorListener { _, what, extra ->
                                    Log.e(
                                        "GreetingCard",
                                        "Greeting video error: what=$what, extra=$extra"
                                    )
                                    isReady = false
                                    isPlaying = false
                                    true
                                }

                                player.prepareAsync()
                            } catch (e: Exception) {
                                Log.e("GreetingCard", "Unable to prepare greeting video", e)
                                player.release()
                                mediaPlayer = null
                                isReady = false
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            mediaPlayer?.let { applyCenterCrop(this@apply, it) }
                        }

                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

                        override fun onSurfaceTextureDestroyed(
                            surface: SurfaceTexture
                        ): Boolean {
                            mediaPlayer?.release()
                            mediaPlayer = null
                            videoSurface?.release()
                            videoSurface = null
                            isReady = false
                            isPlaying = false
                            return true
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // First-frame poster, visible until playback starts.
        if (!hasStarted && firstFrame != null) {
            Image(
                bitmap = firstFrame!!.asImageBitmap(),
                contentDescription = "Greeting video preview",
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
        }

        // Play / replay button.
        if (isReady) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable(enabled = isReady) {
                        mediaPlayer?.let { player ->
                            if (isPlaying) {
                                player.pause()
                                player.seekTo(0)
                                TTSManager.stop()
                                isPlaying = false
                            } else {
                                player.seekTo(0)
                                player.start()

                                hasStarted = true
                                isPlaying = true
                                onPlay()
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause
                    else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(42.dp)
                )
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mediaPlayer?.release()
            mediaPlayer = null
            videoSurface?.release()
            videoSurface = null
        }
    }
}
