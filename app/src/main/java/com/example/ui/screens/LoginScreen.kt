package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Account
import com.example.ui.components.KrasDarkSurfaceButton
import com.example.ui.components.KrasGoldPrimaryButton
import com.example.ui.components.KrasLogo
import com.example.ui.theme.*

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    savedAccounts: List<Account>,
    onSelectAccount: (Account) -> Unit,
    onDemoLogin: () -> Unit,
    onPerformLogin: (serverUrl: String, user: String, pass: String, (Boolean, String?) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    isArabic: Boolean = true
) {
    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val focusManager = LocalFocusManager.current
    val isM3uUrl = remember(serverUrl) {
        com.example.data.api.M3uPlaylistParser.isM3uPlaylistUrl(serverUrl.trim())
    }

    val submitLogin = {
        val trimmedUrl = serverUrl.trim()
        val trimmedUser = username.trim()
        val trimmedPass = password.trim()
        val missingRequiredFields = if (isM3uUrl) {
            trimmedUrl.isBlank()
        } else {
            trimmedUrl.isBlank() || trimmedUser.isBlank() || trimmedPass.isBlank()
        }
        if (missingRequiredFields) {
            errorMessage = if (isM3uUrl) {
                if (isArabic) "يرجى إدخال رابط قائمة M3U صحيح." else "Please enter a valid M3U playlist URL."
            } else {
                if (isArabic) "يرجى إدخال رابط السيرفر واسم المستخدم وكلمة المرور (أو لصق رابط .m3u مباشر)."
                else "Please enter Server URL, Username, and Password (or paste a direct .m3u URL)."
            }
        } else {
            isSubmitting = true
            errorMessage = null
            onPerformLogin(trimmedUrl, trimmedUser, trimmedPass) { success, error ->
                isSubmitting = false
                if (success) {
                    onLoginSuccess()
                } else {
                    errorMessage = error ?: if (isArabic) {
                        "فشل الاتصال. يرجى التأكد من رابط السيرفر وبيانات الحساب."
                    } else {
                        "Connection failed. Please verify server URL and credentials."
                    }
                }
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = LuxuryGold,
        unfocusedBorderColor = OledHairline,
        focusedContainerColor = OledBlack,
        unfocusedContainerColor = OledBlack,
        focusedLabelColor = LuxuryGold,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = LuxuryGold
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("login_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Spacer(modifier = Modifier.height(22.dp))

                KrasLogo(
                    height = 42.dp,
                    modifier = Modifier.testTag("login_brand_logo")
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (isArabic) "تسجيل الدخول" else "Sign In",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (isM3uUrl) {
                        if (isArabic) "تم اكتشاف قائمة M3U • اسم المستخدم وكلمة المرور اختياريان"
                        else "M3U Playlist Detected • Username & Password Optional"
                    } else {
                        if (isArabic) "متوافق مع Xtream Codes وقوائم M3U"
                        else "Xtream Codes & M3U Playlist Compatible"
                    },
                    color = if (isM3uUrl) AccentEmerald else LuxuryGoldText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(24.dp))

                if (errorMessage != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF241111))
                            .border(0.8.dp, KrasErrorRed.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Error",
                            tint = LuxuryGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = errorMessage!!,
                            color = Color.White,
                            fontSize = 12.5.sp
                        )
                    }
                }

                // Pure Black & Gold Form Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(OledSurface)
                        .border(0.8.dp, OledHairline, RoundedCornerShape(20.dp))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(15.dp)
                ) {
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text(if (isArabic) "رابط السيرفر أو M3U" else "Server URL") },
                        placeholder = { Text("http://provider.tv:8080", color = TextMuted) },
                        leadingIcon = {
                            Icon(Icons.Default.Cloud, contentDescription = "Server URL", tint = LuxuryGold)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_server_url_input")
                    )

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text(if (isArabic) "اسم المستخدم" else "Username") },
                        placeholder = { Text(if (isArabic) "أدخل اسم المستخدم" else "Enter Xtream username", color = TextMuted) },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = "Username", tint = LuxuryGold)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_username_input")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(if (isArabic) "كلمة المرور" else "Password") },
                        placeholder = { Text(if (isArabic) "أدخل كلمة المرور" else "Enter Xtream password", color = TextMuted) },
                        leadingIcon = {
                            Icon(Icons.Default.Lock, contentDescription = "Password", tint = LuxuryGold)
                        },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle password visibility",
                                    tint = LuxuryGoldMuted
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                submitLogin()
                            }
                        ),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_password_input")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Gold Gradient Primary Connect Button
                    if (isSubmitting) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .clip(RoundedCornerShape(50))
                                .background(LuxuryGold),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = KrasOnGold,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    } else {
                        KrasGoldPrimaryButton(
                            text = if (isArabic) "اتصال وتسجيل الدخول" else "Connect & Sign In",
                            icon = Icons.Default.Login,
                            onClick = submitLogin,
                            height = 54.dp,
                            cornerRadius = 50.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_submit_button")
                        )
                    }

                    KrasDarkSurfaceButton(
                        text = if (isArabic) "تجربة الوضع الاستعراضي" else "Try Demo Mode",
                        icon = Icons.Default.PlayCircleOutline,
                        trailingLabel = if (isArabic) "تجربة" else "Demo",
                        onClick = onDemoLogin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_demo_button")
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Saved User Profiles / Accounts
            if (savedAccounts.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isArabic) "الحسابات المحفوظة" else "Saved Accounts",
                            color = LuxuryGoldText,
                            fontSize = 14.sp,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                items(savedAccounts, key = { it.id }) { acc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(OledSurface)
                            .border(
                                0.8.dp,
                                if (acc.isActive) LuxuryGold else OledHairline,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelectAccount(acc) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (acc.isActive) LuxuryGold else LuxuryGoldBadgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = if (acc.isActive) KrasOnGold else LuxuryGold,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = acc.name,
                                    color = Color.White,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = acc.serverUrl,
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        if (acc.isActive) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(LuxuryGold)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (isArabic) "نشط" else "ACTIVE",
                                    color = KrasOnGold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
