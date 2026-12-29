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
import androidx.compose.ui.platform.LocalUriHandler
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
    val showing = remember { Request() }
    fun run(block: suspend () -> Unit) {
        scope.launch { request.run(block) }
    }

    val value = settings.value
    val profile = account.profile
    Page(strings.profile, onBack) {
        ProfileFields(
            strings.yourName, value.name, value.avatar, value.wonAvatars,
            onName = { settings.update { copy(name = it) } },
            onAvatar = { settings.update { copy(avatar = it) } },
        )
        if (profile != null) MedalShelf(profile, showing) { scope.launch { showing.run { account.showMedal(it) } } }
        SectionTitle(strings.account)
        if (profile == null) SignIn(account, request, ::run) else SignedIn(account, profile, request, ::run)
    }

    if (profile != null && !account.settled && !account.creatingPasskey) {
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

private enum class Entry { Passkey, NewAccount, NoPasskeyHere }

/** The passkey is the way in; the email creates the account, or recovers it where the passkey is missing. */
@Composable
private fun ColumnScope.SignIn(account: Account, request: Request, run: (suspend () -> Unit) -> Unit) {
    val strings = LocalStrings.current
    var entry by rememberSaveable { mutableStateOf(Entry.Passkey) }
    fun open(next: Entry) {
        entry = next
        request.error = null
    }
    if (entry == Entry.Passkey) {
        AccountCard(strings.accountHint) {
            BigButton(strings.signIn, YatzoIcons.Key, enabled = !request.running) { run(account::signInWithPasskey) }
            BigButton(strings.createAccount, YatzoIcons.AddPerson, main = false, enabled = !request.running) { open(Entry.NewAccount) }
        }
        ErrorText(request.error)
        TextButton({ open(Entry.NoPasskeyHere) }, Modifier.align(Alignment.CenterHorizontally), !request.running) {
            Text(strings.noPasskeyHere)
        }
    } else {
        EmailEntry(
            if (entry == Entry.NewAccount) strings.createAccountHint else strings.noPasskeyHint,
            account, request, run, onCancel = { open(Entry.Passkey) },
        )
    }
}

@Composable
private fun ColumnScope.EmailEntry(
    hint: String,
    account: Account,
    request: Request,
    run: (suspend () -> Unit) -> Unit,
    onCancel: () -> Unit,
) {
    val strings = LocalStrings.current
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var sent by rememberSaveable { mutableStateOf(false) }
    if (!sent) {
        AccountCard(hint) {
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
    } else {
        AccountCard(strings.codeSent(email)) {
            YatzoTextField(
                code, { typed -> code = typed.filter { it in '0'..'9' }.take(CODE_LENGTH) }, strings.code,
                Modifier.fillMaxWidth(), KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            BigButton(strings.confirmCode, YatzoIcons.Key, enabled = code.length == CODE_LENGTH && !request.running) {
                run { account.signIn(email, code, strings.languageTag) }
            }
        }
    }
    ErrorText(request.error)
    TextButton(
        {
            request.error = null
            if (sent) sent = false else onCancel()
        },
        Modifier.align(Alignment.CenterHorizontally),
        !request.running,
    ) { Text(if (sent) strings.changeEmail else strings.cancel) }
}

/** One item, which opens everything about the account. */
@Composable
private fun ColumnScope.SignedIn(account: Account, profile: Profile, request: Request, run: (suspend () -> Unit) -> Unit) {
    val strings = LocalStrings.current
    var open by rememberSaveable { mutableStateOf(false) }
    ActionItem(profile.email, YatzoIcons.Mail, 0, 1, strings.accountActions, opens = true) {
        request.error = null
        open = true
    }
    if (!open) AccountError(request)
    if (profile.passkeys.isEmpty()) {
        Spacer(Modifier.height(12.dp))
        AccountCard(strings.passkeyHint) {
            BigButton(strings.addPasskey, YatzoIcons.Key, enabled = !request.running) { run(account::addPasskey) }
        }
    }
    if (open) AccountSheet(account, profile, request, run) { open = false }
}

/** Here a passkey can only fail to be created. */
@Composable
private fun ColumnScope.AccountError(request: Request) =
    ErrorText(request.error?.let { if (it == "passkey_failed" || it == "passkey_refused") "passkey_not_created" else it })

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AccountSheet(
    account: Account,
    profile: Profile,
    request: Request,
    run: (suspend () -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val links = LocalUriHandler.current
    var removing by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }
    FullSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 8.dp)) {
            Text(strings.account, style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(profile.email, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        }
        AccountError(request)
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            val count = profile.passkeys.size + 1
            profile.passkeys.forEachIndexed { index, passkey ->
                val name = strings.passkeyOf(formatDate(passkey.createdAt, strings.languageTag))
                SegmentedListItem(
                    shapes = ListItemDefaults.segmentedShapes(index, count),
                    verticalAlignment = Alignment.CenterVertically,
                    colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
                    leadingContent = { Icon(YatzoIcons.Key, null) },
                    trailingContent = { IconButton({ removing = passkey.id }) { Icon(YatzoIcons.Close, strings.remove(name)) } },
                ) { Text(name) }
            }
            ActionItem(strings.addPasskey, YatzoIcons.Add, count - 1, count, enabled = !request.running) { run(account::addPasskey) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            val first = if (profile.admin) 1 else 0
            if (profile.admin) ActionItem(strings.adminPage, YatzoIcons.Person, 0, 3, opens = true) { links.openUri(account.adminUrl) }
            ActionItem(strings.signOut, YatzoIcons.Exit, first, first + 2, enabled = !request.running) { run(account::signOut) }
            ActionItem(strings.deleteAccount, YatzoIcons.Delete, first + 1, first + 2, enabled = !request.running, danger = true) { deleting = true }
        }
    }

    removing?.let { id ->
        Confirm(strings.removePasskeyQuestion, strings.removePasskey, { removing = null }) { run { account.removePasskey(id) } }
    }
    if (deleting) Confirm(strings.deleteQuestion, strings.deleteAccount, { deleting = false }) { run(account::delete) }
}
