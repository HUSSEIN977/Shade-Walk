package com.um.coolspot.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.um.coolspot.data.CampusReport
import com.um.coolspot.data.PhotoSuggestion
import com.um.coolspot.data.ReportCategory
import com.um.coolspot.data.ReportPhotos
import com.um.coolspot.data.Severity
import com.um.coolspot.data.TextSuggestion
import com.um.coolspot.ui.AppViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportScreen(vm: AppViewModel) {
    /** Null until a type is suggested or selected. */
    var category by remember { mutableStateOf<ReportCategory?>(null) }
    var severity by remember { mutableStateOf(Severity.MEDIUM) }
    var place by remember { mutableStateOf(vm.currentPlace) }
    var note by remember { mutableStateOf("") }
    var textSuggestion by remember { mutableStateOf<TextSuggestion?>(null) }
    /** A manual choice takes precedence over text suggestions. */
    var pickedByHand by remember { mutableStateOf(false) }
    val timeFormat = remember { SimpleDateFormat("d MMM, HH:mm", Locale.ENGLISH) }
    val context = LocalContext.current
    val cameraUri = remember { ReportPhotos.cameraUri(context) }
    val open = vm.reports.filter { !it.resolved }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        if (saved) vm.attachPhoto(cameraUri)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(vm::attachPhoto)
    }

    LaunchedEffect(vm.suggestion) {
        vm.suggestion?.category?.let {
            category = it
            severity = Severity.suggestedFor(it)
        }
    }

    // Waits for a short pause in typing. A new letter restarts this effect.
    LaunchedEffect(note) {
        if (note.isBlank()) {
            textSuggestion = null
            // Clearing the text re-enables suggestions.
            if (vm.suggestion?.category == null) category = null
            pickedByHand = false
            return@LaunchedEffect
        }
        delay(400)
        textSuggestion = vm.suggestFromText(note)
        val suggested = textSuggestion?.category
        if (!pickedByHand) {
            // Clear the previous text suggestion when there is no confident match.
            category = suggested ?: vm.suggestion?.category
            category?.let { severity = Severity.suggestedFor(it) }
        }
    }

    ScreenColumn {
        Text("Report a problem", style = MaterialTheme.typography.titleLarge)
        MutedText("Describe the problem in English or Malay to get a suggested type. You can change it before submitting.")

        OutlinedTextField(
            value = note, onValueChange = { note = it },
            label = { Text("Describe the problem") },
            placeholder = { Text("e.g. the fan in the library is not spinning") },
            modifier = Modifier.fillMaxWidth()
        )
        textSuggestion?.let { TextSuggestionCard(it) }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { camera.launch(cameraUri) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                Text("Take photo")
            }
            OutlinedButton(
                onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                Text("Gallery")
            }
        }

        vm.draftPhoto?.let { path -> DraftPhoto(path, onRemove = vm::discardDraftPhoto) }
        if (vm.analysingPhoto) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Checking photo…", modifier = Modifier.padding(start = 10.dp))
            }
        }
        vm.photoError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        vm.suggestion?.let { SuggestionCard(it) }

        Text("What's the problem?", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReportCategory.entries.forEach { option ->
                FilterChip(
                    selected = category == option,
                    onClick = { category = option; severity = Severity.suggestedFor(option); pickedByHand = true },
                    label = { Text(option.label) }
                )
            }
        }
        Text("How serious?", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Severity.entries.forEach { option ->
                FilterChip(selected = severity == option, onClick = { severity = option }, label = { Text(option.label) })
            }
        }
        PlacePicker("Where", place, { place = it })
        Button(
            enabled = !vm.analysingPhoto && category != null,
            onClick = {
                category?.let { vm.addReport(it, place, note, severity) }
                note = ""
                category = null
                severity = Severity.MEDIUM
                pickedByHand = false
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (category == null) "Choose a problem type first" else "Submit report") }

        if (open.isNotEmpty()) {
            SectionCard("Hot spots to fix") {
                val byPlace = open.groupBy { it.placeName }.toList()
                    .sortedByDescending { (_, reports) -> reports.sumOf { it.severity.weight } }
                    .take(5)
                val highest = byPlace.first().second.sumOf { it.severity.weight }
                byPlace.forEach { (name, reports) ->
                    Column(Modifier.padding(top = 10.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text("${reports.size} open", style = MaterialTheme.typography.bodyMedium)
                        }
                        LinearProgressIndicator(
                            progress = { reports.sumOf { it.severity.weight }.toFloat() / highest },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(8.dp)
                        )
                    }
                }
            }
        }

        if (vm.reports.isEmpty()) {
            MutedText("No reports yet.")
        }
        vm.reports.forEach { report ->
            ReportRow(report, timeFormat.format(Date(report.timeMillis)), vm)
        }
        MutedText("Reports are saved on this phone for now. They don't reach the facilities office yet.")
    }
}

@Composable
private fun DraftPhoto(path: String, onRemove: () -> Unit) {
    val photo = remember(path) { ReportPhotos.thumbnail(path)?.asImageBitmap() } ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            photo, contentDescription = "Your photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(96.dp).clip(MaterialTheme.shapes.small)
        )
        TextButton(onClick = onRemove) { Text("Remove photo") }
    }
}

@Composable
private fun TextSuggestionCard(suggestion: TextSuggestion) {
    val category = suggestion.category
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.AutoAwesome, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 10.dp)
            )
            Column {
                if (category != null) {
                    Text("Suggested type: ${category.label}", style = MaterialTheme.typography.titleMedium)
                    MutedText("${suggestion.confidencePercent}% sure, from your description. Change it below if it's wrong.")
                } else {
                    Text("No suggestion yet", style = MaterialTheme.typography.titleMedium)
                    MutedText("It may not be a heat or shade problem. Add more detail, or choose a type below.")
                }
            }
        }
    }
}

@Composable
private fun SuggestionCard(suggestion: PhotoSuggestion) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.AutoAwesome, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 10.dp)
            )
            Column {
                val category = suggestion.category
                if (category != null) {
                    Text("Suggested type: ${category.label}", style = MaterialTheme.typography.titleMedium)
                    MutedText("Looks like ${suggestion.seen.label} (${suggestion.confidencePercent}% sure). Change it if it's wrong.")
                } else {
                    Text("No suggestion yet", style = MaterialTheme.typography.titleMedium)
                    MutedText("Please choose the problem below.")
                }
                if (suggestion.alternatives.isNotEmpty()) {
                    MutedText("Also maybe: " + suggestion.alternatives.joinToString(", ") { it.label })
                }
            }
        }
    }
}

@Composable
private fun ReportRow(report: CampusReport, time: String, vm: AppViewModel) {
    val photo = remember(report.photoPath) {
        report.photoPath?.let { ReportPhotos.thumbnail(it)?.asImageBitmap() }
    }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (photo != null) {
                Image(
                    photo, contentDescription = "Report photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.padding(end = 12.dp).size(64.dp).clip(MaterialTheme.shapes.small)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(report.category.label, style = MaterialTheme.typography.titleMedium)
                MutedText("${report.severity.label} priority · ${report.placeName} · $time")
                if (report.note.isNotBlank()) {
                    Text(report.note, style = MaterialTheme.typography.bodyMedium)
                }
            }
            IconButton(onClick = { vm.deleteReport(report) }) {
                Icon(Icons.Default.Close, contentDescription = "Delete report")
            }
        }
        TextButton(onClick = { vm.toggleResolved(report) }) {
            Text(if (report.resolved) "Resolved · Reopen" else "Mark as resolved")
        }
    }
}
