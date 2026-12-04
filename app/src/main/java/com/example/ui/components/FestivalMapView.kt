package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.DystopiaPalette
import com.example.ui.theme.InterFontFamily
import com.example.util.ProjectedMapLocation
import com.example.util.VenueZone
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun FestivalMapView(
    locationGranted: Boolean,
    locationDeniedBefore: Boolean,
    projectedLocation: ProjectedMapLocation?,
    onRequestLocationPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val pulseTransition = rememberInfiniteTransition(label = "mapLiveDotPulse")
    val pulseProgress by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Restart,
        ),
        label = "mapPulseProgress",
    )

    val zoneLabel = when (projectedLocation?.zone) {
        VenueZone.HARD_STAGE -> stringResource(R.string.zone_hard_stage)
        VenueZone.TECHNO_STAGE -> stringResource(R.string.zone_techno_stage)
        VenueZone.CHILL -> stringResource(R.string.zone_chill)
        VenueZone.ENTRANCE -> stringResource(R.string.zone_entrance)
        VenueZone.FIRST_AID -> stringResource(R.string.zone_first_aid)
        VenueZone.LOCKERS -> stringResource(R.string.zone_lockers)
        VenueZone.TOILETS_EXT -> stringResource(R.string.zone_toilets_ext)
        VenueZone.PARC_EXPO, null -> stringResource(R.string.zone_parc_expo)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp)
            .testTag("festival_map_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Venue & Live GPS Status Header Card
        MapLocationStatusCard(
            locationGranted = locationGranted,
            locationDeniedBefore = locationDeniedBefore,
            projectedLocation = projectedLocation,
            zoneLabel = zoneLabel,
            pulseProgress = pulseProgress,
            onRequestLocationPermission = onRequestLocationPermission,
        )

        // Interactive Festival Map Card (1080 x 1350 -> 4:5 aspect ratio)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1080f / 1350f)
                .clip(RoundedCornerShape(16.dp))
                .background(DystopiaPalette.Bg2)
                .border(1.dp, DystopiaPalette.Line, RoundedCornerShape(16.dp))
                .clipToBounds()
                .testTag("festival_map_canvas"),
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }

            fun clampOffset(candidate: Offset, targetScale: Float): Offset {
                val maxX = ((targetScale - 1f) * widthPx) / 2f
                val maxY = ((targetScale - 1f) * heightPx) / 2f
                return Offset(
                    x = candidate.x.coerceIn(-maxX, maxX),
                    y = candidate.y.coerceIn(-maxY, maxY),
                )
            }

            fun recenterOnLocation(loc: ProjectedMapLocation) {
                val targetScale = 2.4f
                val dx = (0.5f - loc.mapX) * widthPx * targetScale
                val dy = (0.5f - loc.mapY) * heightPx * targetScale
                scale = targetScale
                offset = clampOffset(Offset(dx, dy), targetScale)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(widthPx, heightPx) {
                        detectTapGestures(
                            onDoubleTap = { tapPos ->
                                if (scale > 1.15f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    val targetScale = 2.3f
                                    val dx = (widthPx / 2f - tapPos.x) * targetScale
                                    val dy = (heightPx / 2f - tapPos.y) * targetScale
                                    scale = targetScale
                                    offset = clampOffset(Offset(dx, dy), targetScale)
                                }
                            },
                        )
                    }
                    .pointerInput(widthPx, heightPx) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pointerCount = event.changes.count { it.pressed }
                                if (pointerCount >= 2 || scale > 1.02f) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    val oldScale = scale
                                    val newScale = (oldScale * zoomChange).coerceIn(1f, 4f)
                                    val scaleFactor = if (oldScale > 0f) newScale / oldScale else 1f
                                    val centroidDelta = if (centroid != Offset.Unspecified) {
                                        Offset(
                                            x = (widthPx / 2f - centroid.x) * (scaleFactor - 1f),
                                            y = (heightPx / 2f - centroid.y) * (scaleFactor - 1f),
                                        )
                                    } else {
                                        Offset.Zero
                                    }
                                    val newOffset = if (newScale <= 1.01f) {
                                        Offset.Zero
                                    } else {
                                        clampOffset(offset * scaleFactor + panChange + centroidDelta, newScale)
                                    }
                                    if (pointerCount >= 2 || abs(panChange.x) > 0.5f || abs(panChange.y) > 0.5f) {
                                        scale = newScale
                                        offset = newOffset
                                        event.changes.forEach { change ->
                                            if (change.positionChanged()) change.consume()
                                        }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    },
            ) {
                // Transformable layer containing both the official map image and the live GPS dot
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y,
                        ),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.festival_map),
                        contentDescription = stringResource(R.string.map_image_desc),
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (projectedLocation != null) {
                        val animX by animateFloatAsState(
                            targetValue = projectedLocation.mapX,
                            animationSpec = tween(durationMillis = 600),
                            label = "liveDotX",
                        )
                        val animY by animateFloatAsState(
                            targetValue = projectedLocation.mapY,
                            animationSpec = tween(durationMillis = 600),
                            label = "liveDotY",
                        )

                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("live_location_dot_overlay"),
                        ) {
                            val cx = animX * size.width
                            val cy = animY * size.height
                            val center = Offset(cx, cy)

                            // Scale dot counter-proportionally slightly when zoomed in so it stays crisp
                            val invScale = (1f / scale).coerceIn(0.45f, 1f)
                            val dotColor = if (projectedLocation.isOnSite) {
                                DystopiaPalette.Now
                            } else {
                                DystopiaPalette.Lime
                            }

                            // Real GPS accuracy halo when on-site
                            if (projectedLocation.isOnSite) {
                                val accRadius = projectedLocation.accuracyRadiusX * size.width
                                drawCircle(
                                    color = dotColor.copy(alpha = 0.18f),
                                    radius = accRadius,
                                    center = center,
                                )
                            }

                            // Expanding live radar pulse ring
                            val baseRadius = 8.dp.toPx() * invScale
                            val pulseRadius = baseRadius + pulseProgress * 22.dp.toPx() * invScale
                            val pulseAlpha = (1f - pulseProgress) * 0.65f
                            drawCircle(
                                color = dotColor.copy(alpha = pulseAlpha),
                                radius = pulseRadius,
                                center = center,
                            )

                            // Dark contrast halo for legibility on dark green floor plan
                            drawCircle(
                                color = Color.Black.copy(alpha = 0.55f),
                                radius = 10.dp.toPx() * invScale,
                                center = center,
                            )

                            // Crisp white outer ring
                            drawCircle(
                                color = Color.White,
                                radius = 8.dp.toPx() * invScale,
                                center = center,
                            )

                            // Live location core point
                            drawCircle(
                                color = dotColor,
                                radius = 5.5.dp.toPx() * invScale,
                                center = center,
                            )
                        }
                    }
                }

                // Floating zoom reset button (visible when zoomed in)
                if (scale > 1.05f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .size(44.dp)
                            .testTag("map_reset_zoom_button")
                            .clip(CircleShape)
                            .background(DystopiaPalette.Bg.copy(alpha = 0.85f))
                            .border(1.dp, DystopiaPalette.Line, CircleShape)
                            .clickable(role = Role.Button) {
                                scale = 1f
                                offset = Offset.Zero
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CenterFocusStrong,
                            contentDescription = stringResource(R.string.map_reset_zoom_cd),
                            tint = DystopiaPalette.Ink,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Floating recenter on live position button
                if (projectedLocation != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .size(48.dp)
                            .testTag("map_recenter_button")
                            .clip(CircleShape)
                            .background(DystopiaPalette.Paper)
                            .border(1.dp, DystopiaPalette.PaperBorder, CircleShape)
                            .clickable(role = Role.Button) {
                                recenterOnLocation(projectedLocation)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = stringResource(R.string.map_recenter_cd),
                            tint = if (projectedLocation.isOnSite) DystopiaPalette.Now else DystopiaPalette.PaperInk,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        Text(
            text = stringResource(R.string.map_hint),
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = DystopiaPalette.Dim,
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun MapLocationStatusCard(
    locationGranted: Boolean,
    locationDeniedBefore: Boolean,
    projectedLocation: ProjectedMapLocation?,
    zoneLabel: String,
    pulseProgress: Float,
    onRequestLocationPermission: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(DystopiaPalette.Paper)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("map_status_card"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!locationGranted) {
            Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = null,
                tint = DystopiaPalette.PaperAccent,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.map_venue).uppercase(),
                    style = TextStyle(
                        fontFamily = AntonFontFamily,
                        fontSize = 17.sp,
                        letterSpacing = 0.5.sp,
                        color = DystopiaPalette.PaperInk,
                    ),
                )
                Text(
                    text = stringResource(R.string.map_loc_permission_needed),
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = DystopiaPalette.PaperDim,
                    ),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .testTag("map_enable_location_button")
                    .clip(RoundedCornerShape(10.dp))
                    .background(DystopiaPalette.PaperInk)
                    .clickable(role = Role.Button, onClick = onRequestLocationPermission)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (locationDeniedBefore) {
                        stringResource(R.string.map_loc_settings_btn)
                    } else {
                        stringResource(R.string.map_loc_enable_btn)
                    },
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = DystopiaPalette.Paper,
                    ),
                )
            }
        } else {
            val dotColor = when {
                projectedLocation == null -> DystopiaPalette.PaperAccent
                projectedLocation.isOnSite -> DystopiaPalette.Now
                else -> DystopiaPalette.PaperAccent
            }
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .drawBehind {
                        val ringAlpha = (1f - pulseProgress) * 0.55f
                        drawCircle(
                            color = dotColor.copy(alpha = ringAlpha),
                            radius = size.minDimension / 2f + pulseProgress * 7.dp.toPx(),
                        )
                    }
                    .clip(CircleShape)
                    .background(dotColor),
            )

            val subtitleText = when {
                projectedLocation == null -> stringResource(R.string.map_loc_searching)
                projectedLocation.isOnSite -> stringResource(
                    R.string.map_loc_on_site_format,
                    zoneLabel,
                    projectedLocation.accuracyMeters.roundToInt().coerceAtLeast(1),
                )
                projectedLocation.distanceToVenueMeters < 1000f -> stringResource(
                    R.string.map_loc_off_site_m_format,
                    projectedLocation.distanceToVenueMeters.roundToInt(),
                )
                else -> stringResource(
                    R.string.map_loc_off_site_km_format,
                    projectedLocation.distanceToVenueMeters / 1000f,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.map_venue).uppercase(),
                    style = TextStyle(
                        fontFamily = AntonFontFamily,
                        fontSize = 17.sp,
                        letterSpacing = 0.5.sp,
                        color = DystopiaPalette.PaperInk,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = subtitleText,
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        color = DystopiaPalette.PaperDim,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("map_live_status_text"),
                )
            }
        }
    }
}
