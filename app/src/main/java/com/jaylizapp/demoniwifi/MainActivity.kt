package com.jaylizapp.demoniwifi

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jaylizapp.demoniwifi.ui.theme.*
import com.jaylizapp.demoniwifi.ui.menu.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke

class MainActivity : ComponentActivity() {
    private lateinit var wifiHelper: WifiHelper
    private var networksState = mutableStateOf(emptyList<WifiNetwork>())

    private val wifiScanReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val success = intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false)
            if (success) {
                networksState.value = wifiHelper.getScanResults()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wifiHelper = WifiHelper(this)

        enableEdgeToEdge()
        setContent {
            DemonicWifiApp(wifiHelper, networksState)
        }
    }

    override fun onStart() {
        super.onStart()
        val intentFilter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        registerReceiver(wifiScanReceiver, intentFilter)
    }

    override fun onStop() {
        super.onStop()
        try {
            unregisterReceiver(wifiScanReceiver)
        } catch (e: Exception) {
            // Already unregistered
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DemonicWifiApp(wifiHelper: WifiHelper, networksState: MutableState<List<WifiNetwork>>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val networks by networksState
    
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val pagerState = rememberPagerState(pageCount = { 2 })
    val attackLogs = remember { mutableStateListOf<String>() }

    fun addLog(message: String) {
        val timestamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
        attackLogs.add("[$timestamp] $message")
    }
    
    var isDarkTheme by rememberSaveable { mutableStateOf(true) }
    var isEnglish by rememberSaveable { mutableStateOf(false) }

    // Dialog states
    var selectedNetworkForDetails by remember { mutableStateOf<WifiNetwork?>(null) }
    var showChannelAnalyzer by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }

    val menuItems = remember(isDarkTheme, isEnglish) {
        listOf(
            MenuOptionItem(
                id = "scan",
                title = if (isEnglish) "Scan Dimension" else "Escanear Dimensión",
                iconVector = Icons.Default.Refresh
            ) {
                wifiHelper.startScan()
                Toast.makeText(context, if (isEnglish) "Scanning Dimension..." else "Rastreando Dimensión...", Toast.LENGTH_SHORT).show()
            },
            MenuOptionItem(
                id = "attack",
                title = if (isEnglish) "Sequential Attack" else "Ataque Secuencial",
                iconVector = Icons.Default.Warning
            ) {
                // Handled in mapping
            },
            MenuOptionItem(
                id = "analyzer",
                title = if (isEnglish) "Channel Analyzer" else "Analizador de Canales",
                iconVector = Icons.Default.NetworkWifi
            ) {
                showChannelAnalyzer = true
            },
            MenuOptionItem(
                id = "export",
                title = if (isEnglish) "Export Grimoire" else "Exportar Grimorio",
                iconVector = Icons.Default.Share
            ) {
                val report = buildString {
                    append("😈 DEMONIWIFI - GRIMOIRE REPORT 📡\n")
                    append("==================================\n")
                    networks.forEach { net ->
                        append("SSID: ${net.ssid} | BSSID: ${net.bssid} | RSSI: ${net.signalLevel}dBm | Ch: ${net.channel} | Sec: ${net.capabilities}\n")
                    }
                }
                clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(report))
                Toast.makeText(context, if (isEnglish) "Grimoire copied to clipboard!" else "¡Grimorio copiado al portapapeles!", Toast.LENGTH_SHORT).show()
            },
            MenuOptionItem(
                id = "mode",
                title = if (isDarkTheme) (if (isEnglish) "Soul Mode" else "Modo Alma") else (if (isEnglish) "Abyss Mode" else "Modo Abismo"),
                iconVector = if (isDarkTheme) Icons.Default.WbSunny else Icons.Default.NightsStay
            ) {
                isDarkTheme = !isDarkTheme
            },
            MenuOptionItem(
                id = "language",
                title = if (isEnglish) "Language: English" else "Idioma: Español",
                iconVector = Icons.Default.Language
            ) {
                isEnglish = !isEnglish
            },
            MenuOptionItem(
                id = "help",
                title = if (isEnglish) "Help & Ritual" else "Ayuda del Ritual",
                iconVector = Icons.AutoMirrored.Filled.Help
            ) {
                showHelpDialog = true
            }
        )
    }

    DemoniWifiTheme(darkTheme = isDarkTheme) {
        var selectedSsids by remember { mutableStateOf(setOf<String>()) }
        var passwordInput by remember { mutableStateOf("") }
        var isConnecting by remember { mutableStateOf(false) }

        var hasPermission by remember {
            mutableStateOf(
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            )
        }

        val launcher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            hasPermission = isGranted
        }

        LaunchedEffect(hasPermission) {
            if (hasPermission) {
                networksState.value = wifiHelper.getScanResults()
            } else {
                launcher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }

        fun executeSequentialAttack() {
            if (selectedSsids.isNotEmpty() && !isConnecting) {
                isConnecting = true
                scope.launch {
                    pagerState.animateScrollToPage(1) // Deslizar automáticamente a la pantalla de logs
                    addLog("🔥 INICIANDO RITUAL DE ATAQUE SECUENCIAL (${selectedSsids.size} objetivos)")
                    for (ssid in selectedSsids) {
                        addLog("🎯 Objetivo actual: $ssid")
                        Toast.makeText(context, if (isEnglish) "Attacking $ssid..." else "Atacando $ssid...", Toast.LENGTH_SHORT).show()
                        
                        val finalPass = if (passwordInput.isNotEmpty()) {
                            addLog("🔑 Usando Clave del Abismo ingresada manualmente.")
                            passwordInput
                        } else {
                            wifiHelper.getWifiPasswordRoot(ssid) { log -> addLog(log) }
                        }

                        wifiHelper.connectToWifi(ssid, finalPass, context) { log -> addLog(log) }
                        delay(8000)
                    }
                    isConnecting = false
                    addLog("🏁 ATAQUE SECUENCIAL COMPLETADO")
                    Toast.makeText(context, if (isEnglish) "Ritual Complete" else "Ritual Finalizado", Toast.LENGTH_LONG).show()
                }
            } else if (selectedSsids.isEmpty()) {
                Toast.makeText(context, if (isEnglish) "Select targets first" else "Selecciona redes objetivo primero", Toast.LENGTH_SHORT).show()
            }
        }

        JaylizSlideMenuLayout(
            isDarkMode = isDarkTheme,
            versionText = "DemoniWifi v1.0.666",
            items = menuItems.map { item ->
                if (item.id == "attack") {
                    item.copy(onClick = { executeSequentialAttack() })
                } else {
                    item
                }
            },
            creatorSignature = "BY JAYLIZ & DEMONI-TEAM",
            drawerState = drawerState
        ) { openMenu ->
            Scaffold(
                modifier = Modifier.fillMaxSize().imePadding(),
                topBar = {
                    Column {
                        CenterAlignedTopAppBar(
                            modifier = Modifier.height(95.dp),
                            title = {
                                StyledTitle(fontSize = 28, showDevil = false, showAntenna = true)
                            },
                            navigationIcon = {
                                IconButton(onClick = openMenu) {
                                    Icon(Icons.Default.Menu, contentDescription = "Menu", tint = DemonicRed)
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = if (isDarkTheme) Color.Black.copy(alpha = 0.5f) else ShinySilver,
                                titleContentColor = Color.Unspecified
                            )
                        )

                        // Pager Tab Row sin tintado amarillo molesto al seleccionar
                        TabRow(
                            selectedTabIndex = pagerState.currentPage,
                            containerColor = if (isDarkTheme) Color(0xFF141417) else ShinySilver,
                            contentColor = DemonicRed,
                            divider = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(DemonicRed.copy(alpha = 0.6f))
                                )
                            }
                        ) {
                            val activeTabColor = DemonicRed
                            val inactiveTabColor = if (isDarkTheme) SoulWhite else AbyssBlack

                            Tab(
                                selected = pagerState.currentPage == 0,
                                onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                                selectedContentColor = DemonicRed,
                                unselectedContentColor = inactiveTabColor,
                                text = { 
                                    DemoniText(
                                        text = if (isEnglish) "📡 Dimension" else "📡 Dimensión Wi-Fi", 
                                        color = if (pagerState.currentPage == 0) activeTabColor else inactiveTabColor, 
                                        hasShadow = true, 
                                        fontSize = 13.sp 
                                    ) 
                                }
                            )
                            Tab(
                                selected = pagerState.currentPage == 1,
                                onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                                selectedContentColor = DemonicRed,
                                unselectedContentColor = inactiveTabColor,
                                text = { 
                                    DemoniText(
                                        text = if (isEnglish) "📜 Logs (${attackLogs.size})" else "📜 Bitácora Logs (${attackLogs.size})", 
                                        color = if (pagerState.currentPage == 1) activeTabColor else inactiveTabColor, 
                                        hasShadow = true, 
                                        fontSize = 13.sp 
                                    ) 
                                }
                            )
                        }
                    }
                },
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    val bottomShape = RoundedCornerShape(20.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .shadow(elevation = 12.dp, shape = bottomShape, ambientColor = Color.Black, spotColor = Color.Black)
                            .clip(bottomShape)
                            .background(if (isDarkTheme) Color(0xFF141417) else Color.White)
                            .border(1.5.dp, DemonicRed, shape = bottomShape)
                            .padding(14.dp)
                            .navigationBarsPadding()
                    ) {
                        DemoniText(
                            text = if (selectedSsids.isNotEmpty()) 
                                (if (isEnglish) "SELECTED: ${selectedSsids.size}" else "SELECCIONADAS: ${selectedSsids.size}") 
                            else 
                                (if (isEnglish) "SELECT TARGET NETWORKS" else "SELECCIONA LAS REDES OBJETIVO"),
                            color = PentagramGold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            hasShadow = true,
                            isLightMode = !isDarkTheme
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text(if (isEnglish) "ABYSS KEY (GENERAL)" else "CLAVE DEL ABISMO", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), fontSize = 13.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedBorderColor = DemonicRed,
                                unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                focusedLabelColor = DemonicRed,
                                cursorColor = DemonicRed
                            ),
                            singleLine = true,
                            enabled = !isConnecting
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        DemoniButton(
                            text = if(isConnecting) 
                                (if(isEnglish) "PROCESSING SOULS..." else "PROCESANDO...") 
                            else 
                                (if(isEnglish) "INVOKE SEQUENTIAL ATTACK" else "ATAQUE SECUENCIAL"),
                            onClick = { executeSequentialAttack() },
                            isDarkMode = isDarkTheme,
                            enabled = !isConnecting
                        )
                    }
                }
            ) { innerPadding ->
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize()
                ) { page ->
                    if (page == 0) {
                        // SCREEN 1: DIMENSIÓN WIFI (LISTA Y ESCANEO)
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .padding(top = 4.dp, bottom = 8.dp)
                                .fillMaxSize()
                        ) {
                            DemoniButton(
                                text = if (isEnglish) "REFRESH WIFI DIMENSION" else "REFRESCAR DIMENSIÓN WIFI",
                                onClick = { if (hasPermission) wifiHelper.startScan() },
                                isDarkMode = isDarkTheme
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            val headerShape = RoundedCornerShape(16.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(elevation = 6.dp, shape = headerShape, ambientColor = Color.Black, spotColor = Color.Black)
                                    .clip(headerShape)
                                    .background(Color(0xFF1E1E24))
                                    .border(1.2.dp, DemonicRed, shape = headerShape)
                                    .padding(vertical = 10.dp, horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DemoniText("SEL.", Modifier.weight(0.7f), color = PentagramGold, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, hasShadow = true, isLightMode = false)
                                DemoniText("SSID", Modifier.weight(3f), color = PentagramGold, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Start, hasShadow = true, isLightMode = false)
                                DemoniText("RSSI", Modifier.weight(0.8f), color = PentagramGold, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, hasShadow = true, isLightMode = false)
                                DemoniText(if (isEnglish) "SEC." else "SEGUR.", Modifier.weight(1.2f), color = PentagramGold, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, hasShadow = true, isLightMode = false)
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            val listContainerShape = RoundedCornerShape(16.dp)
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .shadow(elevation = 6.dp, shape = listContainerShape, ambientColor = Color.Black, spotColor = Color.Black)
                                    .clip(listContainerShape)
                                    .border(1.2.dp, DemonicRed, shape = listContainerShape),
                                color = if (isDarkTheme) Color(0xFF0F0F12) else Color.White
                            ) {
                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    items(networks) { network ->
                                        WifiRow(
                                            network = network,
                                            isSelected = selectedSsids.contains(network.ssid),
                                            onSelect = {
                                                selectedSsids = if (selectedSsids.contains(network.ssid)) selectedSsids - network.ssid else selectedSsids + network.ssid
                                            },
                                            onDetailClick = {
                                                selectedNetworkForDetails = network
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // SCREEN 2: BITÁCORA DE ATAQUE Y LOGS EN TIEMPO REAL
                        AttackLogsScreen(
                            logs = attackLogs,
                            isDarkTheme = isDarkTheme,
                            isEnglish = isEnglish,
                            onClearLogs = { attackLogs.clear() },
                            onCopyLogs = {
                                val fullLog = attackLogs.joinToString("\n")
                                clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(fullLog))
                                Toast.makeText(context, if (isEnglish) "Logs copied!" else "¡Logs copiados!", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }

        // --- NETWORK DETAILS & PING TEST DIALOG ---
        selectedNetworkForDetails?.let { net ->
            NetworkDetailDialog(
                network = net,
                isEnglish = isEnglish,
                wifiHelper = wifiHelper,
                onDismiss = { selectedNetworkForDetails = null }
            )
        }

        // --- CHANNEL ANALYZER DIALOG ---
        if (showChannelAnalyzer) {
            ChannelAnalyzerDialog(
                networks = networks,
                isEnglish = isEnglish,
                onDismiss = { showChannelAnalyzer = false }
            )
        }

        // --- HELP DIALOG ---
        if (showHelpDialog) {
            HelpDialog(
                isEnglish = isEnglish,
                onDismiss = { showHelpDialog = false }
            )
        }
    }
}

@Composable
fun AttackLogsScreen(
    logs: List<String>,
    isDarkTheme: Boolean,
    isEnglish: Boolean,
    onClearLogs: () -> Unit,
    onCopyLogs: () -> Unit
) {
    val listState = rememberLazyListState()

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DemoniText(
                text = if (isEnglish) "📜 LIVE ATTACK LOGS" else "📜 BITÁCORA DE ATAQUE",
                color = PentagramGold,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                hasShadow = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val circleShape = CircleShape
                Surface(
                    onClick = onCopyLogs,
                    modifier = Modifier.size(36.dp),
                    shape = circleShape,
                    color = if (isDarkTheme) Color(0xFF16161A) else Color.White,
                    border = BorderStroke(1.dp, DemonicRed)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Share, contentDescription = "Copy Logs", tint = DemonicRed, modifier = Modifier.size(18.dp))
                    }
                }

                Surface(
                    onClick = onClearLogs,
                    modifier = Modifier.size(36.dp),
                    shape = circleShape,
                    color = if (isDarkTheme) Color(0xFF16161A) else Color.White,
                    border = BorderStroke(1.dp, DemonicRed)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Delete, contentDescription = "Clear Logs", tint = DemonicRed, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val logShape = RoundedCornerShape(14.dp)
        val consoleBg = if (isDarkTheme) Color(0xFF09090C) else Color(0xFF1E1E24)

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .shadow(elevation = 8.dp, shape = logShape)
                .clip(logShape)
                .border(1.2.dp, DemonicRed, shape = logShape),
            color = consoleBg
        ) {
            if (logs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isEnglish) 
                            "Waiting for attack sequence...\nSelect target networks and press INVOKE SEQUENTIAL ATTACK." 
                        else 
                            "Esperando secuencia de ataque...\nSelecciona redes objetivo y presiona ATAQUE SECUENCIAL.",
                        color = Color.Gray,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                    items(logs) { logEntry ->
                        val logColor = when {
                            logEntry.contains("✅") || logEntry.contains("🔑") -> Color.Green
                            logEntry.contains("❌") || logEntry.contains("🔥") -> HellRed
                            logEntry.contains("⚠️") -> PentagramGold
                            else -> Color(0xFFD1D5D8)
                        }

                        Text(
                            text = logEntry,
                            color = logColor,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DemoniText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: androidx.compose.ui.unit.TextUnit = 13.sp,
    fontWeight: FontWeight = FontWeight.Normal,
    textAlign: TextAlign = TextAlign.Start,
    hasShadow: Boolean = false,
    isLightMode: Boolean = false
) {
    val effectiveColor = if (isLightMode && (color == PentagramGold || color == BrimstoneYellow)) {
        Color(0xFF996500)
    } else {
        color
    }

    val shadow = if (hasShadow) {
        Shadow(
            color = if (isLightMode) Color.Black.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.8f),
            offset = Offset(2f, 2f),
            blurRadius = 4f
        )
    } else null

    Text(
        text = text,
        modifier = modifier,
        color = effectiveColor,
        fontSize = fontSize,
        fontWeight = FontWeight.Bold.coerceAtLeast(fontWeight),
        textAlign = textAlign,
        style = if (shadow != null) TextStyle(color = effectiveColor, fontSize = fontSize, fontWeight = fontWeight, shadow = shadow) else LocalTextStyle.current.copy(color = effectiveColor, fontSize = fontSize, fontWeight = fontWeight)
    )
}

@Composable
fun NetworkDetailDialog(network: WifiNetwork, isEnglish: Boolean, wifiHelper: WifiHelper, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pingOutput by remember { mutableStateOf<String?>(null) }
    var isPingLoading by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(16.dp),
        title = {
            DemoniText(
                text = "😈 ${network.ssid}",
                color = DemonicRed,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                hasShadow = true
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                DetailItem(if (isEnglish) "BSSID:" else "BSSID:", network.bssid)
                DetailItem(if (isEnglish) "Signal (RSSI):" else "Señal (RSSI):", "${network.signalLevel} dBm")
                DetailItem(if (isEnglish) "Frequency:" else "Frecuencia:", "${network.frequency} MHz")
                DetailItem(if (isEnglish) "Channel:" else "Canal:", "${network.channel}")
                DetailItem(if (isEnglish) "Capabilities:" else "Capacidades:", network.capabilities)
                
                Spacer(modifier = Modifier.height(12.dp))
                
                if (pingOutput != null) {
                    DemoniText(
                        text = if (isEnglish) "Gateway Ping Result:" else "Resultado Ping Gateway:",
                        color = PentagramGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        hasShadow = true
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.8f))
                            .border(1.dp, DemonicRed)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = pingOutput!!,
                            color = Color.Green,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Button(
                    onClick = {
                        isPingLoading = true
                        scope.launch {
                            pingOutput = wifiHelper.pingGateway(context)
                            isPingLoading = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF330000)),
                    border = BorderStroke(1.dp, DemonicRed)
                ) {
                    Text(
                        if (isPingLoading) (if (isEnglish) "Pinging..." else "Haciendo Ping...") 
                        else (if (isEnglish) "Abyss Ping" else "Ping al Abismo"),
                        color = Color.White,
                        fontSize = 13.sp
                    )
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = DemonicRed)
                ) {
                    Text(if (isEnglish) "Close" else "Cerrar", color = Color.White, fontSize = 13.sp)
                }
            }
        }
    )
}

@Composable
fun DetailItem(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        DemoniText(label, color = PentagramGold, fontWeight = FontWeight.Bold, fontSize = 14.sp, hasShadow = true)
        Text(value, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
    }
}

@Composable
fun ChannelAnalyzerDialog(networks: List<WifiNetwork>, isEnglish: Boolean, onDismiss: () -> Unit) {
    val channelCounts = networks.groupingBy { it.channel }.eachCount().toSortedMap()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(16.dp),
        title = {
            DemoniText(
                text = if (isEnglish) "📡 Channel Congestion Analyzer" else "📡 Analizador de Canales",
                color = PentagramGold,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                hasShadow = true
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = if (isEnglish) "Detected channel distribution in current dimension:" else "Distribución de canales detectados en la dimensión actual:",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (channelCounts.isEmpty()) {
                    Text(
                        text = if (isEnglish) "No networks scanned yet." else "Aún no hay redes escaneadas.",
                        color = DemonicRed,
                        fontSize = 14.sp
                    )
                } else {
                    channelCounts.forEach { (channel, count) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Channel / Canal $channel", color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
                            Text("$count ${if (isEnglish) "networks" else "redes"}", color = DemonicRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = DemonicRed)
            ) {
                Text(if (isEnglish) "Close" else "Cerrar", color = Color.White, fontSize = 13.sp)
            }
        }
    )
}

@Composable
fun HelpDialog(isEnglish: Boolean, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(16.dp),
        title = {
            DemoniText(
                text = if (isEnglish) "😈 DemoniWifi Help" else "😈 Ayuda de DemoniWifi",
                color = DemonicRed,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                hasShadow = true
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                val helpText = if (isEnglish) {
                    "1. Scan Dimension: Refresh nearby Wi-Fi networks.\n\n" +
                    "2. Select Targets: Check boxes of networks you wish to audit.\n\n" +
                    "3. Abyss Key: Input a universal password or leave blank for root extraction.\n\n" +
                    "4. Sequential Attack: Executes automated connection tests on selected targets.\n\n" +
                    "5. Channel Analyzer: Inspect wireless congestion in your current location.\n\n" +
                    "6. Grimoire Export: Copy full scan report to clipboard."
                } else {
                    "1. Escanear Dimensión: Refresca las redes Wi-Fi cercanas.\n\n" +
                    "2. Seleccionar Objetivos: Marca las casillas de las redes a auditar.\n\n" +
                    "3. Clave del Abismo: Introduce una contraseña universal o déjala en blanco para extracción root.\n\n" +
                    "4. Ataque Secuencial: Ejecuta pruebas de conexión automatizadas en los objetivos seleccionados.\n\n" +
                    "5. Analizador de Canales: Inspecciona la congestión inalámbrica en tu ubicación.\n\n" +
                    "6. Exportar Grimorio: Copia el informe completo de red al portapapeles."
                }
                Text(
                    text = helpText,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = DemonicRed)
            ) {
                Text(if (isEnglish) "Got it" else "Entendido", color = Color.White, fontSize = 13.sp)
            }
        }
    )
}

@Composable
fun StyledTitle(
    showDevil: Boolean = false,
    showAntenna: Boolean = true,
    fontSize: Int = 28, 
    isCentered: Boolean = false,
    modifier: Modifier = Modifier
) {
    val titleShadow = Shadow(
        color = Color.Black.copy(alpha = 0.8f),
        offset = Offset(6f, 6f),
        blurRadius = 12f
    )

    val styledTitle = buildAnnotatedString {
        if (showDevil) {
            withStyle(style = SpanStyle(shadow = titleShadow)) {
                append("😈 ")
            }
        }
        withStyle(style = SpanStyle(
            color = HellRed,
            fontWeight = FontWeight.ExtraBold,
            shadow = titleShadow
        )) {
            append("De")
        }
        withStyle(style = SpanStyle(
            color = PentagramGold,
            fontWeight = FontWeight.ExtraBold,
            shadow = titleShadow
        )) {
            append("moni")
        }
        withStyle(style = SpanStyle(
            color = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color.White else AbyssBlack,
            fontWeight = FontWeight.ExtraBold,
            shadow = titleShadow
        )) {
            append("Wifi")
            if (showAntenna) {
                append(" 📡")
            }
        }
    }

    Text(
        text = styledTitle,
        style = MaterialTheme.typography.headlineMedium.copy(
            fontSize = fontSize.sp,
            fontWeight = FontWeight.ExtraBold
        ),
        textAlign = if (isCentered) TextAlign.Center else TextAlign.Start,
        modifier = modifier.then(if (isCentered) Modifier.fillMaxWidth() else Modifier)
    )
}

@Composable
fun WifiRow(network: WifiNetwork, isSelected: Boolean, onSelect: () -> Unit, onDetailClick: () -> Unit) {
    val security = when {
        network.capabilities.contains("WPA3") -> "WPA3"
        network.capabilities.contains("WPA2") -> "WPA2"
        network.capabilities.contains("WPA") -> "WPA"
        else -> "OPEN"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) Color(0xFF220000).copy(alpha = if(MaterialTheme.colorScheme.background.luminance() < 0.5f) 1f else 0.1f) else Color.Transparent)
            .border(0.5.dp, DemonicRed)
            .clickable { onDetailClick() }
            .padding(vertical = 10.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = isSelected,
            onCheckedChange = { onSelect() },
            modifier = Modifier.weight(0.7f).size(24.dp),
            colors = CheckboxDefaults.colors(
                checkedColor = DemonicRed,
                uncheckedColor = Color.Gray,
                checkmarkColor = Color.White
            )
        )
        
        HeaderCell(network.ssid, Modifier.weight(3f), 13.sp, FontWeight.Medium)
        HeaderCell("${network.signalLevel}", Modifier.weight(0.8f), 13.sp, FontWeight.Bold, DemonicRed, TextAlign.Center)
        HeaderCell(security, Modifier.weight(1.2f), 11.sp, FontWeight.Medium, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), TextAlign.Center)
    }
}

@Composable
fun HeaderCell(text: String, modifier: Modifier = Modifier, fontSize: androidx.compose.ui.unit.TextUnit = 13.sp, fontWeight: FontWeight = FontWeight.Normal, color: Color = MaterialTheme.colorScheme.onSurface, textAlign: TextAlign = TextAlign.Start) {
    Text(text, modifier, color = color, fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign)
}
