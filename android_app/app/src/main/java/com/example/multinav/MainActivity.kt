@file:Suppress("DEPRECATION")

package com.example.multinav

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.multinav.bluetooth.BluetoothViewModel
import com.example.multinav.bluetooth.BluetoothViewModelFactory
import com.example.multinav.chat.ChatViewModel
import com.example.multinav.chat.ChatViewModelFactory
import com.example.multinav.model.AudioRecorder
import com.example.multinav.model.bluetooth_service.BluetoothService
import com.example.multinav.model.paypal.PayPalPaymentManager
import com.example.multinav.ui.theme.MultiNavTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.here.sdk.core.engine.AuthenticationMode
import com.here.sdk.core.engine.SDKNativeEngine
import com.here.sdk.core.engine.SDKOptions
import com.here.sdk.core.errors.InstantiationErrorException
import com.here.sdk.mapview.MapView
import android.Manifest

class MainActivity : ComponentActivity() {
    private val bluetoothService by lazy { BluetoothService(this) }

    private val bluetoothViewModel by viewModels<BluetoothViewModel> {
        BluetoothViewModelFactory(bluetoothService)
    }

    private val audioRecorder by lazy { AudioRecorder(this) }

    private val chatViewModel by viewModels<ChatViewModel> {
        ChatViewModelFactory(
            deviceAddress = null.toString(),
            bluetoothService = bluetoothService,
            audioRecorder = audioRecorder
        )
    }

    private var showSettingsDialog by mutableStateOf(false)

    private val prefs by lazy {
        getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
    }

