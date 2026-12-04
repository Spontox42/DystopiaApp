package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class VenueZone {
    HARD_STAGE,
    TECHNO_STAGE,
    CHILL,
    ENTRANCE,
    FIRST_AID,
    LOCKERS,
    TOILETS_EXT,
    PARC_EXPO,
}

data class ProjectedMapLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val bearingDeg: Float?,
    val mapX: Float,
    val mapY: Float,
    val accuracyRadiusX: Float,
    val distanceToVenueMeters: Float,
    val isOnSite: Boolean,
    val zone: VenueZone,
)

object ParcExpoMapProjection {
    // Parc des Expositions de Saint-Étienne (31 Bd Jules Janin / Allée des Olympiades)
    const val CENTER_LAT = 45.44965
    const val CENTER_LON = 4.39540

    // Normalized center of the floor plan inside festival_map.jpg (1080x1350, aspect 4:5)
    private const val CENTER_MAP_X = 0.505f
    private const val CENTER_MAP_Y = 0.395f

    // Real-world span represented by the full image width/height (isotropic meters-per-pixel)
    private const val METERS_PER_IMAGE_WIDTH = 250.0
    private const val METERS_PER_IMAGE_HEIGHT = 250.0 * (1350.0 / 1080.0)

    // Venue orientation offset: map "up" points roughly NNW (~342 deg, i.e. -18 deg from true North)
    private const val MAP_UP_AZIMUTH_RAD = -18.0 * Math.PI / 180.0

    // Floor plan bounding box inside the poster image
    private const val PLAN_MIN_X = 0.056f
    private const val PLAN_MAX_X = 0.942f
    private const val PLAN_MIN_Y = 0.193f
    private const val PLAN_MAX_Y = 0.530f

    private const val ON_SITE_RADIUS_METERS = 240f

    fun project(location: Location): ProjectedMapLocation {
        val lat = location.latitude
        val lon = location.longitude
        val accuracy = if (location.hasAccuracy() && location.accuracy > 0f) location.accuracy else 12f

        // Local tangent plane meters relative to Parc Expo center
        val metersPerDegLat = 111_132.0
        val metersPerDegLon = 111_320.0 * cos(Math.toRadians(CENTER_LAT))
        val eastMeters = (lon - CENTER_LON) * metersPerDegLon
        val northMeters = (lat - CENTER_LAT) * metersPerDegLat

        val distResults = FloatArray(1)
        Location.distanceBetween(CENTER_LAT, CENTER_LON, lat, lon, distResults)
        val distanceMeters = distResults[0]

        // Rotate into floor-plan frame where +u = right on map, +v = up on map
        val cosA = cos(MAP_UP_AZIMUTH_RAD)
        val sinA = sin(MAP_UP_AZIMUTH_RAD)
        val mapRightMeters = eastMeters * cosA - northMeters * sinA
        val mapUpMeters = eastMeters * sinA + northMeters * cosA

        val rawX = (CENTER_MAP_X + (mapRightMeters / METERS_PER_IMAGE_WIDTH)).toFloat()
        val rawY = (CENTER_MAP_Y - (mapUpMeters / METERS_PER_IMAGE_HEIGHT)).toFloat()

        val isOnSite = distanceMeters <= ON_SITE_RADIUS_METERS
        val clampedX = rawX.coerceIn(PLAN_MIN_X, PLAN_MAX_X)
        val clampedY = rawY.coerceIn(PLAN_MIN_Y, PLAN_MAX_Y)

        val accuracyRadiusX = (accuracy / METERS_PER_IMAGE_WIDTH).toFloat().coerceIn(0.015f, 0.12f)
        val zone = if (isOnSite) detectZone(clampedX, clampedY) else VenueZone.PARC_EXPO

        return ProjectedMapLocation(
            latitude = lat,
            longitude = lon,
            accuracyMeters = accuracy,
            bearingDeg = if (location.hasBearing()) location.bearing else null,
            mapX = clampedX,
            mapY = clampedY,
            accuracyRadiusX = accuracyRadiusX,
            distanceToVenueMeters = distanceMeters,
            isOnSite = isOnSite,
            zone = zone,
        )
    }

    private fun detectZone(x: Float, y: Float): VenueZone = when {
        x in 0.32f..0.43f && y in 0.19f..0.32f -> VenueZone.FIRST_AID
        x < 0.39f && y in 0.36f..0.53f -> VenueZone.HARD_STAGE
        x in 0.59f..0.81f && y in 0.25f..0.42f -> VenueZone.TECHNO_STAGE
        x >= 0.875f && y in 0.45f..0.53f -> VenueZone.TOILETS_EXT
        x in 0.59f..0.88f && y > 0.42f -> VenueZone.LOCKERS
        x in 0.42f..0.60f && y >= 0.44f -> VenueZone.ENTRANCE
        x in 0.42f..0.60f && y in 0.26f..0.44f -> VenueZone.CHILL
        else -> {
            // Pick closest major landmark if slightly outside walls
            val dHard = hypot((x - 0.20f).toDouble(), (y - 0.44f).toDouble())
            val dTechno = hypot((x - 0.70f).toDouble(), (y - 0.35f).toDouble())
            val dChill = hypot((x - 0.51f).toDouble(), (y - 0.37f).toDouble())
            when {
                dHard <= dTechno && dHard <= dChill -> VenueZone.HARD_STAGE
                dTechno <= dHard && dTechno <= dChill -> VenueZone.TECHNO_STAGE
                else -> VenueZone.CHILL
            }
        }
    }
}

object ParcExpoLocationTracker {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun locationUpdates(context: Context): Flow<ProjectedMapLocation> = callbackFlow {
        if (!hasLocationPermission(context)) {
            close()
            return@callbackFlow
        }

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2500L)
            .setMinUpdateIntervalMillis(1200L)
            .setWaitForAccurateLocation(false)
            .build()

        val fusedCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { loc ->
                    trySend(ParcExpoMapProjection.project(loc))
                }
            }
        }

        var usingFallbackManager = false
        var fallbackListener: LocationListener? = null
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

        val startFallbackManager = {
            if (!usingFallbackManager && locationManager != null) {
                usingFallbackManager = true
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        trySend(ParcExpoMapProjection.project(location))
                    }

                    @Deprecated("Deprecated in Android API")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                }
                fallbackListener = listener
                listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).forEach { provider ->
                    runCatching {
                        if (locationManager.isProviderEnabled(provider)) {
                            locationManager.getLastKnownLocation(provider)?.let { last ->
                                trySend(ParcExpoMapProjection.project(last))
                            }
                            locationManager.requestLocationUpdates(
                                provider,
                                2500L,
                                1f,
                                listener,
                                Looper.getMainLooper(),
                            )
                        }
                    }
                }
            }
        }

        runCatching {
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    trySend(ParcExpoMapProjection.project(loc))
                }
            }
            fusedClient.requestLocationUpdates(
                locationRequest,
                fusedCallback,
                Looper.getMainLooper(),
            ).addOnFailureListener {
                startFallbackManager()
            }
        }.onFailure {
            startFallbackManager()
        }

        awaitClose {
            runCatching { fusedClient.removeLocationUpdates(fusedCallback) }
            fallbackListener?.let { listener ->
                runCatching { locationManager?.removeUpdates(listener) }
            }
        }
    }
}
