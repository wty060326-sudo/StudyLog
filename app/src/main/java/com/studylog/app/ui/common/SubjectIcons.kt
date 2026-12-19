package com.studylog.app.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.ui.graphics.vector.ImageVector
import com.studylog.app.data.local.entity.SubjectIconKeys

object SubjectIcons {

    fun iconFor(key: String): ImageVector = when (key) {
        SubjectIconKeys.BOOK -> Icons.AutoMirrored.Rounded.MenuBook
        SubjectIconKeys.MATH -> Icons.Rounded.Calculate
        SubjectIconKeys.CODE -> Icons.Rounded.Code
        SubjectIconKeys.LANGUAGE -> Icons.Rounded.Translate
        SubjectIconKeys.SCIENCE -> Icons.Rounded.Science
        SubjectIconKeys.WRITING -> Icons.Rounded.EditNote
        SubjectIconKeys.EXAM -> Icons.Rounded.Quiz
        SubjectIconKeys.ART -> Icons.Rounded.Brush
        SubjectIconKeys.MUSIC -> Icons.Rounded.MusicNote
        SubjectIconKeys.HEADPHONES -> Icons.Rounded.Headphones
        SubjectIconKeys.LAW -> Icons.Rounded.Gavel
        else -> Icons.Rounded.AutoStories
    }

    fun labelFor(key: String): String = when (key) {
        SubjectIconKeys.BOOK -> "课本"
        SubjectIconKeys.MATH -> "数学"
        SubjectIconKeys.CODE -> "编程"
        SubjectIconKeys.LANGUAGE -> "语言"
        SubjectIconKeys.SCIENCE -> "科学"
        SubjectIconKeys.WRITING -> "写作"
        SubjectIconKeys.EXAM -> "考证"
        SubjectIconKeys.ART -> "艺术"
        SubjectIconKeys.MUSIC -> "音乐"
        SubjectIconKeys.HEADPHONES -> "听力"
        SubjectIconKeys.LAW -> "法学"
        else -> "通用"
    }
}
