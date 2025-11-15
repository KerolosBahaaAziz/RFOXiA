@file:Suppress("DEPRECATION")

package com.example.multinav

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.example.multinav.ui.theme.MultiNavTheme
import android.Manifest
import android.os.Build
import android.util.Log
import android.content.pm.PackageManager
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import com.example.multinav.bluetooth.BluetoothViewModel
import com.example.multinav.bluetooth.BluetoothViewModelFactory
import com.example.multinav.chat.ChatViewModel
import com.example.multinav.chat.ChatViewModelFactory
import com.example.multinav.model.AudioRecorder
import com.example.multinav.model.bluetooth_service.BluetoothService
import com.example.multinav.model.paypal.PayPalPaymentManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.here.sdk.core.engine.AuthenticationMode
import com.here.sdk.core.engine.SDKNativeEngine
import com.here.sdk.core.engine.SDKOptions
import com.here.sdk.core.errors.InstantiationErrorException
import com.here.sdk.mapview.MapView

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

    private var permissionsRequested by mutableStateOf(false)

    // Permission launcher
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            Log.i("TAG", "All permissions granted")
            // Permissions granted - user can now scan
        } else {
            Log.w("TAG", "Some permissions were denied")
            // Show a message to user that Bluetooth won't work without permissions
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        handlePayPalReturn(intent)

        val auth = FirebaseAuth.getInstance()
        val database = FirebaseDatabase.getInstance()

        initializeHereSDK()

        val startDestination = Screen.Splash.route

        setContent {
            MultiNavTheme {
                Navigation(
                    bluetoothViewModel = bluetoothViewModel,
                    database = database,
                    auth = auth,
                    startDestination = startDestination,
                    onSplashComplete = {
                        // Request permissions after splash (only once)
                        if (!permissionsRequested) {
                            permissionsRequested = true
                            checkAndRequestPermissions()
                        }
                    }
                )
            }
        }
    }

    private fun checkAndRequestPermissions() {
        val permissions = getRequiredPermissions()

        // Check if all permissions are already granted
        val allGranted = permissions.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }

        if (allGranted) {
            Log.i("TAG", "All permissions already granted")
        } else {
            // Request permissions
            Log.i("TAG", "Requesting permissions")
            permissionLauncher.launch(permissions.toTypedArray())
        }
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
            Log.i("MainActivity", "HERE SDK initialized successfully with English language")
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
            setIntent(it)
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