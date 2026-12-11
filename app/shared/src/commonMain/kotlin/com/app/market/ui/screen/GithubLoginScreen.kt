package com.app.market.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.market.domain.repository.GithubAccountRepository
import com.app.market.resources.Res
import com.app.market.resources.profile_github_sign_in_local
import com.app.market.resources.profile_github_sign_in_token
import com.app.market.resources.profile_github_signing_in
import com.app.market.resources.profile_github_title
import com.app.market.resources.profile_github_token
import com.app.market.resources.profile_github_token_help
import com.app.market.resources.profile_github_token_hint
import com.app.market.resources.profile_github_username
import com.app.market.resources.profile_github_username_hint
import com.app.market.resources.profile_github_why_body
import com.app.market.resources.profile_github_why_title
import com.app.market.resources.profile_sign_in_failed
import com.app.market.resources.profile_signed_in_as
import com.app.market.ui.component.EdgeFadeScaffold
import com.app.market.ui.theme.AppRadius
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * GitHub 账号登录。
 *
 * 用 Personal Access Token 而不是 OAuth 跳转：客户端里不存任何 Client Secret，
 * 用户自己在 GitHub 生成只读 token 粘贴进来即可，token 只保存在本机。
 *
 * 配色跟随全站主题（浅色/深色自动适配），不再使用碎片动画背景。
 */
@Composable
fun GithubLoginScreen(
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
) {
    val repository = koinInject<GithubAccountRepository>()
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    EdgeFadeScaffold(
        title = stringResource(Res.string.profile_github_title),
        onBack = onBack,
    ) { innerPadding, backdropModifier ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(backdropModifier)
                .verticalScroll(rememberScrollState())
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding(),
                )
                .padding(horizontal = 12.dp)
                .padding(top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
                cornerRadius = AppRadius.card,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(Res.string.profile_github_why_title),
                        color = MiuixTheme.colorScheme.onSurface,
                        style = MiuixTheme.textStyles.main.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = stringResource(Res.string.profile_github_why_body),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.body2.copy(lineHeight = 20.sp),
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
                cornerRadius = AppRadius.card,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FieldLabel(stringResource(Res.string.profile_github_username))
                    InputField(
                        value = username,
                        onValueChange = { username = it },
                        placeholder = stringResource(Res.string.profile_github_username_hint),
                    )
                    FieldLabel(stringResource(Res.string.profile_github_token))
                    InputField(
                        value = token,
                        onValueChange = { token = it },
                        placeholder = stringResource(Res.string.profile_github_token_hint),
                    )
                    Text(
                        text = stringResource(Res.string.profile_github_token_help),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.body2.copy(lineHeight = 18.sp),
                    )
                    if (message.isNotBlank()) {
                        Text(
                            text = message,
                            color = MiuixTheme.colorScheme.primary,
                            style = MiuixTheme.textStyles.body2.copy(lineHeight = 18.sp),
                        )
                    }
                }
            }

            val signedInTemplate = stringResource(Res.string.profile_signed_in_as, "__LOGIN__")
            val signInFailedText = stringResource(Res.string.profile_sign_in_failed)

            PrimaryAction(
                text = if (loading) {
                    stringResource(Res.string.profile_github_signing_in)
                } else {
                    stringResource(Res.string.profile_github_sign_in_token)
                },
                enabled = !loading && token.isNotBlank(),
                onClick = {
                    loading = true
                    message = ""
                    scope.launch {
                        val result = repository.signInWithToken(token)
                        loading = false
                        result.fold(
                            onSuccess = { account ->
                                message = signedInTemplate.replace("__LOGIN__", account.login)
                                onSignedIn()
                            },
                            onFailure = { error ->
                                message = error.message ?: signInFailedText
                            },
                        )
                    }
                },
            )

            SecondaryAction(
                text = stringResource(Res.string.profile_github_sign_in_local),
                enabled = !loading && username.isNotBlank(),
                onClick = {
                    scope.launch {
                        repository.signInLocally(username)
                        onSignedIn()
                    }
                },
            )
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        color = MiuixTheme.colorScheme.onSurface,
        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
    )
}

@Composable
private fun InputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .border(1.dp, MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f), shape)
            .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.main,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MiuixTheme.textStyles.main.copy(color = MiuixTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PrimaryAction(text: String, enabled: Boolean, onClick: () -> Unit) {
    val primary = MiuixTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(AppRadius.card))
            .background(if (enabled) primary else primary.copy(alpha = 0.35f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) {
                MiuixTheme.colorScheme.onPrimary
            } else {
                MiuixTheme.colorScheme.onSurfaceVariantSummary
            },
            style = MiuixTheme.textStyles.main.copy(fontWeight = FontWeight.Medium),
        )
    }
}

@Composable
private fun SecondaryAction(text: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = if (enabled) {
                MiuixTheme.colorScheme.primary
            } else {
                MiuixTheme.colorScheme.onSurfaceVariantSummary
            },
            style = MiuixTheme.textStyles.body2,
        )
    }
}
