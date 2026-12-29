package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.RocketTheme
import kotlinx.coroutines.delay

@Composable
fun DeveloperProfileScreen(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = RocketTheme.colors
    val devName = stringResource(R.string.developer_name)
    val devPhone = stringResource(R.string.developer_phone)
    val devFacebook = stringResource(R.string.developer_facebook)
    val devFacebookUrl = stringResource(R.string.developer_facebook_url)

    var showHeader by remember { mutableStateOf(false) }
    var showActions by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    var showFooter by remember { mutableStateOf(false) }

    val avatarScale = remember { Animatable(0.68f) }

    LaunchedEffect(Unit) {
        showHeader = true
        avatarScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow,
            ),
        )
    }
    LaunchedEffect(Unit) {
        delay(120L)
        showActions = true
        delay(120L)
        showDetails = true
        delay(120L)
        showFooter = true
    }

    val ringTransition = rememberInfiniteTransition(label = "dev_avatar_ring")
    val ringRotation by ringTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring_rotation",
    )
    val glowPulse by ringTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_pulse",
    )

    val dialDeveloper: () -> Unit = {
        runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$devPhone"))
            context.startActivity(intent)
        }.onFailure {
            onShowMessage("Could not open phone dialer")
        }
    }

    val openFacebook: () -> Unit = {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(devFacebookUrl))
            context.startActivity(intent)
        }.onFailure {
            onShowMessage("Could not open browser")
        }
    }

    val copyText: (String, String) -> Unit = { label, text ->
        val cm = context.getSystemService(ClipboardManager::class.java)
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        onShowMessage("$label copied: $text")
    }

    val heroPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_network_hero) else null
    val avatarPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_developer_tushar) else null

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("developer_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.contact_developer_title),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = "Profile & Direct Support",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Hero Profile Card with animated glowing avatar ring
            item {
                AnimatedVisibility(
                    visible = showHeader,
                    enter = fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 6 },
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = colors.heroBackdrop,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        tonalElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            AsyncImage(
                                model = R.drawable.img_network_hero,
                                contentDescription = "Developer profile backdrop",
                                placeholder = heroPreview,
                                error = heroPreview,
                                contentScale = ContentScale.Crop,
                                alpha = 0.50f,
                                modifier = Modifier.matchParentSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                colors.heroBackdrop.copy(alpha = 0.45f),
                                                colors.heroBackdrop.copy(alpha = 0.90f),
                                            ),
                                        ),
                                    ),
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                // Animated rotating gradient ring around portrait
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.scale(avatarScale.value),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(144.dp)
                                            .scale(glowPulse)
                                            .clip(CircleShape)
                                            .background(colors.telemetryCyan.copy(alpha = 0.18f)),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(134.dp)
                                            .rotate(ringRotation)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.sweepGradient(
                                                    colors = listOf(
                                                        colors.telemetryCyan,
                                                        MaterialTheme.colorScheme.primary,
                                                        colors.connected,
                                                        colors.telemetryCyan,
                                                    ),
                                                ),
                                            ),
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White,
                                        border = BorderStroke(3.dp, colors.heroBackdrop),
                                        modifier = Modifier.size(124.dp),
                                    ) {
                                        AsyncImage(
                                            model = R.drawable.img_developer_tushar,
                                            contentDescription = devName,
                                            placeholder = avatarPreview,
                                            error = avatarPreview,
                                            contentScale = ContentScale.Crop,
                                            alignment = Alignment.TopCenter,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = devName,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.testTag("developer_name_text"),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = "Verified Developer",
                                        tint = colors.telemetryCyan,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Code,
                                            contentDescription = null,
                                            tint = colors.telemetryCyan,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "APP DEVELOPER · ROCKETPROXY",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.90f),
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Text(
                                    text = "Feel free to reach out for support, feedback, custom proxy configs, or feature requests.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }

            // Primary Quick Actions
            item {
                AnimatedVisibility(
                    visible = showActions,
                    enter = fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 4 },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = dialDeveloper,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("developer_call_button"),
                        ) {
                            Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Call Now")
                        }
                        FilledTonalButton(
                            onClick = openFacebook,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("developer_facebook_button"),
                        ) {
                            Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Facebook")
                        }
                    }
                }
            }

            // Contact Info Cards
            item {
                AnimatedVisibility(
                    visible = showDetails,
                    enter = fadeIn(tween(440)) + slideInVertically(tween(440)) { it / 4 },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ContactInfoCard(
                            icon = Icons.Outlined.Call,
                            iconTint = colors.connected,
                            iconBg = colors.connectedContainer,
                            label = "CELL / MOBILE",
                            value = devPhone,
                            onTap = dialDeveloper,
                            onCopy = { copyText("Phone", devPhone) },
                            testTag = "developer_phone_card",
                        )

                        ContactInfoCard(
                            icon = Icons.Outlined.Public,
                            iconTint = MaterialTheme.colorScheme.primary,
                            iconBg = MaterialTheme.colorScheme.primaryContainer,
                            label = "FACEBOOK",
                            value = devFacebook,
                            onTap = openFacebook,
                            onCopy = { copyText("Facebook", devFacebook) },
                            testTag = "developer_facebook_card",
                        )
                    }
                }
            }

            // Credit footer
            item {
                AnimatedVisibility(
                    visible = showFooter,
                    enter = fadeIn(tween(460)) + slideInVertically(tween(460)) { it / 5 },
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.cardBorderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.splash_developer_credit),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "RocketProxy v1.0 · Crafted for Android",
                                style = MonoCodeSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactInfoCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    label: String,
    value: String,
    onTap: () -> Unit,
    onCopy: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, RocketTheme.colors.cardBorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = iconBg,
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMono,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(onClick = onTap) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Open $label",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}
