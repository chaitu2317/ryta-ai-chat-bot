package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.database.ChatMessage
import com.example.data.database.ChatSession
import com.example.data.database.Flashcard
import com.example.ui.theme.*
import com.example.ui.viewmodel.RytaViewModel
import kotlinx.coroutines.launch

// Screen navigation enum
enum class Screen {
    Chat, Tools, Flashcards
}

@Composable
fun RytaMainScreen(viewModel: RytaViewModel) {
    var currentScreen by remember { mutableStateOf(Screen.Chat) }

    Scaffold(
        bottomBar = {
            RytaBottomNavigation(
                currentScreen = currentScreen,
                onScreenSelected = { currentScreen = it }
            )
        },
        containerColor = SlateDark
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentScreen) {
                Screen.Chat -> ChatHubScreen(viewModel)
                Screen.Tools -> StudyToolsScreen(viewModel)
                Screen.Flashcards -> FlashcardDeckScreen(viewModel)
            }
        }
    }
}

// --- Custom Modern Navigation Bar ---
@Composable
fun RytaBottomNavigation(
    currentScreen: Screen,
    onScreenSelected: (Screen) -> Unit
) {
    NavigationBar(
        containerColor = SlateMedium,
        tonalElevation = 8.dp,
        modifier = Modifier
            .navigationBarsPadding()
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
    ) {
        NavigationBarItem(
            selected = currentScreen == Screen.Chat,
            onClick = { onScreenSelected(Screen.Chat) },
            icon = { Icon(Icons.Default.Face, contentDescription = "AI Bots") },
            label = { Text("AI Bots", fontWeight = FontWeight.Bold) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = NeonCyan,
                selectedTextColor = NeonCyan,
                indicatorColor = SlateLight,
                unselectedIconColor = TextSlate,
                unselectedTextColor = TextSlate
            ),
            modifier = Modifier.testTag("nav_ai_bots")
        )
        NavigationBarItem(
            selected = currentScreen == Screen.Tools,
            onClick = { onScreenSelected(Screen.Tools) },
            icon = { Icon(Icons.Default.Build, contentDescription = "Study Hub") },
            label = { Text("Study Hub", fontWeight = FontWeight.Bold) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = NeonCyan,
                selectedTextColor = NeonCyan,
                indicatorColor = SlateLight,
                unselectedIconColor = TextSlate,
                unselectedTextColor = TextSlate
            ),
            modifier = Modifier.testTag("nav_study_hub")
        )
        NavigationBarItem(
            selected = currentScreen == Screen.Flashcards,
            onClick = { onScreenSelected(Screen.Flashcards) },
            icon = { Icon(Icons.Default.Star, contentDescription = "Flashcards") },
            label = { Text("Flashcards", fontWeight = FontWeight.Bold) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = NeonCyan,
                selectedTextColor = NeonCyan,
                indicatorColor = SlateLight,
                unselectedIconColor = TextSlate,
                unselectedTextColor = TextSlate
            ),
            modifier = Modifier.testTag("nav_flashcards")
        )
    }
}

// ==========================================
// 1. CHAT HUB SCREEN (AI BOTS)
// ==========================================

@Composable
fun ChatHubScreen(viewModel: RytaViewModel) {
    val selectedBot by viewModel.selectedBot.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.selectedSessionId.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()

    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // Scroll to bottom on new message
    LaunchedEffect(messages.size, isGenerating) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateDark)
    ) {
        // App header & Bot selector
        HeaderSection(
            currentBot = selectedBot,
            onBotSelected = { viewModel.selectBot(it) }
        )

        // Session manager / New chat controls
        SessionManagerRow(
            sessions = sessions,
            activeSessionId = activeSessionId,
            selectedBot = selectedBot,
            onSessionSelected = { viewModel.selectSession(it) },
            onNewSession = { title -> viewModel.createNewSession(title, selectedBot) },
            onDeleteSession = { id -> viewModel.deleteSession(id) }
        )

        // Chat messages
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            if (activeSessionId == null && messages.isEmpty()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 80.dp, top = 8.dp)
                ) {
                    item {
                        WelcomeBotSplash(selectedBot) { prompt ->
                            viewModel.sendMessage(prompt)
                        }
                    }
                    if (sessions.isNotEmpty()) {
                        item {
                            RecentChatHistorySection(
                                sessions = sessions,
                                onSessionSelected = { viewModel.selectSession(it) },
                                onDeleteSession = { viewModel.deleteSession(it) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 80.dp, top = 8.dp)
                ) {
                    items(messages) { msg ->
                        MessageBubble(msg, selectedBot)
                    }

                    if (isGenerating) {
                        item {
                            TypingIndicator(selectedBot)
                        }
                    }
                }
            }
        }

        // Input controls
        ChatInputPanel(
            selectedBot = selectedBot,
            isGenerating = isGenerating,
            onSend = { text -> viewModel.sendMessage(text) }
        )
    }
}