    // Permission launcher
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }

        prefs.edit().putBoolean("permissions_requested", true).apply()

        if (allGranted) {
            Log.i("Permissions", "✅ All permissions granted")
            prefs.edit().putBoolean("all_permissions_granted", true).apply()
        } else {
            Log.w("Permissions", "⚠️ Some permissions were denied")
            prefs.edit().putBoolean("all_permissions_granted", false).apply()

            val shouldShowRationale = permissions.keys.any { permission ->
                shouldShowRequestPermissionRationale(permission)
            }

            if (!shouldShowRationale) {
                showSettingsDialog = true
            }
        }
    }

    // Settings launcher
    private val settingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        checkAndRequestPermissions()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ✅ REQUEST PERMISSIONS IMMEDIATELY - BEFORE ANYTHING ELSE
        checkAndRequestPermissionsImmediately()

        handlePayPalReturn(intent)

        val auth = FirebaseAuth.getInstance()
        val database = FirebaseDatabase.getInstance()

        initializeHereSDK()

        val startDestination = Screen.Splash.route

        setContent {
            MultiNavTheme {
                if (showSettingsDialog) {
                    PermissionSettingsDialog(
                        onDismiss = { showSettingsDialog = false },
                        onOpenSettings = {
                            showSettingsDialog = false
                            openAppSettings()
                        }
                    )
                }

                Navigation(
                    bluetoothViewModel = bluetoothViewModel,
                    database = database,
                    auth = auth,
                    startDestination = startDestination,
                    onSplashComplete = {
                        // Splash complete - permissions already requested
                        Log.i("Splash", "Splash complete")
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()

        // Check if permissions were revoked
        val currentlyGranted = areAllPermissionsGranted()
        val previouslyGranted = prefs.getBoolean("all_permissions_granted", false)

        if (previouslyGranted && !currentlyGranted) {
            Log.w("Permissions", "⚠️ Permissions were revoked")
            checkAndRequestPermissions()
        }
    }

    //  Check if intro has been shown
    fun hasSeenIntro(): Boolean {
        return prefs.getBoolean("intro_seen", false)
    }

    //  Mark intro as seen
    fun markIntroAsSeen() {
        prefs.edit().putBoolean("intro_seen", true).apply()
        Log.i("Intro", "Intro marked as seen")
    }

    /**
     * Request permissions IMMEDIATELY on app start
     * This runs in onCreate() before UI is shown
     */
    private fun checkAndRequestPermissionsImmediately() {
        val permissions = getRequiredPermissions()
        val allGranted = areAllPermissionsGranted()

        val firstTimeRequest = !prefs.getBoolean("permissions_requested", false)

        when {
            allGranted -> {
                Log.i("Permissions", "✅ All permissions already granted")
                prefs.edit().putBoolean("all_permissions_granted", true).apply()
                prefs.edit().putBoolean("permissions_requested", true).apply()
            }
            firstTimeRequest -> {
                Log.i("Permissions", "📱 IMMEDIATE REQUEST - First time")
                // Request permissions immediately
                permissionLauncher.launch(permissions.toTypedArray())
            }
            else -> {
                Log.i("Permissions", "🔄 IMMEDIATE REQUEST - Re-request")
                val shouldShowRationale = permissions.any { permission ->
                    shouldShowRequestPermissionRationale(permission)
                }

                if (shouldShowRationale) {
                    permissionLauncher.launch(permissions.toTypedArray())
                } else {
                    Log.w("Permissions", "⚙️ User denied permanently - will show dialog")
                    // Will show dialog in UI
                    showSettingsDialog = true
                }
            }
        }
    }

    private fun checkAndRequestPermissions() {
        val permissions = getRequiredPermissions()
        val allGranted = areAllPermissionsGranted()

        when {
            allGranted -> {
                Log.i("Permissions", "✅ All permissions already granted")
                prefs.edit().putBoolean("all_permissions_granted", true).apply()
            }
            else -> {
                val shouldShowRationale = permissions.any { permission ->
                    shouldShowRequestPermissionRationale(permission)
                }

                if (shouldShowRationale) {
                    Log.i("Permissions", "🔄 Re-requesting permissions")
                    permissionLauncher.launch(permissions.toTypedArray())
                } else {
                    Log.w("Permissions", "⚙️ Need to open settings")
                    showSettingsDialog = true
                }
            }
        }
    }

    private fun areAllPermissionsGranted(): Boolean {
        return getRequiredPermissions().all { permission ->
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.fromParts("package", packageName, null)
        }
        settingsLauncher.launch(intent)
    }

    fun isLocationEnabled(): Boolean {
        val locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return LocationManagerCompat.isLocationEnabled(locationManager)
    }

    fun openLocationSettings() {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        startActivity(intent)
    }

    @Composable
    private fun PermissionSettingsDialog(
        onDismiss: () -> Unit,
        onOpenSettings: () -> Unit
    ) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Permissions Required") },
            text = {
                Text(
                    "This app needs permissions to function:\n\n" +
                            "• Location - For Bluetooth scanning\n" +
                            "• Bluetooth - To connect to devices\n" +
                            "• Microphone - For voice messages\n\n" +
                            "Please enable them in Settings:\n" +
                            "Settings → Apps → MultiNav → Permissions"
                )
            },
            confirmButton = {
                TextButton(onClick = onOpenSettings) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Later")
                }
            }
        )
    }

    private fun getRequiredPermissions(): List<String> {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions.addAll(
                listOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_ADVERTISE
                )
            )
        } else {
            permissions.addAll(
                listOf(
                    Manifest.permission.BLUETOOTH,
                    Manifest.permission.BLUETOOTH_ADMIN
                )
            )
        }

        permissions.add(Manifest.permission.RECORD_AUDIO)

        return permissions
    }

    private fun initializeHereSDK() {
        val accessKeyId = getString(R.string.here_access_key_id)
        val accessKeySecret = getString(R.string.here_access_key_secret)
        val authenticationMode = AuthenticationMode.withKeySecret(accessKeyId, accessKeySecret)
        val sdkOptions = SDKOptions(authenticationMode).apply {
            cachePath = "${filesDir}/here_sdk_cache"
        }

        try {
            val sdkEngine = SDKNativeEngine.makeSharedInstance(this, sdkOptions)
            MapView.setPrimaryLanguage(com.here.sdk.core.LanguageCode.EN_US)
            MapView.setSecondaryLanguage(null)
            Log.i("MainActivity", "HERE SDK initialized successfully")
        } catch (e: InstantiationErrorException) {
            Log.e("MainActivity", "Failed to initialize HERE SDK: ${e.message}")
            throw RuntimeException("HERE SDK initialization failed", e)
        }
    }

    override fun attachBaseContext(newBase: android.content.Context) {
        val locale = java.util.Locale.ENGLISH
        java.util.Locale.setDefault(locale)
        val config = android.content.res.Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        val context = newBase.createConfigurationContext(config)
        super.attachBaseContext(context)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent?.let {
            handlePayPalReturn(it)
            setIntent(intent)
        }
    }

    private fun handlePayPalReturn(intent: Intent) {
        val data = intent.data
        Log.d("PayPal", "Received intent with data: $data")

        if (data != null && data.scheme == "com.example.multinav" && data.host == "paypal") {
            when (data.path) {
                "/success" -> {
                    val token = data.getQueryParameter("token")
                    val payerId = data.getQueryParameter("PayerID")
                    Log.d("PayPal", "Payment success - Token: $token, PayerID: $payerId")
                    PayPalPaymentManager.onPaymentSuccess(token, payerId)
                }
                "/cancel" -> {
                    Log.d("PayPal", "Payment cancelled")
                    PayPalPaymentManager.onPaymentCancelled()
                }
            }
            intent.data = null
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        bluetoothService.disconnect()
        SDKNativeEngine.getSharedInstance()?.dispose()
    }
}