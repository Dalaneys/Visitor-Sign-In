package stu.gpt.signing.ui

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import stu.gpt.signing.R
import stu.gpt.signing.data.Repository
import stu.gpt.signing.data.VisitorEntry
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun SignInScreen(
    onAdminDirectSuccess: () -> Unit,
    onSignInSuccess: () -> Unit,
) {
    val settings = Repository.settings
    val context = LocalContext.current
    var batteryLevel by remember { mutableIntStateOf(100) }
    var isPluggedIn by remember { mutableStateOf(false) }
    var emailSentForLevel3 by remember { mutableStateOf(false) }
    var adminLogSentForLevel1 by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
                val level = intent.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) {
                    batteryLevel = ((level * 100) / scale).coerceIn(0, 100)
                }
                val status = intent.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1)
                val charging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
                               status == android.os.BatteryManager.BATTERY_STATUS_FULL
                val plugged = intent.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, -1)
                isPluggedIn = plugged > 0 || charging
            }
        }
        val filter = android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)
        val intent = context.registerReceiver(receiver, filter)
        intent?.let {
            val level = it.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
            val scale = it.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) {
                batteryLevel = ((level * 100) / scale).coerceIn(0, 100)
            }
            val status = it.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1)
            val charging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
                           status == android.os.BatteryManager.BATTERY_STATUS_FULL
            val plugged = it.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, -1)
            isPluggedIn = plugged > 0 || charging
        }
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {}
        }
    }

    var lastBatteryLogTime by remember { mutableLongStateOf(0L) }

    LaunchedEffect(batteryLevel, isPluggedIn) {
        val adminLevel = Repository.settings.batteryAdminLogLevel
        val emailLevel = Repository.settings.batteryEmailLevel

        if (isPluggedIn) {
            adminLogSentForLevel1 = false
            emailSentForLevel3 = false
        }

        if (batteryLevel > adminLevel) {
            adminLogSentForLevel1 = false
        }
        if (batteryLevel > emailLevel) {
            emailSentForLevel3 = false
        }

        if (Repository.settings.batteryMonitoringEnabled && !isPluggedIn) {
            if (batteryLevel <= adminLevel) {
                val now = System.currentTimeMillis()
                val oneHour = 60 * 60 * 1000L
                if (!adminLogSentForLevel1 || (now - lastBatteryLogTime >= oneHour)) {
                    adminLogSentForLevel1 = true
                    lastBatteryLogTime = now
                    val logMsg = "Hourly Battery Status: $batteryLevel% (Below Admin Level $adminLevel%)"
                    android.util.Log.w("SignInBattery", logMsg)
                    Repository.logAdminEvent(logMsg)
                }
            }

            if (batteryLevel <= emailLevel && !emailSentForLevel3) {
                emailSentForLevel3 = true
                val emailAddress = Repository.settings.batteryEmailAddressOverride.ifBlank { Repository.questionLines.getOrNull(9) ?: "" }
                val modeName = if (Repository.settings.warehouseModeEnabled) {
                    Repository.questionLines.getOrNull(13) ?: "Warehouse"
                } else {
                    "Theatre"
                }
                val subject = "$modeName Sign-In Tablet Battery Critical $batteryLevel%"
                val body = "The sign-in tablet’s battery is now $batteryLevel% and may shut down soon. Please arrange for someone to check the charger connections as soon as possible. Thankyou"

                if (emailAddress.isNotBlank()) {
                    Repository.sendBackgroundEmail(emailAddress, subject, body)
                }
            }
        }
    }
    val visitors = Repository.visitors
    val stageMembers = Repository.stageMembers
    val stageTappedAt = Repository.stageTappedAt
    val stageActive = Repository.stageActive

    val repositoryScope = rememberCoroutineScope()
    var nameInput by remember { mutableStateOf("") }
    var alreadySignedInWarningName by remember { mutableStateOf<String?>(null) }
    var roleInput by remember { mutableStateOf("") }
    var locationInput by remember { mutableStateOf("") }
    var showRoleDropdown by remember { mutableStateOf(false) }
    var showLocationDropdown by remember { mutableStateOf(false) }
    var showNameDropdown by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    val outerFocusManager = LocalFocusManager.current
    val outerKeyboard = LocalSoftwareKeyboardController.current

    var signOutTarget by remember { mutableStateOf<VisitorEntry?>(null) }
    var memberSignOutTarget by remember { mutableStateOf<String?>(null) }
    var memberSignInTarget by remember { mutableStateOf<String?>(null) }
    var visitorSignInTargetName by remember { mutableStateOf<String?>(null) }
    var visitorSignInTargetRole by remember { mutableStateOf("") }
    var memberVehicleReg by remember { mutableStateOf("") }

    var showCarRegReminder by remember { mutableStateOf(false) }

    val performSignIn = remember {
        { name: String, roleOrLoc: String ->
            val trimmed = name.trim()
            if (Repository.isAlreadySignedIn(trimmed)) {
                alreadySignedInWarningName = trimmed
                nameInput = ""
                roleInput = ""
                locationInput = ""
                outerFocusManager.clearFocus()
                outerKeyboard?.hide()
            } else {
                if (Repository.settings.vehicleRegPromptEnabled) {
                    visitorSignInTargetName = trimmed
                    visitorSignInTargetRole = roleOrLoc
                    memberVehicleReg = Repository.lastVehicleRegForName(trimmed) ?: ""
                    
                    nameInput = ""
                    roleInput = ""
                    locationInput = ""
                    outerFocusManager.clearFocus()
                    outerKeyboard?.hide()
                } else {
                    Repository.signIn(trimmed, roleOrLoc)
                    showCarRegReminder = true
                    nameInput = ""
                    roleInput = ""
                    locationInput = ""
                    outerFocusManager.clearFocus()
                    outerKeyboard?.hide()
                    onSignInSuccess()
                }
            }
        }
    }

    LaunchedEffect(showCarRegReminder) {
        if (showCarRegReminder) {
            delay(Repository.settings.carRegReminderDuration * 1000L)
            showCarRegReminder = false
        }
    }

    val stageMembersOrdered by remember {
        derivedStateOf {
            stageMembers.sortedWith(
                compareBy<String> { stageActive.containsKey(it) } // Absent (false) first, Signed-In (true) second
                    .thenBy { it.lowercase() } // Alphabetical within both groups
            )
        }
    }

    val filteredNames = remember(nameInput) {
        if (nameInput.isBlank()) emptyList()
        else Repository.names.filter { it.startsWith(nameInput, ignoreCase = true) }
    }

    val isSignInEnabled = remember(nameInput, roleInput, locationInput) {
        val trimmed = nameInput.trim()
        val parts = trimmed.split("\\s+".toRegex()).filter { it.isNotBlank() }
        val isKnownMember = Repository.names.any { it.equals(trimmed, ignoreCase = true) }
        
        val nameValid = if (isKnownMember) {
            trimmed.isNotBlank()
        } else {
            // Guest validation: 2 letters first part, 3 letters second part (AA AAA)
            parts.size >= 2 && parts[0].length >= 2 && parts[1].length >= 3
        }
        nameValid && (roleInput.isNotBlank() || locationInput.isNotBlank())
    }
    val signInButtonColor = if (isSignInEnabled) Color(0xff00ff00) else Color(0xFFEAF8E4)

    val isCastSignedIn = Repository.stageActive.isNotEmpty()
    
    // Check meeting mode duration timeout continuously while on screen
    LaunchedEffect(Unit) {
        while (true) {
            Repository.checkAndApplyMeetingTimeout()
            delay(10_000L)
        }
    }

    val isMeetingActive = (!isCastSignedIn) && (
        (settings.meetingModeEnabled && settings.meetingButtonActive) ||
        (settings.warehouseModeEnabled && settings.warehouseState == 2)
    )
    val isDarkMode = stageMembers.isEmpty() || isMeetingActive
    val sortedVisitors = visitors.sortedBy { it.name.trim().lowercase() }
    val midPoint = (sortedVisitors.size + 1) / 2
    val visitorsLeft = sortedVisitors.take(midPoint)
    val visitorsRight = sortedVisitors.drop(midPoint)

    val leftStart = visitorsLeft.firstOrNull()?.name?.trim()?.firstOrNull()?.uppercaseChar() ?: 'A'
    val leftEnd = visitorsLeft.lastOrNull()?.name?.trim()?.firstOrNull()?.uppercaseChar() ?: leftStart
    val leftRangeStr = if (leftStart == leftEnd) "$leftStart" else "$leftStart-$leftEnd"

    val rightStart = visitorsRight.firstOrNull()?.name?.trim()?.firstOrNull()?.uppercaseChar() ?: 'A'
    val rightEnd = visitorsRight.lastOrNull()?.name?.trim()?.firstOrNull()?.uppercaseChar() ?: rightStart
    val rightRangeStr = if (rightStart == rightEnd) "$rightStart" else "$rightStart-$rightEnd"

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = {
                    Repository.isManualScreenSaver = false
                    Repository.updateActivityTime()
                    outerFocusManager.clearFocus()
                    outerKeyboard?.hide()
                })
            },
        color = settings.primaryBgColor
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(16.dp)) {
            Spacer(Modifier.height(15.dp)) // Lowered main heading (5dp + 10dp)

            val adminLevel = Repository.settings.batteryAdminLogLevel
            val emailLevel = Repository.settings.batteryEmailLevel
            val criticalThreshold = adminLevel - 10

            val activeLevel = when {
                !Repository.settings.batteryMonitoringEnabled || isPluggedIn -> 0
                batteryLevel <= emailLevel -> 3
                batteryLevel <= criticalThreshold -> 2
                batteryLevel <= adminLevel -> 1
                else -> 0
            }

            if (activeLevel > 0) {
                BatteryStatusBanner(level = activeLevel, batteryLevel = batteryLevel)
                Spacer(Modifier.height(8.dp))
            }
            val effectiveTitle = if (isMeetingActive || Repository.stageMembers.isEmpty()) settings.headerText else Repository.playTitle
            
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = effectiveTitle,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = settings.primaryTextColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(11.dp))

            // SIGN-IN FORM AREA (Removed Surface box as requested)
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                // Row 1: Name and Sign-In Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp), // Decreased from 8dp
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { 
                                Repository.updateActivityTime()
                                when {
                                    it == Repository.settings.pin -> {
                                        onAdminDirectSuccess()
                                        nameInput = ""
                                    }
                                    it == "##" -> {
                                        repositoryScope.launch {
                                            Repository.resetRegularListAndUseDefaultTitle()
                                        }
                                        nameInput = ""
                                    }
                                    it == "@@" -> {
                                        Repository.isManualScreenSaver = true
                                        nameInput = ""
                                    }
                                    else -> {
                                        nameInput = it.take(30)
                                        showNameDropdown = it.isNotBlank()
                                    }
                                }
                            },
                            placeholder = { Text("Name", fontSize = 22.sp, color = Color.Gray.copy(alpha = 0.7f)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp), // Radiused corners
                            textStyle = LocalTextStyle.current.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold),
                            visualTransformation = if (nameInput.all { it.isDigit() } && nameInput.isNotEmpty()) PasswordVisualTransformation() else VisualTransformation.None,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFFF9F9F9),
                                unfocusedContainerColor = Color(0xFFF9F9F9)
                            )
                        )
                        
                        DropdownMenu(
                            expanded = showNameDropdown && filteredNames.isNotEmpty(),
                            onDismissRequest = { showNameDropdown = false },
                            properties = androidx.compose.ui.window.PopupProperties(focusable = false),
                            modifier = Modifier.fillMaxWidth(0.5f)
                        ) {
                            filteredNames.forEach { name ->
                                DropdownMenuItem(
                                    text = { Text(name, fontSize = 24.sp, fontWeight = FontWeight.Bold) },
                                    onClick = {
                                        nameInput = name
                                        showNameDropdown = false
                                        outerFocusManager.clearFocus()
                                        outerKeyboard?.hide()
                                    }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (isSignInEnabled) {
                                performSignIn(nameInput, roleInput.ifBlank { locationInput })
                            }
                        },
                        enabled = true,
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp) // Adjusted height slightly to be more compact
                            .shadow(if (isSignInEnabled) 4.dp else 0.dp, RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color.Gray),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = signInButtonColor,
                            contentColor = Color.Black
                        )
                    ) {
                        Text(
                            text = "Sign-In",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(3.dp)) // Decreased from 8dp

                // Row 2: Role, Warehouse Toggle (if enabled), and Location
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp), // Decreased from 8dp
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = roleInput,
                            onValueChange = { 
                                Repository.updateActivityTime()
                                roleInput = it.take(20)
                                if (it.isNotBlank()) locationInput = ""
                            },
                            placeholder = { Text("Role", fontSize = 22.sp, color = Color.Gray.copy(alpha = 0.7f)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (it.isFocused) showRoleDropdown = true },
                            singleLine = true,
                            readOnly = false,
                            shape = RoundedCornerShape(8.dp), // Radiused corners
                            textStyle = LocalTextStyle.current.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = {
                                if (isSignInEnabled) {
                                    Repository.signIn(nameInput, roleInput.ifBlank { locationInput })
                                    showCarRegReminder = true
                                    nameInput = ""
                                    roleInput = ""
                                    locationInput = ""
                                    outerFocusManager.clearFocus()
                                    outerKeyboard?.hide()
                                    onSignInSuccess()
                                }
                            }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFFF9F9F9),
                                unfocusedContainerColor = Color(0xFFF9F9F9)
                            )
                        )
                        DropdownMenu(
                            expanded = showRoleDropdown,
                            onDismissRequest = { showRoleDropdown = false },
                            properties = androidx.compose.ui.window.PopupProperties(focusable = false)
                        ) {
                            Repository.roles.forEach { role ->
                                DropdownMenuItem(
                                    text = { Text(role, fontSize = 24.sp, fontWeight = FontWeight.Bold) },
                                    onClick = {
                                        roleInput = role
                                        locationInput = ""
                                        showRoleDropdown = false
                                        outerFocusManager.clearFocus()
                                    }
                                )
                            }
                        }
                    }

                    // Warehouse Mode Push Button (Cycles: 0=GPT, 1=YT, 2=Meeting)
                    if (settings.warehouseModeEnabled) {
                        val isCastSignedIn = Repository.stageActive.isNotEmpty()
                        val currentState = settings.warehouseState
                        val buttonColor = when(currentState) {
                            2 -> Color(0xFF2196F3) // Bright blue for meeting ON
                            1 -> Color(0xFFFFD54F) // Modern amber/yellow for YT
                            else -> Color(0xFF81C784) // Modern green for GPT
                        }
                        Button(
                            onClick = {
                                Repository.updateActivityTime()
                                val nextState = (currentState + 1) % 3
                                Repository.updateSettings { it.copy(warehouseState = nextState) }
                                val modeName = when(nextState) { 1 -> "YT"; 2 -> "Meeting"; else -> "GPT" }
                                Repository.logAdminEvent("Warehouse button pressed: $modeName")
                                repositoryScope.launch {
                                    Repository.refreshAllFromPersistedUris()
                                }
                            },
                            enabled = !isCastSignedIn,
                            modifier = Modifier
                                .width(84.dp)
                                .height(56.dp)
                                .shadow(
                                    elevation = if (currentState == 2) 6.dp else 2.dp,
                                    shape = RoundedCornerShape(10.dp),
                                    clip = false
                                ),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                color = Color.Black.copy(alpha = 0.2f)
                            ),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = buttonColor,
                                contentColor = if (currentState == 2) Color.White else Color.Black,
                                disabledContainerColor = Color.LightGray,
                                disabledContentColor = Color.DarkGray
                            ),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            when (currentState) {
                                2 -> {
                                    Icon(
                                        imageVector = Icons.Default.Groups,
                                        contentDescription = "Meeting Mode",
                                        modifier = Modifier.size(28.dp),
                                        tint = Color.White
                                    )
                                }
                                1 -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.TheaterComedy,
                                            contentDescription = "Youth Theatre",
                                            modifier = Modifier.size(22.dp),
                                            tint = Color.Black
                                        )
                                        Spacer(Modifier.width(2.dp))
                                        Text(
                                            text = "#2",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.Black
                                        )
                                    }
                                }
                                else -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.TheaterComedy,
                                            contentDescription = "Theatre 1",
                                            modifier = Modifier.size(22.dp),
                                            tint = Color.Black
                                        )
                                        Spacer(Modifier.width(2.dp))
                                        Text(
                                            text = "#1",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.Black
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Meeting Mode Push Button (Only allowed in Normal mode - NOT Warehouse)
                    if (settings.meetingModeEnabled && !settings.warehouseModeEnabled) {
                        val isCastSignedIn = Repository.stageActive.isNotEmpty()
                        val meetingActive = settings.meetingButtonActive
                        // Off state is 2 shades lighter than On state (#90CAF9 vs #2196F3)
                        val meetingColor = if (meetingActive) Color(0xFF2196F3) else Color(0xFF90CAF9)
                        Button(
                            onClick = {
                                Repository.updateActivityTime()
                                val newActive = !meetingActive
                                val activationTime = if (newActive) System.currentTimeMillis() else 0L
                                Repository.updateSettings { it.copy(meetingButtonActive = newActive, meetingActivatedTimestamp = activationTime) }
                                Repository.logAdminEvent("Meeting mode toggled: ${if (newActive) "ON" else "OFF"}")
                                repositoryScope.launch {
                                    Repository.refreshAllFromPersistedUris()
                                }
                            },
                            enabled = !isCastSignedIn,
                            modifier = Modifier
                                .width(84.dp)
                                .height(56.dp)
                                .shadow(
                                    elevation = if (meetingActive) 6.dp else 2.dp,
                                    shape = RoundedCornerShape(10.dp),
                                    clip = false
                                ),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                color = Color.Black.copy(alpha = 0.2f)
                            ),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = meetingColor,
                                contentColor = if (meetingActive) Color.White else Color(0xFF0D47A1),
                                disabledContainerColor = Color.LightGray,
                                disabledContentColor = Color.DarkGray
                            ),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = "Meeting Mode",
                                modifier = Modifier.size(28.dp),
                                tint = if (meetingActive) Color.White else Color(0xFF0D47A1)
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = locationInput,
                            onValueChange = { 
                                Repository.updateActivityTime()
                                locationInput = it.take(20)
                                if (it.isNotBlank()) roleInput = ""
                            },
                            placeholder = { Text("Location", fontSize = 22.sp, color = Color.Gray.copy(alpha = 0.7f)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (it.isFocused) showLocationDropdown = true },
                            singleLine = true,
                            readOnly = false,
                            shape = RoundedCornerShape(8.dp), // Radiused corners
                            textStyle = LocalTextStyle.current.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = {
                                if (isSignInEnabled) {
                                    performSignIn(nameInput, roleInput.ifBlank { locationInput })
                                }
                            }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFFF9F9F9),
                                unfocusedContainerColor = Color(0xFFF9F9F9)
                            )
                        )
                        DropdownMenu(
                            expanded = showLocationDropdown,
                            onDismissRequest = { showLocationDropdown = false },
                            properties = androidx.compose.ui.window.PopupProperties(focusable = false)
                        ) {
                            Repository.locations.forEach { loc ->
                                DropdownMenuItem(
                                    text = { Text(loc, fontSize = 24.sp, fontWeight = FontWeight.Bold) },
                                    onClick = {
                                        locationInput = loc
                                        roleInput = ""
                                        showLocationDropdown = false
                                        outerFocusManager.clearFocus()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Row 3: Instruction Block
            BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 3.dp, bottom = 3.dp)) {
                val currentMaxWidth = maxWidth
                var dynamicFontSize by remember(currentMaxWidth) { mutableStateOf(22.sp) }

                Text(
                    text = buildAnnotatedString {
                        append("To Sign-In - Enter Name, select Role/Location, then tap Sign-In\n")
                        append("To Sign-Out - Tap Name and follow instructions.")
                    },
                    fontSize = dynamicFontSize,
                    fontWeight = FontWeight.Medium,
                    color = settings.primaryTextColor,
                    lineHeight = (dynamicFontSize.value * 1.1f).sp,
                    textAlign = TextAlign.Left,
                    onTextLayout = { textLayoutResult ->
                        if (textLayoutResult.lineCount > 2 && dynamicFontSize > 12.sp) {
                            dynamicFontSize = (dynamicFontSize.value - 0.5f).sp
                        }
                    }
                )
            }

            Spacer(Modifier.height(5.dp))

            // Row 4: Lists
            // Always use a single horizontal container row for both Left & Right Panels
            // But when in Dark Mode (No Cast), we eliminate the 16.dp panel spacing gap (0.dp) to blend them together visually
            val compactEnabled = settings.compactCastViewEnabled && stageMembers.isNotEmpty() && !isDarkMode
            val leftWeight = if (compactEnabled) 0.38f else 1f
            val rightWeight = if (compactEnabled) 0.62f else 1f

            Row(
                modifier = Modifier.weight(1f), 
                horizontalArrangement = if (isDarkMode) Arrangement.Start else Arrangement.spacedBy(16.dp)
            ) {
                // Left Panel
                Column(modifier = Modifier.weight(leftWeight)) {
                    val leftText = if (isDarkMode) {
                        (settings.leftHeading.ifBlank { "Members / Visitors" }) + " ($leftRangeStr)"
                    } else {
                        settings.leftHeading.ifBlank { "Members / Visitors" }
                    }
                    Text(
                        text = leftText,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = settings.primaryTextColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))

                    Surface(
                        modifier = Modifier.weight(1f),
                        color = Color(0xFFF9F9F9),
                        // When in dark mode, strip the right rounding so it fits flush against the divider line
                        shape = if (isDarkMode) RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp) else RoundedCornerShape(8.dp),
                        shadowElevation = 4.dp
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            val targetVisitors = if (isDarkMode) visitorsLeft else visitors
                            val roleVis = targetVisitors.filter { e -> Repository.roles.any { it.equals(e.roleOrLocation, ignoreCase = true) } }
                            val locVis = targetVisitors.filter { e -> !Repository.roles.any { it.equals(e.roleOrLocation, ignoreCase = true) } }
                            
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val totalHeight = maxHeight
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        if (roleVis.isNotEmpty()) {
                                            val maxRolesHeight = if (locVis.isNotEmpty()) totalHeight * 0.70f else totalHeight
                                            Box(modifier = Modifier.heightIn(max = maxRolesHeight)) {
                                                LazyColumn(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    contentPadding = PaddingValues(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    items(roleVis) { entry ->
                                                        VisitorRow(entry = entry, onTap = { signOutTarget = entry })
                                                    }
                                                }
                                            }
                                        }

                                        if (roleVis.isNotEmpty() && locVis.isNotEmpty()) {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().height(5.dp).background(settings.primaryBgColor)
                                            )
                                        }

                                        if (locVis.isNotEmpty()) {
                                            Box(modifier = Modifier.weight(1f)) {
                                                LazyColumn(
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentPadding = PaddingValues(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    items(locVis) { entry ->
                                                        VisitorRow(entry = entry, onTap = { signOutTarget = entry })
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (isDarkMode) {
                                        // Watermark LeftRangeStr
                                        Text(
                                            text = leftRangeStr,
                                            fontSize = 80.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.Black.copy(alpha = 0.05f),
                                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Vertical light divider line built explicitly between the flush panels in Dark Mode
                if (isDarkMode) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            // Align background height with the surfaces below headers by matching spacers/text height roughly
                            .padding(top = 38.dp) 
                            .background(Color.Black.copy(alpha = 0.05f))
                    )
                }

                // Right Panel
                Column(modifier = Modifier.weight(rightWeight)) {
                    val rightText = if (isDarkMode) {
                        (settings.leftHeading.ifBlank { "Members / Visitors" }) + " ($rightRangeStr)"
                    } else {
                        settings.rightHeading.ifBlank { "Cast" }
                    }
                    Text(
                        text = rightText,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Repository.primaryTextColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))

                    Surface(
                        modifier = Modifier.weight(1f),
                        color = Color(0xFFF9F9F9),
                        // When in dark mode, strip the left rounding so it sits flush against the divider line
                        shape = if (isDarkMode) RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp) else RoundedCornerShape(8.dp),
                        shadowElevation = 4.dp
                    ) {
                        Box(modifier = Modifier.fillMaxSize().padding(if (isDarkMode) 0.dp else 8.dp)) {
                            if (isDarkMode) {
                                val roleVisRight = visitorsRight.filter { e -> Repository.roles.any { it.equals(e.roleOrLocation, ignoreCase = true) } }
                                val locVisRight = visitorsRight.filter { e -> !Repository.roles.any { it.equals(e.roleOrLocation, ignoreCase = true) } }
                                
                                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                    val totalHeight = maxHeight
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            if (roleVisRight.isNotEmpty()) {
                                                val maxRolesHeight = if (locVisRight.isNotEmpty()) totalHeight * 0.70f else totalHeight
                                                Box(modifier = Modifier.heightIn(max = maxRolesHeight)) {
                                                    LazyColumn(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        contentPadding = PaddingValues(8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        items(roleVisRight) { entry ->
                                                            VisitorRow(entry = entry, onTap = { signOutTarget = entry })
                                                        }
                                                    }
                                                }
                                            }

                                            if (roleVisRight.isNotEmpty() && locVisRight.isNotEmpty()) {
                                                Box(
                                                    modifier = Modifier.fillMaxWidth().height(5.dp).background(settings.primaryBgColor)
                                                )
                                            }

                                            if (locVisRight.isNotEmpty()) {
                                                Box(modifier = Modifier.weight(1f)) {
                                                    LazyColumn(
                                                        modifier = Modifier.fillMaxSize(),
                                                        contentPadding = PaddingValues(8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        items(locVisRight) { entry ->
                                                            VisitorRow(entry = entry, onTap = { signOutTarget = entry })
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        // Watermark RightRangeStr
                                        Text(
                                            text = rightRangeStr,
                                            fontSize = 80.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.Black.copy(alpha = 0.05f),
                                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp)
                                        )
                                    }
                                }
                            } else {
                                MembersList(
                                    members = stageMembersOrdered,
                                    tappedAt = stageTappedAt,
                                    onTap = { name, isActive ->
                                        if (isActive) {
                                            memberSignOutTarget = name
                                        } else {
                                            if (Repository.settings.vehicleRegPromptEnabled) {
                                                memberSignInTarget = name
                                                memberVehicleReg = Repository.stageVehicleReg[name]
                                                    ?: Repository.lastVehicleRegForName(name)
                                                    ?: ""
                                            } else {
                                                Repository.regularListToggle(name)
                                                showCarRegReminder = true
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
      }
    }

    if (showCarRegReminder && settings.carRegReminderEnabled) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            )
        ) {
            CarRegReminderPopup()
        }
    }

    if (signOutTarget != null) {
        val showQuestion = Repository.questionLines.isNotEmpty() && Repository.totalSignedInCount == 1
        AlertDialog(
            onDismissRequest = { signOutTarget = null },
            title = { Text("Sign-Out?", fontSize = 24.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Sign-out ${signOutTarget!!.name}?", fontSize = 20.sp)
                    if (showQuestion) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Please check the following:",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Red
                        )
                        Repository.questionLines.forEach { line ->
                            Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 4.dp)) {
                                Text("•", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.Red)
                                Spacer(Modifier.width(8.dp))
                                Text(line, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Red)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        Repository.updateActivityTime()
                        Repository.signOut(signOutTarget!!)
                        signOutTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xff00b050))
                ) { Text("Sign-Out", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Button(
                    onClick = { 
                        Repository.updateActivityTime()
                        signOutTarget = null 
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xffff0000))
                ) { Text("Cancel", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (memberSignOutTarget != null) {
        val showQuestion = Repository.questionLines.isNotEmpty() && Repository.totalSignedInCount == 1
        AlertDialog(
            onDismissRequest = { memberSignOutTarget = null },
            title = { Text("Sign-Out?", fontSize = 24.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(memberSignOutTarget!!, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Do you want to sign-out?", fontSize = 20.sp)
                    if (showQuestion) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Please check the following:",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Red,
                            textAlign = TextAlign.Center
                        )
                        Repository.questionLines.forEach { line ->
                            Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth()) {
                                Text("•", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.Red)
                                Spacer(Modifier.width(12.dp))
                                Text(line, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.Red)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        Repository.updateActivityTime()
                        Repository.regularListToggle(memberSignOutTarget!!)
                        memberSignOutTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xff00b050))
                ) { Text("Sign-Out", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Button(
                    onClick = { 
                        Repository.updateActivityTime()
                        memberSignOutTarget = null 
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xffff0000))
                ) { Text("Cancel", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (memberSignInTarget != null) {
        AlertDialog(
            onDismissRequest = { memberSignInTarget = null },
            title = { Text("Sign-In?", fontSize = 22.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sign-in ${memberSignInTarget!!}?", fontSize = 20.sp)
                    TextField(
                        value = memberVehicleReg,
                        onValueChange = { input ->
                            memberVehicleReg = input.uppercase().take(20)
                        },
                        placeholder = { Text("Vehicle Registration (optional)") },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        Repository.updateActivityTime()
                        val raw = memberVehicleReg.uppercase()
                        val alnum = raw.filter { it.isLetterOrDigit() }
                        val formatted = when {
                            alnum.length >= 3 && alnum.take(3).all { it.isLetter() } ->
                                (alnum.take(3) + " " + alnum.drop(3))
                            alnum.length >= 4 && alnum[0].isLetter() && alnum[1].isLetter() && alnum[2].isDigit() && alnum[3].isDigit() ->
                                (alnum.take(4) + " " + alnum.drop(4))
                            alnum.length >= 4 && alnum[0].isLetter() && alnum[1].isDigit() && alnum[2].isDigit() && alnum[3].isDigit() ->
                                (alnum.take(4) + " " + alnum.drop(4))
                            else -> raw
                        }.take(20)
                        Repository.regularListToggle(memberSignInTarget!!, formatted.ifBlank { null })
                        showCarRegReminder = true
                        memberSignInTarget = null
                        memberVehicleReg = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xff00b050))
                ) { Text("Sign-In", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Button(
                    onClick = { 
                        Repository.updateActivityTime()
                        memberSignInTarget = null 
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xffff0000))
                ) { Text("Cancel", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (visitorSignInTargetName != null) {
        AlertDialog(
            onDismissRequest = { visitorSignInTargetName = null },
            title = { Text("Sign-In?", fontSize = 22.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sign-in ${visitorSignInTargetName!!}?", fontSize = 20.sp)
                    TextField(
                        value = memberVehicleReg,
                        onValueChange = { input ->
                            memberVehicleReg = input.uppercase().take(20)
                        },
                        placeholder = { Text("Vehicle Registration (optional)") },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        Repository.updateActivityTime()
                        val raw = memberVehicleReg.uppercase()
                        val alnum = raw.filter { it.isLetterOrDigit() }
                        val formatted = when {
                            alnum.length >= 3 && alnum.take(3).all { it.isLetter() } ->
                                (alnum.take(3) + " " + alnum.drop(3))
                            alnum.length >= 4 && alnum[0].isLetter() && alnum[1].isLetter() && alnum[2].isDigit() && alnum[3].isDigit() ->
                                (alnum.take(4) + " " + alnum.drop(4))
                            alnum.length >= 4 && alnum[0].isLetter() && alnum[1].isDigit() && alnum[2].isDigit() && alnum[3].isDigit() ->
                                (alnum.take(4) + " " + alnum.drop(4))
                            else -> raw
                        }.take(20)
                        Repository.signIn(visitorSignInTargetName!!, visitorSignInTargetRole, formatted.ifBlank { null })
                        showCarRegReminder = true
                        visitorSignInTargetName = null
                        memberVehicleReg = ""
                        onSignInSuccess()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xff00b050))
                ) { Text("Sign-In", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Button(
                    onClick = { 
                        Repository.updateActivityTime()
                        visitorSignInTargetName = null 
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xffff0000))
                ) { Text("Cancel", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (alreadySignedInWarningName != null) {
        AlertDialog(
            onDismissRequest = { alreadySignedInWarningName = null },
            title = { Text("Already Signed In", fontSize = 22.sp, fontWeight = FontWeight.Bold) },
            text = { Text("$alreadySignedInWarningName is already signed in!", fontSize = 18.sp) },
            confirmButton = {
                Button(onClick = { alreadySignedInWarningName = null }) {
                    Text("OK", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
fun VisitorRow(entry: VisitorEntry, onTap: () -> Unit) {
    val time = Instant.ofEpochMilli(entry.arrivalEpochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm"))

    val isRole = Repository.roles.any { it.equals(entry.roleOrLocation, ignoreCase = true) }
    val isGuest = entry.name.contains("(Guest)", ignoreCase = true)

    val backgroundColor = when {
        isGuest -> Color(0xFFD7EFF9)
        isRole -> Color(0xFFBEE9AD)
        else -> Color(0xFFDAF2D0) // Location
    }
    val borderColor = when {
        isGuest -> Color(0xFF81C784).copy(alpha = 0.5f)
        isRole -> Color(0xFF388E3C).copy(alpha = 0.5f)
        else -> Color(0xFF4CAF50).copy(alpha = 0.5f)
    }
    val textColor = Color.Black

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { 
                Repository.updateActivityTime()
                onTap() 
            },
        color = backgroundColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = entry.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = textColor)
                Text(text = entry.roleOrLocation, fontSize = 16.sp, color = textColor.copy(alpha = 0.7f))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(text = time, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                if (!entry.vehicleReg.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        color = Color(0xFFFED101),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(0.5.dp, Color.Black)
                    ) {
                        Text(
                            text = entry.vehicleReg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.Black
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MembersList(
    members: List<String>,
    tappedAt: Map<String, Long>,
    onTap: (String, Boolean) -> Unit
) {
    val stageActive = Repository.stageActive
    val stageVehicleReg = Repository.stageVehicleReg
    val compact = Repository.settings.compactCastViewEnabled

    if (compact && members.isNotEmpty()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val totalHeight = maxHeight
            val mid = (members.size + 1) / 2
            val spacing = 6.dp
            val padding = 4.dp
            val availableSpaceForItems = totalHeight - (padding * 2) - (spacing * (mid - 1))
            val calculatedItemHeight = availableSpaceForItems / mid

            // Auto-calculate tile height, allowing up to 20 items per column to fit without scrolling
            val maxItemsPerCol = maxOf(mid, members.size - mid)
            val dynamicMinTileHeight = if (maxItemsPerCol <= 20) {
                (totalHeight * 0.042f).coerceIn(34.dp, 60.dp)
            } else {
                (totalHeight * 0.048f).coerceIn(40.dp, 60.dp)
            }

            val useScrolling = calculatedItemHeight < dynamicMinTileHeight

            val col1 = members.take(mid)
            val col2 = members.drop(mid)

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Column 1
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (useScrolling) {
                        val scrollState = rememberLazyListState()
                        LazyColumn(
                            state = scrollState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(col1) { name ->
                                CastTile(name, stageActive, stageVehicleReg, dynamicMinTileHeight, true, onTap)
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            col1.forEach { name ->
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    CastTile(name, stageActive, stageVehicleReg, Dp.Unspecified, true, onTap, modifier = Modifier.fillMaxHeight())
                                }
                            }
                        }
                    }
                }
                // Column 2
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (useScrolling) {
                        val scrollState = rememberLazyListState()
                        LazyColumn(
                            state = scrollState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(col2) { name ->
                                CastTile(name, stageActive, stageVehicleReg, dynamicMinTileHeight, true, onTap)
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            col2.forEach { name ->
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    CastTile(name, stageActive, stageVehicleReg, Dp.Unspecified, true, onTap, modifier = Modifier.fillMaxHeight())
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        val scrollState = rememberLazyListState()
        LazyColumn(
            state = scrollState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(members) { name ->
                CastTile(name, stageActive, stageVehicleReg, Dp.Unspecified, false, onTap)
            }
        }
    }
}

@Composable
fun CastTile(
    name: String,
    stageActive: Map<String, Long>,
    stageVehicleReg: Map<String, String>,
    preferredHeight: Dp,
    compact: Boolean,
    onTap: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val effectiveHeight = if (preferredHeight != Dp.Unspecified) preferredHeight.value else 50f
    val displayName = if (compact) formatCompactName(name) else name
    val isActive = stageActive.containsKey(name)
    val backgroundColor = if (isActive) Color(0xFFBEE9AD) else Color(0xFFFD958D)
    val borderColor = (if (isActive) Color(0xFF388E3C) else Color(0xFFE57373)).copy(alpha = 0.3f)
    val textColor = Color.Black

    val fontSize = when {
        !compact -> 20.sp
        effectiveHeight <= 45f -> 16.sp
        effectiveHeight <= 52f -> 19.sp
        else -> 22.sp
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .let { 
                if (preferredHeight != Dp.Unspecified) it.height(preferredHeight) 
                else if (compact) it.height(50.dp)
                else it.wrapContentHeight() 
            }
            .clickable { 
                Repository.updateActivityTime()
                onTap(name, isActive) 
            },
        color = backgroundColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 2.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = displayName,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (isActive) {
                Column(horizontalAlignment = Alignment.End) {
                    val time = Instant.ofEpochMilli(stageActive[name]!!)
                        .atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("HH:mm"))
                    Text(text = time, fontSize = if (compact) (fontSize.value - 4).sp else 16.sp, color = textColor)
                    
                    val reg = stageVehicleReg[name]
                    if (!reg.isNullOrBlank()) {
                        Spacer(Modifier.height(1.dp))
                        Surface(
                            color = Color(0xFFFED101),
                            shape = RoundedCornerShape(3.dp),
                            border = BorderStroke(0.5.dp, Color.Black)
                        ) {
                            Text(
                                text = reg,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                fontSize = if (compact) 10.sp else 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.Black
                            )
                        }
                    }
                }
            }
        }
    }
}

fun formatCompactName(fullName: String): String {
    val parts = fullName.trim().split(Regex("\\s+"))
    if (parts.size <= 1) return fullName
    val first = parts.first()
    val lastInitial = parts.last().firstOrNull()?.uppercaseChar() ?: ' '
    return if (lastInitial != ' ') "$first $lastInitial." else fullName
}

@Composable
fun CarRegReminderPopup() {
    val settings = Repository.settings
    val line1 = settings.carRegReminderText
    val line2 = settings.carRegReminderTextLine2
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xFFFED101),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .padding(horizontal = 40.dp)
                .wrapContentWidth()
                .border(1.dp, Color.Black, RoundedCornerShape(12.dp)),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = line1,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.Black,
                    textAlign = TextAlign.Center,
                    lineHeight = 52.sp,
                    letterSpacing = 1.sp
                )
                if (line2.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = line2,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.Black,
                        textAlign = TextAlign.Center,
                        lineHeight = 52.sp,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}

@Composable
fun BatteryStatusBanner(level: Int, batteryLevel: Int) {
    val backgroundColor = if (level == 1) Color(0xFFE0E0E0) else Color(0xFFFED101)
    val textColor = if (level == 1) Color.Black else Color.Red
    val borderStroke = if (level == 1) null else BorderStroke(1.dp, Color.Red)
    val message = if (level == 3) {
        "Battery Level at $batteryLevel% - Check Connections, Technical Dept' Aware"
    } else {
        "Battery Level at $batteryLevel% - Check Connections"
    }

    Surface(
        color = backgroundColor,
        modifier = Modifier
            .fillMaxWidth()
            .let { if (borderStroke != null) it.border(borderStroke, RoundedCornerShape(8.dp)) else it },
        shape = RoundedCornerShape(8.dp),
        shadowElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = message,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                textAlign = TextAlign.Center
            )
        }
    }
}
