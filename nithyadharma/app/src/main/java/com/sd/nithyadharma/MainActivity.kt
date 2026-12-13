package com.sd.nithyadharma

import android.Manifest
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.firebase.messaging.FirebaseMessaging
import com.sd.nithyadharma.model.MainViewModel
import com.sd.nithyadharma.screen.FloatingNavMenu
import com.sd.nithyadharma.screen.MainScreen
import com.sd.nithyadharma.screen.NavMenuProvider
import com.sd.nithyadharma.screen.TempleMapScreen
import com.sd.nithyadharma.ui.theme.NithyaDharmaTheme
import com.sd.nithyadharma.util.AlarmSlotNotificationHelpers.addRasiPalanCard
import com.sd.nithyadharma.util.FirebaseAppAnalytics
import com.sd.nithyadharma.util.LocalAppLanguage
import com.sd.nithyadharma.util.MorningBriefingHelper
import com.sd.nithyadharma.util.ObservanceRepository
import com.sd.nithyadharma.util.PreferencesManager
import com.sd.nithyadharma.util.SlotManager
import com.sd.nithyadharma.util.TTSManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    companion object {
        private const val TAG = "MainActivity"
    }

    private lateinit var appUpdateManager: AppUpdateManager
    private var updateReadyDialog: AlertDialog? = null

    private val updateLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult()
        ) { result ->
            if (result.resultCode != RESULT_OK) {
                Log.d("AppUpdate", "User cancelled or update flow failed: resultCode=${result.resultCode}")
            }
        }

    private val installStateUpdatedListener =
        InstallStateUpdatedListener { state ->
            if (state.installStatus() == InstallStatus.DOWNLOADED) {
                showUpdateReadyDialog()
            }
        }

    private val ndApp: NithyaDharmaApp
        get() = (application as? NithyaDharmaApp) ?: NithyaDharmaApp.instance

    private val preferencesManager: PreferencesManager
        get() = ndApp.preferencesManager

    private val observanceRepository: ObservanceRepository
        get() = ndApp.observanceRepository

    private val mainViewModel: MainViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return MainViewModel(preferencesManager, observanceRepository) as T
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        appUpdateManager = AppUpdateManagerFactory.create(applicationContext)
        appUpdateManager.registerListener(installStateUpdatedListener)

        try {
            FirebaseMessaging.getInstance().subscribeToTopic("updates")
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Log.d("FCM", "Subscribed to updates topic successfully")
                    } else {
                        Log.e("FCM", "Topic subscription failed", task.exception)
                    }
                }
        } catch (e: Exception) {
            Log.e("FCM", "Error initiating topic subscription", e)
        }

        setContent {
            val lifecycleOwner = LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {

                        // Refresh Daily Calendar if the local date has changed
                        mainViewModel.onAppResumed()

                        try {
                            mainViewModel.purgeExpiredCards()
                        } catch (e: Exception) {
                            Log.e(TAG, "Error purging expired cards on resume", e)
                        }
                        try {
                            SlotManager.refreshSlot()
                        } catch (e: Exception) {
                            Log.e(TAG, "Error refreshing slot on resume", e)
                        }
                        checkDownloadedFlexibleUpdate()
                    }
                }

                lifecycleOwner.lifecycle.addObserver(observer)

                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            val requestPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { isGranted: Boolean ->
                if (isGranted) {
                    Log.d("Permission", "POST_NOTIFICATIONS permission granted.")
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        "Notifications disabled. Please enable in settings.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (ContextCompat.checkSelfPermission(
                            applicationContext,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            var activeCardColor by remember { mutableStateOf(Color.Unspecified) }
            val currentLang by mainViewModel.currentLang.collectAsStateWithLifecycle()
            val navController = rememberNavController()
            val coroutineScope = rememberCoroutineScope()

            CompositionLocalProvider(LocalAppLanguage provides currentLang) {
                NithyaDharmaTheme {
                    fun navigateToRoute(route: String) {
                        if (route == "main") {
                            navController.popBackStack("main", inclusive = false)
                        } else {
                            navController.navigate(route) {
                                popUpTo("main") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }

                    val addRasiPalanAction: () -> Unit = {
                        coroutineScope.launch {
                            addRasiPalanCard(applicationContext, preferencesManager)
                        }
                    }

                    val readMorningBriefingAction: () -> Unit = {
                        coroutineScope.launch {
                            val customerInfo = preferencesManager.getCustomerInfo().first()
                            MorningBriefingHelper.toggle(
                                calendar = mainViewModel.dailyCalendar.value,
                                lang = currentLang,
                                referenceDate = mainViewModel.dailyCalendar.value?.calcDttm?.toLocalDate() ?: LocalDate.now(),
                                userName = customerInfo.name.orEmpty(),
                                userRasi = customerInfo.rasi,
                                isSpeaking = { TTSManager.isSpeaking() },
                                stopSpeaking = { TTSManager.stop() },
                                speakText = { text, language -> TTSManager.speak(text,language) }
                            )
                        }
                    }

                    val navMenuConfiguration = remember(currentLang) {
                        NavMenuProvider.createConfiguration(currentLang, addRasiPalanAction, readMorningBriefingAction)
                    }

                    val handleNavMenuItemClick = remember(currentLang, navController) {
                        NavMenuProvider.createClickHandler(
                            context = this@MainActivity,
                            onNavigate = { route -> navigateToRoute(route) },
                            onPushCard = { card -> mainViewModel.saveAndAddCard(card) }
                        )
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = "main",
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable("main") {
                                MainScreen(
                                    mainViewModel = mainViewModel,
                                    onSaveUserSetup = { newName, rasi, language ->
                                        mainViewModel.updateCustomerNameRasiLanguage(newName, rasi, language)
                                    },
                                    onDismissCard = { cardId -> mainViewModel.dismissAndRemoveCard(cardId) },
                                    onTogglePinCard = { cardId -> mainViewModel.togglePinCard(cardId) },
                                    onSlotColorChanged = { primaryColor -> activeCardColor = primaryColor },
                                    onTempleItemClick = { navController.navigate("templeLocator") },
                                    navMenuConfiguration = navMenuConfiguration,
                                    onQuickActionClick = handleNavMenuItemClick,
                                    onReadMorningBriefing = readMorningBriefingAction
                                )
                            }
                            composable("templeLocator") {
                                TempleMapScreen(
                                    onBackClick = { navController.popBackStack() }
                                )
                            }
                        }

                        FloatingNavMenu(
                            menuConfiguration = navMenuConfiguration,
                            onMenuItemClick = handleNavMenuItemClick,
                            cardColor = if (activeCardColor != Color.Unspecified) activeCardColor else Color.Black,
                            onLanguageSelected = { newLang ->
                                mainViewModel.setLanguage(newLang)
                            }
                        )
                    }
                }
            }
        }

        checkForAppUpdate()
    }

    private fun showUpdateReadyDialog() {
        if (isFinishing || isDestroyed) return
        if (updateReadyDialog?.isShowing == true) return

        updateReadyDialog = AlertDialog.Builder(this)
            .setTitle("Update ready")
            .setMessage("A new version of Nithya Dharma has been downloaded. Restart the app to install it.")
            .setPositiveButton("Restart") { _, _ ->
                if (!isFinishing && !isDestroyed && ::appUpdateManager.isInitialized) {
                    appUpdateManager.completeUpdate()
                }
            }
            .setNegativeButton("Later", null)
            .setCancelable(false)
            .create()
            .also { it.show() }
    }

    private fun checkDownloadedFlexibleUpdate() {
        if (!::appUpdateManager.isInitialized) return
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { appUpdateInfo ->
                if (appUpdateInfo.installStatus() == InstallStatus.DOWNLOADED) {
                    showUpdateReadyDialog()
                }
            }
            .addOnFailureListener { exception ->
                Log.e("AppUpdate", "Failed checking downloaded update status", exception)
            }
    }

    private fun checkForAppUpdate() {
        if (!::appUpdateManager.isInitialized) return
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { appUpdateInfo ->
                if (
                    appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                    appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) &&
                    !isFinishing &&
                    !isDestroyed
                ) {
                    val loggingKey = "updated app when android showed update dialog"
                    FirebaseAppAnalytics.logCardLiked(
                        "mainactivity",
                        loggingKey
                    )
                    appUpdateManager.startUpdateFlowForResult(
                        appUpdateInfo,
                        updateLauncher,
                        AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
                    )
                }
            }
            .addOnFailureListener { exception ->
                Log.e("AppUpdate", "Unable to check for updates", exception)
            }
    }

    override fun onDestroy() {
        updateReadyDialog?.dismiss()
        updateReadyDialog = null
        if (::appUpdateManager.isInitialized) {
            appUpdateManager.unregisterListener(installStateUpdatedListener)
        }
        super.onDestroy()
    }
}
