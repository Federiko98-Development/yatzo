package it.federicoraponi.yatzo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import it.federicoraponi.yatzo.account.Account
import it.federicoraponi.yatzo.account.Profile
import it.federicoraponi.yatzo.designsystem.YatzoIcons
import it.federicoraponi.yatzo.designsystem.YatzoTextField
import it.federicoraponi.yatzo.formatDate
import it.federicoraponi.yatzo.game.SettingsStore
import it.federicoraponi.yatzo.ui.lobby.ProfileFields
import kotlinx.coroutines.launch

private const val CODE_LENGTH = 6

/** Name and symbol, which work without an account too, then the account. */
@Composable
fun ProfileScreen(account: Account, settings: SettingsStore, onBack: () -> Unit) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val request = remember { Request() }
    fun run(block: suspend () -> Unit) {
        scope.launch { request.run(block) }
    }

    val value = settings.value
    val profile = account.profile
    Page(strings.profile, onBack) {
        ProfileFields(
            strings.yourName, value.name, value.avatar, value.golden,
            onName = { settings.update { copy(name = it) } },
            onAvatar = { settings.update { copy(avatar = it) } },
        )
        SectionTitle(strings.account)
        if (profile == null) SignIn(account, request, ::run) else SignedIn(account, profile, request, ::run)
    }

    if (profile != null && !account.settled) {
        AlertDialog(
            onDismissRequest = {}, // both answers are fine, but one is needed
            confirmButton = {
                TextButton({ run { account.settleImport(add = true) } }, enabled = !request.running) { Text(strings.importYes) }
            },
            dismissButton = {
                TextButton({ run { account.settleImport(add = false) } }, enabled = !request.running) { Text(strings.importNo) }
            },
            text = {
                Column {
                    Text(strings.importQuestion, style = MaterialTheme.typography.bodyLarge)
                    ErrorText(request.error)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AccountCard(text: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        colors = CardDefaults.cardColors(colors.primaryContainer, colors.onPrimaryContainer),
    ) {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            content()
        }
    }
}

@Composable
private fun ColumnScope.SignIn(account: Account, request: Request, run: (suspend () -> Unit) -> Unit) {
    val strings = LocalStrings.current
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var sent by rememberSaveable { mutableStateOf(false) }
    if (!sent) {
        AccountCard(strings.accountHint) {
            YatzoTextField(
                email, { email = it.trim() }, strings.email, Modifier.fillMaxWidth(),
                KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Email),
            )
            BigButton(strings.sendCode, YatzoIcons.Mail, enabled = '@' in email && !request.running) {
                run {
                    account.sendCode(email, strings.languageTag)
                    code = ""
                    sent = true
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        BigButton(strings.signInWithPasskey, YatzoIcons.Key, main = false, enabled = !request.running) {
            run(account::signInWithPasskey)
        }
    } else {
        AccountCard(strings.codeSent(email)) {
            YatzoTextField(
                code, { typed -> code = typed.filter { it in '0'..'9' }.take(CODE_LENGTH) }, strings.code,
                Modifier.fillMaxWidth(), KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            BigButton(strings.signIn, YatzoIcons.Enter, enabled = code.length == CODE_LENGTH && !request.running) {
                run { account.signIn(email, code, strings.languageTag) }
            }
        }
        TextButton(
            {
                sent = false
                request.error = null
            },
            Modifier.align(Alignment.CenterHorizontally),
        ) { Text(strings.changeEmail) }
    }
    ErrorText(request.error)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColumnScope.SignedIn(account: Account, profile: Profile, request: Request, run: (suspend () -> Unit) -> Unit) {
    val strings = LocalStrings.current
    var removing by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright)
    val count = profile.passkeys.size + 1

    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(0, count),
        colors = colors,
        leadingContent = { Icon(YatzoIcons.Mail, null) },
        supportingContent = { Text(strings.signedInHint) },
    ) { Text(profile.email) }
    profile.passkeys.forEachIndexed { index, passkey ->
        val name = strings.passkeyOf(formatDate(passkey.createdAt, strings.languageTag))
        SegmentedListItem(
            shapes = ListItemDefaults.segmentedShapes(index + 1, count),
            verticalAlignment = Alignment.CenterVertically,
            colors = colors,
            leadingContent = { Icon(YatzoIcons.Key, null) },
            trailingContent = { IconButton({ removing = passkey.id }) { Icon(YatzoIcons.Close, strings.remove(name)) } },
        ) { Text(name) }
    }
    ErrorText(request.error)
    Spacer(Modifier.height(12.dp))
    if (profile.passkeys.isEmpty()) {
        AccountCard(strings.passkeyHint) {
            BigButton(strings.addPasskey, YatzoIcons.Key, enabled = !request.running) { run(account::addPasskey) }
        }
    } else {
        BigButton(strings.addPasskey, YatzoIcons.Key, main = false, enabled = !request.running) { run(account::addPasskey) }
    }
    Spacer(Modifier.height(12.dp))
    TextButton({ run(account::signOut) }, Modifier.align(Alignment.CenterHorizontally), !request.running) {
        Text(strings.signOut)
    }
    TextButton({ deleting = true }, Modifier.align(Alignment.CenterHorizontally), !request.running) {
        Text(strings.deleteAccount, color = MaterialTheme.colorScheme.error)
    }

    removing?.let { id ->
        Confirm(strings.removePasskeyQuestion, strings.removePasskey, { removing = null }) { run { account.removePasskey(id) } }
    }
    if (deleting) Confirm(strings.deleteQuestion, strings.deleteAccount, { deleting = false }) { run(account::delete) }
}
