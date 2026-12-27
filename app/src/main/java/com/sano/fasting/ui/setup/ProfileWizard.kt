package com.sano.fasting.ui.setup

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.UnitSystem
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.CadenceSchedule
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.GlucoseUnit
import com.sano.fasting.domain.LifeStage
import com.sano.fasting.domain.ProfilePlan
import com.sano.fasting.notify.NotificationHelper
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.InnerPiece
import com.sano.fasting.ui.components.PieceGroup
import com.sano.fasting.ui.components.SanoIconWell
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SnapGap
import com.sano.fasting.ui.components.VitaIcon
import com.sano.fasting.ui.components.VitaPicture
import com.sano.fasting.ui.components.VitaScene
import com.sano.fasting.ui.health.MedicationSheet
import com.sano.fasting.ui.theme.Hue
import com.sano.fasting.ui.theme.LocalSimpleMode
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private const val START_CM = 165.0
private const val START_KG = 68.0
private const val WELCOME = -1

/** Setup, one question per screen. [onClose] is null on first start, when there is nothing to go back to. */
@Composable
fun ProfileWizard(vm: SanoViewModel, s: UserSettings, onClose: (() -> Unit)?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val card by vm.emergencyCard.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val meds by vm.medications.collectAsStateWithLifecycle()
    val cycle by vm.cycleEntries.collectAsStateWithLifecycle()

    var draftJson by rememberSaveable { mutableStateOf<String?>(null) }
    var touched by rememberSaveable { mutableStateOf(false) }
    // Saved data arrives a moment after opening; keep refreshing the starting point until the first answer.
    val start = Draft.from(s, profile, card, weights.lastOrNull()?.kg, meds.isNotEmpty())
    val d = remember(draftJson, if (touched) null else start) { draftJson?.takeIf { touched }?.let { Json.decodeFromString<Draft>(it) } ?: start }
    fun set(next: Draft) { touched = true; draftJson = Json.encodeToString(Draft.serializer(), next) }

    val askNotifications = remember { !NotificationHelper.canNotify(context) }
    val hadCycle = remember(cycle.isEmpty()) { cycle.isNotEmpty() }
    val questions = d.questions(hadCycle, askNotifications)
    /** Position by name, so adding or removing questions never loses the place. */
    var at by rememberSaveable { mutableStateOf(if (onClose == null) "welcome" else questions.first().name) }
    val index = when (at) { "welcome" -> WELCOME; "done" -> questions.size; else -> questions.indexOfFirst { it.name == at }.coerceAtLeast(0) }
    fun open(i: Int) { at = when { i < 0 -> "welcome"; i >= questions.size -> "done"; else -> questions[i].name } }
    var addMedicine by remember { mutableStateOf(false) }

    fun next(from: Draft = d) {
        val list = from.questions(hadCycle, askNotifications)
        val here = list.indexOfFirst { it.name == at }
        at = list.getOrNull(here + 1)?.name ?: "done"
    }
    /** For single-choice questions: show the choice, then move on by itself. */
    fun choose(value: Draft) { set(value); scope.launch { delay(350); next(value) } }
    fun finish() { vm.saveProfile(d.answers(s, profile, card)); onClose?.invoke() }

    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { next() }
    val canGoBack = index > 0 || (index == 0 && onClose == null)
    BackHandler(enabled = canGoBack || onClose != null) { if (canGoBack) open(index - 1) else onClose?.invoke() }

    val large = LocalDensity.current.fontScale >= 1.3f || LocalSimpleMode.current

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        val current = questions.getOrNull(index)
        if (current != null) TopRow(questions, current, onBack = if (canGoBack) ({ open(index - 1) }) else null, onClose = onClose, onSkip = { next() })
        AnimatedContent(
            targetState = at,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                fun pos(k: String) = when (k) { "welcome" -> WELCOME; "done" -> 99; else -> Question.valueOf(k).ordinal }
                val dir = if (pos(targetState) >= pos(initialState)) 1 else -1
                (slideInHorizontally(tween(260)) { it * dir / 4 } + fadeIn(tween(200))) togetherWith (slideOutHorizontally(tween(220)) { -it * dir / 4 } + fadeOut(tween(140)))
            },
            label = "question",
        ) { key ->
            val q = Question.entries.firstOrNull { it.name == key }
            BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
                val room = maxHeight
                Column(
                    Modifier.verticalScroll(rememberScrollState()).heightIn(min = room).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (q != null) {
                        val (title, hint) = wording(q, d)
                        // Short questions get a big picture; long lists keep it small so the answers fit without scrolling.
                        val long = q in setOf(Question.CONDITIONS, Question.LAST_PERIOD, Question.CHECKUP, Question.DOCTOR, Question.PRESSURE, Question.SUGAR, Question.BORN, Question.LOOK)
                        QuestionCard(q.hue, title, hint, if (room < 560.dp) 84.dp else if (large || q == Question.CONDITIONS) 96.dp else if (long) 120.dp else 210.dp) { h ->
                            if (q == Question.WHO) VitaScene("person_care", Modifier.align(Alignment.BottomCenter).size(h * 1.44f, h))
                            else VitaIcon(q.icon, q.hue, Modifier.align(Alignment.Center), size = h * 0.66f, onFill = true)
                        }
                    } else VitaPicture(if (key == "done") "all_done" else "welcome", Modifier.padding(top = 24.dp).size(if (large || room < 560.dp) 130.dp else 220.dp).align(Alignment.CenterHorizontally))
                    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when {
                            key == "welcome" -> Welcome()
                            key == "done" -> Done(d, meds.size)
                            q != null -> Body(q, d, medCount = meds.size, set = ::set, choose = ::choose, next = { next() }, addMedicine = { addMedicine = true })
                        }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            when (index) {
                WELCOME -> {
                    TextButton(onClick = { vm.saveProfile(Draft.from(s, profile, card, null, meds.isNotEmpty()).answers(s, profile, card)) }, Modifier.height(56.dp)) { Text("Skip", style = MaterialTheme.typography.titleMedium) }
                    SanoPrimaryButton("Let's begin", onClick = { open(0) }, modifier = Modifier.weight(1f), height = 64.dp)
                }
                questions.size -> SanoPrimaryButton(if (onClose == null) "Open VitaSync" else "Save", onClick = ::finish, modifier = Modifier.fillMaxWidth(), height = 64.dp)
                else -> {
                    val q = questions[index]
                    if (q == Question.REMINDERS && Build.VERSION.SDK_INT >= 33) {
                        SanoPrimaryButton("Allow reminders", onClick = { notifications.launch(Manifest.permission.POST_NOTIFICATIONS) }, modifier = Modifier.weight(1f), height = 64.dp)
                    } else if (q in singleChoice && !answered(q, d)) {
                        // Tapping an answer moves on, so a Next button would only do the same as Skip.
                        Text("Tap an answer", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).heightIn(min = 64.dp).wrapContentHeight())
                    } else SanoPrimaryButton("Next", onClick = {
                        // Next accepts the height or weight on show, even if the ruler was not moved. Skip leaves it unanswered.
                        val shown = when (q) {
                            Question.HEIGHT -> d.copy(heightCm = d.heightCm ?: START_CM)
                            Question.WEIGHT -> d.copy(weightKg = d.weightKg ?: START_KG)
                            else -> d
                        }
                        set(shown); next(shown)
                    }, modifier = Modifier.weight(1f), height = 64.dp)
                }
            }
        }
    }

    if (addMedicine) MedicationSheet(null, onDismiss = { addMedicine = false }, onSave = { vm.saveMed(it); addMedicine = false })
}