@Composable
fun HeaderSection(
    currentBot: String,
    onBotSelected: (String) -> Unit
) {
    val bots = listOf("Gemini", "ChatGPT", "Claude", "Copilot", "DeepSeek", "Qwen", "MetaAI")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SlateDark)
            .padding(top = 16.dp, bottom = 12.dp)
    ) {
        // App brand (Bento-style header)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(NeonCyan), // Deep Purple
                    contentAlignment = Alignment.Center
                ) {
                    Text("R", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "RYTA",
                        color = WarmWhite, // Dark Charcoal
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text = "STUDENT AI HUB",
                        color = TextSlate, // Muted Slate
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }
            
            // Decorative Bento User Avatar Profile
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(SlateMedium)
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(NeonPurple) // Light Purple
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Horizontal Bot Selector Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(bots) { botName ->
                val isSelected = currentBot == botName
                val botColor = getBotThemeColor(botName)

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) SlateLight else SlateMedium
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) NeonCyan else SlateLight
                    ),
                    modifier = Modifier
                        .clickable { onBotSelected(botName) }
                        .testTag("bot_selector_$botName")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) botColor else botColor.copy(alpha = 0.6f))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = botName,
                            color = if (isSelected) WarmWhite else TextSlate,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SessionManagerRow(
    sessions: List<ChatSession>,
    activeSessionId: String?,
    selectedBot: String,
    onSessionSelected: (String?) -> Unit,
    onNewSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit
) {
    val filteredSessions = sessions.filter { it.botType == selectedBot }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SlateDark)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (filteredSessions.isEmpty()) {
                Text(
                    text = "No active $selectedBot logs",
                    color = TextSlate,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
            } else {
                // Horizontal scroll of sessions for current Bot
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        // All sessions selector button (clear active session to see splash)
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (activeSessionId == null) SlateLight else SlateMedium
                            ),
                            border = BorderStroke(1.dp, SlateLight),
                            modifier = Modifier.clickable { onSessionSelected(null) }
                        ) {
                            Text(
                                text = "New Study",
                                color = if (activeSessionId == null) NeonCyan else TextSlate,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    items(filteredSessions) { session ->
                        val isActive = session.id == activeSessionId
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActive) SlateLight else SlateMedium
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isActive) NeonCyan else SlateLight
                            ),
                            modifier = Modifier.clickable { onSessionSelected(session.id) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                Text(
                                    text = session.title,
                                    color = WarmWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = TextSlate.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onDeleteSession(session.id) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Create Session button
            Button(
                onClick = { onNewSession("Study Session ${filteredSessions.size + 1}") },
                colors = ButtonDefaults.buttonColors(containerColor = SlateMedium),
                border = BorderStroke(1.dp, SlateLight),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Session", tint = NeonCyan, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Create Log", color = WarmWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        
        HorizontalDivider(color = SlateLight, thickness = 1.dp)
    }
}

@Composable
fun WelcomeBotSplash(selectedBot: String, onShortcutClick: (String) -> Unit) {
    val bentoDetails = when (selectedBot) {
        "ChatGPT" -> BentoBotDetail(
            title = "ChatGPT-4o",
            subtitle = "General study support & tutoring",
            badge = "Primary AI",
            cardBg = NeonCyan, // Deep Purple #6750A4
            textColor = Color.White,
            iconChar = "R"
        )
        "Claude" -> BentoBotDetail(
            title = "Claude 3.5",
            subtitle = "Essay & writing specialist",
            badge = "Writing Specialist",
            cardBg = Color(0xFFEADDFF), // Bento Light Purple
            textColor = Color(0xFF21005D), // Dark Purple
            iconChar = "C"
        )
        "Gemini" -> BentoBotDetail(
            title = "Gemini Pro",
            subtitle = "Research & real-time info",
            badge = "Research Assistant",
            cardBg = Color(0xFFD0BCFF), // Bento Highlight Purple
            textColor = Color(0xFF21005D), // Dark Purple
            iconChar = "G"
        )
        "Copilot" -> BentoBotDetail(
            title = "Copilot",
            subtitle = "Coding & study resources",
            badge = "Coding & Tools",
            cardBg = SlateMedium,
            textColor = WarmWhite,
            iconChar = "M"
        )
        "DeepSeek" -> BentoBotDetail(
            title = "DeepSeek R1",
            subtitle = "Advanced math & nested reasoning logs",
            badge = "Advanced Math",
            cardBg = SlateMedium,
            textColor = WarmWhite,
            iconChar = "DS"
        )
        "Qwen" -> BentoBotDetail(
            title = "Qwen Chat",
            subtitle = "Logic, reasoning & science solver",
            badge = "Logic & Reasoning",
            cardBg = SlateMedium,
            textColor = WarmWhite,
            iconChar = "Q"
        )
        "MetaAI" -> BentoBotDetail(
            title = "Meta AI",
            subtitle = "Conversational social study guide",
            badge = "Social Insights",
            cardBg = SlateMedium,
            textColor = WarmWhite,
            iconChar = "M"
        )
        else -> BentoBotDetail(
            title = "AI Study Assistant",
            subtitle = "Always ready to assist your study",
            badge = "Helper",
            cardBg = SlateMedium,
            textColor = WarmWhite,
            iconChar = "AI"
        )
    }

    val shortcuts = when (selectedBot) {
        "ChatGPT" -> listOf("Create academic study guide for Cellular Biology", "Draft an essay structure for Hamlet's themes")
        "Claude" -> listOf("Explain the historical significance of the Magna Carta", "Contrast romanticism vs realism in literature")
        "Gemini" -> listOf("Explain photosynthesis with a memorable analogy", "Create a 30-minute revision method for Algebra")
        "Copilot" -> listOf("Cite primary sources analyzing the Great Depression", "Find academic arguments on global warming factors")
        "DeepSeek" -> listOf("Derive the quadratic formula step-by-step", "Debug this recursive Python search algorithm")
        "Qwen" -> listOf("Translate and explain this French idiom: 'C'est la vie'", "Solve and explain: Integral of x * sin(x)")
        "MetaAI" -> listOf("Give me 5 fun trivia facts about quantum physics", "Lively debate prompt: impact of AI on writing")
        else -> listOf("Explain this topic", "Generate revision plan")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        // Large Bento Card Hero
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = bentoDetails.cardBg),
            border = if (bentoDetails.cardBg == SlateMedium) BorderStroke(1.dp, SlateLight) else null,
            modifier = Modifier
                .fillMaxWidth()
                .shadow(4.dp, shape = RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Top Badge + Symbol
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (bentoDetails.cardBg == NeonCyan) Color.White.copy(alpha = 0.2f)
                                else bentoDetails.textColor.copy(alpha = 0.1f)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = bentoDetails.badge.uppercase(),
                            color = bentoDetails.textColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp
                        )
                    }

                    // Rounded letter box matching html
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (bentoDetails.cardBg == NeonCyan) Color.White else NeonCyan),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = bentoDetails.iconChar,
                            color = if (bentoDetails.cardBg == NeonCyan) NeonCyan else Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }

                // Title + Subtitle at bottom
                Column {
                    Text(
                        text = bentoDetails.title,
                        color = bentoDetails.textColor,
                        fontWeight = FontWeight.Black,
                        fontSize = 28.sp,
                        letterSpacing = (-0.5).sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = bentoDetails.subtitle,
                        color = if (bentoDetails.cardBg == NeonCyan) Color.White.copy(alpha = 0.85f) else bentoDetails.textColor.copy(alpha = 0.75f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Secondary Bento Module: Shortcuts Grid Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "SUGGESTED STUDY SHORTCUTS",
                color = NeonCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }

        // Shortcuts list as secondary grid capsules
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
        ) {
            shortcuts.forEach { prompt ->
                Card(
                    shape = RoundedCornerShape(24.dp), // Bento rounded style
                    colors = CardDefaults.cardColors(containerColor = SlateMedium),
                    border = BorderStroke(1.dp, SlateLight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onShortcutClick(prompt) }
                        .shadow(1.dp, shape = RoundedCornerShape(24.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(NeonCyan.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = prompt,
                            color = WarmWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

// Simple helper state holder for Bento Details
data class BentoBotDetail(
    val title: String,
    val subtitle: String,
    val badge: String,
    val cardBg: Color,
    val textColor: Color,
    val iconChar: String
)

@Composable
fun MessageBubble(message: ChatMessage, currentBot: String) {
    val isUser = message.sender == "user"
    val botColor = getBotThemeColor(currentBot)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        // Sender label
        Text(
            text = if (isUser) "You" else currentBot,
            color = if (isUser) NeonCyan else botColor,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )

        // Custom Bubble design
        Card(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 0.dp,
                bottomEnd = if (isUser) 0.dp else 16.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) SlateLight else SlateMedium
            ),
            border = BorderStroke(
                1.dp,
                if (isUser) SlateLight else botColor.copy(alpha = 0.3f)
            ),
            modifier = Modifier
                .widthIn(max = 320.dp)
                .shadow(4.dp, shape = RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(12.dp)
            ) {
                // If bot is DeepSeek and has a thoughtProcess log, render it inside an elegant collapsible card!
                if (!isUser && currentBot == "DeepSeek" && !message.thoughtProcess.isNullOrEmpty()) {
                    var isThoughtExpanded by remember { mutableStateOf(false) }

                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = SlateLight.copy(alpha = 0.5f)),
                        border = BorderStroke(1.dp, DeepSeekRoyal.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .clickable { isThoughtExpanded = !isThoughtExpanded }
                                .padding(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = NeonCyan,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "DeepSeek Reasoning Log",
                                        color = NeonCyan,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                        )
                                }
                                Icon(
                                    imageVector = if (isThoughtExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = TextSlate,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            if (isThoughtExpanded) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = message.thoughtProcess,
                                    color = TextSlate,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }

                // Main Message Body
                Text(
                    text = message.content,
                    color = WarmWhite,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

@Composable
fun TypingIndicator(currentBot: String) {
    val botColor = getBotThemeColor(currentBot)
    val infiniteTransition = rememberInfiniteTransition(label = "typing")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Start
    ) {
        Card(
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp),
            colors = CardDefaults.cardColors(containerColor = SlateMedium),
            border = BorderStroke(1.dp, botColor.copy(alpha = 0.3f)),
            modifier = Modifier.widthIn(max = 120.dp)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(botColor.copy(alpha = alpha)))
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(botColor.copy(alpha = alpha)))
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(botColor.copy(alpha = alpha)))
                Spacer(modifier = Modifier.width(4.dp))
                Text("typing...", color = TextSlate, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun ChatInputPanel(
    selectedBot: String,
    isGenerating: Boolean,
    onSend: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    Surface(
        color = SlateMedium,
        tonalElevation = 16.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .navigationBarsPadding()
        ) {
            // Preset Student Helper Chips Row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                val chips = listOf(
                    "🎓 Explain Concept" to "Explain the details and give an intuitive analogy for: ",
                    "📅 Revision Plan" to "Create a rigorous 3-day revision study plan for the exam topic: ",
                    "📝 Grade Writing" to "Please grade and offer constructive criticisms on my academic writing snippet: ",
                    "🧠 Quiz Me" to "Generate a 5-question multiple choice quiz on the study subject: "
                )

                items(chips) { (label, promptPrefix) ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = SlateLight),
                        modifier = Modifier.clickable {
                            text = promptPrefix
                        }
                    ) {
                        Text(
                            text = label,
                            color = WarmWhite,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Input Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Ask $selectedBot Anything...", color = TextSlate, fontSize = 13.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = WarmWhite,
                        unfocusedTextColor = WarmWhite,
                        focusedBorderColor = getBotThemeColor(selectedBot),
                        unfocusedBorderColor = SlateLight,
                        focusedContainerColor = SlateDark,
                        unfocusedContainerColor = SlateDark
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field"),
                    maxLines = 4
                )

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (isGenerating || text.trim().isEmpty()) SlateLight else getBotThemeColor(selectedBot)
                        )
                        .clickable(enabled = !isGenerating && text.trim().isNotEmpty()) {
                            onSend(text)
                            text = ""
                            focusManager.clearFocus()
                        }
                        .testTag("chat_send_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = "Send",
                        tint = if (isGenerating || text.trim().isEmpty()) TextSlate else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

// ==========================================
// 2. STUDY TOOLS WORKSTATION
// ==========================================

@Composable
fun StudyToolsScreen(viewModel: RytaViewModel) {
    val selectedBot by viewModel.selectedBot.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val flashcardStatus by viewModel.flashcardGenerationStatus.collectAsStateWithLifecycle()

    var explainerTopic by remember { mutableStateOf("") }
    var plannerTopic by remember { mutableStateOf("") }
    var plannerDays by remember { mutableStateOf("5") }
    var flashcardTopic by remember { mutableStateOf("") }

    val focusManager = LocalFocusManager.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateDark)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 80.dp)
    ) {
        item {
            Text(
                text = "RYTA Study Hub",
                color = WarmWhite,
                fontWeight = FontWeight.Black,
                fontSize = 24.sp
            )
            Text(
                text = "Specialized AI study helpers designed for college and school tasks.",
                color = TextSlate,
                fontSize = 13.sp
            )
        }

        // Google Workspace Integration Card
        item {
            GoogleWorkspaceBento(viewModel)
        }

        // Status Card for AI Flashcard generation
        if (flashcardStatus != null) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = SlateMedium),
                    border = BorderStroke(1.5.dp, NeonCyan)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = flashcardStatus!!,
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.clearFlashcardStatus() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Clear", tint = TextSlate)
                        }
                    }
                }
            }
        }

        // Tool 1: AI Instant Flashcard Generator
        item {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = SlateMedium),
                border = BorderStroke(1.dp, SlateLight)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(NeonCyan.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = NeonCyan)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("AI Study Cards Builder", color = WarmWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Enter a subject to generate 5 high-yield study flashcards.", color = TextSlate, fontSize = 11.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = flashcardTopic,
                        onValueChange = { flashcardTopic = it },
                        placeholder = { Text("e.g., Photosynthesis steps, WW2 factors", color = TextSlate, fontSize = 13.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = WarmWhite,
                            unfocusedTextColor = WarmWhite,
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = SlateLight,
                            focusedContainerColor = SlateDark,
                            unfocusedContainerColor = SlateDark
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("ai_cards_input"),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            if (flashcardTopic.trim().isNotEmpty()) {
                                viewModel.triggerGenerateAIFlashcards(flashcardTopic)
                                flashcardTopic = ""
                                focusManager.clearFocus()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        enabled = !isGenerating && flashcardTopic.trim().isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ai_cards_generate_btn")
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                        } else {
                            Text("Generate Flashcards", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Tool 2: AI Step-by-Step Concept Explainer (ELI5)
        item {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = SlateMedium),
                border = BorderStroke(1.dp, SlateLight)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(NeonPurple.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Face, contentDescription = null, tint = NeonCyan)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Deep Concept Explainer", color = WarmWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Generates simple breakdowns & memorable analogies.", color = TextSlate, fontSize = 11.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = explainerTopic,
                        onValueChange = { explainerTopic = it },
                        placeholder = { Text("e.g., Quantum Entanglement, Krebs Cycle", color = TextSlate, fontSize = 13.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = WarmWhite,
                            unfocusedTextColor = WarmWhite,
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = SlateLight,
                            focusedContainerColor = SlateDark,
                            unfocusedContainerColor = SlateDark
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("ai_explain_input"),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            if (explainerTopic.trim().isNotEmpty()) {
                                viewModel.triggerStudyExplainer(explainerTopic)
                                explainerTopic = ""
                                focusManager.clearFocus()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                        enabled = !isGenerating && explainerTopic.trim().isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ai_explain_btn")
                    ) {
                        Text("Explain Concept", color = WarmWhite, fontWeight = FontWeight.Bold) // Dark Charcoal on Violet
                    }
                }
            }
        }

        // Tool 3: AI Revision Planner
        item {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = SlateMedium),
                border = BorderStroke(1.dp, SlateLight)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(NeonPurple.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.DateRange, contentDescription = null, tint = NeonCyan)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("AI Subject Revision Planner", color = WarmWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Builds a detailed daily study grid for upcoming exams.", color = TextSlate, fontSize = 11.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = plannerTopic,
                        onValueChange = { plannerTopic = it },
                        placeholder = { Text("e.g., AP Calculus BC, SAT History", color = TextSlate, fontSize = 13.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = WarmWhite,
                            unfocusedTextColor = WarmWhite,
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = SlateLight,
                            focusedContainerColor = SlateDark,
                            unfocusedContainerColor = SlateDark
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("ai_plan_input"),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Study Window (Days):", color = WarmWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("3", "5", "7", "14").forEach { d ->
                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (plannerDays == d) NeonPurple else SlateLight
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (plannerDays == d) NeonCyan else Color.Transparent
                                    ),
                                    modifier = Modifier.clickable { plannerDays = d }
                                ) {
                                    Text(
                                        text = "$d Days",
                                        color = WarmWhite,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (plannerTopic.trim().isNotEmpty()) {
                                viewModel.triggerStudyPlanner(plannerTopic, plannerDays.toIntOrNull() ?: 5)
                                plannerTopic = ""
                                focusManager.clearFocus()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ClaudeAmber),
                        enabled = !isGenerating && plannerTopic.trim().isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ai_plan_btn")
                    ) {
                        Text("Draft Revision Plan", color = WarmWhite, fontWeight = FontWeight.Bold) // Dark Charcoal on Light Purple
                    }
                }
            }
        }
    }
}

// ==========================================
// 3. FLASHCARDS REVIEW DECK
// ==========================================

@Composable
fun FlashcardDeckScreen(viewModel: RytaViewModel) {
    val flashcards by viewModel.flashcards.collectAsStateWithLifecycle()
    var currentCardIndex by remember { mutableStateOf(0) }
    var isAnswerRevealed by remember { mutableStateOf(false) }

    var questionInput by remember { mutableStateOf("") }
    var answerInput by remember { mutableStateOf("") }
    var isAddCardExpanded by remember { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateDark)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Study Practice",
                    color = WarmWhite,
                    fontWeight = FontWeight.Black,
                    fontSize = 24.sp
                )
                Text(
                    text = "Master your flashcards via active recall.",
                    color = TextSlate,
                    fontSize = 13.sp
                )
            }

            Button(
                onClick = { isAddCardExpanded = !isAddCardExpanded },
                colors = ButtonDefaults.buttonColors(containerColor = SlateMedium),
                border = BorderStroke(1.dp, SlateLight)
            ) {
                Icon(
                    imageVector = if (isAddCardExpanded) Icons.Default.Close else Icons.Default.Add,
                    contentDescription = "Add Card",
                    tint = NeonCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Card", color = WarmWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Manual Card adder Form (expandable)
        AnimatedVisibility(visible = isAddCardExpanded) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SlateMedium),
                border = BorderStroke(1.dp, SlateLight),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Create Study Card", color = WarmWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = questionInput,
                        onValueChange = { questionInput = it },
                        placeholder = { Text("Enter study question...", color = TextSlate, fontSize = 12.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = WarmWhite,
                            unfocusedTextColor = WarmWhite,
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = SlateLight,
                            focusedContainerColor = SlateDark,
                            unfocusedContainerColor = SlateDark
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().testTag("manual_question_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = answerInput,
                        onValueChange = { answerInput = it },
                        placeholder = { Text("Enter answer/definition...", color = TextSlate, fontSize = 12.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = WarmWhite,
                            unfocusedTextColor = WarmWhite,
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = SlateLight,
                            focusedContainerColor = SlateDark,
                            unfocusedContainerColor = SlateDark
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().testTag("manual_answer_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            if (questionInput.trim().isNotEmpty() && answerInput.trim().isNotEmpty()) {
                                viewModel.addFlashcard(questionInput, answerInput)
                                questionInput = ""
                                answerInput = ""
                                isAddCardExpanded = false
                                focusManager.clearFocus()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        enabled = questionInput.trim().isNotEmpty() && answerInput.trim().isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(40.dp).testTag("save_card_button")
                    ) {
                        Text("Add to Deck", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (flashcards.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = TextSlate,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Your Flashcard Deck is empty!",
                        color = WarmWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Go to the Study Hub tab to auto-generate customized academic flashcards with AI, or click '+ Card' above to write your own!",
                        color = TextSlate,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    )
                }
            }
        } else {
            // Keep currentCardIndex bounded
            if (currentCardIndex >= flashcards.size) {
                currentCardIndex = 0
            }
            val card = flashcards[currentCardIndex]

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                // Interactive study card element with dynamic flip indicator
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isAnswerRevealed) NeonPurple.copy(alpha = 0.08f) else SlateMedium
                    ),
                    border = BorderStroke(
                        2.dp,
                        if (isAnswerRevealed) NeonPurple else SlateLight
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .shadow(8.dp, shape = RoundedCornerShape(28.dp))
                        .clickable { isAnswerRevealed = !isAnswerRevealed }
                        .testTag("study_card_surface")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Card Header indicator
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "CARD ${currentCardIndex + 1} OF ${flashcards.size}",
                                color = TextSlate,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isAnswerRevealed) NeonPurple.copy(alpha = 0.15f) else SlateLight)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (isAnswerRevealed) "ANSWER" else "QUESTION",
                                    color = if (isAnswerRevealed) NeonPurple else NeonCyan,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Core Question or Answer content
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.weight(1f)
                        ) {
                            AnimatedContent(
                                targetState = isAnswerRevealed,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
                                },
                                label = "card_flip"
                            ) { revealed ->
                                if (revealed) {
                                    Text(
                                        text = card.answer,
                                        color = WarmWhite,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 24.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                } else {
                                    Text(
                                        text = card.question,
                                        color = WarmWhite,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 26.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }
                        }

                        // Help Hint footer
                        Text(
                            text = if (isAnswerRevealed) "Tap card to see question" else "Tap card to reveal answer",
                            color = TextSlate,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            style = androidx.compose.ui.text.TextStyle(letterSpacing = 0.5.sp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Active Study Card review controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Delete active card
                IconButton(
                    onClick = {
                        viewModel.deleteFlashcard(card.id)
                        if (currentCardIndex >= flashcards.size - 1 && currentCardIndex > 0) {
                            currentCardIndex--
                        }
                        isAnswerRevealed = false
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(SlateMedium)
                        .testTag("delete_card_btn")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete Card", tint = QwenRose)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Previous card button
                    Button(
                        onClick = {
                            if (currentCardIndex > 0) currentCardIndex-- else currentCardIndex = flashcards.size - 1
                            isAnswerRevealed = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SlateMedium),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text("Prev", color = WarmWhite, fontWeight = FontWeight.Bold)
                    }

                    // Next card button
                    Button(
                        onClick = {
                            if (currentCardIndex < flashcards.size - 1) currentCardIndex++ else currentCardIndex = 0
                            isAnswerRevealed = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(44.dp).testTag("next_card_btn")
                    ) {
                        Text("Next Card", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// Helper to resolve colors matching brand guidelines
fun getBotThemeColor(botName: String): Color {
    return when (botName) {
        "ChatGPT" -> ChatGptGreen
        "Claude" -> ClaudeAmber
        "Gemini" -> GeminiBlue
        "Copilot" -> CopilotTeal
        "DeepSeek" -> DeepSeekRoyal
        "Qwen" -> QwenRose
        "MetaAI" -> MetaAiViolet
        else -> NeonCyan
    }
}

@Composable
fun GoogleWorkspaceBento(viewModel: RytaViewModel) {
    val userEmail by viewModel.userEmail.collectAsStateWithLifecycle()
    val userDisplayName by viewModel.userDisplayName.collectAsStateWithLifecycle()
    val isSearchingDrive by viewModel.isSearchingDrive.collectAsStateWithLifecycle()
    val driveFiles by viewModel.driveFiles.collectAsStateWithLifecycle()
    val driveSearchQuery by viewModel.driveSearchQuery.collectAsStateWithLifecycle()
    val isSyncingSheets by viewModel.isSyncingSheets.collectAsStateWithLifecycle()
    val sheetsSyncResult by viewModel.sheetsSyncResult.collectAsStateWithLifecycle()

    var customTokenInput by remember { mutableStateOf("") }
    var showTokenDialog by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = SlateMedium),
        border = BorderStroke(1.dp, SlateLight),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("google_workspace_bento")
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // Header Section
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE8F0FE)),
                        contentAlignment = Alignment.Center
                    ) {
                        // Styled Google Letter G
                        Text(
                            text = "G",
                            color = Color(0xFF4285F4),
                            fontWeight = FontWeight.Black,
                            fontSize = 22.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Google Drive & Sheets",
                            color = WarmWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Student Cloud Integration",
                            color = TextSlate,
                            fontSize = 11.sp
                        )
                    }
                }

                // Small Status Indicator
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (userEmail != null) Color(0xFFE6F4EA) else Color(0xFFFCE8E6))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (userEmail != null) "CONNECTED" else "DISCONNECTED",
                        color = if (userEmail != null) Color(0xFF137333) else Color(0xFFC5221F),
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (userEmail == null) {
                // DISCONNECTED / AUTHENTICATION FLOW
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SlateDark)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Access your lecture files, spreadsheets, and sync study logs directly with Google Workspace.",
                        color = TextSlate,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    Button(
                        onClick = {
                            // Automatically logs in with user's email from metadata
                            viewModel.loginWithGoogle(
                                email = "shaikriyaz2005@gmail.com",
                                name = "Shaik Riyaz",
                                token = "MOCK_TOKEN"
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("google_login_btn")
                    ) {
                        Icon(Icons.Default.AccountBox, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Connect with Google", color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Or configure developer access token",
                        color = NeonPurple,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable { showTokenDialog = true }
                            .padding(vertical = 4.dp)
                    )
                }
            } else {
                // CONNECTED STATE
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Connected User Profile Card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SlateDark)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(NeonPurple),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (userDisplayName ?: "S").take(1).uppercase(),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName ?: "Shaik Riyaz",
                                color = WarmWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = userEmail ?: "shaikriyaz2005@gmail.com",
                                color = TextSlate,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(
                            onClick = { viewModel.logoutFromGoogle() },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.ExitToApp, contentDescription = "Disconnect", tint = TextSlate)
                        }
                    }

                    // Section 1: Google Sheets Sync Bento Box
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = SlateLight.copy(alpha = 0.4f)),
                        border = BorderStroke(1.dp, SlateLight)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Send,
                                        contentDescription = null,
                                        tint = Color(0xFF0F9D58),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Google Sheets Sync",
                                        color = WarmWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Export all study chat logs, flashcard decks, and session summaries into a centralized spreadsheet store.",
                                color = TextSlate,
                                fontSize = 11.sp
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            if (isSyncingSheets) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(color = NeonCyan, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Writing columns and syncing data...", color = TextSlate, fontSize = 12.sp)
                                }
                            } else {
                                Button(
                                    onClick = { viewModel.syncDataToGoogleSheets() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F9D58)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                        .testTag("sheets_sync_btn")
                                ) {
                                    Text("Sync Active Data to Sheets", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }

                            sheetsSyncResult?.let { result ->
                                Spacer(modifier = Modifier.height(10.dp))
                                Card(
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (result.success) Color(0xFFE6F4EA) else Color(0xFFFCE8E6)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = result.message,
                                            color = if (result.success) Color(0xFF137333) else Color(0xFFC5221F),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (result.success && result.spreadsheetUrl != null) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Open Spreadsheet ↗",
                                                color = Color(0xFF1A73E8),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                modifier = Modifier
                                                    .clickable {
                                                        // Open URL action
                                                    }
                                                    .padding(vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Section 2: Google Drive File Explorer & Search
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SEARCH FILES IN GOOGLE DRIVE",
                            color = NeonCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )

                        OutlinedTextField(
                            value = driveSearchQuery,
                            onValueChange = { viewModel.updateDriveSearchQuery(it) },
                            placeholder = { Text("Search lecture notes, worksheets, PDFs...", color = TextSlate, fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSlate, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (driveSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateDriveSearchQuery("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear", tint = TextSlate, modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = WarmWhite,
                                unfocusedTextColor = WarmWhite,
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = SlateLight,
                                focusedContainerColor = SlateDark,
                                unfocusedContainerColor = SlateDark
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        if (isSearchingDrive) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = NeonCyan, modifier = Modifier.size(24.dp))
                            }
                        } else if (driveFiles.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No matching Google Drive files found", color = TextSlate, fontSize = 12.sp)
                            }
                        } else {
                            // File List Cards
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                driveFiles.take(4).forEach { file ->
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = SlateDark),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Dynamic Icon based on mimeType
                                            val iconTint = when {
                                                file.mimeType.contains("spreadsheet") -> Color(0xFF0F9D58)
                                                file.mimeType.contains("document") -> Color(0xFF4285F4)
                                                file.mimeType.contains("pdf") -> Color(0xFFDB4437)
                                                else -> NeonCyan
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(iconTint.copy(alpha = 0.15f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (file.mimeType.contains("spreadsheet")) Icons.Default.Menu
                                                                  else if (file.mimeType.contains("document")) Icons.Default.Edit
                                                                  else Icons.Default.Info,
                                                    contentDescription = null,
                                                    tint = iconTint,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.width(10.dp))

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = file.name,
                                                    color = WarmWhite,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = if (file.mimeType.contains("spreadsheet")) "Google Sheet"
                                                           else if (file.mimeType.contains("document")) "Google Doc"
                                                           else if (file.mimeType.contains("pdf")) "PDF Document"
                                                           else "Drive File",
                                                    color = TextSlate,
                                                    fontSize = 10.sp
                                                )
                                            }

                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = "Open",
                                                tint = TextSlate,
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clickable {
                                                        // Open webViewLink action
                                                    }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTokenDialog) {
        AlertDialog(
            onDismissRequest = { showTokenDialog = false },
            title = { Text("Developer Access Token", color = WarmWhite, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("If you have configured custom Google APIs, enter your OAuth Access Token here:", color = TextSlate, fontSize = 12.sp)
                    OutlinedTextField(
                        value = customTokenInput,
                        onValueChange = { customTokenInput = it },
                        placeholder = { Text("ya29.a0Ac...", color = TextSlate) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = WarmWhite,
                            unfocusedTextColor = WarmWhite,
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = SlateLight,
                            focusedContainerColor = SlateDark,
                            unfocusedContainerColor = SlateDark
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val token = customTokenInput.trim()
                        if (token.isNotEmpty()) {
                            viewModel.loginWithGoogle(
                                email = "shaikriyaz2005@gmail.com",
                                name = "Shaik Riyaz",
                                token = token
                            )
                        }
                        showTokenDialog = false
                    }
                ) {
                    Text("Set Token", color = NeonCyan, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTokenDialog = false }) {
                    Text("Cancel", color = TextSlate)
                }
            },
            containerColor = SlateMedium,
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
fun RecentChatHistorySection(
    sessions: List<ChatSession>,
    onSessionSelected: (String) -> Unit,
    onDeleteSession: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Section Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "RECENT STUDY CHATS",
                    color = NeonCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
            Text(
                text = "${sessions.size} sessions",
                color = TextSlate,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // List of past chat sessions
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            sessions.take(6).forEach { session ->
                val botColor = getBotThemeColor(session.botType)
                val formattedTime = try {
                    java.text.SimpleDateFormat("MMM dd, h:mm a", java.util.Locale.getDefault()).format(java.util.Date(session.timestamp))
                } catch (e: Exception) {
                    "Just now"
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SlateMedium),
                    border = BorderStroke(1.dp, SlateLight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSessionSelected(session.id) }
                        .testTag("recent_chat_item_${session.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Styled Bot badge inside a nice circle
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(botColor.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = session.botType.take(1).uppercase(),
                                color = botColor,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // Text content: Title and details
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.title,
                                color = WarmWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = session.botType,
                                    color = botColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = "•",
                                    color = TextSlate,
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = formattedTime,
                                    color = TextSlate,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Delete button
                        IconButton(
                            onClick = { onDeleteSession(session.id) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete study log",
                                tint = TextSlate.copy(alpha = 0.7f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Open arrow
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Open Chat",
                            tint = NeonCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
