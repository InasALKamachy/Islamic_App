package com.example.ui.screens.prayer

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.NearbyMosque
import com.example.data.model.SurahCatalog
import com.example.data.preferences.SavedPrayerState
import com.example.ui.components.ShimmerBox
import com.google.android.gms.location.LocationServices
import java.util.Locale

@Composable
fun MosquesTab(
    savedState: SavedPrayerState,
    uiState: PrayerUiState,
    mosqueState: MosqueUiState,
    onUseGps: () -> Unit,
    onLocationDenied: () -> Unit,
    onLoadMosques: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    fun checkLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    var hasLocationPermission by remember { mutableStateOf(checkLocationPermission()) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) {
            onUseGps()
        } else {
            onLocationDenied()
        }
    }

    fun triggerGpsWithPermission() {
        val granted = checkLocationPermission()
        hasLocationPermission = granted
        if (granted) {
            onUseGps()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Primary button action: get current location and immediately open Google Maps mosque search
    @SuppressLint("MissingPermission")
    fun openNearestMosqueInGoogleMaps() {
        val granted = checkLocationPermission()
        hasLocationPermission = granted
        if (granted) {
            onUseGps()
            if (savedState.hasLocation) {
                launchGoogleMapsMosqueSearch(context, savedState.latitude, savedState.longitude)
            } else {
                // Attempt quick lastLocation lookup before falling back to URL without coordinates
                val client = LocationServices.getFusedLocationProviderClient(context)
                client.lastLocation
                    .addOnSuccessListener { loc ->
                        if (loc != null) {
                            launchGoogleMapsMosqueSearch(context, loc.latitude, loc.longitude)
                        } else {
                            launchGoogleMapsMosqueSearch(context, null, null)
                        }
                    }
                    .addOnFailureListener {
                        launchGoogleMapsMosqueSearch(context, null, null)
                    }
            }
        } else {
            // Request permission for in-app search while still opening Google Maps without coordinates
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            launchGoogleMapsMosqueSearch(context, null, null)
        }
    }

    // Automatically request location when tab opens
    LaunchedEffect(Unit) {
        triggerGpsWithPermission()
    }

    // Automatically query OpenStreetMap Overpass when coordinates are ready
    LaunchedEffect(savedState.hasLocation, savedState.latitude, savedState.longitude) {
        if (savedState.hasLocation) {
            onLoadMosques(false)
        }
    }

    val coordsText = if (savedState.hasLocation) {
        String.format(Locale.US, "%.5f, %.5f", savedState.latitude, savedState.longitude)
    } else {
        "غير متوفرة"
    }
    val permissionText = if (hasLocationPermission) "ممنوح" else "غير ممنوح"
    val radiusText = "${SurahCatalog.toArabicDigits(mosqueState.radiusMetersUsed / 1000)} كم (${mosqueState.radiusMetersUsed} م)"
    val diagnosticReport = remember(
        coordsText,
        uiState.locationSource,
        permissionText,
        mosqueState.serverUsed,
        mosqueState.httpStatusOrError,
        radiusText,
        mosqueState.mosques.size
    ) {
        buildString {
            appendLine("=== تشخيص المساجد - تطبيق محياي ===")
            appendLine("الإحداثيات: $coordsText")
            appendLine("مصدر الموقع: ${uiState.locationSource}")
            appendLine("إذن الموقع: $permissionText")
            appendLine("خادم Overpass: ${mosqueState.serverUsed}")
            appendLine("الحالة / الخطأ: ${mosqueState.httpStatusOrError}")
            appendLine("نطاق البحث: $radiusText")
            append("عدد النتائج: ${mosqueState.mosques.size}")
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. PRIMARY ACTION: Big full-width Google Maps button at the very top
        item(key = "primary_google_maps") {
            Button(
                onClick = { openNearestMosqueInGoogleMaps() },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .testTag("primary_google_maps_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Map,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "أقرب مسجد (خرائط جوجل)",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                )
            }
        }

        // 2. SECONDARY SECTION: "نتائج داخل التطبيق"
        item(key = "in_app_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "نتائج داخل التطبيق",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (savedState.hasLocation) {
                        Text(
                            text = stringResource(
                                R.string.p2_mosques_radius,
                                "${SurahCatalog.toArabicDigits(mosqueState.radiusMetersUsed / 1000)} كم"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = {
                        hasLocationPermission = checkLocationPermission()
                        if (savedState.hasLocation) onLoadMosques(true)
                        else triggerGpsWithPermission()
                    },
                    modifier = Modifier.testTag("mosques_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_retry),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        val isWaitingLocation = !savedState.hasLocation && uiState.isLocatingGps
        when {
            isWaitingLocation || mosqueState.isLoading -> {
                items(3) {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp),
                        cornerRadius = 18.dp
                    )
                }
            }

            mosqueState.mosques.isNotEmpty() -> {
                items(mosqueState.mosques, key = { it.id }) { mosque ->
                    MosqueListRow(
                        mosque = mosque,
                        onDirectionsClick = { openWalkingDirections(context, mosque) }
                    )
                }
            }

            else -> {
                // Short calm note instead of an error when OpenStreetMap returns nothing or fails
                item(key = "osm_empty_note") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("osm_empty_note")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mosque,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "لم تظهر نتائج من OpenStreetMap، استخدم زر خرائط جوجل أعلاه",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    hasLocationPermission = checkLocationPermission()
                                    if (savedState.hasLocation) onLoadMosques(true)
                                    else triggerGpsWithPermission()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .height(48.dp)
                                    .testTag("osm_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.action_retry))
                            }
                        }
                    }
                }
            }
        }

        // Required OpenStreetMap Attribution
        item(key = "osm_attribution") {
            Text(
                text = stringResource(R.string.p2_mosques_osm_attr),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            )
        }

        // 4. DIAGNOSTICS SECTION: "تشخيص"
        item(key = "diagnostics_section") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .testTag("mosques_diagnostics_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BugReport,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "تشخيص",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    DiagnosticRow("الإحداثيات", coordsText)
                    DiagnosticRow("مصدر الموقع", uiState.locationSource)
                    DiagnosticRow("إذن الموقع", permissionText)
                    DiagnosticRow("خادم Overpass", mosqueState.serverUsed)
                    DiagnosticRow("الحالة / الخطأ", mosqueState.httpStatusOrError)
                    DiagnosticRow("نطاق البحث", radiusText)
                    DiagnosticRow("عدد النتائج", SurahCatalog.toArabicDigits(mosqueState.mosques.size))

                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("تشخيص المساجد", diagnosticReport))
                            Toast.makeText(context, "تم نسخ التشخيص", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("copy_diagnostics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "نسخ التشخيص", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MosqueListRow(
    mosque: NearbyMosque,
    onDirectionsClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Mosque,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = mosque.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = formatDistanceArabic(mosque.distanceMeters),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            FilledTonalButton(
                onClick = onDirectionsClick,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DirectionsWalk,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "اتجاهات",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
        }
    }
}

private fun formatDistanceArabic(distanceMeters: Double): String {
    return if (distanceMeters < 1000.0) {
        "${SurahCatalog.toArabicDigits(distanceMeters.toInt())} م"
    } else {
        val km = String.format(Locale.US, "%.1f", distanceMeters / 1000.0)
        val eastern = km.map { ch ->
            when (ch) {
                in '0'..'9' -> "٠١٢٣٤٥٦٧٨٩"[ch - '0']
                else -> ch
            }
        }.joinToString("")
        "$eastern كم"
    }
}

private fun launchGoogleMapsMosqueSearch(
    context: Context,
    lat: Double?,
    lon: Double?
) {
    if (lat != null && lon != null) {
        val geoUri = Uri.parse("geo:$lat,$lon?q=mosque")
        val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            setPackage("com.google.android.apps.maps")
        }
        if (mapsIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(mapsIntent)
            return
        }
        val anyGeoIntent = Intent(Intent.ACTION_VIEW, geoUri)
        if (anyGeoIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(anyGeoIntent)
            return
        }
        val webFallback = Uri.parse("https://www.google.com/maps/search/mosque/@$lat,$lon,15z")
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webFallback)) }
    } else {
        val webUri = Uri.parse("https://www.google.com/maps/search/mosque")
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }
    }
}

private fun openWalkingDirections(context: Context, mosque: NearbyMosque) {
    val gmmUri = Uri.parse(
        "google.navigation:q=${mosque.latitude},${mosque.longitude}&mode=w"
    )
    val mapIntent = Intent(Intent.ACTION_VIEW, gmmUri).apply {
        setPackage("com.google.android.apps.maps")
    }
    if (mapIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(mapIntent)
    } else {
        val webUri = Uri.parse(
            "https://www.google.com/maps/dir/?api=1&destination=${mosque.latitude},${mosque.longitude}&travelmode=walking"
        )
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
        }
    }
}
