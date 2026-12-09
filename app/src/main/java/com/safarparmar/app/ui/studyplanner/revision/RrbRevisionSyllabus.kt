package com.safarparmar.app.ui.studyplanner.revision

import android.content.Context
import com.google.gson.GsonBuilder
import com.safarparmar.app.data.remote.TemplateTopicDeserializer
import com.safarparmar.app.domain.model.studyplanner.ExamTemplate
import com.safarparmar.app.domain.model.studyplanner.TemplateTopic
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RrbRevisionSyllabus @Inject constructor(@ApplicationContext private val context: Context) {
    private val gson = GsonBuilder()
        .registerTypeAdapter(TemplateTopic::class.java, TemplateTopicDeserializer())
        .create()

    suspend fun load(): ExamTemplate? = withContext(Dispatchers.IO) {
        runCatching {
            context.assets.open("rrb-ntpc-revision-syllabus.json").bufferedReader().use {
                gson.fromJson(it, ExamTemplate::class.java)
            }
        }.getOrNull()
    }
}
