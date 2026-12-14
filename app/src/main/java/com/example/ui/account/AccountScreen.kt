package com.example.ui.account

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.ui.theme.AgroDarkGreen
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import kotlinx.coroutines.launch

private val AccountGreen = Color(0xFF145735)
private val AccountErrorRed = Color(0xFFDC2626)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    userEmail: String,
    providers: List<Pair<String, String>>,
    isBusy: Boolean,
    onLinkEmailPassword: (String, String) -> Unit,
    onLinkGoogle: (String) -> Unit,
    onChangePassword: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val hasPasswordProvider = remember(providers) {
        providers.any { it.first == "password" }
    }

    // Section C state: Add password to current email
    var addPass by remember { mutableStateOf("") }
    var addConfirmPass by remember { mutableStateOf("") }
    var addPassError by remember { mutableStateOf<String?>(null) }

    // Section D state: Link another email + password
    var linkEmail by remember { mutableStateOf("") }
    var linkPass by remember { mutableStateOf("") }
    var linkEmailError by remember { mutableStateOf<String?>(null) }

    // Section F state: Change password
    var changePass by remember { mutableStateOf("") }
    var changeConfirmPass by remember { mutableStateOf("") }
    var changePassError by remember { mutableStateOf<String?>(null) }

    var googlePickerBusy by remember { mutableStateOf(false) }
    val effectiveBusy = isBusy || googlePickerBusy

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "حسابي",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("account_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AccountGreen)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // a) Light green info card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFECFDF5)),
                border = BorderStroke(1.dp, Color(0xFFA7F3D0))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = AccountGreen,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "بياناتك محفوظة في حسابك. إضافة بريد أو كلمة مرور أو حساب Google جديد لا تغيّر بياناتك ولا تنقلها، وتسمح لك بالدخول من أي جهاز بأي منهم.",
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = AccountGreen,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // b) Linked sign-in methods
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = AccountGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "طرق الدخول المرتبطة",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccountGreen
                        )
                    }

                    if (providers.isEmpty()) {
                        Text(
                            text = "لا توجد",
                            fontSize = 13.sp,
                            color = Color(0xFF64748B)
                        )
                    } else {
                        providers.forEach { (providerId, email) ->
                            val lineText = when (providerId) {
                                "google.com" -> "حساب Google - $email"
                                "password" -> "بريد وكلمة مرور - $email"
                                else -> "$providerId - $email"
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Text(
                                    text = lineText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF1E293B),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // c) If no password provider exists: Add password to current account
            if (!hasPasswordProvider) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.VpnKey,
                                contentDescription = null,
                                tint = AccountGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "إضافة كلمة مرور لحسابي",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = AccountGreen
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = null,
                                    tint = Color(0xFF64748B),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = userEmail.ifBlank { "-" },
                                    fontSize = 13.sp,
                                    color = Color(0xFF334155),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        CompactAccountField(
                            value = addPass,
                            onValueChange = {
                                addPass = it
                                addPassError = null
                            },
                            placeholder = "كلمة المرور الجديدة",
                            isPassword = true,
                            testTag = "account_add_password_input"
                        )

                        CompactAccountField(
                            value = addConfirmPass,
                            onValueChange = {
                                addConfirmPass = it
                                addPassError = null
                            },
                            placeholder = "تأكيد كلمة المرور",
                            isPassword = true,
                            testTag = "account_add_confirm_password_input"
                        )

                        if (addPassError != null) {
                            Text(
                                text = addPassError!!,
                                color = AccountErrorRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Button(
                            onClick = {
                                when {
                                    userEmail.isBlank() -> addPassError = "لا يوجد بريد إلكتروني مسجل للحساب"
                                    addPass.length < 6 -> addPassError = "كلمة المرور يجب ألا تقل عن 6 أحرف"
                                    addPass != addConfirmPass -> addPassError = "كلمتا المرور غير متطابقتين"
                                    else -> {
                                        addPassError = null
                                        onLinkEmailPassword(userEmail, addPass)
                                    }
                                }
                            },
                            enabled = !effectiveBusy,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccountGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("account_add_password_btn")
                        ) {
                            if (effectiveBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = "إضافة كلمة مرور",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // d) Link another email + password
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = null,
                            tint = AccountGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ربط بريد آخر بكلمة مرور",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccountGreen
                        )
                    }

                    CompactAccountField(
                        value = linkEmail,
                        onValueChange = {
                            linkEmail = it
                            linkEmailError = null
                        },
                        placeholder = "البريد الإلكتروني",
                        keyboardType = KeyboardType.Email,
                        testTag = "account_link_email_input"
                    )

                    CompactAccountField(
                        value = linkPass,
                        onValueChange = {
                            linkPass = it
                            linkEmailError = null
                        },
                        placeholder = "كلمة المرور",
                        isPassword = true,
                        testTag = "account_link_email_password_input"
                    )

                    if (linkEmailError != null) {
                        Text(
                            text = linkEmailError!!,
                            color = AccountErrorRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Button(
                        onClick = {
                            val trimmed = linkEmail.trim()
                            when {
                                trimmed.isBlank() -> linkEmailError = "يرجى إدخال البريد الإلكتروني"
                                linkPass.length < 6 -> linkEmailError = "كلمة المرور يجب ألا تقل عن 6 أحرف"
                                else -> {
                                    linkEmailError = null
                                    onLinkEmailPassword(trimmed, linkPass)
                                }
                            }
                        },
                        enabled = !effectiveBusy,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccountGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("account_link_email_btn")
                    ) {
                        if (effectiveBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = "ربط البريد",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            // e) Link another Google account
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "ربط حساب Google آخر",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccountGreen
                    )

                    OutlinedButton(
                        onClick = {
                            val clientId = try {
                                context.getString(R.string.default_web_client_id)
                            } catch (_: Throwable) {
                                Toast.makeText(context, "تعذر العثور على إعدادات Google", Toast.LENGTH_SHORT).show()
                                return@OutlinedButton
                            }
                            val signInOption = try {
                                GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
                            } catch (_: Throwable) {
                                Toast.makeText(context, "تعذر إنشاء طلب ربط Google", Toast.LENGTH_SHORT).show()
                                return@OutlinedButton
                            }
                            val request = GetCredentialRequest.Builder()
                                .addCredentialOption(signInOption)
                                .build()

                            googlePickerBusy = true
                            coroutineScope.launch {
                                try {
                                    val act = context as? Activity
                                    if (act == null) {
                                        Toast.makeText(context, "نافذة التطبيق غير متاحة حالياً", Toast.LENGTH_SHORT).show()
                                        return@launch
                                    }
                                    val result = credentialManager.getCredential(act, request)
                                    val credential = result.credential
                                    if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                                        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                                        onLinkGoogle(idToken)
                                    } else {
                                        Toast.makeText(context, "نوع بيانات الاعتماد غير متطابق", Toast.LENGTH_SHORT).show()
                                    }
                                } catch (_: GetCredentialCancellationException) {
                                    // User cancelled - ignore silently
                                } catch (_: Throwable) {
                                    Toast.makeText(context, "تعذر ربط حساب Google", Toast.LENGTH_SHORT).show()
                                } finally {
                                    googlePickerBusy = false
                                }
                            }
                        },
                        enabled = !effectiveBusy,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AccountGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("account_link_google_btn")
                    ) {
                        if (effectiveBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = AccountGreen
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = "اختيار حساب Google",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccountGreen
                        )
                    }
                }
            }

            // f) If password provider exists: Change password
            if (hasPasswordProvider) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = AccountGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "تغيير كلمة المرور",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = AccountGreen
                            )
                        }

                        CompactAccountField(
                            value = changePass,
                            onValueChange = {
                                changePass = it
                                changePassError = null
                            },
                            placeholder = "كلمة المرور الجديدة",
                            isPassword = true,
                            testTag = "account_change_password_input"
                        )

                        CompactAccountField(
                            value = changeConfirmPass,
                            onValueChange = {
                                changeConfirmPass = it
                                changePassError = null
                            },
                            placeholder = "تأكيد كلمة المرور",
                            isPassword = true,
                            testTag = "account_change_confirm_password_input"
                        )

                        if (changePassError != null) {
                            Text(
                                text = changePassError!!,
                                color = AccountErrorRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Button(
                            onClick = {
                                when {
                                    changePass.length < 6 -> changePassError = "كلمة المرور يجب ألا تقل عن 6 أحرف"
                                    changePass != changeConfirmPass -> changePassError = "كلمتا المرور غير متطابقتين"
                                    else -> {
                                        changePassError = null
                                        onChangePassword(changePass)
                                    }
                                }
                            },
                            enabled = !effectiveBusy,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccountGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("account_change_password_btn")
                        ) {
                            if (effectiveBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = "تغيير كلمة المرور",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun CompactAccountField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = if (isPassword) KeyboardType.Password else KeyboardType.Text,
    testTag: String
) {
    val focusRequester = remember { FocusRequester() }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clickable { focusRequester.requestFocus() },
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 13.sp,
                    color = Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                textStyle = TextStyle(
                    fontSize = 13.5.sp,
                    color = Color(0xFF0F172A)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag(testTag)
            )
        }
    }
}