/** The question as a snapped card: picture above, words below. */
@Composable
private fun QuestionCard(hue: Hue, title: String, hint: String?, height: Dp, picture: @Composable BoxScope.(Dp) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(SnapGap)) {
    Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(28.dp, 28.dp, 6.dp, 6.dp)).background(hue.colors.fill)) { picture(height - 14.dp) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp, 6.dp, 28.dp, 28.dp)).background(MaterialTheme.colorScheme.surface).padding(20.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite })
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Back, one capsule per chapter that fills as its questions are done, and Skip. */
@Composable
private fun TopRow(questions: List<Question>, q: Question, onBack: (() -> Unit)?, onClose: (() -> Unit)?, onSkip: () -> Unit) {
    val at = questions.indexOf(q)
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onBack != null) SanoIconWell(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack)
        if (onClose != null) SanoIconWell(Icons.Rounded.Close, "Close without saving", onClick = onClose)
        Row(
            Modifier.weight(1f).clearAndSetSemantics { contentDescription = "${q.chapter.title}. Question ${at + 1} of ${questions.size}" },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Chapter.entries.forEach { ch ->
                val own = questions.filter { it.chapter == ch }
                val done by animateFloatAsState(own.count { questions.indexOf(it) <= at } / own.size.coerceAtLeast(1).toFloat(), tween(260), label = "chapter")
                Box(Modifier.weight(1f).height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(Modifier.fillMaxWidth(done).fillMaxHeight().clip(CircleShape).background(ch.hue.colors.fill))
                }
            }
        }
        Text("${q.chapter.ordinal + 1} of ${Chapter.entries.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics {})
        TextButton(onClick = onSkip, Modifier.heightIn(min = 48.dp)) { Text("Skip", style = MaterialTheme.typography.labelLarge) }
    }
}

