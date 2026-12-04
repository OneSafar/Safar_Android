package com.safarparmar.app.ui.components.sharing

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.safarparmar.app.R
import com.safarparmar.app.ui.components.popups.SafarModalBottomSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SafarStoryPreview(story: SafarStory, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var file by remember(story) { mutableStateOf<File?>(null) }
    var error by remember(story) { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(story, attempt) {
        error = null
        try {
            file = withContext(Dispatchers.IO) { SafarStoryImage.render(context, story) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = R.string.safar_story_image_failed
        }
    }

    fun save(uri: android.net.Uri? = null) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val source = file ?: SafarStoryImage.render(context, story)
                    if (uri != null) SafarStoryImage.copyTo(context, source, uri)
                    else SafarStoryImage.saveToGallery(context, source)
                }
                error = R.string.safar_story_saved
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = R.string.safar_story_save_failed
            } finally {
                saving = false
            }
        }
    }
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) save(uri)
    }

    SafarModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.safar_story_preview), style = MaterialTheme.typography.titleLarge)
            val source = file
            if (source != null) {
                AsyncImage(
                    model = source,
                    contentDescription = listOf(story.heading, story.title, story.subtitle, story.detail, story.footnote)
                        .filter(String::isNotBlank).joinToString(". "),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    contentScale = ContentScale.Fit,
                )
                Button(onClick = {
                    error = try {
                        SafarStoryImage.share(context, source)
                        null
                    } catch (_: Exception) {
                        R.string.safar_story_share_failed
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.shabdkosh_share_story))
                }
                OutlinedButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= 29) save()
                        else createDocument.launch(source.name)
                    },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.safar_story_save))
                }
            } else if (error == null) {
                CircularProgressIndicator()
            } else {
                Button(onClick = { attempt++ }) { Text(stringResource(R.string.shabdkosh_retry)) }
            }
            error?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
        }
    }
}
