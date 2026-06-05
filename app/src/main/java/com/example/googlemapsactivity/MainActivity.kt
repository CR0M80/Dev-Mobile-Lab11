package com.example.googlemapsactivity

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.floatingactionbutton.FloatingActionButton
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

class MainActivity : AppCompatActivity() {

    private lateinit var map: MapView
    private lateinit var locationManager: LocationManager
    private var userPath = Polyline()
    private var userMarker: Marker? = null

    // Gère les permissions de manière moderne
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            initLocationTracking()
        } else {
            Toast.makeText(this, "Permission de localisation refusée.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configuration OSMDroid (obligatoire avant le setContentView)
        Configuration.getInstance().load(this, getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = packageName

        setContentView(R.layout.activity_main)

        setupMap()
        setupUI()
        checkPermissions()
    }

    private fun setupMap() {
        map = findViewById(R.id.map)
        map.setTileSource(TileSourceFactory.MAPNIK)
        map.setMultiTouchControls(true)
        map.controller.setZoom(18.0)

        // Ajout d'une ligne de suivi (créatif : trace le chemin en bleu)
        userPath.outlinePaint.color = Color.parseColor("#1A73E8")
        userPath.outlinePaint.strokeWidth = 12f
        map.overlays.add(userPath)
    }

    private fun setupUI() {
        // Bouton flottant pour recentrer sur l'utilisateur
        findViewById<FloatingActionButton>(R.id.fab_center).setOnClickListener {
            centerOnUser()
        }
    }

    private fun checkPermissions() {
        val permissions = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (permissions.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }) {
            initLocationTracking()
        } else {
            requestPermissionLauncher.launch(permissions)
        }
    }

    private fun initLocationTracking() {
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager

        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            showGpsDisabledDialog()
        }

        try {
            // Écoute les changements de position toutes les 2 secondes ou 2 mètres
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 2f, locationListener)
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000L, 2f, locationListener)
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val point = GeoPoint(location.latitude, location.longitude)
            
            updateUserMarker(point)
            updateUserPath(point)
            
            // Animation fluide vers la nouvelle position
            map.controller.animateTo(point)
        }

        override fun onProviderDisabled(provider: String) {
            if (provider == LocationManager.GPS_PROVIDER) showGpsDisabledDialog()
        }
        
        override fun onProviderEnabled(provider: String) {}
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    private fun updateUserMarker(point: GeoPoint) {
        if (userMarker == null) {
            userMarker = Marker(map).apply {
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "Ma Position"
                // Icône système par défaut pour le marker
                icon = ContextCompat.getDrawable(this@MainActivity, android.R.drawable.ic_menu_mylocation)
            }
            map.overlays.add(userMarker)
        }
        userMarker?.position = point
        map.invalidate()
    }

    private fun updateUserPath(point: GeoPoint) {
        userPath.addPoint(point)
        map.invalidate()
    }

    private fun centerOnUser() {
        userMarker?.let {
            map.controller.animateTo(it.position)
            map.controller.setZoom(18.0)
        } ?: Toast.makeText(this, "Localisation en cours...", Toast.LENGTH_SHORT).show()
    }

    private fun showGpsDisabledDialog() {
        AlertDialog.Builder(this)
            .setTitle("GPS désactivé")
            .setMessage("Ton GPS est éteint. Veux-tu l'activer pour que la carte fonctionne ?")
            .setCancelable(false)
            .setPositiveButton("Paramètres") { _, _ ->
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
            .setNegativeButton("Plus tard", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        map.onResume()
    }

    override fun onPause() {
        super.onPause()
        map.onPause()
    }
}