/** Questions with one answer, which move on by themselves. */
private val singleChoice = setOf(Question.WHO, Question.SEX, Question.LAST_PERIOD, Question.MEDICINES, Question.PRESSURE, Question.SUGAR, Question.SUGAR_UNIT, Question.EXERCISE, Question.DOCTOR, Question.CHECKUP)

private fun answered(q: Question, d: Draft) = when (q) {
    Question.SEX -> d.sex.isNotEmpty()
    Question.LAST_PERIOD -> d.lastPeriodDaysAgo != null
    Question.MEDICINES -> d.takesMedicines != null
    Question.PRESSURE -> d.bpPerWeek != null
    Question.SUGAR -> d.sugarPerWeek != null
    Question.EXERCISE -> d.workoutsPerWeek != null
    Question.DOCTOR -> d.doctorVisits != null
    Question.CHECKUP -> d.checkupMonthsAgo != null
    else -> true
}

private fun wording(q: Question, d: Draft): Pair<String, String?> {
    val o = d.other
    val they = d.name.trim().ifBlank { "they" }
    fun ask(me: String, other: String) = if (o) other else me
    return when (q) {
        Question.WHO -> "Who is VitaSync for?" to "It keeps one person's health on this phone."
        Question.NAME -> ask("What should we call you?", "What's their name?") to null
        Question.BORN -> ask("When were you born?", "When were they born?") to "Age decides which check-ups are worth knowing about."
        Question.SEX -> ask("Which care should we include?", "Which care should we include?") to "Used only to show health topics that fit."
        Question.STAGES -> ask("What would help you?", "What would help $they?") to "Choose any that fit."
        Question.LAST_PERIOD -> "When did the last period start?" to "A guess is fine."
        Question.CYCLE_LENGTH -> "How long is a usual cycle?" to "From the first day of one period to the first day of the next."
        Question.HEIGHT -> ask("How tall are you?", "How tall are they?") to null
        Question.WEIGHT -> ask("What do you weigh?", "What do they weigh?") to null
        Question.CONDITIONS -> ask("Are you living with any of these?", "Do they live with any of these?") to "Choose any that fit, or just tap Next."
        Question.ALLERGIES -> "Any allergies?" to "This goes on the emergency card."
        Question.MEDICINES -> ask("Do you take regular medicines?", "Do they take regular medicines?") to "Including vitamins, drops and inhalers."
        Question.PRESSURE -> "How often is blood pressure checked?" to "We'll remind you on those days."
        Question.SUGAR -> "How often is blood sugar checked?" to "We'll remind you on those days."
        Question.SUGAR_UNIT -> "Which unit does the sugar meter show?" to "A typical reading looks like one of these."
        Question.EXERCISE -> ask("How many days a week do you exercise?", "How many days a week do they exercise?") to "Walking counts."
        Question.DOCTOR -> ask("How often do you see a doctor?", "How often do they see a doctor?") to "We'll remind you when the next visit is due."
        Question.CHECKUP -> "When was the last full check-up?" to "Blood tests, blood pressure, the lot."
        Question.CONTACT -> "Who should be called in an emergency?" to "One tap on the emergency card opens the dialler."
        Question.LOOK -> "Which is easier to read?" to "You can switch at any time under More."
        Question.REMINDERS -> "Can we remind you?" to "Without permission, medicine reminders stay silent."
    }
}

