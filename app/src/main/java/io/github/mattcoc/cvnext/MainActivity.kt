package io.github.mattcoc.cvnext

import android.os.SystemClock
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.withContext
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings as SettingsIcon
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.materialkolor.rememberDynamicColorScheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val target = mutableStateOf<String?>(null)
    private val targetAccount = mutableStateOf<String?>(null)
    private val locked = mutableStateOf(false)
    private var leftAt = 0L
    private var lockOn: () -> Boolean = { false }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { enableEdgeToEdge() }
        val api = Api(applicationContext)
        val settings = Settings(applicationContext)
        Notifier.channels(this)
        Notifier.schedule(this, settings.alerts)
        Evening.schedule(this, settings)
        target.value = intent?.getStringExtra("section")
        targetAccount.value = intent?.getStringExtra("account")
        // Solo nella versione di sviluppo: apre direttamente una schermata, per gli screenshot automatici.
        val debuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val debugScreen = if (debuggable) intent?.getStringExtra("debugScreen") else null
        if (debuggable) intent?.getIntExtra("debugMode", -1)?.takeIf { it >= 0 }?.let { settings.update(mode = it) }
        if (debuggable) intent?.getIntExtra("debugStyle", -1)?.let { AppStyle.entries.getOrNull(it) }?.let { settings.updateStyle(it) }
        if (debuggable) intent?.getStringExtra("debugSeed")?.let { name -> seeds.firstOrNull { it.second == name }?.let { settings.update(seed = it.first) } }
        lockOn = { debugScreen == null && settings.lock && AppLock.available(this) }
        locked.value = savedInstanceState?.getBoolean("locked") ?: lockOn()
        setContent {
            AppTheme(settings) {
                Backdrop(Modifier.fillMaxSize()) {
                    // Negli screenshot si vedono anche le spunte dei compiti.
                    CompositionLocalProvider(LocalDone provides remember { DoneStore(applicationContext, "debug") }) {
                    when (debugScreen) {
                        "settings" -> SettingsScreen(settings) { finish() }
                        "grades" -> Box(Modifier.statusBarsPadding()) { GradesScreen(DebugData.grades, DebugData.periods) }
                        "today" -> Box(Modifier.fillMaxSize()) {
                            Box(Modifier.statusBarsPadding().padding(start = if (LocalWide.current) 100.dp else 0.dp)) {
                                TodayScreen(
                                    "Marco Rossi", School("Istituto Tecnico", "Padova PD"), DebugData.lessons, DebugData.grades, DebugData.agenda,
                                    DebugData.absences, emptyList(), {}, {}, null, {}, {}
                                ) {}
                            }
                            if (LocalWide.current) SideRail(Section.Oggi, Modifier.statusBarsPadding()) {}
                            else FloatingNavBar(Section.Oggi, Modifier.align(Alignment.BottomCenter)) {}
                        }
                        "day", "guide" -> Box(Modifier.fillMaxSize()) {
                            Box(Modifier.statusBarsPadding().padding(start = if (LocalWide.current) 100.dp else 0.dp)) {
                                DayScreen(DebugData.lessons, DebugData.grades, DebugData.agenda, DebugData.absences, DebugData.reminders)
                            }
                            if (LocalWide.current) SideRail(Section.Giornata, Modifier.statusBarsPadding()) {}
                            else FloatingNavBar(Section.Giornata, Modifier.align(Alignment.BottomCenter)) {}
                            if (debugScreen == "guide") GuideOverlay({}, start = 2) {}
                        }
                        "invite" -> Box(Modifier.fillMaxSize()) {
                            Box(Modifier.statusBarsPadding().padding(start = if (LocalWide.current) 100.dp else 0.dp)) {
                                TodayScreen(
                                    "Marco Rossi", School("Istituto Tecnico", "Padova PD"), DebugData.lessons, DebugData.grades, DebugData.agenda,
                                    DebugData.absences, emptyList(), {}, {}, null, {}, {}
                                ) {}
                            }
                            if (LocalWide.current) SideRail(Section.Oggi, Modifier.statusBarsPadding()) {}
                            else FloatingNavBar(Section.Oggi, Modifier.align(Alignment.BottomCenter)) {}
                            NotificationInvite(settings) {}
                        }
                        "absences" -> Box(Modifier.statusBarsPadding()) { AbsencesScreen(DebugData.absences) }
                        "payments" -> SubScreen("PagOnline", {}) {
                            PaymentsScreen(
                                listOf(
                                    Charge("1", "Contributo volontario a.s. 2026/27", "50,00", "0,00", LocalDate.now().plusDays(20).toString(), false),
                                    Charge("2", "Uscita didattica a Venezia", "35,00", "0,00", LocalDate.now().minusDays(3).toString(), false),
                                    Charge("3", "Assicurazione scolastica", "8,50", "8,50", LocalDate.now().minusDays(30).toString(), true)
                                )
                            ) {}
                        }
                        "tests" -> SubScreen("Verifiche e interrogazioni", {}) { TestsScreen(DebugData.agenda, DebugData.lessons) }
                        "agenda" -> Box(Modifier.statusBarsPadding()) { AgendaScreen(DebugData.agenda, "Tutto", DebugData.lessons) {} }
                        "subject" -> SubjectSheet("Matematica", DebugData.grades.filter { it.subject == "Matematica" }, DebugData.periods) {}
                        else -> Box(Modifier.fillMaxSize()) {
                            App(api, settings, target, targetAccount)
                            if (locked.value) LockScreen { AppLock.unlock(this@MainActivity) { locked.value = false } }
                        }
                    }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        leftAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        if (leftAt > 0 && SystemClock.elapsedRealtime() - leftAt > AppLock.GRACE_MS && lockOn()) locked.value = true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("locked", locked.value)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        targetAccount.value = intent.getStringExtra("account")
        target.value = intent.getStringExtra("section")
    }
}

@Composable
fun AppTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = when (settings.mode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val seeded = rememberDynamicColorScheme(Color(if (settings.seed == 0) seeds[1].first else settings.seed), dark, false)
    val base = if (settings.seed == 0 && Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else seeded
    val colors = styledColors(settings.style, base, dark)
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let {
            WindowCompat.getInsetsController(it, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme = colors, shapes = styledShapes(settings.style), typography = styledTypography(settings.style)) {
        CompositionLocalProvider(
            LocalStyle provides settings.style, LocalDark provides dark,
            LocalWide provides (LocalConfiguration.current.screenWidthDp >= 600), content = content
        )
    }
}

@Composable
fun App(api: Api, settings: Settings, target: MutableState<String?>, targetAccount: MutableState<String?>) {
    val appContext = LocalContext.current
    var crash by remember { mutableStateOf(CrashLog.pending(appContext)) }
    crash?.let { details ->
        val close = { CrashLog.clear(appContext); crash = null }
        AlertDialog(
            onDismissRequest = close,
            title = { Text("L'app si è chiusa") },
            text = { Text("L'ultima volta CV Next si è chiusa per un errore. Vuoi aprire una segnalazione su GitHub con i dettagli tecnici? Potrai rileggerla prima di inviarla.") },
            confirmButton = { TextButton({ openLink(appContext, issueUrl(appContext, "L'app si è chiusa", details)); close() }) { Text("Segnala") } },
            dismissButton = { TextButton(close) { Text("Ignora") } }
        )
    }
    var current by remember { mutableStateOf(api.current) }
    var adding by remember { mutableStateOf(false) }
    val appScope = rememberCoroutineScope()
    // Il widget mostra i compiti dell'account attivo: va aggiornato quando si cambia account.
    val widget = { appScope.launch { runCatching { HomeworkWidget.refresh(appContext) } }; Unit }
    LaunchedEffect(targetAccount.value) {
        targetAccount.value?.let { key ->
            if (key != current && api.accounts.any { it.key == key }) {
                api.switchTo(key)
                current = key
            }
        }
        targetAccount.value = null
    }
    val screen = if (current == null || adding) "login" else current!!
    AnimatedContent(
        screen,
        transitionSpec = { (fadeIn(tween(400)) + scaleIn(initialScale = 0.92f)) togetherWith (fadeOut(tween(200)) + scaleOut(targetScale = 1.05f)) },
        label = "app"
    ) { s ->
        if (s == "login") Login(api, if (current != null) ({ adding = false }) else null) { adding = false; current = api.current; widget() }
        else key(s) {
            Home(
                api, settings, target, targetAccount.value,
                onSwitch = { api.switchTo(it); current = it; widget() },
                onAdd = { adding = true },
                onLogout = { api.logout(); current = api.current; widget() }
            )
        }
    }
}

private fun Exception.text() = (this as? ApiException)?.message ?: "Nessuna connessione. Controlla internet e riprova."

@Composable
fun Login(api: Api, onBack: (() -> Unit)?, onDone: () -> Unit) {
    var user by rememberSaveable { mutableStateOf("") }
    var pass by rememberSaveable { mutableStateOf("") }
    var show by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var choices by remember { mutableStateOf<List<Student>?>(null) }
    val canSubmit = !loading && user.isNotBlank() && pass.isNotEmpty()
    onBack?.let { BackHandler(onBack = it) }
    val login: (Student?) -> Unit = { student ->
        scope.launch {
            loading = true
            error = null
            try {
                api.login(user, pass, student)
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ChoiceNeeded) {
                choices = e.choices
            } catch (e: Exception) {
                error = e.text()
            }
            loading = false
        }
    }
    val submit: () -> Unit = { if (canSubmit) login(null) }
    choices?.let { list ->
        AlertDialog(
            onDismissRequest = { choices = null },
            confirmButton = {},
            dismissButton = { TextButton({ choices = null }) { Text("Annulla") } },
            title = { Text("Scegli lo studente") },
            text = {
                Column {
                    Text("Al tuo account sono collegati più studenti. Puoi aggiungere gli altri dopo, con \"Aggiungi account\".", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    list.forEach { st ->
                        ListItem(
                            headlineContent = { Text(st.name.ifBlank { st.ident }) },
                            supportingContent = st.school.takeIf { it.isNotBlank() }?.let { { Text(it) } },
                            leadingContent = { Avatar(st.name.ifBlank { st.ident }) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable { choices = null; login(st) }
                        )
                    }
                }
            }
        )
    }
    Box(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        onBack?.let { IconButton(it, Modifier.padding(8.dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Indietro") } }
        // Sui tablet il modulo resta largo come su un telefono, al centro
        Column(
            Modifier.fillMaxHeight().widthIn(max = 480.dp).fillMaxWidth().align(Alignment.TopCenter).verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
        ) {
            Text("CV Next", Modifier.appear(0), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(
                if (onBack != null) "Aggiungi un altro account" else "Accedi con le stesse credenziali del registro elettronico",
                Modifier.appear(1), color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                user, { user = it.trim(); error = null }, Modifier.fillMaxWidth().appear(2),
                label = { Text("Codice utente o email") }, singleLine = true, isError = error != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
            )
            OutlinedTextField(
                pass, { pass = it; error = null }, Modifier.fillMaxWidth().appear(3),
                label = { Text("Password") }, singleLine = true, isError = error != null,
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton({ show = !show }) {
                        Icon(if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (show) "Nascondi password" else "Mostra password")
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() })
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(submit, Modifier.fillMaxWidth().height(52.dp).appear(4), enabled = canSubmit) {
                if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Accedi")
            }
            Column(Modifier.fillMaxWidth().appear(5), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text("Le credenziali restano cifrate solo sul tuo telefono", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("App non ufficiale. Non affiliata a Gruppo Spaggiari Parma S.p.A.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

class Res<T>(private val load: suspend () -> T) {
    var data by mutableStateOf<T?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set

    suspend fun refresh() {
        loading = true
        error = null
        // Se il caricamento viene annullato (si cambia schermata) non deve restare la rotellina per sempre.
        try {
            if (data == null) try {
                data = withContext(CacheOnly) { load() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
            try {
                data = load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.text()
            }
        } finally {
            loading = false
        }
    }
}

/** [inBar] falso: la sezione si apre da Home e da Funzioni ma non ha un tasto nella barra in basso. */
enum class Section(val label: String, val icon: ImageVector, val selected: ImageVector, val inBar: Boolean = true) {
    Oggi("Home", Icons.Outlined.Home, Icons.Rounded.Home),
    Giornata("Giornata", Icons.Outlined.Today, Icons.Rounded.Today),
    Voti("Voti", Icons.Outlined.Grade, Icons.Rounded.Grade),
    Agenda("Agenda", Icons.Outlined.CalendarMonth, Icons.Rounded.CalendarMonth, inBar = false),
    Bacheca("Bacheca", Icons.Outlined.Campaign, Icons.Rounded.Campaign),
    Funzioni("Funzioni", Icons.Outlined.Apps, Icons.Rounded.Apps)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Home(api: Api, settings: Settings, target: MutableState<String?>, pendingAccount: String?, onSwitch: (String) -> Unit, onAdd: () -> Unit, onLogout: () -> Unit) {
    var section by rememberSaveable { mutableStateOf(Section.Oggi) }
    var agendaFilter by rememberSaveable { mutableStateOf("Tutto") }
    var menu by remember { mutableStateOf(false) }
    val stack = remember { mutableStateListOf<Page>() }
    var depth by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var today by remember { mutableStateOf(LocalDate.now()) }
    val lessons = remember { Res { LocalDate.now().let { api.lessons(it.minusDays(30), it) } } }
    val grades = remember { Res { api.grades() } }
    val agenda = remember { Res { api.agenda() } }
    val yearAgenda = remember { Res { schoolYear().let { (from, to) -> api.agenda(from, to, "/agenda/year") } } }
    val charges = remember { Res { api.charges() } }
    val lastYear = remember { Res { api.lastYearGrades() } }
    val absences = remember { Res { api.absences() } }
    val notices = remember { Res { api.notices() } }
    val notes = remember { Res { api.notes() } }
    val didactics = remember { Res { api.didactics() } }
    val documents = remember { Res { api.documents() } }
    val periods = remember { Res { api.periods() } }
    val school = remember { Res { api.school() } }
    val payments = remember { Res { api.payments() } }
    val loadAll = { listOf(lessons, grades, agenda, absences, notices, periods, school, payments).forEach { scope.launch { it.refresh() } } }
    var loadedAt by remember { mutableLongStateOf(0L) }
    // All'apertura e quando si torna sull'app dopo un po' (o il giorno dopo) i dati si ricaricano e "oggi" si aggiorna.
    LifecycleResumeEffect(Unit) {
        val now = System.currentTimeMillis()
        if (LocalDate.now() != today || now - loadedAt > 15 * 60_000L) {
            today = LocalDate.now()
            loadedAt = now
            loadAll()
        }
        onPauseOrDispose { }
    }
    val context = LocalContext.current
    var update by remember { mutableStateOf<Release?>(null) }
    val reminders = remember { ReminderStore(context) }
    LaunchedEffect(Unit) { if (settings.autoUpdate) update = Updater.dailyCheck(context) }
    // Finita la guida, invita ad attivare le notifiche se manca qualcosa (permesso, risparmio batteria).
    var invite by remember { mutableStateOf(false) }
    LaunchedEffect(settings.guideDone) { if (settings.guideDone) invite = Invite.due(context, settings) }
    // Da una notifica di un altro account: la sezione la apre la Home di quell'account, dopo il cambio.
    val mine = remember { api.current }
    var noticeReload by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(target.value, pendingAccount, notices.data, notices.loading) {
        if (pendingAccount != null || api.current != mine) return@LaunchedEffect
        val t = target.value ?: return@LaunchedEffect
        when {
            // Da una notifica della Bacheca: apre la circolare appena arriva l'elenco aggiornato.
            t.startsWith("notice:") -> {
                if (section != Section.Bacheca) { stack.clear(); section = Section.Bacheca }
                val n = notices.data?.firstOrNull { "${it.id}" == t.removePrefix("notice:") }
                if (n == null) {
                    // Non c'è ancora: ricarica la Bacheca una volta, poi lascia perdere.
                    if (!notices.loading) {
                        if (noticeReload != t) { noticeReload = t; scope.launch { notices.refresh() } } else target.value = null
                    }
                    return@LaunchedEffect
                }
                stack.add(Page.NoticePage(n))
            }
            // Scorciatoie dell'icona dell'app.
            t == "Tests" -> { stack.clear(); stack.add(Page.Tests) }
            t == "Compiti" -> { stack.clear(); agendaFilter = "Compiti"; section = Section.Agenda }
            // Dalle notifiche: materiale dei docenti, note e pagamenti si aprono direttamente.
            t == "Didactics" -> { stack.clear(); section = Section.Funzioni; stack.add(Page.Didactics) }
            t == "Notes" -> { stack.clear(); section = Section.Funzioni; stack.add(Page.Notes) }
            t == "Payments" -> { stack.clear(); stack.add(Page.Payments) }
            t == "Agenda" -> { stack.clear(); agendaFilter = "Tutto"; section = Section.Agenda }
            else -> Section.entries.firstOrNull { it.name == t }?.let { stack.clear(); section = it }
        }
        target.value = null
    }
    BackHandler(section != Section.Oggi && stack.isEmpty()) { section = Section.Oggi }
    val done = remember { DoneStore(context, api.current) { scope.launch { runCatching { HomeworkWidget.refresh(context) } } } }
    val seen = remember { SeenGrades(context, api.current) }
    LaunchedEffect(grades.data) { grades.data?.let { seen.start(it) } }
    val fresh = grades.data?.let { seen.fresh(it) }.orEmpty()
    val badges = mapOf(Section.Voti to fresh.size, Section.Bacheca to notices.data.orEmpty().count { !it.read })
    CompositionLocalProvider(LocalDone provides done, LocalNewGrades provides fresh, LocalBadges provides badges) {
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        AnimatedContent(
                            section.label,
                            transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut()) },
                            label = "title"
                        ) { Text(it, fontWeight = FontWeight.SemiBold) }
                    },
                    navigationIcon = {
                        if (!section.inBar) IconButton({ section = Section.Oggi }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Indietro") }
                    },
                    actions = {
                        IconButton({ stack.add(Page.Preferences) }) { Icon(Icons.Rounded.SettingsIcon, "Impostazioni") }
                        IconButton({ menu = true }, Modifier.semantics { contentDescription = "Account e profilo" }) { Avatar(api.name) }
                    }
                )
            }
        ) { padding ->
            val wide = LocalWide.current
            Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
                AnimatedContent(
                    section,
                    Modifier.fillMaxSize().padding(start = if (wide) 100.dp else 0.dp),
                    transitionSpec = {
                        (fadeIn(tween(220, delayMillis = 90)) + scaleIn(tween(220, delayMillis = 90), initialScale = 0.96f)) togetherWith
                            fadeOut(tween(90))
                    },
                    label = "section"
                ) { s ->
                    key(today) { when (s) {
                        Section.Oggi -> Refreshable(lessons, grades, agenda, absences) {
                            TodayScreen(
                                api.name, school.data, lessons.data!!, grades.data!!, agenda.data!!, absences.data!!, payments.data.orEmpty(),
                                { section = it }, { stack.add(Page.Payments) },
                                update, { stack.add(Page.Preferences) }, { update = null },
                                api.accounts.firstOrNull { it.key == api.current }?.let { Mentions.names(context, it) }.orEmpty(),
                                { stack.add(Page.Tests) }
                            ) { stack.add(Page.Absences) }
                        }
                        Section.Giornata -> Refreshable(lessons, grades, agenda, absences) {
                            DayScreen(
                                lessons.data!!, grades.data!!, agenda.data!!, absences.data!!,
                                reminders.of(api.current), { date, text -> api.current?.let { reminders.add(it, date, text) } }, { reminders.remove(it) }
                            )
                        }
                        Section.Voti -> {
                            // Uscendo dalla scheda Voti quelli nuovi diventano visti.
                            DisposableEffect(Unit) { onDispose { grades.data?.let { seen.markSeen(it) } } }
                            Refreshable(grades) { GradesScreen(grades.data!!, periods.data.orEmpty()) }
                        }
                        Section.Agenda -> Refreshable(agenda) { AgendaScreen(agenda.data!!, agendaFilter, lessons.data.orEmpty()) { agendaFilter = it } }
                        Section.Bacheca -> Refreshable(notices) {
                            NoticesScreen(notices.data!!, { stack.add(Page.NoticePage(it)) }) { list, progress ->
                                // Una alla volta, come se si aprissero: Classeviva non ha un "segna tutte".
                                // Gira nello scope della Home, così non si interrompe se la Bacheca si ridisegna.
                                scope.async {
                                    var failed = 0
                                    list.forEachIndexed { i, n ->
                                        if (runCatching { api.readNotice(n) }.isFailure) failed++
                                        progress(i + 1)
                                    }
                                    Notifier.dismiss(context, Alert.Notices, api.current, list.map { "${it.id}" })
                                    scope.launch { notices.refresh() }
                                    failed
                                }.await()
                            }
                        }
                        Section.Funzioni -> FunctionsScreen({ stack.add(it) }, { agendaFilter = "Compiti"; section = Section.Agenda }) {
                            if (it == Section.Agenda) agendaFilter = "Tutto"
                            section = it
                        }
                    } }
                }
                if (wide) SideRail(section, Modifier.align(Alignment.TopStart)) { section = it }
                else FloatingNavBar(section, Modifier.align(Alignment.BottomCenter)) { section = it }
            }
        }
        val back: () -> Unit = { stack.removeLastOrNull() }
        AnimatedContent(
            stack.lastOrNull(),
            transitionSpec = {
                val forward = targetState != null && (initialState == null || stack.size > depth)
                depth = stack.size
                if (forward) (slideInHorizontally(tween(320)) { it / 3 } + fadeIn(tween(240))) togetherWith fadeOut(tween(160))
                else fadeIn(tween(200)) togetherWith (slideOutHorizontally(tween(260)) { it / 3 } + fadeOut(tween(200)))
            },
            label = "page"
        ) { p ->
            if (p != null) Backdrop(Modifier.fillMaxSize()) {
                when (p) {
                    is Page.NoticePage -> {
                        LaunchedEffect(p.notice.id) { Notifier.dismiss(context, Alert.Notices, api.current, listOf("${p.notice.id}")) }
                        NoticeScreen(api, p.notice) { back(); scope.launch { notices.refresh() } }
                    }
                    is Page.FilePage -> FileScreen(p.title, p.file, back)
                    is Page.Web -> WebScreen(api, p.title, p.url, back)
                    Page.Absences -> SubScreen("Assenze", back) { Refreshable(absences) { AbsencesScreen(absences.data!!) } }
                    Page.Notes -> SubScreen("Note", back) { Lazy(notes) { NotesScreen(api, notes.data!!) { scope.launch { notes.refresh() } } } }
                    Page.Didactics -> SubScreen("File dei docenti", back) { Lazy(didactics) { DidacticsScreen(api, didactics.data!!) { stack.add(it) } } }
                    Page.Documents -> SubScreen("Scrutini", back) { Lazy(documents) { DocumentsScreen(api, documents.data!!) { stack.add(it) } } }
                    Page.Lessons -> SubScreen("Lezioni", back) { Refreshable(lessons) { LessonsScreen(lessons.data!!) } }
                    Page.Payments -> SubScreen("PagOnline", back) {
                        Lazy(charges) { PaymentsScreen(charges.data!!) { stack.add(Page.Web("PagOnline", WebLinks.payments)) } }
                    }
                    Page.LastYear -> SubScreen("Anno ${schoolYear().first.year - 1}/${schoolYear().first.year % 100}", back, actions = {
                        IconButton({ stack.add(Page.Web("Anno precedente", WebLinks.lastYear)) }) {
                            Icon(Icons.Rounded.Language, "Apri il registro web dell'anno precedente")
                        }
                    }) {
                        Lazy(lastYear) {
                            if (lastYear.data!!.isEmpty()) Message("Nessun voto trovato per l'anno precedente. Con il pulsante in alto apri il registro web di quell'anno.")
                            else GradesScreen(lastYear.data!!, emptyList())
                        }
                    }
                    Page.Tests -> SubScreen("Verifiche e interrogazioni", back) {
                        Lazy(yearAgenda) {
                            TestsScreen(
                                yearAgenda.data!!, lessons.data.orEmpty(),
                                api.accounts.firstOrNull { it.key == api.current }?.let { Mentions.names(context, it) }.orEmpty()
                            )
                        }
                    }
                    Page.Preferences -> SettingsScreen(settings, api, back)
                }
            }
        }
        if (!settings.guideDone) GuideOverlay({ stack.clear(); section = it }) { settings.updateGuide(true) }
    }
    }
    if (invite) NotificationInvite(settings) { invite = false }
    if (menu) AccountSheet(
        api, school.data, { menu = false }, { menu = false; onSwitch(it) }, { menu = false; onAdd() },
        { menu = false; onLogout() }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSheet(api: Api, school: School?, onDismiss: () -> Unit, onSwitch: (String) -> Unit, onAdd: () -> Unit, onLogout: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val clear = ListItemDefaults.colors(containerColor = Color.Transparent)
    ModalBottomSheet(onDismiss) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(24.dp, 8.dp, 24.dp, 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(api.name, 64.dp, Modifier.appear(0))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.appear(1)) {
                    Text(api.name.pretty(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(api.uid, color = c.onSurfaceVariant)
                    school?.let {
                        Text(listOf(it.name, it.city).filter(String::isNotBlank).joinToString(" · "), style = MaterialTheme.typography.labelLarge, color = c.primary)
                    }
                }
            }
            HorizontalDivider(Modifier.padding(horizontal = 24.dp))
            Text("Account", Modifier.padding(24.dp, 16.dp, 24.dp, 4.dp), style = MaterialTheme.typography.titleSmall, color = c.primary)
            api.accounts.forEachIndexed { i, a ->
                val active = a.key == api.current
                ListItem(
                    headlineContent = { Text(a.name.pretty()) },
                    supportingContent = { Text(if (active) "In uso" else "Tocca per passare a questo account") },
                    leadingContent = { Avatar(a.name) },
                    trailingContent = if (active) { { Icon(Icons.Rounded.Check, null, tint = c.primary) } } else null,
                    colors = clear,
                    modifier = Modifier.appear(i + 2).clickable(enabled = !active) { onSwitch(a.key) }.padding(horizontal = 8.dp)
                )
            }
            ListItem(
                headlineContent = { Text("Aggiungi account") },
                leadingContent = { Icon(Icons.Rounded.PersonAdd, null) },
                colors = clear,
                modifier = Modifier.appear(7).clickable(onClick = onAdd).padding(horizontal = 8.dp)
            )
            HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            ListItem(
                headlineContent = { Text("Esci da questo account", color = c.error) },
                leadingContent = { Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = c.error) },
                colors = clear,
                modifier = Modifier.appear(8).clickable(onClick = onLogout).padding(horizontal = 8.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Refreshable(vararg res: Res<*>, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val retry: () -> Unit = { res.forEach { scope.launch { it.refresh() } } }
    val ready = res.all { it.data != null }
    PullToRefreshBox(ready && res.any { it.loading }, retry, Modifier.fillMaxSize()) {
        val error = res.firstNotNullOfOrNull { it.error }
        when {
            ready && error != null -> Column(Modifier.fillMaxSize()) {
                OfflineBanner(error, retry)
                Box(Modifier.weight(1f)) { content() }
            }
            ready -> content()
            error != null -> Message(error, retry)
            else -> LoadingState()
        }
    }
}

@Composable
fun OfflineBanner(error: String, retry: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(16.dp, 4.dp, 16.dp, 4.dp).clip(MaterialTheme.shapes.medium)
        .background(MaterialTheme.colorScheme.secondaryContainer).clickable(onClick = retry).padding(14.dp, 10.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    Icon(Icons.Rounded.CloudOff, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
    Spacer(Modifier.width(10.dp))
    Column(Modifier.weight(1f)) {
        Text("Dati dell'ultimo aggiornamento", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
        Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
    Text("Riprova", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

@Composable
fun Lazy(res: Res<*>, content: @Composable () -> Unit) {
    LaunchedEffect(res) { if (res.data == null && !res.loading) res.refresh() }
    Refreshable(res, content = content)
}

/** Schermata coperta finché non si sblocca con impronta, volto o codice. */
@Composable
fun LockScreen(unlock: () -> Unit) {
    LaunchedEffect(Unit) { unlock() }
    BackHandler { }
    Backdrop(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { }) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            Icon(Icons.Rounded.Lock, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Text("CV Next è bloccata", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Button(unlock) {
                Icon(Icons.Rounded.Fingerprint, null)
                Spacer(Modifier.width(8.dp))
                Text("Sblocca")
            }
        }
    }
}