@Composable
private fun ColumnScope.Body(q: Question, d: Draft, medCount: Int, set: (Draft) -> Unit, choose: (Draft) -> Unit, next: () -> Unit, addMedicine: () -> Unit) {
    val hue = q.hue
    val imperial = d.units == UnitSystem.IMPERIAL
    when (q) {
        Question.WHO -> {
            AnswerTile("Me", hue, d.forWhom == "me", "person") { choose(d.copy(forWhom = "me")) }
            AnswerTile("Someone I care for", hue, d.other, "family", "A parent, partner or relative") { choose(d.copy(forWhom = "other")) }
        }
        Question.NAME -> Field(d.name, "Name", next) { set(d.copy(name = it.take(30))) }
        Question.BORN -> BirthYearPicker(d.birthYear, hue) { set(d.copy(birthYear = it)) }
        Question.SEX -> {
            AnswerTile("Women's health", hue, d.sex == "female", "womens_health", iconHue = Hue.WOMEN) { choose(d.copy(sex = "female")) }
            AnswerTile("Men's health", hue, d.sex == "male", "mens_health", iconHue = Hue.MEN) { choose(d.copy(sex = "male")) }
            AnswerTile("Let me choose topics", hue, d.sex == "other", "settings") { choose(d.copy(sex = "other")) }
        }
        Question.STAGES -> {
            fun flip(k: String) = set(d.copy(stages = if (k in d.stages) d.stages - k else d.stages + k))
            AnswerTile("Periods and hygiene", hue, LifeStage.PERIODS in d.stages, "pad", "Predictions, supplies and change reminders", multi = true) { flip(LifeStage.PERIODS) }
            AnswerTile("Pregnancy", hue, LifeStage.PREGNANT in d.stages, "pregnancy", multi = true) { flip(LifeStage.PREGNANT) }
            AnswerTile("Menopause", hue, LifeStage.MENOPAUSE in d.stages, "menopause", multi = true) { flip(LifeStage.MENOPAUSE) }
        }
        Question.LAST_PERIOD -> TileGrid(listOf("Today" to 0, "3 days ago" to 3, "1 week ago" to 7, "2 weeks ago" to 14, "3 weeks ago" to 21, "4 weeks ago" to 28)) { (label, days) ->
            AnswerTile(label, hue, d.lastPeriodDaysAgo == days) { choose(d.copy(lastPeriodDaysAgo = days)) }
        }
        Question.CYCLE_LENGTH -> Ruler(d.cycleLength.toDouble(), 21.0, 45.0, 1.0, hue, "days", { "${it.toInt()}" }) { set(d.copy(cycleLength = it.toInt())) }
        Question.HEIGHT -> {
            UnitSwitch(listOf("cm", "feet"), if (imperial) 1 else 0) { set(d.copy(units = if (it == 1) UnitSystem.IMPERIAL else UnitSystem.METRIC)) }
            val cm = d.heightCm ?: START_CM
            if (imperial) Ruler(cm / 2.54, 48.0, 84.0, 1.0, hue, "", { "${it.toInt() / 12} ft ${it.toInt() % 12} in" }, major = 12, tickLabel = { "${it.toInt() / 12} ft" }) { set(d.copy(heightCm = it * 2.54)) }
            else Ruler(cm, 120.0, 215.0, 1.0, hue, "cm", { "${it.toInt()}" }) { set(d.copy(heightCm = it)) }
        }
        Question.WEIGHT -> {
            UnitSwitch(listOf("kg", "lb"), if (imperial) 1 else 0) { set(d.copy(units = if (it == 1) UnitSystem.IMPERIAL else UnitSystem.METRIC)) }
            val kg = d.weightKg ?: START_KG
            if (imperial) Ruler(Format.weightValue(kg, d.units), 60.0, 450.0, 1.0, hue, "lb", { "${it.toInt()}" }) { set(d.copy(weightKg = Format.weightToKg(it, d.units))) }
            else Ruler(kg, 30.0, 200.0, 0.5, hue, "kg", { "%.1f".format(it) }) { set(d.copy(weightKg = it)) }
        }
        Question.CONDITIONS -> {
            val icons = mapOf("bp" to ("heart_pressure" to Hue.HEART), "diabetes" to ("blood_sugar" to Hue.SUGAR), "heart" to ("pulse" to Hue.HEART), "cholesterol" to ("lab" to Hue.LABS),
                "thyroid" to ("thyroid" to Hue.LABS), "kidney" to ("kidney" to Hue.LABS), "lungs" to ("oxygen" to Hue.WATER), "joints" to ("bones" to Hue.SENIOR))
            TileGrid(ProfilePlan.conditions) { (key, label) ->
                val (icon, iconHue) = icons.getValue(key)
                AnswerTile(label, hue, key in d.conditions, icon, multi = true, iconHue = iconHue, stacked = true) {
                    set(d.copy(conditions = if (key in d.conditions) d.conditions - key else d.conditions + key))
                }
            }
        }
        Question.ALLERGIES -> {
            Field(d.allergies, "For example penicillin or peanuts", next) { set(d.copy(allergies = it)) }
            AnswerTile("No known allergies", hue, d.allergies == "None known") { choose(d.copy(allergies = "None known")) }
        }
        Question.MEDICINES -> {
            AnswerTile(if (medCount > 0) "Add another medicine" else "Yes, add one now", hue, d.takesMedicines == true && medCount > 0, "pill",
                if (medCount > 0) "$medCount added so far" else "Name, dose and times") { set(d.copy(takesMedicines = true)); addMedicine() }
            AnswerTile("Yes, I'll add them later", hue, d.takesMedicines == true && medCount == 0) { choose(d.copy(takesMedicines = true)) }
            if (medCount == 0) AnswerTile("No", hue, d.takesMedicines == false) { choose(d.copy(takesMedicines = false)) }
        }
        Question.PRESSURE -> Often(d.bpPerWeek, hue) { choose(d.copy(bpPerWeek = it)) }
        Question.SUGAR -> Often(d.sugarPerWeek, hue) { choose(d.copy(sugarPerWeek = it)) }
        Question.SUGAR_UNIT -> {
            AnswerTile("110 mg/dL", hue, d.glucoseUnit == GlucoseUnit.MG_DL, detail = "Common in India, the US and much of Asia") { choose(d.copy(glucoseUnit = GlucoseUnit.MG_DL)) }
            AnswerTile("6.1 mmol/L", hue, d.glucoseUnit == GlucoseUnit.MMOL_L, detail = "Common in the UK, Canada and Australia") { choose(d.copy(glucoseUnit = GlucoseUnit.MMOL_L)) }
        }
        Question.EXERCISE -> NumberPad((0..7).toList(), d.workoutsPerWeek, hue, { "$it" }, describe = { if (it == 1) "1 day" else "$it days" }) { choose(d.copy(workoutsPerWeek = it)) }
        Question.DOCTOR -> PieceGroup { listOf("Every month" to "monthly", "Every 3 months" to "quarterly", "Every 6 months" to "half_yearly", "Once a year" to "yearly", "Only when something is wrong" to "")
            .forEach { (label, key) -> AnswerTile(label, hue, d.doctorVisits == key, shape = InnerPiece) { choose(d.copy(doctorVisits = key)) } } }
        Question.CHECKUP -> PieceGroup { listOf("In the last 3 months" to 1.5, "3 to 6 months ago" to 4.5, "6 to 12 months ago" to 9.0, "More than a year ago" to 18.0, "Never, or not sure" to -1.0)
            .forEach { (label, months) -> AnswerTile(label, hue, d.checkupMonthsAgo == months, shape = InnerPiece) { choose(d.copy(checkupMonthsAgo = months)) } } }
        Question.CONTACT -> {
            Field(d.contactName, "Name, such as Daughter", null) { set(d.copy(contactName = it)) }
            Field(d.contactPhone, "Phone number", next, KeyboardType.Phone) { set(d.copy(contactPhone = it)) }
        }
        Question.LOOK -> {
            AnswerTile("Standard", hue, !d.simple, detail = "More on each screen") { set(d.copy(simple = false)) }
            LargeSample(hue, d.simple) { set(d.copy(simple = true)) }
        }
        Question.REMINDERS -> {
            Promise("pill", Hue.MEDICINES, "Medicines, repeated until you answer")
            Promise("refill", Hue.SENIOR, "A warning before a medicine runs out")
            Promise("doctor", Hue.LABS, "Doctor visits and tests that are due")
        }
    }
}

@Composable
private fun Often(value: Int?, hue: Hue, onPick: (Int) -> Unit) = PieceGroup {
    listOf("Not regularly" to 0, "Once a week" to 1, "3 times a week" to 3, "Every day" to 7, "Twice a day" to ProfilePlan.TWICE_DAILY).forEach { (label, n) ->
        AnswerTile(label, hue, value == n, shape = InnerPiece, trailing = { WeekTablets(ProfilePlan.days(n.coerceAtMost(7)).takeIf { n > 0 }.orEmpty(), if (n > 7) 2 else 1, hue, value == n) }) { onPick(n) }
    }
}

/** The week as seven tablets, filled on the days an answer means. */
@Composable
private fun WeekTablets(days: List<Int>, rows: Int, hue: Hue, selected: Boolean) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    repeat(rows) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (day in 1..7) Box(Modifier.size(12.dp).clip(CircleShape).background(if (day in days) (if (selected) hue.colors.onFill else hue.colors.fill) else if (selected) hue.colors.onFill.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant))
        }
    }
}

@Composable
private fun Welcome() {
    Text("Health, looked after properly", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
    Text("Medicines, readings and care for you or someone you love. A few quick questions set it up, one at a time.", style = MaterialTheme.typography.bodyLarge)
    Text("Everything stays on this phone. Skip anything you'd rather not answer.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text("Have a backup? Tap Skip, then restore it under More, Settings and backup.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Done(d: Draft, medCount: Int) {
    Text(if (d.name.isBlank() || d.other) "All set" else "All set, ${d.name.trim()}", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
    val reminders = ProfilePlan.reminders(d.profile(null), LocalDate.now())
    if (reminders.isEmpty() && medCount == 0) Text("You can add medicines, readings and reminders whenever you like.", style = MaterialTheme.typography.bodyLarge)
    else Text("Here's what VitaSync will do for you:", style = MaterialTheme.typography.bodyLarge)
    if (medCount > 0) Promise("pill", Hue.MEDICINES, if (medCount == 1) "Remind you about 1 medicine" else "Remind you about $medCount medicines")
    reminders.forEach { r ->
        val (icon, hue) = when (r.title) {
            ProfilePlan.BP, ProfilePlan.BP_EVENING -> "heart_pressure" to Hue.HEART
            ProfilePlan.SUGAR, ProfilePlan.SUGAR_EVENING -> "blood_sugar" to Hue.SUGAR
            ProfilePlan.EXERCISE -> "workout" to Hue.STEPS
            else -> "doctor" to Hue.LABS
        }
        Promise(icon, hue, r.title, CadenceSchedule.scheduleSummary(r.frequency, r.minuteOfDay, r.daysOfWeek, r.dayOfMonth, r.monthOfYear))
    }
    if (d.contactPhone.isNotBlank()) Promise("emergency", Hue.EMERGENCY, "Keep ${d.contactName.ifBlank { "your contact" }} one tap away")
    if (reminders.isNotEmpty()) Text("Change any time under Medicines, Reminders.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Promise(icon: String, hue: Hue, title: String, detail: String? = null) = Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
    VitaIcon(icon, hue, size = 44.dp)
    Spacer(Modifier.width(14.dp))
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Field(value: String, label: String, onDone: (() -> Unit)?, type: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) = OutlinedTextField(
    value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, textStyle = MaterialTheme.typography.titleLarge, shape = RoundedCornerShape(16.dp),
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, keyboardType = type, imeAction = ImeAction.Next),
    keyboardActions = if (onDone != null) KeyboardActions(onNext = { onDone() }) else KeyboardActions.Default,
)
